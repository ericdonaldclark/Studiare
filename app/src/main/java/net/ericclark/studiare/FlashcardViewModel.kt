package net.ericclark.studiare

import android.app.Application
import android.content.Context
import androidx.compose.remote.creation.first
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import net.ericclark.studiare.screens.Dialogs.pendingVoiceLanguagesFor
import net.ericclark.studiare.data.*
import net.ericclark.studiare.screens.UI_Components.ModeOption
import net.ericclark.studiare.components.*
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import net.ericclark.studiare.screens.Dialogs.AnkiMappingConfig
import net.ericclark.studiare.screens.Dialogs.CreateStudySessionDialog
import net.ericclark.studiare.screens.Dialogs.PendingCreateSession
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import java.util.concurrent.TimeUnit

/** [FlashcardViewModel]'s reactive (re)scheduling trigger for Scheduled Export Backup's periodic WorkManager job. */
private data class BackupScheduleState(val enabled: Boolean, val unit: Int, val count: Int, val destination: Int)

enum class ConflictResolutionStrategy {
    USE_CLOUD_WIPE_LOCAL,
    USE_LOCAL_WIPE_CLOUD,
    MERGE_KEEP_LOCAL, // Overwrite cloud matches with local
    MERGE_KEEP_CLOUD  // Keep cloud matches, add new local
}

sealed class PaneDestination(val paneKey: String) {
    data object DeckList : PaneDestination("deckList")
    data class SetManager(val deckId: String) : PaneDestination("set:$deckId")
    // autoOpen mirrors the "?autoOpen=" query param the NavController route accepts
    // (e.g. "study"/"quiz"/"game"/"fsrs" from the Study split-button's dropdown) — it's
    // excluded from paneKey on purpose so re-pushing the same deck's pane still dedupes.
    data class StudyModeSelection(val deckId: String, val autoOpen: String? = null) : PaneDestination("study:$deckId")
    data class SavedSessions(val deckId: String) : PaneDestination("sessions:$deckId")
    // Add more cases here as you add new drill-down layers (card browser, etc.)
}

/**
 * The pane-stack equivalent of [NavController.realSetManagerAncestors] (CommonCards.kt) - the
 * deck ids with a genuine [PaneDestination.SetManager] pane currently on [paneStack], in stack
 * order (root first), resolved to their [Deck] via [allDecks], with [currentDeckId] itself dropped
 * from the end if the current pane happens to be one of the matches. Drives [BreadcrumbsBar]'s
 * displayed trail (when shown inside a pane) from the real pane-stack history instead of the full
 * `parentDeckId` hierarchy - a flat jump (e.g. Home's own nested-set carousel pushing straight to
 * `StudyModeSelection` after `DeckList`, never pushing the parent deck's own `SetManager` pane)
 * must NOT show that parent as an ancestor, since there's no real pane left to go back to.
 */
fun paneStackSetManagerAncestors(paneStack: List<PaneDestination>, allDecks: List<Deck>, currentDeckId: String): List<Deck> {
    val matches = paneStack.mapNotNull { dest ->
        (dest as? PaneDestination.SetManager)?.let { sm -> allDecks.find { it.id == sm.deckId } }
    }
    return if (matches.lastOrNull()?.id == currentDeckId) matches.dropLast(1) else matches
}

/**
 * The main ViewModel for the application. It handles business logic and delegates
 * infrastructure/syncing/audio/study operations to specialized Managers.
 */
class FlashcardViewModel(application: Application) : AndroidViewModel(application) {

    // --- Core Dependencies ---
    // Initialize these FIRST so they are available for the Managers below
    private val preferenceManager = PreferenceManager(application)
    private val cardUtils = CardUtils()

    // --- Bulk/Simple Editor scroll position hand-off ---
    // Deliberately a one-shot hand-off, not a general "remember where I left off" cache: a
    // position is only ever written right before the Bulk/Simple Editor toggle button navigates
    // to the other editor, and reading it immediately clears it. So it only ever restores a
    // position when the *other* editor is the very next screen visited for this deck — leaving
    // the editor some other way (back, Decks list, etc.) and returning later always falls back to
    // that screen's normal default scroll position, never a stale one from last time.
    private val bulkEditorScrollHandoff = mutableMapOf<String, Pair<Int, Int>>()
    private val simpleEditorScrollHandoff = mutableMapOf<String, Pair<Int, Int>>()

    fun consumeBulkEditorScrollHandoff(deckId: String): Pair<Int, Int>? = bulkEditorScrollHandoff.remove(deckId)
    fun setBulkEditorScrollHandoff(deckId: String, index: Int, offset: Int) { bulkEditorScrollHandoff[deckId] = index to offset }

    fun consumeSimpleEditorScrollHandoff(deckId: String): Pair<Int, Int>? = simpleEditorScrollHandoff.remove(deckId)
    fun setSimpleEditorScrollHandoff(deckId: String, index: Int, offset: Int) { simpleEditorScrollHandoff[deckId] = index to offset }

    // --- Universal search "jump to item" hand-off ---
    // Same one-shot shape as the scroll hand-offs above, but keyed by (parent id, item id)
    // instead of a raw scroll position - the destination screen resolves the item's current
    // index itself once its list is loaded, then scrolls to it and flashes it, rather than being
    // told a position that could already be stale by the time it gets there.
    private var pendingHighlight: Pair<String, String>? = null
    // A screen that's already mounted when setPendingHighlight is called (e.g. the Decks screen's
    // own grid, reached from its own search icon rather than by navigating to it) won't naturally
    // re-run a LaunchedEffect(Unit) consumption the way a freshly-navigated-to screen does - this
    // strictly-increasing counter gives such a screen something to key its own LaunchedEffect on
    // instead, so it re-checks every time a new highlight is requested, not just once on mount.
    private val _pendingHighlightVersion = MutableStateFlow(0)
    val pendingHighlightVersion: StateFlow<Int> = _pendingHighlightVersion

    fun setPendingHighlight(parentId: String, itemId: String) {
        pendingHighlight = parentId to itemId
        _pendingHighlightVersion.update { it + 1 }
    }
    // --- Universal search recents (3 recent queries + 7 recent items) ---
    val recentSearches: StateFlow<List<String>> = preferenceManager.recentSearchesFlow
        .map { it.take(UNIVERSAL_RECENT_SEARCH_LIMIT) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Records [query] as the most recent search, deduping case-insensitively (an existing entry
     * moves to the front rather than duplicating) and capping the stored list at 3. */
    fun addRecentSearch(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            val updated = net.ericclark.studiare.search.prependRecentSearchQuery(
                recentSearches.value,
                query,
                UNIVERSAL_RECENT_SEARCH_LIMIT
            )
            preferenceManager.setRecentSearches(updated)
        }
    }

    fun clearRecentSearches() { viewModelScope.launch { preferenceManager.setRecentSearches(emptyList()) } }

    val recentSearchItems: StateFlow<List<net.ericclark.studiare.search.RecentSearchItemKey>> = preferenceManager.recentSearchItemsFlow
        .map { it.take(UNIVERSAL_RECENT_ITEM_LIMIT) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun addRecentSearchItem(type: net.ericclark.studiare.search.SearchResultType, id: String) {
        if (id.isBlank()) return
        val key = net.ericclark.studiare.search.RecentSearchItemKey(type, id)
        viewModelScope.launch {
            val updated = net.ericclark.studiare.search.prependRecentSearchItem(
                recentSearchItems.value,
                key,
                UNIVERSAL_RECENT_ITEM_LIMIT
            )
            preferenceManager.setRecentSearchItems(updated)
        }
    }

    fun clearRecentSearchItems() { viewModelScope.launch { preferenceManager.setRecentSearchItems(emptyList()) } }

    // --- Settings search recent items (separate from Universal Search, capped at 10) ---
    val settingsRecentItems: StateFlow<List<net.ericclark.studiare.search.RecentSearchItemKey>> = preferenceManager.settingsRecentItemsFlow
        .map { it.take(SETTINGS_RECENT_ITEM_LIMIT) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun addSettingsRecentItem(type: net.ericclark.studiare.search.SearchResultType, id: String) {
        if (id.isBlank()) return
        val key = net.ericclark.studiare.search.RecentSearchItemKey(type, id)
        viewModelScope.launch {
            val updated = net.ericclark.studiare.search.prependRecentSearchItem(
                settingsRecentItems.value,
                key,
                SETTINGS_RECENT_ITEM_LIMIT
            )
            preferenceManager.setSettingsRecentItems(updated)
        }
    }

    fun clearSettingsRecentItems() { viewModelScope.launch { preferenceManager.setSettingsRecentItems(emptyList()) } }

    // --- Media storage folder ---
    /** The user-granted shared-storage folder (a SAF tree Uri, as a string) new card media is
     * copied into, or null if no folder has been granted yet (or the grant was revoked) — see
     * [net.ericclark.studiare.components.MediaStorageUtils.copyMediaToStorage]. */
    val mediaFolderUri: StateFlow<String?> = preferenceManager.mediaFolderUriFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setMediaFolderUri(uri: String?) { viewModelScope.launch { preferenceManager.setMediaFolderUri(uri) } }

    /** The result [migrateMediaFolder] reports back — Settings' "Change Folder" flow drives its
     * progress dialog and success/failure messaging off this. */
    sealed class MediaFolderMigrationResult {
        object Success : MediaFolderMigrationResult()
        object NothingToMigrate : MediaFolderMigrationResult()
        data class Failed(val reason: String) : MediaFolderMigrationResult()
    }

    /**
     * Moves every card/deck's media from the currently-granted folder to [newFolderUri]: copies
     * every referenced file (via [net.ericclark.studiare.components.MediaStorageUtils.copyAllMediaToNewFolder]),
     * rewrites and persists every affected [Card]/[Deck] to point at the new files, only then
     * switches [mediaFolderUri] to [newFolderUri], and finally deletes the old files. Each step
     * only runs once the previous one has durably succeeded, so a failure or process death at any
     * point leaves the old folder/preference/references fully intact rather than half-migrated.
     */
    fun migrateMediaFolder(
        context: android.content.Context,
        newFolderUri: String,
        onProgress: (copied: Int, total: Int) -> Unit,
        onResult: (MediaFolderMigrationResult) -> Unit
    ) {
        val oldFolderUri = mediaFolderUri.value
        if (oldFolderUri == null) {
            // Nothing to move — this is really just a first-time grant, same as "Choose Folder".
            setMediaFolderUri(newFolderUri)
            onResult(MediaFolderMigrationResult.NothingToMigrate)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val decks = deckDao.getAllActiveDecks().first()
                val cards = cardDao.getAllActiveCards().first()

                when (val copyResult = net.ericclark.studiare.components.MediaStorageUtils.copyAllMediaToNewFolder(
                    context, oldFolderUri, newFolderUri, decks, cards
                ) { copied, total -> onProgress(copied, total) }) {
                    is net.ericclark.studiare.components.MediaStorageUtils.MediaFolderCopyResult.NothingToCopy -> {
                        preferenceManager.setMediaFolderUri(newFolderUri)
                        withContext(Dispatchers.Main) { onResult(MediaFolderMigrationResult.NothingToMigrate) }
                    }
                    is net.ericclark.studiare.components.MediaStorageUtils.MediaFolderCopyResult.Failed -> {
                        withContext(Dispatchers.Main) { onResult(MediaFolderMigrationResult.Failed(copyResult.reason)) }
                    }
                    is net.ericclark.studiare.components.MediaStorageUtils.MediaFolderCopyResult.Success -> {
                        val movedUris = copyResult.movedUris
                        fun remap(content: String) = movedUris[content] ?: content

                        val updatedDecks = decks.filter { deck ->
                            deck.frontNoteTemplates.any { it.content in movedUris } || deck.backNoteTemplates.any { it.content in movedUris }
                        }.map { deck ->
                            deck.copy(
                                frontNoteTemplates = deck.frontNoteTemplates.map { it.copy(content = remap(it.content)) },
                                backNoteTemplates = deck.backNoteTemplates.map { it.copy(content = remap(it.content)) }
                            )
                        }
                        val updatedCards = cards.filter { card ->
                            card.frontNotes.any { it.content in movedUris } || card.backNotes.any { it.content in movedUris }
                        }.map { card ->
                            card.copy(
                                frontNotes = card.frontNotes.map { it.copy(content = remap(it.content)) },
                                backNotes = card.backNotes.map { it.copy(content = remap(it.content)) }
                            )
                        }

                        if (updatedDecks.isNotEmpty()) deckDao.insertOrUpdateAll(updatedDecks)
                        if (updatedCards.isNotEmpty()) cardDao.insertOrUpdateAll(updatedCards)

                        preferenceManager.setMediaFolderUri(newFolderUri)
                        net.ericclark.studiare.components.MediaStorageUtils.deleteMigratedFiles(context, movedUris.keys)

                        withContext(Dispatchers.Main) { onResult(MediaFolderMigrationResult.Success) }
                    }
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Media folder migration failed", e)
                withContext(Dispatchers.Main) { onResult(MediaFolderMigrationResult.Failed(e.message ?: "Migration failed")) }
            }
        }
    }
    fun consumePendingHighlight(parentId: String): String? {
        val (pendingParentId, itemId) = pendingHighlight ?: return null
        if (pendingParentId != parentId) return null
        pendingHighlight = null
        return itemId
    }

    /** Like [consumePendingHighlight], but for a shared [parentId] many independent callers check
     * at once (e.g. every individual Settings row, all watching "settings-row") — only clears the
     * pending highlight, and returns true, when [itemId] matches too, so the one caller it was
     * actually meant for is the only one that consumes it. */
    fun consumePendingHighlightIfMatches(parentId: String, itemId: String): Boolean {
        val (pendingParentId, pendingItemId) = pendingHighlight ?: return false
        if (pendingParentId != parentId || pendingItemId != itemId) return false
        pendingHighlight = null
        return true
    }

    // --- BYOB Credentials & State ---
    private val credentialManager = FirebaseCredentialManager(application)

    private val _isBackendConnected = MutableStateFlow(credentialManager.hasCredentials())
    val isBackendConnected: StateFlow<Boolean> = _isBackendConnected

    private val _backendProjectId = MutableStateFlow(credentialManager.getActiveProjectId())
    val backendProjectId: StateFlow<String?> = _backendProjectId
    private var dynamicApp: com.google.firebase.FirebaseApp? = null
    private var auth: FirebaseAuth? = null
    private var db: FirebaseFirestore? = null

    // --- NEW: ROOM DATABASE ---
    private val database = AppDatabase.getDatabase(application)
    private val deckDao: DeckDao = database.deckDao()
    private val cardDao: CardDao = database.cardDao()
    private val tagDao: TagDao = database.tagDao()
    private val templateSetDao: TemplateSetDao = database.templateSetDao()
    private val sessionPresetDao: SessionPresetDao = database.sessionPresetDao()
    private val sessionDao: SessionDao = database.sessionDao()
    private val deckCollectionDao: DeckCollectionDao = database.deckCollectionDao()

    var hasStartedLoading = false

    // Set once by DecksScreen (the start destination) the first time its own deckTilesSettled
    // gate (see DecksScreen.kt) flips true — i.e. once the real deck grid has actually settled
    // and faded in, not merely once this ViewModel object exists. MainActivity's splash screen
    // keep-on-screen condition also waits on this, so the splash (a cheap, static system window)
    // covers the expensive first composition of the real grid instead of the grid's own chrome
    // (nav bar/header) appearing with a visibly blank body underneath for up to ~1s while the
    // tiles are still composing — confirmed via cold-start screen recording.
    var decksScreenContentReady by mutableStateOf(false)

    // Null until the real DataStore-persisted value has actually loaded — MainActivity reads this
    // (not the eagerly-shared startupTab StateFlow below) to decide the NavHost's startDestination
    // on cold start, because that StateFlow's seeded default (HOME) is reliably what .value reads
    // as during the very first composition pass, before the eager collector coroutine has had a
    // chance to run and replace it with the persisted value - reading it synchronously via
    // remember{} on first composition picked up that stale default every time, so "open to
    // Pinned/Recents" silently did nothing. Resolved once, here, via a real suspend read.
    var startupTabResolved by mutableStateOf<StartupTab?>(null)
        private set

    // --- Managers ---

    // 1. Initialize AuthAndSyncManager
    private val authAndSyncManager = AuthAndSyncManager(
        context = application,
        db = db,
        auth = auth,
        preferenceManager = preferenceManager,
        viewModelScope = viewModelScope,
        onProcessingChanged = { isProcessing = it }
    )

    // Plain Dispatchers.IO gives no ordering guarantee between two coroutines launched close
    // together - its thread pool can run and finish them in either order. StudySessionManager
    // (pauseSessionClock in particular) and ordinary in-session autosaves both fire off
    // independent, un-awaited sessionDao writes to the same row via saveSession below; without
    // this, a slightly older autosave's write (still carrying pre-pause accumulatedTimeSeconds)
    // could land on a DB thread *after* the correct, just-folded pause write and silently
    // overwrite it - the resumed session would then read back a lower elapsed time than was
    // actually banked. limitedParallelism(1) makes every coroutine launched on this dispatcher
    // instance run strictly in launch order, one at a time, while staying off the main thread -
    // a cheap, sufficient fix given how infrequent and small these writes are.
    private val sessionWriteDispatcher = Dispatchers.IO.limitedParallelism(1)

    // 2. Initialize StudySessionManager
    private val studySessionManager = StudySessionManager(
        cardUtils = cardUtils,
        viewModelScope = viewModelScope,
        getStudyState = { studyState },
        setStudyState = { studyState = it },
        getAllDecks = { _allDecksWithCards.value ?: emptyList() },
        getAllActiveSessions = { _allActiveSessions.value },
        onToastMessage = { toastMessage = it },
        saveCard = { card -> updateCard(card) },
        saveDeck = { deck -> viewModelScope.launch(Dispatchers.IO) { deckDao.insertOrUpdate(deck.copy(isPendingSync = true)) } },
        saveSession = { session -> viewModelScope.launch(sessionWriteDispatcher) { sessionDao.insertOrUpdate(session.copy(isPendingSync = true)) } },
        deleteSessionById = { sessionId -> viewModelScope.launch(sessionWriteDispatcher) { sessionDao.softDelete(sessionId) } }
    )

    // 3. Initialize AudioServiceManager
    private val audioServiceManager by lazy {
        AudioServiceManager(
            context = getApplication(),
            preferenceManager = preferenceManager,
            viewModelScope = viewModelScope,
            getCurrentStudyState = { studyState },
            onAudioProgressUpdate = { index -> updateAudioSessionProgress(index) }
        )
    }

    // 4. Initialize ImportExportManager
    private val importExportManager by lazy {
        ImportExportManager(
            db = db,
            preferenceManager = preferenceManager,
            viewModelScope = viewModelScope,
            userIdProvider = { authAndSyncManager.userId.value },
            getLocalDecks = { localDecks },
            getLocalCards = { localCards },
            getLocalTags = { tags.value },
            getLocalTemplateSets = { templateSets.value },
            onProcessingChanged = { isProcessing = it },
            onOverwriteConfirmationChanged = { _overwriteConfirmation.value = it },
            getOverwriteConfirmation = { _overwriteConfirmation.value },
            onMediaConflictDetected = { count, resolve -> _pendingAnkiMediaConflict.value = PendingAnkiMediaConflict(count, resolve) },
            safeWrite = { task -> authAndSyncManager.safeWrite(task) },
            // Redirect saves to Room DAOs
            saveDeckToFirestore = { deck -> deckDao.insertOrUpdate(deck.copy(isPendingSync = true)) },
            saveCardToFirestore = { card -> cardDao.insertOrUpdate(card.copy(isPendingSync = true)) },
            saveTagsLocally = { tagsToSave -> tagDao.insertOrUpdateAll(tagsToSave.map { it.copy(isPendingSync = true) }) },
            saveTemplateSetsLocally = { templateSetsToSave -> templateSetDao.insertOrUpdateAll(templateSetsToSave.map { it.copy(isPendingSync = true) }) },
            onError = { importError = it },
            onImportCompleted = { importCompleted = true }
        )
    }

    // --- Constants / Utils ---
    private val TAG = "FlashcardViewModel"

    val buildTime: Long = BuildConfig.BUILD_TIME

    // --- Coroutine Handling ---
    private val errorHandler = CoroutineExceptionHandler { _, exception ->
        AppLogger.e(TAG, "Uncaught coroutine exception", exception)
    }

    // --- Delegated State Flows (Auth & Data) ---
    val isUserAnonymous: StateFlow<Boolean> get() = authAndSyncManager.isUserAnonymous
    val userEmail: StateFlow<String?> get() = authAndSyncManager.userEmail
    val isSyncSetupPending: StateFlow<Boolean> get() = authAndSyncManager.isSyncSetupPending
    val showConflictDialog: StateFlow<Boolean> get() = authAndSyncManager.showConflictDialog
    val tags: StateFlow<List<TagDefinition>> = tagDao.getAllActiveTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val templateSets: StateFlow<List<TemplateSet>> = templateSetDao.getAllActiveTemplateSets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val presets: StateFlow<List<SessionPreset>> = sessionPresetDao.getAllActiveSessionPresets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val defaultDeckOptions: StateFlow<DefaultDeckOptions?> = preferenceManager.defaultDeckOptionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val tagNormalization: StateFlow<TagNormalizationSettings> = preferenceManager.tagNormalizationFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TagNormalizationSettings())

    // --- Delegated State Flows (Audio) ---
    val audioFeedback: StateFlow<String?> get() = audioServiceManager.audioFeedback
    val audioCardIndex: StateFlow<Int> get() = audioServiceManager.audioCardIndex
    val audioIsFlipped: StateFlow<Boolean> get() = audioServiceManager.audioIsFlipped
    val audioIsPlaying: StateFlow<Boolean> get() = audioServiceManager.audioIsPlaying
    val isAudioServiceBound: StateFlow<Boolean> get() = audioServiceManager.isAudioServiceBound

    // --- Delegated State Flows (Sync Status) ---
    val isSyncing: StateFlow<Boolean> get() = authAndSyncManager.isSyncing
    val hasPendingChanges: StateFlow<Boolean> get() = authAndSyncManager.hasPendingChanges



    fun checkPendingChanges() {
        authAndSyncManager.checkPendingChanges()
    }

    val deckSortMode: StateFlow<DeckSortMode> = preferenceManager.deckSortModeFlow
        .map { DeckSortMode.fromInt(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DeckSortMode.A_TO_Z)
    val showPinnedDecksFirst: StateFlow<Boolean> = preferenceManager.showPinnedDecksFirstFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    fun setShowPinnedDecksFirst(enabled: Boolean) {
        viewModelScope.launch { preferenceManager.setShowPinnedDecksFirst(enabled) }
    }
    val deckViewMode: StateFlow<Int> = preferenceManager.deckViewModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    // Nullable (not seeded to 1) + Eagerly so the persisted stop loads during splash and
    // DecksScreen can distinguish "DataStore hasn't emitted yet" from "saved value is 1" —
    // avoiding a brief flash of the multi-column button selected on startup when left in 1-col.
    val decksColumnSplitStop: StateFlow<Int?> = preferenceManager.decksColumnSplitStopFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    fun setDecksColumnSplitStop(stop: Int) {
        viewModelScope.launch { preferenceManager.setDecksColumnSplitStop(stop) }
    }

    // --- Study Hub active-session sort/grouping (global, same for every deck) ---
    val groupByCategory: StateFlow<Boolean> = preferenceManager.groupByCategoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val groupByMode: StateFlow<Boolean> = preferenceManager.groupByModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val categorySortMode: StateFlow<GroupSortMode> = preferenceManager.categorySortModeFlow
        .map { GroupSortMode.fromInt(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GroupSortMode.MOST_RECENT)
    val categorySortDirection: StateFlow<Direction> = preferenceManager.categorySortDirectionFlow
        .map { it.toDirection() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Direction.DESC)
    val modeSortMode: StateFlow<GroupSortMode> = preferenceManager.modeSortModeFlow
        .map { GroupSortMode.fromInt(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GroupSortMode.MOST_RECENT)
    val modeSortDirection: StateFlow<Direction> = preferenceManager.modeSortDirectionFlow
        .map { it.toDirection() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Direction.DESC)
    val sessionTileSortMode: StateFlow<SessionTileSortMode> = preferenceManager.sessionTileSortModeFlow
        .map { SessionTileSortMode.fromInt(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SessionTileSortMode.LAST_ACCESSED)
    val sessionTileSortDirection: StateFlow<Direction> = preferenceManager.sessionTileSortDirectionFlow
        .map { it.toDirection() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Direction.DESC)
    // Independent Tree-view mini session tile sort (never alters Study Hub's sessionTileSort*).
    val treeSessionSortMode: StateFlow<TreeSessionSortMode> = preferenceManager.treeSessionSortModeFlow
        .map { TreeSessionSortMode.fromInt(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, TreeSessionSortMode.LAST_ACCESSED)
    val treeSessionSortDirection: StateFlow<Direction> = preferenceManager.treeSessionSortDirectionFlow
        .map { it.toDirection() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Direction.DESC)
    val treeShowPinnedSessionsFirst: StateFlow<Boolean> = preferenceManager.treeShowPinnedSessionsFirstFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    fun setTreeSessionSortMode(mode: TreeSessionSortMode) {
        viewModelScope.launch { preferenceManager.setTreeSessionSortMode(mode.value) }
    }
    fun setTreeSessionSortDirection(direction: Direction) {
        viewModelScope.launch { preferenceManager.setTreeSessionSortDirection(direction.name) }
    }
    fun setTreeShowPinnedSessionsFirst(enabled: Boolean) {
        viewModelScope.launch { preferenceManager.setTreeShowPinnedSessionsFirst(enabled) }
    }
    // Overrides categorySortMode/categorySortDirection above (but not groupByCategory) when enabled.
    val useCustomCategoryOrder: StateFlow<Boolean> = preferenceManager.useCustomCategoryOrderFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val customCategoryOrder: StateFlow<List<StudyCategory>> = preferenceManager.customCategoryOrderFlow
        .map { StudyCategory.orderFromString(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyCategory.DEFAULT_ORDER)
    val presetPosition: StateFlow<PresetPosition> = preferenceManager.presetPositionFlow
        .map { PresetPosition.fromInt(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PresetPosition.FIRST)
    val useCustomModeOrder: StateFlow<Boolean> = preferenceManager.useCustomModeOrderFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    // Raw stored string, passed through as-is - parsing it into a per-category Map needs the
    // localized `sections` list, which only StudyScreens.kt has (see parseModeOrder).
    val customModeOrderRaw: StateFlow<String?> = preferenceManager.customModeOrderFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- PINNED SCREEN SORT ---
    val pinnedScreenDeckSortMode: StateFlow<DeckSortMode> = preferenceManager.pinnedScreenDeckSortModeFlow
        .map { DeckSortMode.fromInt(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DeckSortMode.A_TO_Z)
    val pinnedScreenCardSortMode: StateFlow<DeckSortMode> = preferenceManager.pinnedScreenCardSortModeFlow
        .map { DeckSortMode.fromInt(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DeckSortMode.A_TO_Z)
    val pinnedScreenSessionSortMode: StateFlow<SessionTileSortMode> = preferenceManager.pinnedScreenSessionSortModeFlow
        .map { SessionTileSortMode.fromInt(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SessionTileSortMode.LAST_ACCESSED)
    val pinnedScreenSessionSortDirection: StateFlow<Direction> = preferenceManager.pinnedScreenSessionSortDirectionFlow
        .map { it.toDirection() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Direction.DESC)
    val pinnedScreenSectionOrder: StateFlow<List<PinnedSectionType>> = preferenceManager.pinnedScreenSectionOrderFlow
        .map { PinnedSectionType.fromString(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PinnedSectionType.DEFAULT_ORDER)
    fun setPinnedScreenDeckSortMode(mode: DeckSortMode) { viewModelScope.launch { preferenceManager.setPinnedScreenDeckSortMode(mode.value) } }
    fun setPinnedScreenCardSortMode(mode: DeckSortMode) { viewModelScope.launch { preferenceManager.setPinnedScreenCardSortMode(mode.value) } }
    fun setPinnedScreenSessionSortMode(mode: SessionTileSortMode) { viewModelScope.launch { preferenceManager.setPinnedScreenSessionSortMode(mode.value) } }
    fun setPinnedScreenSessionSortDirection(direction: Direction) { viewModelScope.launch { preferenceManager.setPinnedScreenSessionSortDirection(direction.name) } }
    fun setPinnedScreenSectionOrder(order: List<PinnedSectionType>) { viewModelScope.launch { preferenceManager.setPinnedScreenSectionOrder(PinnedSectionType.toStoredString(order)) } }

    // Settings → Mode Defaults (global, same for every deck): per-(category, mode) defaults for
    // CreateStudySessionScreen's mode-specific options.
    val modeDefaultSettings: StateFlow<Map<Pair<StudyCategory, SessionMode>, ModeDefaultSettings>> = preferenceManager.modeDefaultSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // --- ROOM STATE FLOWS ---
    val allCollectionsWithDecks: StateFlow<List<CollectionWithDecks>> = deckCollectionDao.getCollectionsWithDecks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- SELECTED COLLECTION STATE ---
    private val _selectedCollectionId = MutableStateFlow<String?>("UNINITIALIZED") // null represents the virtual "All Decks"
    val selectedCollectionId: StateFlow<String?> = _selectedCollectionId

    fun selectCollection(collectionId: String?) {
        _selectedCollectionId.value = collectionId
        viewModelScope.launch { preferenceManager.setSelectedCollectionId(collectionId) }
    }
    private val localDecksFlow: StateFlow<List<Deck>> = deckDao.getAllActiveDecks()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val localCardsFlow: StateFlow<List<Card>> = cardDao.getAllActiveCards()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Cross-deck by design - the Pinned screen's Cards section shows pinned cards from any deck.
    val pinnedCards: StateFlow<List<Card>> = localCardsFlow
        .map { cards -> cards.filter { it.isPinned } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Lightweight UI Flow ---
    val groupedAndSortedDecks: StateFlow<List<Pair<DeckSummary, List<DeckSummary>>>> = combine(
        localDecksFlow,
        deckSortMode,
        _selectedCollectionId,
        allCollectionsWithDecks,
        showPinnedDecksFirst
    ) { decks, sortMode, selectedCollId, collections, pinnedFirst ->
        withContext(Dispatchers.Default) {
            val summaries = decks.map { DeckSummary(it, it.cardIds.size) }

            // 1. Determine which parent decks belong in the current view
            val allowedRootDecks = if (selectedCollId == "UNINITIALIZED") {
                emptyList()
            } else if (selectedCollId == null) {
                // "All Decks" mode: Get all decks that don't have a parent
                summaries.filter { it.deck.parentDeckId == null }
            } else {
                // Specific Collection mode: Get decks mapped to this collection
                val collectionData = collections.find { it.collection.id == selectedCollId }
                val validDeckIds = collectionData?.decks?.map { it.id } ?: emptyList()
                summaries.filter { it.deck.id in validDeckIds }
            }

            // 2. Map sets to their parents (this remains the same across all views)
            // 2. Map sets to their parents (this remains the same across all views)
            val setsByParent = summaries.filter { it.deck.parentDeckId != null }.groupBy { it.deck.parentDeckId!! }

            val deckComparator = getDeckComparator(sortMode, pinnedFirst)

            val mainDecks = allowedRootDecks.sortedWith(deckComparator)
            mainDecks.map { mainDeck ->
                val sets = (setsByParent[mainDeck.deck.id] ?: emptyList()).sortedWith(deckComparator)
                mainDeck to sets
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- USER COLLECTION STATS ---
    val totalDecks: StateFlow<Int> = localDecksFlow.map { list -> list.count { it.parentDeckId == null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalSets: StateFlow<Int> = localDecksFlow.map { list -> list.count { it.parentDeckId != null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalCards: StateFlow<Int> = localCardsFlow.map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    data class CardStats(
        val newCards: Int = 0,
        val learning: Int = 0,
        val review: Int = 0,
        val relearning: Int = 0,
        val suspended: Int = 0,
        val known: Int = 0,
        val difficultyCounts: Map<DifficultySetting, Int> = emptyMap(),
        val totalReviews: Int = 0,
        val reviewedToday: Int = 0
    )

    // Eagerly: this aggregation does ~9 full passes over every card (counts, a groupingBy, a
    // sumOf) and is read almost nowhere but Settings' Info category. With WhileSubscribed, that
    // whole computation ran synchronously the moment Settings first subscribed, on top of
    // whatever else was already landing on that first composition. Eager starts it at ViewModel
    // construction instead, well before the user ever navigates there.
    val cardStats: StateFlow<CardStats> = localCardsFlow.map { cards ->
        val startOfDay = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        CardStats(
            newCards = cards.count { it.fsrsState == null || it.fsrsState == FsrsState.NEW },
            learning = cards.count { it.fsrsState == FsrsState.LEARNING },
            review = cards.count { it.fsrsState == FsrsState.REVIEW },
            relearning = cards.count { it.fsrsState == FsrsState.RELEARNING },
            suspended = cards.count { it.isSuspended },
            known = cards.count { it.isKnown },
            difficultyCounts = cards.groupingBy { it.difficulty }.eachCount(),
            totalReviews = cards.sumOf { it.reviewedCount },
            reviewedToday = cards.count { (it.reviewedAt ?: 0L) >= startOfDay }
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, CardStats())

    // --- Internal Helpers for Data Access ---
    private val localDecks: List<Deck> get() = localDecksFlow.value
    private val localCards: List<Card> get() = localCardsFlow.value
    private val currentUserId: String? get() = authAndSyncManager.userId.value

    // --- ViewModel UI State ---
    private val _isInitialDataLoaded = MutableStateFlow(false)
    val isInitialDataLoaded: StateFlow<Boolean> = _isInitialDataLoaded

    private val _allDecksWithCards = MutableLiveData<List<DeckWithCards>>(emptyList())
    val allDecks: LiveData<List<DeckWithCards>> = _allDecksWithCards

    var studyState by mutableStateOf<StudyState?>(null)
        private set

    // Confirmation gate for leaving a study-mode screen (back arrow or hardware/gesture back) while
    // a Timed Session is running without Pause Outside Session on - see attemptLeaveStudySession.
    var showLeaveTimedSessionDialog by mutableStateOf(false)
        private set
    private var pendingLeaveStudySessionAction: (() -> Unit)? = null

    /**
     * There's no genuine reason to leave a running Timed Session for the rest of the app - unlike
     * backgrounding the whole app, which has its own separate real-world reasons - when Pause
     * Outside Session is off, so this gates [onProceed] (the actual navigation) behind a
     * confirmation dialog in that one case, and calls it immediately otherwise. Shared by every
     * study-mode route's back arrow and the hardware/gesture back handler (see
     * StudySessionScreenLifecycle in MainActivity.kt).
     */
    fun attemptLeaveStudySession(onProceed: () -> Unit) {
        val state = studyState
        val atRisk = state != null && !state.isComplete && state.timedSessionEnabled && !state.timedSessionPauseOutsideSession
        if (atRisk) {
            pendingLeaveStudySessionAction = onProceed
            showLeaveTimedSessionDialog = true
            // The countdown would otherwise keep running while the user decides what to do -
            // see pauseTimedSessionCountdown's own doc comment for why this needs its own call
            // rather than reusing pauseSessionClock.
            studySessionManager.pauseTimedSessionCountdown()
        } else {
            onProceed()
        }
    }

    /** "Leave (delete session)": discards the session outright (same pin-protects-from-deletion
     *  policy as every other exit path - see [StudySessionManager.deleteCurrentStudySession]). */
    fun confirmLeaveTimedSessionDelete() {
        deleteCurrentStudySession()
        completeLeaveStudySession()
    }

    /** "Leave (restart and save)": keeps the session, but resets its progress and both clocks back
     *  to the start, so resuming it later is a genuine fresh attempt rather than a stale one. */
    fun confirmLeaveTimedSessionRestartAndSave() {
        studySessionManager.restartCurrentStudySession()
        completeLeaveStudySession()
    }

    /** "Remain": closes the dialog without leaving, and resumes the countdown that was paused
     *  while it was up (see [attemptLeaveStudySession]). */
    fun dismissLeaveTimedSessionDialog() {
        pendingLeaveStudySessionAction = null
        showLeaveTimedSessionDialog = false
        studySessionManager.resumeTimedSessionCountdown()
    }

    private fun completeLeaveStudySession() {
        val proceed = pendingLeaveStudySessionAction
        pendingLeaveStudySessionAction = null
        showLeaveTimedSessionDialog = false
        proceed?.invoke()
    }

    // CreateStudySessionDialog is a plain overlay (shown by AppNavigation, a sibling of the
    // NavHost, not one of its destinations) rather than its own nav destination, so whatever
    // screen was already on screen stays composed and visible - and dimmed - behind it, instead of
    // the dialog depending on how long the previous destination's own content happens to stay
    // composed during a nav transition (which, on top of being fragile, stopped working reliably
    // after a Compose library bump: see the chip-grid/dialog-scrim memory notes). Every entry point
    // sets this instead of navigating to a route; AppNavigation renders the dialog when non-null.
    var pendingCreateSession by mutableStateOf<PendingCreateSession?>(null)
        private set

    fun requestCreateSession(
        deck: DeckWithCards,
        category: StudyCategory,
        presetId: String? = null,
        restoredSettings: SessionPreset? = null
    ) {
        pendingCreateSession = PendingCreateSession(deck, category, presetId, restoredSettings)
    }

    fun clearPendingCreateSession() {
        pendingCreateSession = null
    }

    var isLoading by mutableStateOf(true)
        private set

    // Tree view UI state: kept here (not in the composable) so it survives navigating to another
    // screen and back. It's in-memory only, so it resets like everything else when the app restarts.
    val treeSelectedPath = mutableStateListOf<String>()
    val treeExpandedNodeIds = mutableStateSetOf<String>()
    // Chronological expansion order (oldest -> most recently expanded) so switching from
    // Vertical/Horizontal to Panes can open the most recently expanded visible branch.
    val treeExpandedOrder = mutableStateListOf<String>()

    fun expandTreeNode(id: String) {
        treeExpandedNodeIds.add(id)
        treeExpandedOrder.remove(id)
        treeExpandedOrder.add(id)
    }

    fun collapseTreeNode(id: String) {
        treeExpandedNodeIds.remove(id)
        treeExpandedOrder.remove(id)
    }

    fun pruneTreeExpandedNodes(existingIds: Set<String>) {
        treeExpandedNodeIds.removeAll { it !in existingIds }
        treeExpandedOrder.removeAll { it !in existingIds }
    }

    fun collapseTreeToTopLevel() {
        treeSelectedPath.clear()
        treeExpandedNodeIds.clear()
        treeExpandedOrder.clear()
    }

    var isProcessing by mutableStateOf(false)
        private set

    var importError by mutableStateOf<String?>(null)
        private set

    fun clearImportError() {
        importError = null
    }

    fun reportImportError(message: String) {
        importError = message
    }

    var importCompleted by mutableStateOf(false)
        private set

    fun clearImportCompleted() {
        importCompleted = false
    }

    // UI State Flows
    private val _editorDuplicateResult = MutableStateFlow<DuplicateCheckResult?>(null)
    val editorDuplicateResult: StateFlow<DuplicateCheckResult?> = _editorDuplicateResult

    private val _importDuplicateQueue = MutableStateFlow<List<DuplicateCheckResult>>(emptyList())
    val importDuplicateQueue: StateFlow<List<DuplicateCheckResult>> = _importDuplicateQueue

    private val _overwriteConfirmation = MutableStateFlow<ImportSelectionData?>(null)
    val overwriteConfirmation: StateFlow<ImportSelectionData?> = _overwriteConfirmation

    /** Non-null while an Anki import is paused waiting for the user to say what to do about
     * [conflictCount] media files that collide with ones already in their destination deck
     * folder(s) — see [ImportExportManager]'s media-conflict detection pass. The chosen
     * resolution applies to every conflicting file in this import, not just one; null cancels
     * the whole import instead of picking a resolution. */
    data class PendingAnkiMediaConflict(
        val conflictCount: Int,
        val resolve: (net.ericclark.studiare.components.MediaStorageUtils.ConflictResolution?) -> Unit
    )
    private val _pendingAnkiMediaConflict = MutableStateFlow<PendingAnkiMediaConflict?>(null)
    val pendingAnkiMediaConflict: StateFlow<PendingAnkiMediaConflict?> = _pendingAnkiMediaConflict

    /** Null cancels the whole Anki import rather than choosing a resolution — see
     * [PendingAnkiMediaConflict]. */
    fun resolveAnkiMediaConflict(resolution: net.ericclark.studiare.components.MediaStorageUtils.ConflictResolution?) {
        _pendingAnkiMediaConflict.value?.resolve?.invoke(resolution)
        _pendingAnkiMediaConflict.value = null
    }

    val hasPromptedHdLanguages: StateFlow<Boolean> = preferenceManager.hasPromptedHdLanguagesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val hdPromptDismissedLanguages: StateFlow<Set<String>> = preferenceManager.hdPromptDismissedLanguagesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    var toastMessage by mutableStateOf<String?>(null)
        private set

    /** Everything needed to undo the most recent [mergeDecks] call — see [revertLastMerge]. */
    var lastMergeUndo by mutableStateOf<MergeUndoSnapshot?>(null)
        private set

    val themeMode: StateFlow<Int>
    val useSystemTheme: StateFlow<Boolean> = preferenceManager.useSystemThemeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    // null until Room has actually delivered the sessions table, so screens can tell
    // "not loaded yet" apart from "genuinely no sessions".
    //
    // Eagerly (not Lazily) shared: StudySessionManager.updateAndSaveStudyState reads
    // _allActiveSessions.value directly (not via collectAsState) to find-and-update the
    // session row being saved. Lazily only starts the underlying Room query once some
    // Compose screen actually collects it — and a full-screen route with no other screen
    // composed behind it (e.g. AudioStudyScreen) has no such collector. Confirmed live: with
    // Lazily, saving the Audio session's card position from inside that screen read back
    // availableIds=[] (an empty list) every time, so the position was silently never
    // persisted and force-stopping the app rewound the session to card 1. Eagerly keeps this
    // populated for the ViewModel's whole lifetime regardless of what's on screen.
    private val _allActiveSessionsOrNull: StateFlow<List<ActiveSession>?> = sessionDao.getAllActiveSessions()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val allActiveSessionsOrNull: StateFlow<List<ActiveSession>?> get() = _allActiveSessionsOrNull

    private val _allActiveSessions: StateFlow<List<ActiveSession>> = _allActiveSessionsOrNull
        .map { it ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    // ── Miller-column pane stack ──────────────────────────────────────────────
    // Each entry is one "layer" the user drilled into. New layers are always
    // pushed onto the end; popping removes the deepest layer. The UI decides
    // how many of the tail entries fit on screen (see takeLast in DecksScreen).
    private val _paneStack = MutableStateFlow<List<PaneDestination>>(listOf(PaneDestination.DeckList))
    val paneStack: StateFlow<List<PaneDestination>> = _paneStack

    fun pushPane(destination: PaneDestination) {
        // Replace rather than duplicate if the same pane is already topmost.
        _paneStack.update { stack ->
            if (stack.lastOrNull()?.paneKey == destination.paneKey) stack else stack + destination
        }
    }

    fun popPane() {
        _paneStack.update { stack -> if (stack.size > 1) stack.dropLast(1) else stack }
    }

    // Opens [destination] as the pane directly after [afterPaneKey], dropping anything
    // that was previously open deeper than that pane (Miller-column behaviour).
    fun pushPaneAfter(afterPaneKey: String, destination: PaneDestination) {
        _paneStack.update { stack ->
            val idx = stack.indexOfFirst { it.paneKey == afterPaneKey }
            val base = if (idx >= 0) stack.take(idx + 1) else stack
            if (base.lastOrNull()?.paneKey == destination.paneKey) base else base + destination
        }
    }

    // Closes [paneKey] and every pane deeper than it, going up exactly one level.
    fun closePane(paneKey: String) {
        _paneStack.update { stack ->
            val idx = stack.indexOfFirst { it.paneKey == paneKey }
            if (idx > 0) stack.take(idx) else stack
        }
    }

    fun popToPane(paneKey: String) {
        _paneStack.update { stack ->
            val idx = stack.indexOfFirst { it.paneKey == paneKey }
            if (idx >= 0) stack.take(idx + 1) else stack
        }
    }


    // ── Settings screen navigation ────────────────────────────────────────────
    // Held here (not as rememberSaveable inside SettingsScreen) so it survives the Settings
    // NavBackStackEntry being destroyed and recreated when you leave via another dock tab and
    // come back — the dock's Settings icon also reads isAtSettingsRoot/isInSettingsSection off
    // this same state to drive its selected/filled-in-path behavior, mirroring Home's paneStack.
    private val _settingsOpenCategoryId = MutableStateFlow<String?>(null)
    val settingsOpenCategoryId: StateFlow<String?> = _settingsOpenCategoryId
    fun setSettingsOpenCategoryId(id: String?) { _settingsOpenCategoryId.value = id }

    private val _settingsSelectedWideCategoryIndex = MutableStateFlow(0)
    val settingsSelectedWideCategoryIndex: StateFlow<Int> = _settingsSelectedWideCategoryIndex
    fun setSettingsSelectedWideCategoryIndex(index: Int) { _settingsSelectedWideCategoryIndex.value = index }

    private val _settingsOpenAppToolsSubCategoryId = MutableStateFlow<String?>(null)
    val settingsOpenAppToolsSubCategoryId: StateFlow<String?> = _settingsOpenAppToolsSubCategoryId
    fun setSettingsOpenAppToolsSubCategoryId(id: String?) { _settingsOpenAppToolsSubCategoryId.value = id }

    // Root = category list showing (narrow) or no app-tools subcategory drilled into (either
    // layout) — wide layout always has some category selected in its detail pane, so it has no
    // "nothing open" state at the top level the way narrow's category list does.
    fun isSettingsAtRoot(isWideLayout: Boolean): Boolean =
        _settingsOpenAppToolsSubCategoryId.value == null && (isWideLayout || _settingsOpenCategoryId.value == null)

    fun resetSettingsToRoot() {
        _settingsOpenCategoryId.value = null
        _settingsOpenAppToolsSubCategoryId.value = null
    }

    // ── Back-compat shims ─────────────────────────────────────────────────────
    // Old call sites (DecksScreen, SetsScreen, StudyScreens, NavigationDrawer)
    // call setCurrentDeckId/setCurrentSetId directly — keep those signatures
    // working by mapping them onto the stack, so you don't have to touch
    // every call site in this pass.
    val currentDeckId: StateFlow<String?> = paneStack
        .map { stack -> (stack.getOrNull(1) as? PaneDestination.SetManager)?.deckId }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    val currentSetId: StateFlow<String?> = paneStack
        .map { stack -> (stack.lastOrNull() as? PaneDestination.StudyModeSelection)?.deckId }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    fun setCurrentSetId(id: String?) {
        _paneStack.update { stack ->
            val withoutStudy = stack.filterNot { it is PaneDestination.StudyModeSelection }
            if (id == null) withoutStudy else withoutStudy + PaneDestination.StudyModeSelection(id)
        }
    }

    fun setCurrentDeckId(deckId: String?) {
        _paneStack.value = if (deckId == null) {
            listOf(PaneDestination.DeckList)
        } else {
            listOf(PaneDestination.DeckList, PaneDestination.SetManager(deckId))
        }
    }
    val activeSessions: StateFlow<List<ActiveSession>>

    val allActiveSessions: StateFlow<List<ActiveSession>> get() = _allActiveSessions

    //val databaseVersion: Int = 10
    val lastExportTimestamp: StateFlow<Long>
    val lastImportTimestamp: StateFlow<Long>

    val downloadedHdLanguages: StateFlow<Set<String>> = preferenceManager.downloadedHdLanguagesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    // null = no Whisper speech-recognition model downloaded/chosen yet. Eagerly (not
    // WhileSubscribed): the listening modes gate their front-audio autoplay on this resolving to
    // its real persisted value before the first card plays (so audio doesn't start before the
    // first-use prompt has had a chance to show) — WhileSubscribed left `.value` stuck at the
    // default until *this* screen's own collectAsState() started subscribing, which was too late.
    val whisperModelSize: StateFlow<String?> = preferenceManager.whisperModelSizeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val hasPromptedWhisperModel: StateFlow<Boolean> = preferenceManager.hasPromptedWhisperModelFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val spacingMode: StateFlow<Int> = preferenceManager.spacingModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SpacingMode.COMFORTABLE)

    val animationMode: StateFlow<Int> = preferenceManager.animationModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnimationMode.NORMAL)

    // Null = never explicitly chosen; resolved against the current window size in the UI layer
    // (DeckSetsDisplayMode.resolve/resolveTreeDirection) rather than a fixed default here, since
    // window size class isn't available at the ViewModel level.
    val deckSetsDisplayMode: StateFlow<DeckSetsDisplayMode?> = preferenceManager.deckSetsDisplayModeFlow
        .map { it?.let { v -> DeckSetsDisplayMode.fromInt(v) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val treeLargeScreenLayout: StateFlow<Boolean?> = preferenceManager.treeLargeScreenLayoutFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Wraps the nullable TreeLayoutMode preference so DecksScreen can tell "DataStore hasn't
    // emitted yet" (Loading) apart from "loaded, and genuinely unset" (Loaded(null) -> use
    // window-size default), preventing a startup toggle flash without hiding the toggle on a
    // fresh install.
    sealed class TreeLayoutPrefState {
        data object Loading : TreeLayoutPrefState()
        data class Loaded(val mode: TreeLayoutMode?) : TreeLayoutPrefState()
    }
    val treeLayoutModeState: StateFlow<TreeLayoutPrefState> = preferenceManager.treeLayoutModeFlow
        .map { TreeLayoutPrefState.Loaded(it?.let(TreeLayoutMode::fromInt)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, TreeLayoutPrefState.Loading)
    fun setTreeLayoutMode(mode: TreeLayoutMode) {
        viewModelScope.launch { preferenceManager.setTreeLayoutMode(mode.value) }
    }
    val reduceMotion: StateFlow<Boolean> = preferenceManager.reduceMotionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val disableCardFlipAnimations: StateFlow<Boolean> = preferenceManager.disableCardFlipAnimationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    // Read in MainActivity's always-composing top-level content (like reduceMotion above) to
    // drive LocalSideSheetOnLeft, so WhileSubscribed never actually unsubscribes in practice.
    val sideSheetOnLeft: StateFlow<Boolean> = preferenceManager.sideSheetOnLeftFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    // Read once by MainActivity to pick the NavHost's startDestination on cold start — not meant
    // to be reactive after that, so WhileSubscribed/eager sharing doesn't matter here the way it
    // does for the flags above that stay read for the app's whole lifetime.
    val startupTab: StateFlow<StartupTab> = preferenceManager.startupTabFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, StartupTab.HOME)
    // Nullable (not defaulted to 1, even though 1 is itself DataAndPreferences' real
    // not-yet-configured default) so DetailedTimedSessionCard's tick loop can tell "the real
    // preference hasn't loaded from DataStore yet" apart from "loaded, and it's genuinely 1" -
    // without that distinction, every session would briefly tick once at this StateFlow's own
    // synchronous seed value before the real (possibly different) saved frequency arrives a
    // moment later, same class of bug hasSeenTutorial's own nullable seed exists to avoid.
    val stopwatchDisplayUpdateSeconds: StateFlow<Int?> = preferenceManager.stopwatchDisplayUpdateSecondsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val hideSessionStopwatch: StateFlow<Boolean> = preferenceManager.hideSessionStopwatchFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val sessionSideSheetOpen: StateFlow<Boolean> = preferenceManager.sessionSideSheetOpenFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val editorSideSheetOpen: StateFlow<Boolean> = preferenceManager.editorSideSheetOpenFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    // Eagerly (not WhileSubscribed): these are read almost nowhere but Settings, so with
    // WhileSubscribed they'd all start their first real DataStore subscription together the
    // moment Settings first composes — ~10 flows launching their first collection at once was
    // real, measurable jank that ate the whole nav transition on a cold first visit. Same fix
    // already applied to whisperModelSize above, for the same reason.
    val alwaysOpenBulkEditor: StateFlow<Boolean> = preferenceManager.alwaysOpenBulkEditorFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    // Whether the first-launch tutorial has already been shown/dismissed. Nullable (not
    // defaulted to false) so MainActivity's first-launch check can tell "not loaded from
    // DataStore yet" apart from "loaded, and it's actually false" — without that distinction, a
    // returning user would see the tutorial flash open for a frame before the real value arrives.
    // Only ever read once, in a LaunchedEffect in MainActivity's always-composing top-level
    // content lambda, so (unlike alwaysOpenBulkEditor above) there's no "bunches up with other
    // Settings flows" problem to dodge — WhileSubscribed matches most other flows in this file.
    val hasSeenTutorial: StateFlow<Boolean?> = preferenceManager.hasSeenTutorialFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    // In-memory only — whether the tutorial dialog is open right now, independent of whether it's
    // ever been "seen". Settings' Replay Tutorial button and the first-launch auto-trigger both
    // just call requestShowTutorial().
    private val _showTutorial = MutableStateFlow(false)
    val showTutorial: StateFlow<Boolean> = _showTutorial
    fun requestShowTutorial() { _showTutorial.value = true }
    fun dismissTutorial() {
        _showTutorial.value = false
        markTutorialSeen()
    }
    val hasSeenFirstTimeSetup: StateFlow<Boolean?> = preferenceManager.hasSeenFirstTimeSetupFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    private val _showFirstTimeSetup = MutableStateFlow(false)
    val showFirstTimeSetup: StateFlow<Boolean> = _showFirstTimeSetup
    var hasDismissedFirstTimeSetupThisLaunch: Boolean = false
        private set
    fun requestShowFirstTimeSetup() { _showFirstTimeSetup.value = true }
    fun dismissFirstTimeSetup() {
        hasDismissedFirstTimeSetupThisLaunch = true
        _showFirstTimeSetup.value = false
        viewModelScope.launch { preferenceManager.setHasSeenFirstTimeSetup(true) }
    }
    companion object {
        const val UNIVERSAL_RECENT_SEARCH_LIMIT = 3
        const val UNIVERSAL_RECENT_ITEM_LIMIT = 7
        const val SETTINGS_RECENT_ITEM_LIMIT = 10

        val ALL_IN_APP_TIP_GROUPS: Set<String> = setOf(
            "home_keyboard_alt",
            "home_first_deck",
            "create_session_overview",
            "create_session_timers_weights",
            "editor_deck_options",
            "simple_editor_card_preview",
            "card_editor_extra_fields",
            "study_hub_preset_menu",
            "study_hub_session_menu",
            "study_session_sheet"
        )
    }

    // Nullable until DataStore emits so returning users never see a 1-frame tooltip flash on cold start.
    val seenInAppTipGroups: StateFlow<Set<String>?> = preferenceManager.seenInAppTipGroupsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    fun markInAppTipGroupSeen(groupId: String) {
        viewModelScope.launch { preferenceManager.markInAppTipGroupSeen(groupId) }
    }
    fun dismissAllInAppTips() {
        viewModelScope.launch { preferenceManager.markAllInAppTipGroupsSeen(ALL_IN_APP_TIP_GROUPS) }
    }
    fun resetInAppTips() {
        viewModelScope.launch { preferenceManager.clearSeenInAppTipGroups() }
    }
    // Eager so `.value` is current when the + button reads it on click; Learn until a category has been used
    val lastStudyCategory: StateFlow<StudyCategory> = preferenceManager.lastStudyCategoryFlow
        .map { name -> StudyCategory.entries.firstOrNull { it.name == name } ?: StudyCategory.LEARN }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StudyCategory.LEARN)
    val sortTagsMode: StateFlow<TagSortMode> = preferenceManager.sortTagsModeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, TagSortMode.A_TO_Z)
    val sortTemplatesByDateCreated: StateFlow<Boolean> = preferenceManager.sortTemplatesByDateCreatedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val shortcutsCurrentScreenOnly: StateFlow<Boolean> = preferenceManager.shortcutsCurrentScreenOnlyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val showSizeOverlay: StateFlow<Boolean> = preferenceManager.showSizeOverlayFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val forceShowKeyboardSettings: StateFlow<Boolean> = preferenceManager.forceShowKeyboardSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val isDebug: StateFlow<Boolean> = preferenceManager.isDebugFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val shortcutRemaps: StateFlow<Map<String, Long>> = preferenceManager.shortcutRemapsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val altHintUseLeft: StateFlow<Boolean> = preferenceManager.altHintUseLeftFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val altHintUseRight: StateFlow<Boolean> = preferenceManager.altHintUseRightFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val deckSetCountsSnapshotMap: StateFlow<Map<String, List<Int>>?> = preferenceManager.deckSetCountsSnapshotFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val deckSetCountsSnapshot: StateFlow<List<Int>?> = combine(
        deckSetCountsSnapshotMap,
        _selectedCollectionId
    ) { map, selectedId ->
        if (map == null || selectedId == "UNINITIALIZED") null
        else map[selectedId ?: "ALL_DECKS"] ?: emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val customThemeColors: StateFlow<CustomThemeColors> = combine(
        preferenceManager.customPrimaryFlow,
        preferenceManager.customSecondaryFlow,
        preferenceManager.customTertiaryFlow,
        preferenceManager.customBackgroundFlow
    ) { p, s, t, b -> CustomThemeColors(p, s, t, b) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000),
            CustomThemeColors("#6750A4", "#625B71", "#7D5260", "#FFFBFE"))

    // --- Sync Toggles --- (Eagerly: Settings-only, see the alwaysOpenBulkEditor comment above)
    val syncDecksAndCards: StateFlow<Boolean> = preferenceManager.syncDecksAndCardsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val syncReviewData: StateFlow<Boolean> = preferenceManager.syncReviewDataFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val syncSavedSessions: StateFlow<Boolean> = preferenceManager.syncSavedSessionsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    // Sync Only on WiFi State
    val syncOnlyOnWifi: StateFlow<Boolean> = preferenceManager.syncOnlyOnWifiFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    // --- Scheduled Export Backup --- (Eagerly: Settings-only, same reasoning as the sync toggles above)
    val scheduledBackupEnabled: StateFlow<Boolean> = preferenceManager.scheduledBackupEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val scheduledBackupIntervalUnit: StateFlow<Int> = preferenceManager.scheduledBackupIntervalUnitFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, BackupIntervalUnit.DAYS)
    val scheduledBackupIntervalCount: StateFlow<Int> = preferenceManager.scheduledBackupIntervalCountFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1)
    val backupDestination: StateFlow<Int> = preferenceManager.backupDestinationFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, BackupDestination.LOCAL)
    val localBackupFolderUri: StateFlow<String?> = preferenceManager.localBackupFolderUriFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val backupRetentionCount: StateFlow<Int> = preferenceManager.backupRetentionCountFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 10)
    val backupLastRunAt: StateFlow<Long> = preferenceManager.backupLastRunAtFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L)
    val backupLastRunSuccess: StateFlow<Boolean?> = preferenceManager.backupLastRunSuccessFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val backupLastRunFailureReason: StateFlow<BackupFailureReason?> = preferenceManager.backupLastRunFailureReasonFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val backupNotificationsEnabled: StateFlow<Boolean> = preferenceManager.backupNotificationsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val driveBackupAccountEmail: StateFlow<String?> = preferenceManager.driveBackupAccountEmailFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val driveBackupFolderId: StateFlow<String?> = preferenceManager.driveBackupFolderIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val driveBackupNeedsReauth: StateFlow<Boolean> = preferenceManager.driveBackupNeedsReauthFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val backupFormat: StateFlow<String> = preferenceManager.backupFormatFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "JSON")
    val backupDeckIds: StateFlow<String?> = preferenceManager.backupDeckIdsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val backupIncludeMetadata: StateFlow<Boolean> = preferenceManager.backupIncludeMetadataFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    init {
        // Initialize Theme & Preferences
        // Initialize Theme & Preferences
        hasStartedLoading = true
        initializeDynamicFirebase()

        // See startupTabResolved's own declaration — this is the real (non-default-seeded) read.
        viewModelScope.launch { startupTabResolved = preferenceManager.startupTabFlow.first() }

        // Time Tracking: pause/resume the active session's clock with the whole app's foreground
        // state, so backgrounded time isn't counted as time spent studying - same
        // ProcessLifecycleOwner pattern AuthAndSyncManager uses for its own ON_START/ON_STOP hook.
        // Same hook also starts/stops TimedSessionNotificationService: leaving the app with a Timed
        // Session running (and "pause outside session" off) keeps its countdown visible via a
        // notification instead of just going silent, matching the app bar pill.
        try {
            ProcessLifecycleOwner.get().lifecycle.addObserver(LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        studySessionManager.pauseSessionClock()
                        if (timedSessionNotificationsEnabled.value) {
                            studySessionManager.timedSessionNotificationSnapshot()?.let { snapshot ->
                                TimedSessionNotificationService.start(getApplication(), snapshot)
                            }
                        }
                    }
                    Lifecycle.Event.ON_START -> {
                        studySessionManager.resumeSessionClock()
                        TimedSessionNotificationService.stop(getApplication())
                    }
                    else -> {}
                }
            })
        } catch (e: Exception) {
            AppLogger.e(TAG, "ProcessLifecycleOwner not found.", e)
        }
        viewModelScope.launch {
            _selectedCollectionId.value = preferenceManager.selectedCollectionIdFlow.first()
        }
        themeMode = preferenceManager.themeModeFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.DARK)
        lastExportTimestamp = preferenceManager.lastExportTimestampFlow.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)
        lastImportTimestamp = preferenceManager.lastImportTimestampFlow.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

        // Scheduled Export Backup: (re)schedule WorkManager's periodic job whenever the master
        // toggle, interval, or destination changes (the destination matters here too, since it
        // decides whether the job needs a network constraint).
        viewModelScope.launch {
            combine(
                scheduledBackupEnabled, scheduledBackupIntervalUnit, scheduledBackupIntervalCount, backupDestination
            ) { enabled, unit, count, destination -> BackupScheduleState(enabled, unit, count, destination) }
                .collect { state ->
                    val workManager = WorkManager.getInstance(getApplication())
                    if (state.enabled) {
                        val safeCount = state.count.coerceAtLeast(1).toLong()
                        val (repeatInterval, timeUnit) = when (state.unit) {
                            BackupIntervalUnit.HOURS -> safeCount to TimeUnit.HOURS
                            BackupIntervalUnit.WEEKS -> (safeCount * 7L) to TimeUnit.DAYS
                            BackupIntervalUnit.MONTHS -> (safeCount * 30L) to TimeUnit.DAYS
                            else -> safeCount to TimeUnit.DAYS // DAYS
                        }
                        val constraints = Constraints.Builder()
                            .setRequiresStorageNotLow(true)
                            .apply { if (state.destination == BackupDestination.DRIVE) setRequiredNetworkType(NetworkType.CONNECTED) }
                            .build()
                        val request = PeriodicWorkRequestBuilder<ScheduledBackupWorker>(repeatInterval, timeUnit)
                            .setInputData(androidx.work.workDataOf(ScheduledBackupWorker.EXTRA_IS_AUTOMATIC to true))
                            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
                            .setConstraints(constraints)
                            .build()
                        workManager.enqueueUniquePeriodicWork(
                            ScheduledBackupWorker.PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request
                        )
                    } else {
                        workManager.cancelUniqueWork(ScheduledBackupWorker.PERIODIC_WORK_NAME)
                    }
                }
        }

        activeSessions = combine(_allActiveSessions, currentDeckId) { sessions, deckId ->
            if (deckId == null) emptyList() else sessions.filter { it.deckId == deckId }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // --- Deterministic Initial Load Check ---
        viewModelScope.launch(Dispatchers.IO) {
            val initialDecks = deckDao.getAllActiveDecks().first()
            deckCollectionDao.getCollectionsWithDecks().first()
            sessionDao.getAllActiveSessions().first()

            withContext(Dispatchers.Main) {
                _isInitialDataLoaded.value = true
                // ONLY drop loading instantly if DB is completely empty.
                if (initialDecks.isEmpty()) {
                    isLoading = false
                } else {
                    // Give groupedAndSortedDecks a fraction of a second to combine, then drop
                    // loading so we don't hang for 2 seconds on legitimately empty collections.
                    viewModelScope.launch {
                        kotlinx.coroutines.delay(100)
                        isLoading = false
                    }
                }
            }
        }

        // Safely drop the loading spinner ONLY once the real mapped data is ready
        viewModelScope.launch {
            groupedAndSortedDecks.collect { groups ->
                if (groups.isNotEmpty() && isLoading) {
                    isLoading = false
                }
            }
        }

        // Safety fallback: Prevent infinite loading
        viewModelScope.launch {
            kotlinx.coroutines.delay(2000)
            if (isLoading) {
                isLoading = false
            }
        }

        // Safety fallback: decksScreenContentReady (see its own declaration) is normally set by
        // DecksScreen itself once its real content actually settles — if that never happens for
        // any reason (an unexpected nav destination on launch, a future bug in that gating logic),
        // this prevents the splash screen in MainActivity from being held on screen forever.
        viewModelScope.launch {
            kotlinx.coroutines.delay(5000)
            decksScreenContentReady = true
        }

        // 4. Observe Data Changes from Room
        viewModelScope.launch {
            // Give the UI 300ms to paint the lightweight DecksScreen before hammering the CPU
            kotlinx.coroutines.delay(300)

            // FIX: Reuse the cached flows instead of querying the DB again
            combine(localDecksFlow, localCardsFlow) { decks, cards ->
                combineDecksAndCards(decks, cards)
            }.collect {}
        }

        // 5. Run Media Garbage Collection once on startup
        viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(5000) // Let the app settle first
            try {
                // Call .first() directly on the Flow for decks
                val decks = deckDao.getAllActiveDecks().first()

                // Fetch cards in 100-item chunks to prevent CursorWindow crashes
                val allCards = mutableListOf<Card>()
                var currentOffset = 0
                val batchSize = 100

                while (true) {
                    val batch = cardDao.getActiveCardsPaged(limit = batchSize, offset = currentOffset)
                    if (batch.isEmpty()) break
                    allCards.addAll(batch)
                    currentOffset += batchSize
                }

                net.ericclark.studiare.components.MediaStorageUtils.cleanOrphanedMedia(application, allCards, decks, mediaFolderUri.value)
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to run startup GC", e)
            }
        }

        // 6. Run Database Garbage Collection for ghost records
        // Snapshot Updater: Observe root decks and update the lightweight snapshot in DataStore
        viewModelScope.launch(Dispatchers.Default) {
            // Using raw Room flows guarantees it suspends and skips the fake 'emptyList' state
            combine(deckDao.getAllActiveDecks(), deckSortMode, deckCollectionDao.getCollectionsWithDecks(), showPinnedDecksFirst) { decks, sortMode, collections, pinnedFirst ->
                val snapshotMap = mutableMapOf<String, List<Int>>()
                val comparator = getDeckComparator(sortMode, pinnedFirst)

                val summaries = decks.map { DeckSummary(it, it.cardIds.size) }
                val setsByParent = summaries.filter { it.deck.parentDeckId != null }.groupBy { it.deck.parentDeckId!! }

                fun computeCounts(allowedRootDecks: List<DeckSummary>): List<Int> {
                    val sortedRootDecks = allowedRootDecks.sortedWith(comparator)
                    return sortedRootDecks.map { root -> setsByParent[root.deck.id]?.size ?: 0 }
                }

                // 1. "All Decks"
                val allDecksRoot = summaries.filter { it.deck.parentDeckId == null }
                snapshotMap["ALL_DECKS"] = computeCounts(allDecksRoot)

                // 2. Each Collection
                collections.forEach { collectionData ->
                    val validDeckIds = collectionData.decks.map { it.id }
                    val collectionRootDecks = summaries.filter { it.deck.id in validDeckIds }
                    snapshotMap[collectionData.collection.id] = computeCounts(collectionRootDecks)
                }

                snapshotMap
            }.collect { snapshotMap ->
                preferenceManager.setDeckSetCountsSnapshot(snapshotMap)
            }
        }

        // 6. Run Database Garbage Collection for ghost records
        viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(2000)
            if (isUserAnonymous.value) {
                try {
                    cardDao.purgeDeletedCards()
                    deckDao.purgeDeletedDecks()
                    sessionDao.purgeDeletedSessions()
                    tagDao.purgeDeletedTags()
                    deckCollectionDao.purgeDeletedCollections()
                } catch (e: Exception) {
                    AppLogger.e(TAG, "Failed to purge ghost records", e)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        authAndSyncManager.cleanup()
    }

    fun setCustomThemeColors(primary: String, secondary: String, tertiary: String, background: String) {
        viewModelScope.launch {
            preferenceManager.setCustomThemeColors(primary, secondary, tertiary, background)
            // Automatically switch to Custom Mode when saving
            preferenceManager.setThemeMode(ThemeMode.CUSTOM)
        }
    }

    fun setDeckSortMode(mode: DeckSortMode) {
        viewModelScope.launch { preferenceManager.setDeckSortMode(mode.value) }
    }
    fun setDeckViewMode(mode: Int) {
        // Panes opened from the old layout (sets, sessions) don't belong in the new one.
        if (mode != deckViewMode.value) popToPane("deckList")
        viewModelScope.launch { preferenceManager.setDeckViewMode(mode) }
    }

    fun setGroupByCategory(value: Boolean) {
        viewModelScope.launch { preferenceManager.setGroupByCategory(value) }
    }
    fun setGroupByMode(value: Boolean) {
        viewModelScope.launch { preferenceManager.setGroupByMode(value) }
    }
    fun setCategorySortMode(mode: GroupSortMode) {
        viewModelScope.launch { preferenceManager.setCategorySortMode(mode.value) }
    }
    fun setCategorySortDirection(direction: Direction) {
        viewModelScope.launch { preferenceManager.setCategorySortDirection(direction.name) }
    }
    fun setModeSortMode(mode: GroupSortMode) {
        viewModelScope.launch { preferenceManager.setModeSortMode(mode.value) }
    }
    fun setModeSortDirection(direction: Direction) {
        viewModelScope.launch { preferenceManager.setModeSortDirection(direction.name) }
    }
    fun setSessionTileSortMode(mode: SessionTileSortMode) {
        viewModelScope.launch { preferenceManager.setSessionTileSortMode(mode.value) }
    }
    fun setSessionTileSortDirection(direction: Direction) {
        viewModelScope.launch { preferenceManager.setSessionTileSortDirection(direction.name) }
    }
    fun setUseCustomCategoryOrder(value: Boolean) {
        viewModelScope.launch { preferenceManager.setUseCustomCategoryOrder(value) }
    }
    fun setCustomCategoryOrder(order: List<StudyCategory>) {
        viewModelScope.launch { preferenceManager.setCustomCategoryOrder(StudyCategory.orderToStoredString(order)) }
    }
    fun setPresetPosition(position: PresetPosition) {
        viewModelScope.launch { preferenceManager.setPresetPosition(position.value) }
    }
    fun setUseCustomModeOrder(value: Boolean) {
        viewModelScope.launch { preferenceManager.setUseCustomModeOrder(value) }
    }
    fun setCustomModeOrder(stored: String) {
        viewModelScope.launch { preferenceManager.setCustomModeOrder(stored) }
    }

    fun setModeDefaultSettings(category: StudyCategory, mode: SessionMode, settings: ModeDefaultSettings) {
        viewModelScope.launch { preferenceManager.setModeDefaultSettings(category, mode, settings) }
    }

    /**
     * Settings → Mode Defaults' per-option "apply to all categories"/"apply everywhere this option
     * appears" actions: copies [option]'s own value from [source] into every pair in [targets],
     * leaving each pair's other stored defaults untouched. Returns each target's prior stored
     * settings (read before anything is written) so the caller can offer an exact Undo.
     */
    fun applyModeOptionToPairs(
        option: ModeOption,
        source: ModeDefaultSettings,
        targets: List<Pair<StudyCategory, SessionMode>>
    ): List<Pair<Pair<StudyCategory, SessionMode>, ModeDefaultSettings>> {
        val previous = targets.map { it to (modeDefaultSettings.value[it] ?: ModeDefaultSettings()) }
        viewModelScope.launch {
            previous.forEach { (pair, existing) ->
                preferenceManager.setModeDefaultSettings(pair.first, pair.second, option.copyValue(source, existing))
            }
        }
        return previous
    }

    /**
     * Settings → Mode Defaults' mode-level "apply to all categories" button: copies the whole
     * currently-configured [source] settings bundle (every option for this mode, not just one) into
     * every pair in [targets], replacing each one outright. Returns each target's prior stored
     * settings for an exact Undo, same as `applyModeOptionToPairs`.
     */
    fun applyAllOptionsToCategories(
        source: ModeDefaultSettings,
        targets: List<Pair<StudyCategory, SessionMode>>
    ): List<Pair<Pair<StudyCategory, SessionMode>, ModeDefaultSettings>> {
        val previous = targets.map { it to (modeDefaultSettings.value[it] ?: ModeDefaultSettings()) }
        viewModelScope.launch {
            targets.forEach { pair -> preferenceManager.setModeDefaultSettings(pair.first, pair.second, source) }
        }
        return previous
    }

    /** Restores every pair in [snapshot] to the settings it held before an `applyModeOptionToPairs` call. */
    fun restoreModeDefaults(snapshot: List<Pair<Pair<StudyCategory, SessionMode>, ModeDefaultSettings>>) {
        viewModelScope.launch {
            snapshot.forEach { (pair, settings) -> preferenceManager.setModeDefaultSettings(pair.first, pair.second, settings) }
        }
    }

    /**
     * Settings → Mode Defaults' "Reset to Default" button: clears every stored override for one
     * (category, mode) pair, so every option falls back to its YAML-declared default. Returns the
     * pair's prior stored settings for Undo.
     */
    fun resetModeDefaults(category: StudyCategory, mode: SessionMode): List<Pair<Pair<StudyCategory, SessionMode>, ModeDefaultSettings>> {
        val previous = listOf((category to mode) to (modeDefaultSettings.value[category to mode] ?: ModeDefaultSettings()))
        viewModelScope.launch { preferenceManager.setModeDefaultSettings(category, mode, ModeDefaultSettings()) }
        return previous
    }

    /**
     * Settings → Mode Defaults' "Reset All to Default" button: clears every stored override for
     * every (category, mode) pair in the app. Returns every pair's prior stored settings for Undo.
     */
    fun resetAllModeDefaults(): List<Pair<Pair<StudyCategory, SessionMode>, ModeDefaultSettings>> {
        val allPairs = StudyCategory.entries.flatMap { c -> modesForCategory(c).map { c to it } }
        val previous = allPairs.map { it to (modeDefaultSettings.value[it] ?: ModeDefaultSettings()) }
        viewModelScope.launch {
            allPairs.forEach { pair -> preferenceManager.setModeDefaultSettings(pair.first, pair.second, ModeDefaultSettings()) }
        }
        return previous
    }

    private fun initializeDynamicFirebase() {
        dynamicApp = credentialManager.getOrInitializeFirebaseApp()
        if (dynamicApp != null) {
            auth = FirebaseAuth.getInstance(dynamicApp!!)
            db = FirebaseFirestore.getInstance(dynamicApp!!)
            _isBackendConnected.value = true
            _backendProjectId.value = credentialManager.getActiveProjectId()
        } else {
            auth = null
            db = null
            _isBackendConnected.value = false
            _backendProjectId.value = null
        }
        authAndSyncManager.updateFirebaseInstances(db, auth)
        importExportManager.updateDb(db)
    }

    fun importBackendConfig(context: Context, uri: android.net.Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val jsonString = inputStream?.bufferedReader().use { it?.readText() }
                if (jsonString != null) {
                    val success = credentialManager.parseAndSaveCredentials(jsonString)
                    withContext(Dispatchers.Main) {
                        if (success) {
                            initializeDynamicFirebase()
                            toastMessage = "Backend connected successfully!"
                        } else {
                            toastMessage = "Invalid configuration file."
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { toastMessage = "Error reading file." }
            }
        }
    }

    fun linkEmailAccount(email: String, pass: String, context: Context) {
        authAndSyncManager.linkEmailAccount(email, pass) { success, errorMsg ->
            if (success) {
                // Conflict resolution dialog will trigger automatically if needed via the state flow
            } else {
                toastMessage = "Authentication failed: ${errorMsg ?: "Unknown error"}"
            }
        }
    }

    fun removeBackendConnection() {
        credentialManager.clearCredentials()
        _isBackendConnected.value = false
        _backendProjectId.value = null
        authAndSyncManager.updateFirebaseInstances(null, null)
        importExportManager.updateDb(null)
    }

    // --- Sync Preference Setters (With Hierarchy Logic) ---

    fun setSyncDecksAndCards(enabled: Boolean) {
        viewModelScope.launch {
            preferenceManager.setSyncDecksAndCards(enabled)
            // If Master is OFF, children MUST be OFF
            if (!enabled) {
                preferenceManager.setSyncReviewData(false)
                preferenceManager.setSyncSavedSessions(false)
            }
        }
    }

    fun setSyncReviewData(enabled: Boolean) {
        viewModelScope.launch {
            // Cannot enable if parent is disabled
            if (enabled && !syncDecksAndCards.value) return@launch

            preferenceManager.setSyncReviewData(enabled)
            // If Review is OFF, Session MUST be OFF
            if (!enabled) {
                preferenceManager.setSyncSavedSessions(false)
            }
        }
    }

    fun setSyncSavedSessions(enabled: Boolean) {
        viewModelScope.launch {
            // Cannot enable if parents are disabled
            if (enabled && (!syncDecksAndCards.value || !syncReviewData.value)) return@launch

            preferenceManager.setSyncSavedSessions(enabled)
        }
    }

    fun setSyncOnlyOnWifi(enabled: Boolean) {
        viewModelScope.launch {
            preferenceManager.setSyncOnlyOnWifi(enabled)
        }
    }

    // --- Scheduled Export Backup Setters ---

    fun setScheduledBackupEnabled(enabled: Boolean) { viewModelScope.launch { preferenceManager.setScheduledBackupEnabled(enabled) } }
    fun setScheduledBackupIntervalUnit(unit: Int) { viewModelScope.launch { preferenceManager.setScheduledBackupIntervalUnit(unit) } }
    fun setScheduledBackupIntervalCount(count: Int) { viewModelScope.launch { preferenceManager.setScheduledBackupIntervalCount(count) } }
    fun setBackupDestination(destination: Int) { viewModelScope.launch { preferenceManager.setBackupDestination(destination) } }
    fun setLocalBackupFolderUri(uri: String?) { viewModelScope.launch { preferenceManager.setLocalBackupFolderUri(uri) } }
    fun setBackupRetentionCount(count: Int) { viewModelScope.launch { preferenceManager.setBackupRetentionCount(count) } }
    fun setDriveBackupAccountEmail(email: String?) { viewModelScope.launch { preferenceManager.setDriveBackupAccountEmail(email) } }
    fun setDriveBackupFolderId(folderId: String?) { viewModelScope.launch { preferenceManager.setDriveBackupFolderId(folderId) } }

    /** Applied from Settings → Automatic Backups → "Select Format and Content"'s Apply button. [deckIds] null means "all decks." */
    fun setScheduledBackupContent(format: String, deckIds: List<String>?, includeMetadata: Boolean) {
        viewModelScope.launch { preferenceManager.setBackupContent(format, deckIds, includeMetadata) }
    }

    /** Clears the local connection state. Note: the Authorization API used here exposes no way to
     * revoke the OAuth grant itself (verified against the actual `AuthorizationClient`/`SignInClient`
     * interfaces — neither has a revoke method); a user wanting to fully revoke access needs to do
     * that from their Google Account's own permissions page. The Settings UI copy should say so. */
    fun disconnectDriveBackup() {
        viewModelScope.launch { preferenceManager.clearDriveBackupConnection() }
    }

    /** Enqueues an immediate one-off run of the exact same worker the periodic schedule uses.
     *  Tagged as not-automatic (see [ScheduledBackupWorker.EXTRA_IS_AUTOMATIC]) so it never posts a
     *  result notification - the user triggering this is already watching the screen for it. */
    fun triggerScheduledBackupNow() {
        val request = OneTimeWorkRequestBuilder<ScheduledBackupWorker>()
            .setInputData(androidx.work.workDataOf(ScheduledBackupWorker.EXTRA_IS_AUTOMATIC to false))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(getApplication())
            .enqueueUniqueWork(ScheduledBackupWorker.MANUAL_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    fun setBackupNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferenceManager.setBackupNotificationsEnabled(enabled) }
    }

    // --- Delegation to AuthAndSyncManager ---

    fun resolveConflict(strategy: ConflictResolutionStrategy) {
        authAndSyncManager.resolveConflict(strategy)
    }

    fun signOut() {
        authAndSyncManager.signOut()
    }

    fun triggerSync() {
        authAndSyncManager.triggerSync()
    }

    // --- Delegation to AudioServiceManager ---

    fun bindAudioService() {
        audioServiceManager.bindAudioService()
    }

    fun unbindAudioService() {
        audioServiceManager.unbindAudioService()
    }

    fun toggleAudioPlayPause() {
        audioServiceManager.toggleAudioPlayPause()
    }

    fun playAudioShownSide() {
        audioServiceManager.playAudioShownSide()
    }

    fun flipAudioShownSide() {
        audioServiceManager.flipAudioShownSide()
    }

    fun skipAudioNext() {
        audioServiceManager.skipAudioNext()
    }

    fun skipAudioPrevious() {
        audioServiceManager.skipAudioPrevious()
    }

    fun setAudioContinuousPlay(enabled: Boolean) {
        audioServiceManager.setAudioContinuousPlay(enabled)
    }

    fun setAudioPlaybackSpeed(speed: Float) {
        audioServiceManager.setAudioPlaybackSpeed(speed)
    }

    fun setAudioReplayCount(count: Int) {
        audioServiceManager.setAudioReplayCount(count)
    }

    // In-session settings button: changes apply to the running session and are saved with it.
    fun updateSessionOptions(values: ModeDefaultSettings) {
        studySessionManager.applySessionOptions(values)
    }

    fun updateAudioDelays(answerDelaySeconds: Double, nextCardDelaySeconds: Double) {
        audioServiceManager.updateAudioDelays(answerDelaySeconds, nextCardDelaySeconds)
    }

    fun setAudioPromptSide(promptSide: CardSide, resolvedAutoByDeckSide: CardSide) {
        audioServiceManager.setAudioPromptSide(promptSide, resolvedAutoByDeckSide)
    }

    // --- Delegation to ImportExportManager ---

    fun getDecksAsString(decksToExport: List<DeckWithCards>, format: String, includeMetadata: Boolean = true): String {
        val finalDecks = if (includeMetadata) decksToExport else stripMetadataForExport(decksToExport)
        return importExportManager.getDecksAsString(finalDecks, format)
    }

    fun importDecksFromString(content: String, mimeType: String?) {
        importExportManager.importDecksFromString(content, mimeType)
    }

    /** Settings → About → Help's "Import Sample Deck" action — inserts (or re-inserts, in place,
     * since it uses fixed ids) the hand-authored showcase deck + its session presets. */
    fun importSampleDeck() {
        viewModelScope.launch(Dispatchers.IO) {
            // Single transaction: writing each deck's row and then its cards as separate DAO
            // calls let Room's invalidation tracker fire in between them, so the decks/cards
            // Flow combine (combineDecksAndCards) could briefly observe the deck with zero cards
            // — and a session created from that exact snapshot would persist with a stale/empty
            // card list forever after. Wrapping the whole import in one transaction means Room
            // only notifies observers once, after every row above is already committed.
            database.withTransaction {
                SampleDeckProvider.buildDecksWithCards(getApplication()).forEach { deckWithCards ->
                    deckDao.insertOrUpdate(deckWithCards.deck)
                    cardDao.insertOrUpdateAll(deckWithCards.cards)
                }
                SampleDeckProvider.buildSessionPresets(getApplication()).forEach { sessionPresetDao.insertOrUpdate(it) }
            }
        }
    }

    suspend fun analyzeAnkiPackage(context: Context, sourceUri: android.net.Uri): List<Pair<String, List<Pair<String, net.ericclark.studiare.data.MediaType>>>> {
        return importExportManager.analyzeAnkiPackage(context, sourceUri)
    }

    fun importFromAnkiPackage(
        context: Context,
        ankiPackageUri: android.net.Uri,
        fieldMappings: List<net.ericclark.studiare.screens.Dialogs.AnkiMappingConfig>? = null
    ) {
        viewModelScope.launch {
            importExportManager.importFromAnkiPackage(context, ankiPackageUri, fieldMappings)
        }
    }

    fun exportToAnkiPackage(context: Context, decksToExport: List<DeckWithCards>, destinationUri: android.net.Uri, includeMetadata: Boolean = true) {
        val finalDecks = if (includeMetadata) decksToExport else stripMetadataForExport(decksToExport)
        viewModelScope.launch {
            importExportManager.exportToAnkiPackage(context, finalDecks, destinationUri)
        }
    }

    fun exportToStudiareArchive(context: Context, decksToExport: List<DeckWithCards>, destinationUri: android.net.Uri, isTarGz: Boolean, includeMetadata: Boolean = true) {
        val finalDecks = if (includeMetadata) decksToExport else stripMetadataForExport(decksToExport)
        viewModelScope.launch {
            importExportManager.exportToStudiareArchive(context, finalDecks, destinationUri, isTarGz)
        }
    }

    fun importFromStudiareArchive(context: Context, archiveUri: android.net.Uri, isTarGz: Boolean) {
        viewModelScope.launch {
            importExportManager.importFromStudiareArchive(context, archiveUri, isTarGz)
        }
    }

    /** Peeks a picked `.zip`'s entries to tell an Anki package apart from a Studiare archive —
     * see [net.ericclark.studiare.components.detectZipArchiveKind]. `.tar.gz` needs no such
     * check since nothing else in the app uses that extension. */
    suspend fun detectZipArchiveKind(context: Context, uri: android.net.Uri): net.ericclark.studiare.components.ImportArchiveKind {
        return net.ericclark.studiare.components.detectZipArchiveKind(context, uri)
    }

    fun cancelImport() {
        importExportManager.cancelImport()
    }

    fun proceedWithImport(selectedIdsToImport: Set<String>, selectedIdsToOverwrite: Set<String>) {
        importExportManager.proceedWithImport(selectedIdsToImport, selectedIdsToOverwrite)
    }

    private fun processNextInImportQueue() { _importDuplicateQueue.value = _importDuplicateQueue.value.drop(1) }
    fun dismissImportDuplicateWarning() { processNextInImportQueue() }

    fun saveImportWithDuplicatesRemoved() {
        _importDuplicateQueue.value.firstOrNull()?.let { result ->
            val distinctCards = result.cardsToSave.distinctBy { it.front.normalizeForDuplicateCheck() to it.back.normalizeForDuplicateCheck() }
            saveDeckWithCards(
                result.deckId, result.deckName, distinctCards, result.normalizationType, result.sortType,
                result.parentDeckId, null, result.frontLanguage, result.backLanguage,
                result.description, result.dailyNewCardLimit, result.dailyReviewLimit,
                textCorrections = result.textCorrections
            )
        }
        processNextInImportQueue()
    }

    fun saveImportIgnoringDuplicates() {
        _importDuplicateQueue.value.firstOrNull()?.let { result ->
            saveDeckWithCards(
                result.deckId, result.deckName, result.cardsToSave, result.normalizationType, result.sortType,
                result.parentDeckId, null, result.frontLanguage, result.backLanguage,
                result.description, result.dailyNewCardLimit, result.dailyReviewLimit,
                textCorrections = result.textCorrections
            )
        }
        processNextInImportQueue()
    }

    // --- Delegation to AudioServiceManager (HD Audio / Sherpa) ---

    // Whether the one-time notification explainer has been shown (see CreateStudySessionScreen)
    val notificationPromptShown: StateFlow<Boolean> = preferenceManager.notificationPromptShownFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    fun markNotificationPromptShown() { viewModelScope.launch { preferenceManager.setNotificationPromptShown(true) } }

    // Per-feature notification toggles - see SessionSetupFlow.kt for where these get their
    // first-run ask, and SettingsNotifications.kt's rememberNotificationGatedToggle for the
    // permission-request flow both the Settings rows and the setup-flow steps share.
    val audioSessionNotificationsEnabled: StateFlow<Boolean> = preferenceManager.audioSessionNotificationsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    fun setAudioSessionNotificationsEnabled(enabled: Boolean) { viewModelScope.launch { preferenceManager.setAudioSessionNotificationsEnabled(enabled) } }

    val timedSessionNotificationsEnabled: StateFlow<Boolean> = preferenceManager.timedSessionNotificationsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    fun setTimedSessionNotificationsEnabled(enabled: Boolean) { viewModelScope.launch { preferenceManager.setTimedSessionNotificationsEnabled(enabled) } }

    val hasPromptedTimedSessionNotifications: StateFlow<Boolean> = preferenceManager.hasPromptedTimedSessionNotificationsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    fun markTimedSessionNotificationPromptShown() { viewModelScope.launch { preferenceManager.setHasPromptedTimedSessionNotifications(true) } }
    // Debug: the saved-preferences table
    val savedPreferences: StateFlow<List<PreferenceEntry>> = preferenceManager.preferenceEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun savePreference(name: String, type: String, text: String) {
        viewModelScope.launch { preferenceManager.setPreference(name, type, text) }
    }
    fun clearPreference(name: String, type: String) {
        viewModelScope.launch { preferenceManager.clearPreference(name, type) }
    }
    fun resetAllPreferences() {
        viewModelScope.launch { preferenceManager.clearAllEditablePreferences(savedPreferences.value) }
    }

    fun setHdAudioPrompted(prompted: Boolean = true) {
        audioServiceManager.setHdAudioPrompted(prompted)
    }

    /** Languages in the decks the voice prompt would still ask about: not downloaded and not dismissed. */
    fun pendingVoiceLanguages(): List<String> = pendingVoiceLanguagesFor(
        deckLanguages = getUniqueDeckLanguages(),
        downloaded = downloadedHdLanguages.value,
        dismissed = hdPromptDismissedLanguages.value,
        allDismissed = hasPromptedHdLanguages.value
    )

    /** "Dismiss for these languages": the voice prompt stops asking about [languages]. */
    fun dismissVoicePromptFor(languages: List<String>) {
        viewModelScope.launch { preferenceManager.addHdPromptDismissedLanguages(languages) }
    }

    /** "Dismiss for all languages": the voice prompt stops asking altogether. */
    fun dismissVoicePromptForAll() = setHdAudioPrompted(true)

    fun getUniqueDeckLanguages(): List<String> {
        return audioServiceManager.getUniqueDeckLanguages(_allDecksWithCards.value ?: emptyList())
    }

    fun getFormattedModelSize(langCode: String): String {
        return audioServiceManager.getFormattedModelSize(langCode)
    }

    fun startHdLanguageDownload(context: Context, languages: List<String>) {
        audioServiceManager.startHdLanguageDownload(languages)
    }
    /** The voice download in progress (language, fraction, queued languages), or null when none is running. */
    val voiceDownload: StateFlow<AudioServiceManager.VoiceDownloadProgress?> get() = audioServiceManager.voiceDownload
    fun cancelVoiceDownload() = audioServiceManager.cancelVoiceDownload()

    fun deleteHdLanguage(context: Context, language: String) {
        audioServiceManager.deleteHdLanguage(language) { msg ->
            toastMessage = msg
        }
    }
    fun deleteAllHdLanguages(context: Context) {
        audioServiceManager.deleteAllHdLanguages { msg ->
            toastMessage = msg
        }
    }

    // --- Delegation to AudioServiceManager (Whisper speech recognition) ---

    fun startWhisperModelDownload(
        size: net.ericclark.studiare.components.speech.WhisperModelSize,
        onProgress: (Float) -> Unit,
        onComplete: (Boolean) -> Unit
    ): kotlinx.coroutines.Job {
        return audioServiceManager.startWhisperModelDownload(size, onProgress, onComplete)
    }

    fun deleteWhisperModel(size: net.ericclark.studiare.components.speech.WhisperModelSize) {
        audioServiceManager.deleteWhisperModel(size) { msg -> toastMessage = msg }
    }

    fun setHasPromptedWhisperModel(prompted: Boolean = true) {
        viewModelScope.launch { preferenceManager.setHasPromptedWhisperModel(prompted) }
    }

    // --- Delegation to StudySessionManager (Study Logic) ---

    fun startStudySession(
        parentDeck: DeckWithCards, mode: SessionMode, category: StudyCategory, isWeighted: Boolean, numCards: Int, quizPromptSide: CardSide,
        numAnswers: Int, showCorrectLetters: Boolean, limitAnswerPool: Boolean, isGraded: Boolean,
        allowMultipleGuesses: Boolean,
        maxMemoryTiles: Int, gridDensity: Int, config: AutoSetConfig, freeformLayoutVertical: Boolean,
        onSessionCreated: () -> Unit
    ) {
        studySessionManager.startStudySession(parentDeck, mode, category, isWeighted, numCards, quizPromptSide, numAnswers,
            showCorrectLetters, limitAnswerPool, isGraded, allowMultipleGuesses,
            maxMemoryTiles, gridDensity, freeformLayoutVertical, config,
            onSessionCreated = onSessionCreated)
    }
    /**
     * Builds a brand-new [SessionPreset] from the session-creation screen's current config
     * (whatever `buildSessionConfig()` just produced, plus the scalars it keeps separate) and
     * saves it. Returns the built object so the caller can immediately treat it as "the loaded
     * preset" (`CreateStudySessionScreen`'s own dirty-tracking keys off this).
     */
    fun createPresetFromCurrentConfig(
        deckId: String, name: String?, config: AutoSetConfig, sessionMode: SessionMode, category: StudyCategory, isWeighted: Boolean,
        numCards: Int, quizPromptSide: CardSide, numberOfAnswers: Int, showCorrectLetters: Boolean,
        limitAnswerPool: Boolean, isGraded: Boolean, allowMultipleGuesses: Boolean, maxMemoryTiles: Int,
        gridDensity: Int, freeformLayoutVertical: Boolean
    ): SessionPreset {
        val preset = sessionPresetFrom(
            id = java.util.UUID.randomUUID().toString(), deckId = deckId, name = name,
            config = config, sessionMode = sessionMode, category = category, isWeighted = isWeighted, numCards = numCards,
            quizPromptSide = quizPromptSide, numberOfAnswers = numberOfAnswers, showCorrectLetters = showCorrectLetters,
            limitAnswerPool = limitAnswerPool, isGraded = isGraded, allowMultipleGuesses = allowMultipleGuesses,
            maxMemoryTiles = maxMemoryTiles, gridDensity = gridDensity, freeformLayoutVertical = freeformLayoutVertical,
            createdAt = System.currentTimeMillis()
        )
        viewModelScope.launch(Dispatchers.IO) { sessionPresetDao.insertOrUpdate(preset) }
        return preset
    }

    /** The reverse of [createPresetFromCurrentConfig] for an already-existing preset: keeps its
     * [SessionPreset.id]/[SessionPreset.name]/[SessionPreset.createdAt], updates everything else. */
    fun updatePresetInPlace(
        preset: SessionPreset, config: AutoSetConfig, sessionMode: SessionMode, category: StudyCategory, isWeighted: Boolean,
        numCards: Int, quizPromptSide: CardSide, numberOfAnswers: Int, showCorrectLetters: Boolean,
        limitAnswerPool: Boolean, isGraded: Boolean, allowMultipleGuesses: Boolean, maxMemoryTiles: Int,
        gridDensity: Int, freeformLayoutVertical: Boolean
    ): SessionPreset {
        val updated = sessionPresetFrom(
            id = preset.id, deckId = preset.deckId, name = preset.name,
            config = config, sessionMode = sessionMode, category = category, isWeighted = isWeighted, numCards = numCards,
            quizPromptSide = quizPromptSide, numberOfAnswers = numberOfAnswers, showCorrectLetters = showCorrectLetters,
            limitAnswerPool = limitAnswerPool, isGraded = isGraded, allowMultipleGuesses = allowMultipleGuesses,
            maxMemoryTiles = maxMemoryTiles, gridDensity = gridDensity, freeformLayoutVertical = freeformLayoutVertical,
            createdAt = preset.createdAt
        )
        viewModelScope.launch(Dispatchers.IO) { sessionPresetDao.insertOrUpdate(updated) }
        return updated
    }

    /** Shared field-copy both [createPresetFromCurrentConfig] and [updatePresetInPlace] build from. */
    private fun sessionPresetFrom(
        id: String, deckId: String, name: String?, config: AutoSetConfig, sessionMode: SessionMode, category: StudyCategory,
        isWeighted: Boolean, numCards: Int, quizPromptSide: CardSide, numberOfAnswers: Int,
        showCorrectLetters: Boolean, limitAnswerPool: Boolean, isGraded: Boolean, allowMultipleGuesses: Boolean,
        maxMemoryTiles: Int, gridDensity: Int, freeformLayoutVertical: Boolean, createdAt: Long
    ): SessionPreset = SessionPreset(
        id = id, deckId = deckId, name = name,
        sessionMode = sessionMode, startedCategory = category, isWeighted = isWeighted, numCards = numCards, quizPromptSide = quizPromptSide,
        numberOfAnswers = numberOfAnswers, showCorrectLetters = showCorrectLetters, limitAnswerPool = limitAnswerPool,
        isGraded = isGraded, allowMultipleGuesses = allowMultipleGuesses, maxMemoryTiles = maxMemoryTiles,
        gridDensity = gridDensity, freeformLayoutVertical = freeformLayoutVertical,
        selectionMode = config.selectionMode, selectedTags = config.selectedTags, selectedDifficulties = config.selectedDifficulties,
        excludeKnown = config.excludeKnown, includeSuspended = config.includeSuspended, selectedFlags = config.selectedFlags,
        audioPlaybackSpeed = config.audioPlaybackSpeed, audioReplayCount = config.audioReplayCount,
        audioAutoAdvance = config.audioAutoAdvance, audioAnswerDelaySeconds = config.audioAnswerDelaySeconds,
        audioNextCardDelaySeconds = config.audioNextCardDelaySeconds, freeformShowBothSides = config.freeformShowBothSides,
        freeformSwipeNavigation = config.freeformSwipeNavigation, typingIgnoreFormatting = config.typingIgnoreFormatting,
        typingDisableAutocorrect = config.typingDisableAutocorrect, typingShowLengthHint = config.typingShowLengthHint,
        typedListenUseMultipleChoice = config.typedListenUseMultipleChoice, hearMatchAutoPlayAllOptions = config.hearMatchAutoPlayAllOptions,
        hideDifficultySelection = config.hideDifficultySelection, continuousSession = config.continuousSession, flashcardAutoFlipSeconds = config.flashcardAutoFlipSeconds,
        flashcardAutoFlip = config.flashcardAutoFlip, flashcardDoubleTapToFlip = config.flashcardDoubleTapToFlip,
        flashcardRandomizeFirstSide = config.flashcardRandomizeFirstSide, requireConfirmTap = config.requireConfirmTap,
        autoAdvance = config.autoAdvance, autoAdvanceDelaySeconds = config.autoAdvanceDelaySeconds, autoListen = config.autoListen,
        listenStartSound = config.listenStartSound, listenCorrectSound = config.listenCorrectSound,
        listenIncorrectSound = config.listenIncorrectSound, speakingFrontSpeed = config.speakingFrontSpeed,
        speakingBackSpeed = config.speakingBackSpeed, listResetPosition = config.listResetPosition,
        listDimWrongGuesses = config.listDimWrongGuesses, listRemoveGuessed = config.listRemoveGuessed,
        matchingHighlightStyle = config.matchingHighlightStyle, matchingWrongDelayMs = config.matchingWrongDelayMs,
        matchingCorrectHighlightMs = config.matchingCorrectHighlightMs, matchingShowCorrectDialog = config.matchingShowCorrectDialog,
        anagramFirstLetterHint = config.anagramFirstLetterHint, anagramUppercase = config.anagramUppercase,
        anagramColorVowels = config.anagramColorVowels, crosswordHighlightWord = config.crosswordHighlightWord,
        crosswordAutoAdvanceCell = config.crosswordAutoAdvanceCell, crosswordCompactClues = config.crosswordCompactClues,
        hangmanMaxMistakes = config.hangmanMaxMistakes, hangmanHideVisual = config.hangmanHideVisual,
        memoryGrayMatched = config.memoryGrayMatched, memoryPeekSeconds = config.memoryPeekSeconds,
        memoryGridColumnsPortrait = config.memoryGridColumnsPortrait, memoryGridColumnsLandscape = config.memoryGridColumnsLandscape,
        memoryWrongPairMs = config.memoryWrongPairMs, memoryCorrectPairMs = config.memoryCorrectPairMs,
        memorySubmitAnswer = config.memorySubmitAnswer, wordSearchHideFound = config.wordSearchHideFound,
        wordSearchHighlightColor = config.wordSearchHighlightColor,
        timedSessionEnabled = config.timedSessionEnabled, timedSessionDurationSeconds = config.timedSessionDurationSeconds,
        timedSessionPauseOutsideSession = config.timedSessionPauseOutsideSession,
        timedSessionDisplayUpdateSecondsUnder60 = config.timedSessionDisplayUpdateSecondsUnder60, timedSessionDisplayUpdateSecondsOver60 = config.timedSessionDisplayUpdateSecondsOver60,
        sortMode = config.sortMode, sortDirection = config.sortDirection, sortSide = config.sortSide,
        alphabetStart = config.alphabetStart, alphabetEnd = config.alphabetEnd, filterSide = config.filterSide,
        cardOrderStart = config.cardOrderStart, cardOrderEnd = config.cardOrderEnd, timeValue = config.timeValue,
        timeUnit = config.timeUnit, filterType = config.filterType, reviewCountThreshold = config.reviewCountThreshold,
        reviewCountDirection = config.reviewCountDirection, scoreThreshold = config.scoreThreshold,
        scoreDirection = config.scoreDirection, schedulingMode = config.schedulingMode,
        createdAt = createdAt, updatedAt = System.currentTimeMillis()
    )

    /**
     * Builds a brand-new, independent [ActiveSession] from [preset]'s stored settings via the
     * existing [startStudySession] path (a normal start, same as "Start Session") —
     * [preset] itself is never consumed or mutated. Reconstructs the [AutoSetConfig] this
     * function's own `config` param needs from [preset]'s fields, the reverse of
     * [sessionPresetFrom].
     */
    fun startSessionFromPreset(preset: SessionPreset, parentDeck: DeckWithCards, onSessionCreated: () -> Unit) {
        val config = AutoSetConfig(
            mode = AutoSetCreationMode.ONE, numSets = 1, maxCardsPerSet = preset.numCards,
            selectionMode = preset.selectionMode, selectedTags = preset.selectedTags, selectedDifficulties = preset.selectedDifficulties,
            excludeKnown = preset.excludeKnown, includeSuspended = preset.includeSuspended, selectedFlags = preset.selectedFlags,
            difficultyCounts = null,
            audioPlaybackSpeed = preset.audioPlaybackSpeed, audioReplayCount = preset.audioReplayCount,
            audioAutoAdvance = preset.audioAutoAdvance, audioAnswerDelaySeconds = preset.audioAnswerDelaySeconds,
            audioNextCardDelaySeconds = preset.audioNextCardDelaySeconds, freeformShowBothSides = preset.freeformShowBothSides,
            freeformSwipeNavigation = preset.freeformSwipeNavigation, typingIgnoreFormatting = preset.typingIgnoreFormatting,
            typingDisableAutocorrect = preset.typingDisableAutocorrect, typingShowLengthHint = preset.typingShowLengthHint,
            typedListenUseMultipleChoice = preset.typedListenUseMultipleChoice, hearMatchAutoPlayAllOptions = preset.hearMatchAutoPlayAllOptions,
            hideDifficultySelection = preset.hideDifficultySelection, continuousSession = preset.continuousSession, flashcardAutoFlipSeconds = preset.flashcardAutoFlipSeconds,
            flashcardAutoFlip = preset.flashcardAutoFlip, flashcardDoubleTapToFlip = preset.flashcardDoubleTapToFlip,
            flashcardRandomizeFirstSide = preset.flashcardRandomizeFirstSide, requireConfirmTap = preset.requireConfirmTap,
            autoAdvance = preset.autoAdvance, autoAdvanceDelaySeconds = preset.autoAdvanceDelaySeconds, autoListen = preset.autoListen,
            listenStartSound = preset.listenStartSound, listenCorrectSound = preset.listenCorrectSound,
            listenIncorrectSound = preset.listenIncorrectSound, speakingFrontSpeed = preset.speakingFrontSpeed,
            speakingBackSpeed = preset.speakingBackSpeed, listResetPosition = preset.listResetPosition,
            listDimWrongGuesses = preset.listDimWrongGuesses, listRemoveGuessed = preset.listRemoveGuessed,
            matchingHighlightStyle = preset.matchingHighlightStyle, matchingWrongDelayMs = preset.matchingWrongDelayMs,
            matchingCorrectHighlightMs = preset.matchingCorrectHighlightMs, matchingShowCorrectDialog = preset.matchingShowCorrectDialog,
            anagramFirstLetterHint = preset.anagramFirstLetterHint, anagramUppercase = preset.anagramUppercase,
            anagramColorVowels = preset.anagramColorVowels, crosswordHighlightWord = preset.crosswordHighlightWord,
            crosswordAutoAdvanceCell = preset.crosswordAutoAdvanceCell, crosswordCompactClues = preset.crosswordCompactClues,
            hangmanMaxMistakes = preset.hangmanMaxMistakes, hangmanHideVisual = preset.hangmanHideVisual,
            memoryGrayMatched = preset.memoryGrayMatched, memoryPeekSeconds = preset.memoryPeekSeconds,
            memoryGridColumnsPortrait = preset.memoryGridColumnsPortrait, memoryGridColumnsLandscape = preset.memoryGridColumnsLandscape,
            memoryWrongPairMs = preset.memoryWrongPairMs, memoryCorrectPairMs = preset.memoryCorrectPairMs,
            memorySubmitAnswer = preset.memorySubmitAnswer, wordSearchHideFound = preset.wordSearchHideFound,
            wordSearchHighlightColor = preset.wordSearchHighlightColor,
            timedSessionEnabled = preset.timedSessionEnabled, timedSessionDurationSeconds = preset.timedSessionDurationSeconds,
            timedSessionPauseOutsideSession = preset.timedSessionPauseOutsideSession,
            timedSessionDisplayUpdateSecondsUnder60 = preset.timedSessionDisplayUpdateSecondsUnder60, timedSessionDisplayUpdateSecondsOver60 = preset.timedSessionDisplayUpdateSecondsOver60,
            sortMode = preset.sortMode, sortDirection = preset.sortDirection, sortSide = preset.sortSide,
            alphabetStart = preset.alphabetStart, alphabetEnd = preset.alphabetEnd, filterSide = preset.filterSide,
            cardOrderStart = preset.cardOrderStart, cardOrderEnd = preset.cardOrderEnd, timeValue = preset.timeValue,
            timeUnit = preset.timeUnit, filterType = preset.filterType, reviewCountThreshold = preset.reviewCountThreshold,
            reviewCountDirection = preset.reviewCountDirection, scoreThreshold = preset.scoreThreshold,
            scoreDirection = preset.scoreDirection, schedulingMode = preset.schedulingMode
        )
        startStudySession(
            parentDeck = parentDeck, mode = preset.sessionMode, category = preset.startedCategory, isWeighted = preset.isWeighted, numCards = preset.numCards,
            quizPromptSide = preset.quizPromptSide, numAnswers = preset.numberOfAnswers, showCorrectLetters = preset.showCorrectLetters,
            limitAnswerPool = preset.limitAnswerPool, isGraded = preset.isGraded, allowMultipleGuesses = preset.allowMultipleGuesses,
            maxMemoryTiles = preset.maxMemoryTiles, gridDensity = preset.gridDensity, config = config,
            freeformLayoutVertical = preset.freeformLayoutVertical, onSessionCreated = onSessionCreated
        )
    }

    /** A preset only ever exists pinned (no separate pinned/unpinned state), so "unpin" is a soft
     * delete. [setPresetDeleted] is the explicit-value counterpart used to undo it. */
    fun unpinPreset(preset: SessionPreset) { setPresetDeleted(preset, true) }

    fun setPresetDeleted(preset: SessionPreset, deleted: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (deleted) sessionPresetDao.softDelete(preset.id)
            else sessionPresetDao.insertOrUpdate(preset.copy(isDeleted = false, isPendingSync = true))
        }
    }

    /** Updates just [SessionPreset.name], leaving every other field untouched. */
    fun renamePreset(preset: SessionPreset, name: String?) {
        val renamed = preset.copy(name = name, updatedAt = System.currentTimeMillis(), isPendingSync = true)
        viewModelScope.launch(Dispatchers.IO) { sessionPresetDao.insertOrUpdate(renamed) }
    }

    /** The "Save" half of the overflow menu's "Change Deck" action — same in-place-update
     * semantics as [updatePresetInPlace], just for a single field. */
    fun updatePresetDeck(preset: SessionPreset, newDeckId: String): SessionPreset {
        val updated = preset.copy(deckId = newDeckId, updatedAt = System.currentTimeMillis(), isPendingSync = true)
        viewModelScope.launch(Dispatchers.IO) { sessionPresetDao.insertOrUpdate(updated) }
        return updated
    }

    /** The "Pin as New" half of the overflow menu's "Change Deck" action — same new-preset
     * semantics as [createPresetFromCurrentConfig], just copying every field off an existing
     * preset instead of rebuilding them from the session-creation screen's current config. */
    fun pinPresetWithNewDeck(preset: SessionPreset, newDeckId: String, name: String?): SessionPreset {
        val newPreset = preset.copy(
            id = java.util.UUID.randomUUID().toString(), deckId = newDeckId, name = name,
            createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis(),
            isPendingSync = true, isDeleted = false
        )
        viewModelScope.launch(Dispatchers.IO) { sessionPresetDao.insertOrUpdate(newPreset) }
        return newPreset
    }

    fun submitFsrsGrade(rating: Int) { studySessionManager.submitFsrsGrade(rating) }
    fun restartStudySession(pin: Boolean = false, name: String? = null, onSessionStarted: () -> Unit = {}) {
        studySessionManager.restartStudySession(pin, name, onSessionStarted)
    }
    fun restartSameSession(pin: Boolean = false, name: String? = null) { studySessionManager.restartSameSession(pin, name) }
    fun finishKeepingSession(pin: Boolean, name: String?) { studySessionManager.finishKeepingSession(pin, name) }
    fun deleteCurrentSessionUnconditionally() { studySessionManager.deleteCurrentSessionUnconditionally() }
    fun restartWithMissedCardsOnly(pin: Boolean = false, name: String? = null, onSessionStarted: () -> Unit = {}) {
        studySessionManager.restartWithMissedCardsOnly(pin, name, onSessionStarted)
    }
    fun resumeStudySession(session: ActiveSession) { studySessionManager.resumeStudySession(session) }
    // Same pause/resume the ProcessLifecycleOwner hook in init{} uses for whole-app
    // backgrounding - also called per-screen (see StudySessionScreenLifecycle in MainActivity.kt)
    // so navigating away from the active study screen within the app excludes that time too,
    // not just backgrounding the whole app.
    fun pauseSessionClock() { studySessionManager.pauseSessionClock() }
    fun resumeSessionClock() { studySessionManager.resumeSessionClock() }
    fun pauseTimedSessionCountdown() { studySessionManager.pauseTimedSessionCountdown() }
    fun resumeTimedSessionCountdown() { studySessionManager.resumeTimedSessionCountdown() }
    fun endStudySession() { studySessionManager.endStudySession() }
    fun deleteCurrentStudySession() { studySessionManager.deleteCurrentStudySession() }
    fun deleteSession(session: ActiveSession) { studySessionManager.deleteSession(session) }
    /** Undoes [deleteSession] — the caller already holds the pre-delete session object (it's
     * passed into deleteSession itself), so this just re-inserts it directly. */
    fun restoreDeletedSession(session: ActiveSession) {
        viewModelScope.launch(sessionWriteDispatcher) { sessionDao.insertOrUpdate(session.copy(isPendingSync = true)) }
    }
    fun pinSession(session: ActiveSession, name: String) { studySessionManager.pinSession(session, name) }
    fun unpinSession(session: ActiveSession) { studySessionManager.unpinSession(session) }
    fun setSessionHiddenFromRecents(session: ActiveSession, hidden: Boolean) { studySessionManager.setSessionHiddenFromRecents(session, hidden) }
    fun renameSession(session: ActiveSession, name: String?) { studySessionManager.renameSession(session, name) }
    fun copySession(session: ActiveSession) { studySessionManager.copySession(session) }
    fun restartSession(session: ActiveSession): ActiveSession = studySessionManager.restartSession(session)

    fun submitSelfGradedResult(isCorrect: Boolean) { studySessionManager.submitSelfGradedResult(isCorrect) }
    fun submitHangmanGuess(char: Char) { studySessionManager.submitHangmanGuess(char) }
    fun submitFlashcardQuizAnswer(selected: String) { studySessionManager.submitFlashcardQuizAnswer(selected) }
    fun submitTypingAnswer(answer: String) { studySessionManager.submitTypingAnswer(answer) }
    fun submitListenAnswer(answer: String, isCorrect: Boolean) { studySessionManager.submitListenAnswer(answer, isCorrect) }
    fun submitTypingCorrect() { studySessionManager.submitTypingCorrect() }
    fun selectAnswer(option: String) { studySessionManager.selectAnswer(option) }
    fun revealAnswer() { studySessionManager.revealAnswer() }
    fun generateOptionsForCurrentCardIfNeeded() { studySessionManager.generateOptionsForCurrentCardIfNeeded() }

    fun flipCard() { studySessionManager.flipCard() }
    fun nextCard() { studySessionManager.nextCard() }
    fun previousCard() { studySessionManager.previousCard() }

    fun initMemoryGrid() { studySessionManager.initMemoryGrid() }
    fun selectMemoryTile(cardId: String, side: CardSide) { studySessionManager.selectMemoryTile(cardId, side) }
    fun clearMemorySelection() { studySessionManager.clearMemorySelection() }

    fun selectCrosswordWord(wordId: String) { studySessionManager.selectCrosswordWord(wordId) }
    fun selectCrosswordCell(x: Int, y: Int) { studySessionManager.selectCrosswordCell(x, y) }
    fun submitCrosswordChar(char: Char) { studySessionManager.submitCrosswordChar(char) }
    fun deleteCrosswordChar() { studySessionManager.deleteCrosswordChar() }
    fun provideCrosswordHint(wordId: String, fillEntireWord: Boolean) { studySessionManager.provideCrosswordHint(wordId, fillEntireWord) }

    fun submitWordSearchMatch(startCell: Pair<Int, Int>, endCell: Pair<Int, Int>) {
        studySessionManager.submitWordSearchMatch(startCell, endCell)
    }
    fun startNewMatchingRound(cardsPerColumn: Int) {
        studySessionManager.startNewMatchingRound(cardsPerColumn)
    }

    fun advanceMatchingRound() {
        studySessionManager.advanceMatchingRound()
    }

    fun selectMatchingItem(cardId: String, side: String) {
        studySessionManager.selectMatchingItem(cardId, side)
    }

    fun clearMatchingSelection() {
        studySessionManager.clearMatchingSelection()
    }

    fun revealMatchingAnswer() {
        studySessionManager.revealMatchingAnswer()
    }

    fun getIncorrectCardInfo(selectedAnswer: String) { studySessionManager.getIncorrectCardInfo(selectedAnswer) }
    fun clearToastMessage() { toastMessage = null }

    fun updateFreeformIndex(index: Int) { studySessionManager.updateFreeformIndex(index) }
    fun completeFreeformSession() { studySessionManager.completeFreeformSession() }

    // --- Core Logic & Data Combination ---

    // Suspends until postValue actually happens — this is called from inside the combine(...)
    // collector below, whose sequential-by-design semantics otherwise only hold if this function
    // itself waits for its work. A fire-and-forget viewModelScope.launch here let two rapid
    // emissions (e.g. a brand-new deck's own insertOrUpdate landing fractionally before its first
    // card's) run concurrently and post out of order, with the stale (cardless) snapshot
    // sometimes winning over the fresh one — a new deck's first card going invisible in the
    // editor until some unrelated later write retriggered this with fully-settled data.
    private suspend fun combineDecksAndCards(decks: List<Deck>, cards: List<Card>) {
        withContext(Dispatchers.Default) {
            _allDecksWithCards.postValue(DeckLinkageResolver.resolveEffectiveDecks(decks, cards))
        }
    }

    // internal (not private): SetManagerScreen reuses this so its flat set list sorts the exact
    // same way sets already do when shown nested under a deck on the Decks screen (groupedAndSortedDecks).
    internal fun getDeckComparator(sortMode: DeckSortMode, pinnedFirst: Boolean): Comparator<DeckSummary> {
        val byMode = Comparator<DeckSummary> { d1, d2 ->
            when (sortMode) {
                DeckSortMode.A_TO_Z -> naturalOrderComparator.compare(d1.deck.name, d2.deck.name)
                DeckSortMode.Z_TO_A -> naturalOrderComparator.compare(d2.deck.name, d1.deck.name)
                DeckSortMode.DATE_ADDED_NEW_TO_OLD -> d2.deck.createdAt.compareTo(d1.deck.createdAt)
                DeckSortMode.DATE_ADDED_OLD_TO_NEW -> d1.deck.createdAt.compareTo(d2.deck.createdAt)
                DeckSortMode.DATE_MODIFIED_NEW_TO_OLD -> d2.deck.updatedAt.compareTo(d1.deck.updatedAt)
                DeckSortMode.DATE_MODIFIED_OLD_TO_NEW -> d1.deck.updatedAt.compareTo(d2.deck.updatedAt)
                else -> naturalOrderComparator.compare(d1.deck.name, d2.deck.name)
            }
        }
        // Pinned decks and sets come first (unless the user has turned that off), then the
        // chosen sort applies within each group.
        return if (pinnedFirst) compareByDescending<DeckSummary> { it.deck.isPinned }.then(byMode) else byMode
    }

    private fun updateAudioSessionProgress(index: Int) {
        studySessionManager.updateAudioProgress(index)
    }

    fun setThemeMode(mode: Int) {
        viewModelScope.launch { preferenceManager.setThemeMode(mode) }
    }

    fun setUseSystemTheme(enabled: Boolean) {
        viewModelScope.launch { preferenceManager.setUseSystemTheme(enabled) }
    }


    fun setSpacingMode(mode: Int) {
        viewModelScope.launch { preferenceManager.setSpacingMode(mode) }
    }

    fun setAnimationMode(mode: Int) {
        viewModelScope.launch { preferenceManager.setAnimationMode(mode) }
    }

    fun setDeckSetsDisplayMode(mode: DeckSetsDisplayMode) { viewModelScope.launch { preferenceManager.setDeckSetsDisplayMode(mode.value) } }
    fun setTreeLargeScreenLayout(enabled: Boolean) { viewModelScope.launch { preferenceManager.setTreeLargeScreenLayout(enabled) } }
    fun setReduceMotion(enabled: Boolean) { viewModelScope.launch { preferenceManager.setReduceMotion(enabled) } }
    fun setDisableCardFlipAnimations(enabled: Boolean) { viewModelScope.launch { preferenceManager.setDisableCardFlipAnimations(enabled) } }
    fun setAlwaysOpenBulkEditor(enabled: Boolean) { viewModelScope.launch { preferenceManager.setAlwaysOpenBulkEditor(enabled) } }
    fun setSideSheetOnLeft(enabled: Boolean) { viewModelScope.launch { preferenceManager.setSideSheetOnLeft(enabled) } }
    fun setStartupTab(tab: StartupTab) { viewModelScope.launch { preferenceManager.setStartupTab(tab.value) } }
    fun setStopwatchDisplayUpdateSeconds(seconds: Int) { viewModelScope.launch { preferenceManager.setStopwatchDisplayUpdateSeconds(seconds) } }
    fun setHideSessionStopwatch(hidden: Boolean) { viewModelScope.launch { preferenceManager.setHideSessionStopwatch(hidden) } }
    fun setSessionSideSheetOpen(open: Boolean) { viewModelScope.launch { preferenceManager.setSessionSideSheetOpen(open) } }
    fun setEditorSideSheetOpen(open: Boolean) { viewModelScope.launch { preferenceManager.setEditorSideSheetOpen(open) } }
    private fun markTutorialSeen() { viewModelScope.launch { preferenceManager.setHasSeenTutorial(true) } }
    fun setLastStudyCategory(category: StudyCategory) { viewModelScope.launch { preferenceManager.setLastStudyCategory(category.name) } }
    fun setSortTagsMode(mode: TagSortMode) { viewModelScope.launch { preferenceManager.setSortTagsMode(mode) } }
    fun setSortTemplatesByDateCreated(enabled: Boolean) { viewModelScope.launch { preferenceManager.setSortTemplatesByDateCreated(enabled) } }
    /** A one-shot routing decision at click-time, not reactive UI — reads `.value` directly rather than via `collectAsState()`. */
    fun deckEditRoute(deckId: String): String = if (alwaysOpenBulkEditor.value) "deckEditor?deckId=$deckId" else "simpleEditor?deckId=$deckId"
    fun setShortcutsCurrentScreenOnly(enabled: Boolean) { viewModelScope.launch { preferenceManager.setShortcutsCurrentScreenOnly(enabled) } }
    fun setShowSizeOverlay(enabled: Boolean) { viewModelScope.launch { preferenceManager.setShowSizeOverlay(enabled) } }
    fun setForceShowKeyboardSettings(enabled: Boolean) { viewModelScope.launch { preferenceManager.setForceShowKeyboardSettings(enabled) } }
    fun enableDebugMode() { viewModelScope.launch { preferenceManager.setIsDebug(true) } }
    fun setShortcutRemap(id: String, key: androidx.compose.ui.input.key.Key?) {
        viewModelScope.launch { preferenceManager.setShortcutRemap(id, key?.keyCode) }
    }
    fun setAltHintUseLeft(enabled: Boolean) { viewModelScope.launch { preferenceManager.setAltHintUseLeft(enabled) } }
    fun setAltHintUseRight(enabled: Boolean) { viewModelScope.launch { preferenceManager.setAltHintUseRight(enabled) } }

    // --- Editor & CRUD Helpers ---

    private fun String.normalizeForDuplicateCheck(): String = this.filter { it.isLetterOrDigit() }.lowercase()

    /**
     * Simple Editor has no top-level Save — every per-card dialog commits immediately. Rather than
     * a parallel single-card persistence path, this reuses the exact whole-deck save pipeline Bulk
     * Editor's own `saveAction` uses: the deck's current persisted cards, unchanged, with just the
     * one target card upserted (edited or newly added), going through the same duplicate check.
     */
    fun saveSingleCard(deck: DeckWithCards, cardData: CardDataForSave) {
        val cardsToSave = deck.cards.filter { it.id != cardData.id }.map { it.toCardDataForSave() } + cardData
        checkForDuplicatesInEditor(
            deck.deck.id, deck.deck.name, cardsToSave, deck.deck.normalizationType, deck.deck.deckSortMode,
            deck.deck.parentDeckId, deck.deck.frontLanguage, deck.deck.backLanguage, deck.deck.description,
            deck.deck.dailyNewCardLimit, deck.deck.dailyReviewLimit, deck.deck.frontNoteTemplates, deck.deck.backNoteTemplates,
            textCorrections = deck.deck.textCorrections
        )
    }

    /**
     * True independent duplicates — fresh ids, review/FSRS state reset to the same defaults a
     * newly-created card gets (matching [cloneDecksForSelection]'s own "true independent
     * duplicate" semantics for decks/sets) — not snapshots of review progress, since a clone's
     * whole point is a fresh starting point. Builds the full cardsToSave list (originals + all
     * clones) in one call rather than looping [saveSingleCard] per id, since that single-card
     * path's cardsToSave is derived from this same stale `deck` snapshot each time and would
     * silently drop earlier clones in the same batch.
     */
    fun cloneCardsForSelection(deck: DeckWithCards, cardIds: Set<String>) {
        val clones = deck.cards.filter { it.id in cardIds }.map { it.toCardDataForSave().asClone() }
        if (clones.isEmpty()) return
        val cardsToSave = deck.cards.map { it.toCardDataForSave() } + clones
        checkForDuplicatesInEditor(
            deck.deck.id, deck.deck.name, cardsToSave, deck.deck.normalizationType, deck.deck.deckSortMode,
            deck.deck.parentDeckId, deck.deck.frontLanguage, deck.deck.backLanguage, deck.deck.description,
            deck.deck.dailyNewCardLimit, deck.deck.dailyReviewLimit, deck.deck.frontNoteTemplates, deck.deck.backNoteTemplates,
            textCorrections = deck.deck.textCorrections
        )
    }

    fun cloneSingleCard(deck: DeckWithCards, cardId: String) = cloneCardsForSelection(deck, setOf(cardId))

    /** Per-card "Use Template": adds any of [templateSet]'s fields a card doesn't already have
     * (matched by name+type) onto its existing frontNotes/backNotes — never removes or reorders
     * what's already there. */
    fun applyTemplateToCards(deck: DeckWithCards, cardIds: Set<String>, templateSet: TemplateSet) {
        if (cardIds.isEmpty()) return
        val cardsToSave = deck.cards.map { card ->
            val data = card.toCardDataForSave()
            if (card.id !in cardIds) return@map data
            val currentFront = data.frontNotes.map { it.name to it.type }
            val currentBack = data.backNotes.map { it.name to it.type }
            val missingFront = templateSet.frontFields.filter { (it.name to it.type) !in currentFront }.map { it.copy(content = "") }
            val missingBack = templateSet.backFields.filter { (it.name to it.type) !in currentBack }.map { it.copy(content = "") }
            data.copy(frontNotes = data.frontNotes + missingFront, backNotes = data.backNotes + missingBack)
        }
        checkForDuplicatesInEditor(
            deck.deck.id, deck.deck.name, cardsToSave, deck.deck.normalizationType, deck.deck.deckSortMode,
            deck.deck.parentDeckId, deck.deck.frontLanguage, deck.deck.backLanguage, deck.deck.description,
            deck.deck.dailyNewCardLimit, deck.deck.dailyReviewLimit, deck.deck.frontNoteTemplates, deck.deck.backNoteTemplates,
            textCorrections = deck.deck.textCorrections
        )
    }

    /**
     * Cross-deck move to an *existing* deck or set — reassigns each card's `ownerDeckId` and
     * updates both decks' `cardIds`, the same direct-DAO pattern [mergeDecks] already uses for
     * reparenting cards, rather than [saveDeckWithCards]'s single-deck whole-list-diff pipeline
     * (not shaped for "remove from one deck, add to a different one" in one transaction). Unlike
     * [cloneCardsForSelection], review/FSRS state moves with the card as-is — see
     * [CardDataForSave.toMovedCard]. [cardsToMove] carries each card's latest (possibly
     * unsaved-in-editor) content so a move also commits any in-progress edit.
     */
    fun moveCardsToDeck(cardsToMove: List<CardDataForSave>, fromDeckId: String, toDeckId: String) {
        if (cardsToMove.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val toDeck = localDecks.find { it.id == toDeckId } ?: return@launch
            val fromDeck = localDecks.find { it.id == fromDeckId }
            val allCards = localCards
            val movedIds = cardsToMove.map { it.id }
            val now = System.currentTimeMillis()

            // Deck id -> cardIds to add/remove, accumulated (not applied directly) so a deck that's
            // touched from two directions at once — e.g. a parent shared by both the from- and
            // to-set, or moving directly into/out of a set's own parent — only gets written once,
            // with the net effect, instead of one write clobbering the other.
            val additions = mutableMapOf<String, MutableSet<String>>()
            val removals = mutableMapOf<String, MutableSet<String>>()
            fun addTo(deckId: String, ids: List<String>) = additions.getOrPut(deckId) { mutableSetOf() }.addAll(ids)
            fun removeFrom(deckId: String, ids: List<String>) = removals.getOrPut(deckId) { mutableSetOf() }.addAll(ids)

            if (fromDeckId != toDeckId) {
                removeFrom(fromDeckId, movedIds)
                addTo(toDeckId, movedIds)

                // Mirror saveDeckWithCards' parent-sync for a direct single-deck edit — a move is a
                // delete from one deck plus an add to another, so it needs the same
                // syncCardDeletions/syncCardAdditions propagation to each side's own parent (if it
                // has one and is linked that way), or the parent is left referencing a card its set
                // no longer has, or missing one it just gained.
                fromDeck?.let { from ->
                    if (from.parentDeckId != null && from.linkageSettings.syncCardDeletions) {
                        removeFrom(from.parentDeckId, movedIds)
                    }
                }
                if (toDeck.parentDeckId != null && toDeck.linkageSettings.syncCardAdditions) {
                    addTo(toDeck.parentDeckId, movedIds)
                }
            }

            database.withTransaction {
                cardsToMove.forEach { data ->
                    cardDao.insertOrUpdate(data.toMovedCard(ownerDeckId = toDeckId, existing = allCards.find { it.id == data.id }))
                }
                (additions.keys + removals.keys).forEach { deckId ->
                    val deck = localDecks.find { it.id == deckId } ?: return@forEach
                    val newCardIds = (deck.cardIds + additions[deckId].orEmpty()).distinct() - removals[deckId].orEmpty()
                    if (newCardIds != deck.cardIds) {
                        deckDao.insertOrUpdate(deck.copy(cardIds = newCardIds, updatedAt = now, isPendingSync = true))
                    }
                }
            }
        }
    }

    /** Same as [moveCardsToDeck], but the destination is a brand-new top-level deck created from
     * [newDeckName] rather than an existing one — inherits the source deck's language/
     * normalization settings (so moved cards keep displaying/validating the same way) but nothing
     * else (templates, limits, etc. start at their own defaults, like any other new deck). */
    fun moveCardsToNewDeck(cardsToMove: List<CardDataForSave>, fromDeckId: String, newDeckName: String, onCreated: (newDeckId: String) -> Unit) {
        if (cardsToMove.isEmpty() || newDeckName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val fromDeck = localDecks.find { it.id == fromDeckId }
            val allCards = localCards
            val movedIds = cardsToMove.map { it.id }
            val now = System.currentTimeMillis()
            val newId = UUID.randomUUID().toString()
            val newDeck = Deck(
                id = newId,
                name = newDeckName,
                createdAt = now,
                updatedAt = now,
                cardIds = movedIds,
                normalizationType = fromDeck?.normalizationType ?: NormalizationType.NONE,
                frontLanguage = fromDeck?.frontLanguage ?: java.util.Locale.getDefault().language,
                backLanguage = fromDeck?.backLanguage ?: java.util.Locale.getDefault().language,
                textCorrections = fromDeck?.textCorrections ?: TextCorrectionSettings(),
                isPendingSync = true
            )
            database.withTransaction {
                cardsToMove.forEach { data ->
                    cardDao.insertOrUpdate(data.toMovedCard(ownerDeckId = newId, existing = allCards.find { it.id == data.id }))
                }
                deckDao.insertOrUpdate(newDeck)
                fromDeck?.let { from ->
                    deckDao.insertOrUpdate(from.copy(cardIds = from.cardIds - movedIds.toSet(), updatedAt = now, isPendingSync = true))
                    // Mirror saveDeckWithCards' parent-sync — see moveCardsToDeck's comment. The new
                    // deck itself is never linked (it was just created), so only this side applies.
                    if (from.parentDeckId != null && from.linkageSettings.syncCardDeletions) {
                        localDecks.find { it.id == from.parentDeckId }?.let { parent ->
                            val newParentCardIds = parent.cardIds - movedIds.toSet()
                            if (newParentCardIds != parent.cardIds) {
                                deckDao.insertOrUpdate(parent.copy(cardIds = newParentCardIds, updatedAt = now, isPendingSync = true))
                            }
                        }
                    }
                }
            }
            withContext(Dispatchers.Main) { onCreated(newId) }
        }
    }

    /** See [saveSingleCard] — same pipeline, with [cardIds] excluded instead of upserted, for a
     * single deck's own card list (unlike [deleteCard], which strips a card from every deck that
     * references it). Batched into one save instead of one call per id — doing it id-by-id would
     * have each call recompute "all cards minus this one" from the same stale [deck] snapshot,
     * so only the last call's removal would actually stick. Returns each removed card together
     * with its original index in [deck.cards], so the caller can offer an Undo that restores
     * them to those exact positions via [restoreCardsToDeck] instead of appending them at the
     * end. */
    fun deleteCardsFromDeck(deck: DeckWithCards, cardIds: Set<String>): List<Pair<CardDataForSave, Int>> {
        if (cardIds.isEmpty()) return emptyList()
        val removed = deck.cards.withIndex().filter { (_, c) -> c.id in cardIds }.map { (index, c) -> c.toCardDataForSave() to index }
        val cardsToSave = deck.cards.filter { it.id !in cardIds }.map { it.toCardDataForSave() }
        checkForDuplicatesInEditor(
            deck.deck.id, deck.deck.name, cardsToSave, deck.deck.normalizationType, deck.deck.deckSortMode,
            deck.deck.parentDeckId, deck.deck.frontLanguage, deck.deck.backLanguage, deck.deck.description,
            deck.deck.dailyNewCardLimit, deck.deck.dailyReviewLimit, deck.deck.frontNoteTemplates, deck.deck.backNoteTemplates,
            textCorrections = deck.deck.textCorrections
        )
        return removed
    }

    /** Undoes [deleteCardsFromDeck] — re-inserts each removed card at its original index
     * (ascending order, so each insertion doesn't shift a later one out of place first),
     * restoring the deck's card order as closely as possible to how it was before the delete. */
    fun restoreCardsToDeck(deck: DeckWithCards, removed: List<Pair<CardDataForSave, Int>>) {
        if (removed.isEmpty()) return
        val removedIds = removed.map { it.first.id }.toSet()
        val cardsToSave = deck.cards.filter { it.id !in removedIds }.map { it.toCardDataForSave() }.toMutableList()
        removed.sortedBy { it.second }.forEach { (cardData, index) ->
            cardsToSave.add(index.coerceIn(0, cardsToSave.size), cardData)
        }
        checkForDuplicatesInEditor(
            deck.deck.id, deck.deck.name, cardsToSave, deck.deck.normalizationType, deck.deck.deckSortMode,
            deck.deck.parentDeckId, deck.deck.frontLanguage, deck.deck.backLanguage, deck.deck.description,
            deck.deck.dailyNewCardLimit, deck.deck.dailyReviewLimit, deck.deck.frontNoteTemplates, deck.deck.backNoteTemplates,
            textCorrections = deck.deck.textCorrections
        )
    }

    fun setDeckSortMode(deck: DeckWithCards, mode: DeckSortMode) {
        val cardsToSave = deck.cards.map { it.toCardDataForSave() }
        checkForDuplicatesInEditor(
            deck.deck.id, deck.deck.name, cardsToSave, deck.deck.normalizationType, mode,
            deck.deck.parentDeckId, deck.deck.frontLanguage, deck.deck.backLanguage, deck.deck.description,
            deck.deck.dailyNewCardLimit, deck.deck.dailyReviewLimit, deck.deck.frontNoteTemplates, deck.deck.backNoteTemplates,
            textCorrections = deck.deck.textCorrections
        )
    }

    /** Changing the normalization type itself still needs its own save: saveDeckWithCards only
     * re-normalizes with whatever type is passed in, so picking a new one here has to go through
     * that same pipeline for the change to actually apply to every existing card. */
    fun updateDeckOptions(
        deck: DeckWithCards,
        newName: String,
        normalizationType: NormalizationType,
        sortMode: DeckSortMode,
        sortPinnedCardsFirst: Boolean,
        defaultPromptSide: CardSide,
        frontLanguage: String,
        backLanguage: String,
        textCorrections: TextCorrectionSettings = deck.deck.textCorrections
    ) {
        val cardsToSave = deck.cards.map { it.toCardDataForSave() }
        checkForDuplicatesInEditor(
            deck.deck.id, newName, cardsToSave, normalizationType, sortMode,
            deck.deck.parentDeckId, frontLanguage, backLanguage, deck.deck.description,
            deck.deck.dailyNewCardLimit, deck.deck.dailyReviewLimit, deck.deck.frontNoteTemplates, deck.deck.backNoteTemplates,
            defaultPromptSide, sortPinnedCardsFirst, textCorrections = textCorrections
        )
    }

    /** Settings → Deck Options' "All future decks"/"All current and future decks" choice. */
    fun setDefaultDeckOptions(options: DefaultDeckOptions?) {
        viewModelScope.launch { preferenceManager.setDefaultDeckOptions(options) }
    }

    /** Settings → Tags' "Tag Text Normalization" rule set. */
    fun setTagNormalization(settings: TagNormalizationSettings) {
        viewModelScope.launch { preferenceManager.setTagNormalization(settings) }
    }

    /** Applies the current [tagNormalization] rules to a tag name exactly as
     * [applyDeckOptionsToDecks] applies card normalization — corrections (whitespace/punctuation
     * cleanup) first, then the case rule. Used by [saveTagDefinition]/[renameTag] so every tag
     * create/rename path in the app normalizes the same way, without each call site repeating it. */
    private fun normalizeTagName(name: String): String {
        val settings = tagNormalization.value
        return normalizeText(settings.normalizationType, applyTextCorrections(settings.textCorrections, name))
    }

    /** Result of [applyDeckOptionsToDecks] — [deckCount]/[cardCount] drive the confirmation/
     * snackbar copy, while [snapshotDecks]/[snapshotCards] (the pre-apply rows, held only in
     * memory) are handed back to [undoDeckOptionsApply] if the user taps Undo. */
    data class DeckOptionsApplyResult(
        val deckCount: Int,
        val cardCount: Int,
        val snapshotDecks: List<Deck>,
        val snapshotCards: List<Card>
    )

    /** Settings → Deck Options' bulk-apply: pushes [options] onto every deck named by [deckIds]
     * (or every current deck, if null) in one go. Unlike [updateDeckOptions]/[saveDeckWithCards],
     * this never goes through the single-deck duplicate-check pipeline — it operates directly on
     * each target deck's already-saved rows, so a Settings-wide sweep across many decks can't
     * trigger a per-deck duplicate-resolution dialog. Mirrors that same pipeline's normalization
     * step though: when [options]' normalization/corrections actually differ from a deck's
     * current ones, that deck's existing cards are re-normalized immediately (not deferred to the
     * next edit), same as [net.ericclark.studiare.screens.Screens.DeckEditorScreen]'s own
     * applyNormalization does when you change it there. */
    fun applyDeckOptionsToDecks(
        deckIds: Set<String>?,
        options: DefaultDeckOptions,
        fields: Set<DeckOptionField> = DeckOptionField.ALL,
        onProgress: (Boolean) -> Unit,
        onComplete: (DeckOptionsApplyResult) -> Unit
    ) {
        onProgress(true)
        viewModelScope.launch(Dispatchers.IO) {
            val targets = if (deckIds == null) localDecks else localDecks.filter { it.id in deckIds }
            val now = System.currentTimeMillis()

            // Only Normalization actually touches card text — and only for a deck whose merged
            // (fields-filtered) normalization/corrections end up different from what it already has.
            val normalizationChangedDecks = if (DeckOptionField.NORMALIZATION !in fields) emptyList() else targets.filter {
                it.normalizationType != options.normalizationType || it.textCorrections != options.textCorrections
            }
            val targetCardIds = normalizationChangedDecks.flatMap { it.cardIds }.toSet()
            val snapshotCards = localCards.filter { it.id in targetCardIds }

            fun normalizeOne(text: String) = normalizeText(options.normalizationType, applyTextCorrections(options.textCorrections, text))
            fun normalizeNotes(notes: List<NoteField>) = notes.map {
                if (it.type == MediaType.PLAIN_TEXT) it.copy(content = normalizeOne(it.content)) else it
            }

            val updatedDecks = targets.map { deck ->
                deck.copy(
                    deckSortMode = if (DeckOptionField.CARD_ORDER in fields) options.deckSortMode else deck.deckSortMode,
                    defaultPromptSide = if (DeckOptionField.PROMPT_SIDE in fields) options.defaultPromptSide else deck.defaultPromptSide,
                    frontLanguage = if (DeckOptionField.LANGUAGE in fields) options.frontLanguage else deck.frontLanguage,
                    backLanguage = if (DeckOptionField.LANGUAGE in fields) options.backLanguage else deck.backLanguage,
                    normalizationType = if (DeckOptionField.NORMALIZATION in fields) options.normalizationType else deck.normalizationType,
                    textCorrections = if (DeckOptionField.NORMALIZATION in fields) options.textCorrections else deck.textCorrections,
                    updatedAt = now,
                    isPendingSync = true
                )
            }
            val updatedCards = snapshotCards.map { card ->
                card.copy(
                    front = normalizeOne(card.front),
                    back = normalizeOne(card.back),
                    frontNotes = normalizeNotes(card.frontNotes),
                    backNotes = normalizeNotes(card.backNotes),
                    updatedAt = now,
                    isPendingSync = true
                )
            }

            database.withTransaction {
                deckDao.insertOrUpdateAll(updatedDecks)
                if (updatedCards.isNotEmpty()) cardDao.insertOrUpdateAll(updatedCards)
            }

            withContext(Dispatchers.Main) {
                onProgress(false)
                onComplete(DeckOptionsApplyResult(updatedDecks.size, updatedCards.size, targets, snapshotCards))
            }
        }
    }

    /** Undoes [applyDeckOptionsToDecks], restoring exactly the rows it snapshotted beforehand. */
    fun undoDeckOptionsApply(snapshotDecks: List<Deck>, snapshotCards: List<Card>) {
        viewModelScope.launch(Dispatchers.IO) {
            database.withTransaction {
                deckDao.insertOrUpdateAll(snapshotDecks)
                if (snapshotCards.isNotEmpty()) cardDao.insertOrUpdateAll(snapshotCards)
            }
        }
    }

    /**
     * Saves the deck's own default template fields, linking the deck to the already-persisted
     * shared [TemplateSet] named by [templateSetId] (resolved and saved by
     * `AdvancedDeckEditorDialog` itself before calling this — see its `commitTemplateEdit`).
     * [applyToAll] (true only for the Template Editor's "Apply to All" button, false for "Apply
     * to New") reuses the existing merge (add any of the new template's fields a card doesn't
     * already have, by name, leaving content alone) against every card in the deck right now —
     * "Apply to New" touches no existing card at all, only `seedNewCardsFromTemplate` going
     * forward (see blankCardState()/blankEditorState() in the Bulk/Simple Editor screens).
     */
    fun saveNoteTemplates(
        deck: DeckWithCards, templateSetId: String, newFront: List<NoteField>, newBack: List<NoteField>,
        applyToAll: Boolean
    ) {
        val cardsToSave = deck.cards.map { card ->
            var data = card.toCardDataForSave()
            if (applyToAll) {
                val currentFrontNames = data.frontNotes.map { it.name }
                val currentBackNames = data.backNotes.map { it.name }
                val missingFront = newFront.filter { it.name !in currentFrontNames }.map { it.copy(content = "") }
                val missingBack = newBack.filter { it.name !in currentBackNames }.map { it.copy(content = "") }
                if (missingFront.isNotEmpty() || missingBack.isNotEmpty()) {
                    data = data.copy(frontNotes = data.frontNotes + missingFront, backNotes = data.backNotes + missingBack)
                }
            }
            data
        }
        checkForDuplicatesInEditor(
            deck.deck.id, deck.deck.name, cardsToSave, deck.deck.normalizationType, deck.deck.deckSortMode,
            deck.deck.parentDeckId, deck.deck.frontLanguage, deck.deck.backLanguage, deck.deck.description,
            deck.deck.dailyNewCardLimit, deck.deck.dailyReviewLimit, newFront, newBack,
            seedNewCardsFromTemplate = true, activeTemplateSetId = templateSetId, textCorrections = deck.deck.textCorrections
        )
    }

    fun checkForDuplicatesInEditor(
        deckId: String?,
        deckName: String,
        cards: List<CardDataForSave>,
        normalizationType: NormalizationType,
        sortType: DeckSortMode,
        parentDeckId: String?,
        frontLanguage: String,
        backLanguage: String,
        description: String,
        dailyNewCardLimit: Int,
        dailyReviewLimit: Int,
        frontNoteTemplates: List<NoteField>,
        backNoteTemplates: List<NoteField>,
        defaultPromptSide: CardSide? = null,
        sortPinnedCardsFirst: Boolean? = null,
        seedNewCardsFromTemplate: Boolean? = null,
        activeTemplateSetId: String? = null,
        // See DuplicateCheckResult.clearActiveTemplateSetId — pass true when `activeTemplateSetId`
        // above is this save's definitive value (even null), not "unspecified, keep existing."
        clearActiveTemplateSetId: Boolean = false,
        textCorrections: TextCorrectionSettings = TextCorrectionSettings()
    ) {
        val duplicates = cards.groupBy { it.front.normalizeForDuplicateCheck() to it.back.normalizeForDuplicateCheck() }
            .filter { it.value.size > 1 }
            .map { (pair, group) ->
                DuplicateInfo("Front: '${group.first().front}'", group.size)
            }

        if (duplicates.isNotEmpty()) {
            _editorDuplicateResult.value = DuplicateCheckResult(
                duplicates, deckId, deckName, cards, normalizationType, sortType, parentDeckId,
                frontLanguage, backLanguage, description, dailyNewCardLimit, dailyReviewLimit,
                frontNoteTemplates, backNoteTemplates, defaultPromptSide, sortPinnedCardsFirst,
                seedNewCardsFromTemplate, activeTemplateSetId, clearActiveTemplateSetId, textCorrections
            )
        } else {
            saveDeckWithCards(
                deckId, deckName, cards, normalizationType, sortType, parentDeckId, null,
                frontLanguage, backLanguage, description, dailyNewCardLimit, dailyReviewLimit,
                frontNoteTemplates, backNoteTemplates, defaultPromptSide, sortPinnedCardsFirst,
                seedNewCardsFromTemplate, activeTemplateSetId, clearActiveTemplateSetId,
                textCorrections = textCorrections
            )
        }
    }

    fun clearDeckReviewData(deckId: String, onCleared: (List<Card>) -> Unit = {}) {
        val deck = localDecks.find { it.id == deckId } ?: return
        clearReviewDataForCards(deck.cardIds.toSet(), onCleared)
    }

    /** Same reset [clearDeckReviewData] applies deck-wide, but scoped to just the given cards —
     * backs the per-card/multi-select "Clear Data" action in both deck editors' card overflow
     * menus, which should only ever touch the card(s) it was invoked on. */
    fun clearCardReviewData(cardIds: Set<String>, onCleared: (List<Card>) -> Unit = {}) = clearReviewDataForCards(cardIds, onCleared)

    /** Undoes [clearDeckReviewData]/[clearCardReviewData] — re-inserts the exact pre-clear card rows. */
    fun restoreClearedReviewData(snapshot: List<Card>) {
        viewModelScope.launch(Dispatchers.IO) {
            if (snapshot.isNotEmpty()) cardDao.insertOrUpdateAll(snapshot.map { it.copy(isPendingSync = true) })
        }
    }

    private fun clearReviewDataForCards(cardIds: Set<String>, onCleared: (List<Card>) -> Unit = {}) {
        val cardsToReset = localCards.filter { it.id in cardIds }
        if (cardsToReset.isEmpty()) return
        val preClearSnapshot = cardsToReset

        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) { isProcessing = true }
            try {
                val updatedCards = cardsToReset.map { card ->
                    card.copy(
                        reviewedCount = 0,
                        gradedAttempts = emptyList(),
                        incorrectAttempts = emptyList(),
                        reviewLogs = emptyList(),
                        absoluteDueDate = null, // <--- ADD THIS MISSING RESET
                        reviewedAt = null,
                        isKnown = false,
                        updatedAt = System.currentTimeMillis(),
                        fsrsStability = null,
                        fsrsDifficulty = null,
                        fsrsElapsedDays = null,
                        fsrsScheduledDays = null,
                        fsrsState = FsrsState.NEW,
                        fsrsLastReview = null,
                        fsrsLapses = 0,
                        isPendingSync = true
                    )
                }
                cardDao.insertOrUpdateAll(updatedCards)

                withContext(Dispatchers.Main) {
                    toastMessage = "Review data cleared for ${cardsToReset.size} cards."
                    onCleared(preClearSnapshot)
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to clear review data", e)
                withContext(Dispatchers.Main) {
                    toastMessage = "Failed to clear review data."
                }
            } finally {
                withContext(Dispatchers.Main) { isProcessing = false }
            }
        }
    }

    fun dismissEditorDuplicateWarning() { _editorDuplicateResult.value = null }
    fun saveEditorWithDuplicatesRemoved() { _editorDuplicateResult.value?.let { result ->
        saveDeckWithCards(result.deckId, result.deckName, result.cardsToSave.distinctBy
        { it.front.normalizeForDuplicateCheck() to it.back.normalizeForDuplicateCheck() },
            result.normalizationType, result.sortType, result.parentDeckId, null, result.frontLanguage, result.backLanguage,
            result.description, result.dailyNewCardLimit, result.dailyReviewLimit, result.frontNoteTemplates, result.backNoteTemplates,
            result.defaultPromptSide, result.sortPinnedCardsFirst, result.seedNewCardsFromTemplate, result.activeTemplateSetId,
            result.clearActiveTemplateSetId, result.textCorrections) }; dismissEditorDuplicateWarning() }
    fun saveEditorIgnoringDuplicates() { _editorDuplicateResult.value?.let { result ->
        saveDeckWithCards(result.deckId, result.deckName, result.cardsToSave,
            result.normalizationType, result.sortType, result.parentDeckId,
            null, result.frontLanguage, result.backLanguage,
            result.description, result.dailyNewCardLimit, result.dailyReviewLimit, result.frontNoteTemplates, result.backNoteTemplates,
            result.defaultPromptSide, result.sortPinnedCardsFirst, result.seedNewCardsFromTemplate, result.activeTemplateSetId,
            result.clearActiveTemplateSetId, result.textCorrections) }; dismissEditorDuplicateWarning() }

    private fun saveDeckWithCards(
        deckId: String?,
        deckName: String,
        cardsToSave: List<CardDataForSave>,
        normalizationType: NormalizationType,
        sortType: DeckSortMode,
        parentDeckId: String? = null,
        isPinned: Boolean? = null,
        frontLanguage: String,
        backLanguage: String,
        description: String,
        dailyNewCardLimit: Int,
        dailyReviewLimit: Int,
        frontNoteTemplates: List<NoteField> = emptyList(),
        backNoteTemplates: List<NoteField> = emptyList(),
        defaultPromptSide: CardSide? = null,
        sortPinnedCardsFirst: Boolean? = null,
        seedNewCardsFromTemplate: Boolean? = null,
        activeTemplateSetId: String? = null,
        clearActiveTemplateSetId: Boolean = false,
        textCorrections: TextCorrectionSettings = TextCorrectionSettings()
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = deckId ?: UUID.randomUUID().toString()
            val existingDeck = localDecks.find { it.id == id }

            // This is the single choke point every card save goes through — Simple Editor's
            // per-card commits (saveSingleCard), Bulk Editor's whole-deck save, duplicate-removal
            // re-saves — so applying normalization here (instead of only when Deck Options itself
            // is explicitly saved, see updateDeckOptions) is what makes it also cover newly added
            // or edited cards, not just a deck's already-existing ones. normalizeText is
            // idempotent for every NormalizationType, so re-applying it to untouched cards on
            // every save is harmless. Corrections run first (they're idempotent too), then casing.
            fun normalizeOne(text: String) = normalizeText(normalizationType, applyTextCorrections(textCorrections, text))
            fun normalizeNotes(notes: List<NoteField>) = notes.map {
                if (it.type == MediaType.PLAIN_TEXT) it.copy(content = normalizeOne(it.content)) else it
            }
            val normalizedCardsToSave = cardsToSave.map {
                it.copy(
                    front = normalizeOne(it.front),
                    back = normalizeOne(it.back),
                    frontNotes = normalizeNotes(it.frontNotes),
                    backNotes = normalizeNotes(it.backNotes)
                )
            }
            val cardIds = normalizedCardsToSave.map { it.id }

            val deck = Deck(
                id = id,
                name = deckName,
                parentDeckId = parentDeckId ?: existingDeck?.parentDeckId,
                createdAt = existingDeck?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                averageQuizScore = existingDeck?.averageQuizScore,
                normalizationType = normalizationType,
                deckSortMode = sortType,
                defaultPromptSide = defaultPromptSide ?: existingDeck?.defaultPromptSide ?: CardSide.AUTO_BY_DECK,
                isPinned = isPinned ?: existingDeck?.isPinned ?: false,
                sortPinnedCardsFirst = sortPinnedCardsFirst ?: existingDeck?.sortPinnedCardsFirst ?: true,
                cardIds = cardIds,
                frontLanguage = frontLanguage,
                backLanguage = backLanguage,
                frontNoteTemplates = frontNoteTemplates,
                backNoteTemplates = backNoteTemplates,
                description = description,
                dailyNewCardLimit = dailyNewCardLimit,
                dailyReviewLimit = dailyReviewLimit,
                seedNewCardsFromTemplate = seedNewCardsFromTemplate ?: existingDeck?.seedNewCardsFromTemplate ?: false,
                activeTemplateSetId = if (clearActiveTemplateSetId) activeTemplateSetId else (activeTemplateSetId ?: existingDeck?.activeTemplateSetId),
                textCorrections = textCorrections,
                isPendingSync = true
            )

            val mappedCards = normalizedCardsToSave.map { cd ->
                val ex = localCards.find { it.id == cd.id }
                Card(
                    id = cd.id,
                    front = cd.front,
                    back = cd.back,
                    frontNotes = cd.frontNotes,
                    backNotes = cd.backNotes,
                    difficulty = cd.difficulty,
                    isKnown = cd.isKnown,
                    reviewedAt = ex?.reviewedAt,
                    reviewedCount = ex?.reviewedCount ?: cd.reviewedCount,
                    gradedAttempts = ex?.gradedAttempts ?: cd.gradedAttempts,
                    incorrectAttempts = ex?.incorrectAttempts ?: cd.incorrectAttempts,
                    reviewLogs = ex?.reviewLogs ?: cd.reviewLogs,
                    absoluteDueDate = ex?.absoluteDueDate ?: cd.absoluteDueDate,
                    tags = cd.tags,
                    ownerDeckId = if (parentDeckId == null) id else ex?.ownerDeckId,
                    createdAt = ex?.createdAt ?: cd.createdAt ?: System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    isSuspended = cd.isSuspended,
                    flag = cd.flag,
                    isPinned = cd.isPinned,
                    lastReviewDurationMs = ex?.lastReviewDurationMs ?: cd.lastReviewDurationMs,
                    fsrsStability = ex?.fsrsStability ?: cd.fsrsStability,
                    // A new or never-reviewed card has no FSRS-computed difficulty yet — seed one
                    // from its 1-5 difficulty tag instead of leaving it null (FsrsAlgorithm.seedDifficulty).
                    fsrsDifficulty = ex?.fsrsDifficulty ?: cd.fsrsDifficulty ?: FsrsAlgorithm.seedDifficulty(cd.difficulty),
                    fsrsElapsedDays = ex?.fsrsElapsedDays ?: cd.fsrsElapsedDays,
                    fsrsScheduledDays = ex?.fsrsScheduledDays ?: cd.fsrsScheduledDays,
                    fsrsState = ex?.fsrsState ?: cd.fsrsState,
                    fsrsLastReview = ex?.fsrsLastReview ?: cd.fsrsLastReview,
                    fsrsLapses = ex?.fsrsLapses ?: cd.fsrsLapses,
                    enforcedTemplateSetId = ex?.enforcedTemplateSetId,
                    isDeckTemplateEnforced = ex?.isDeckTemplateEnforced ?: false,
                    isPendingSync = true
                )
            }

            // Save to Room
            deckDao.insertOrUpdate(deck)
            cardDao.insertOrUpdateAll(mappedCards)

            // --- NEW: Handle Addition/Deletion Sync Logic ---
            val removedCardIds = (existingDeck?.cardIds ?: emptyList()).filter { it !in cardIds }
            val addedCardIds = cardIds.filter { it !in (existingDeck?.cardIds ?: emptyList()) }

            if (deck.parentDeckId != null) {
                // We are editing a CHILD SET. Sync changes UP to the parent based on settings.
                localDecks.find { it.id == deck.parentDeckId }?.let { parent ->
                    var newParentCardIds = parent.cardIds

                    if (deck.linkageSettings.syncCardAdditions && addedCardIds.isNotEmpty()) {
                        newParentCardIds = (newParentCardIds + addedCardIds).distinct()
                    }

                    if (deck.linkageSettings.syncCardDeletions && removedCardIds.isNotEmpty()) {
                        newParentCardIds = newParentCardIds - removedCardIds.toSet()
                    }

                    if (newParentCardIds != parent.cardIds) {
                        deckDao.insertOrUpdate(parent.copy(
                            updatedAt = System.currentTimeMillis(),
                            cardIds = newParentCardIds,
                            isPendingSync = true
                        ))
                    }
                }
            } else {
                // We are editing a ROOT DECK. Sync deletions DOWN to child sets to prevent orphaned references.
                if (removedCardIds.isNotEmpty()) {
                    val childSets = localDecks.filter { it.parentDeckId == id }
                    childSets.forEach { child ->
                        if (child.cardIds.any { it in removedCardIds }) {
                            deckDao.insertOrUpdate(child.copy(
                                updatedAt = System.currentTimeMillis(),
                                cardIds = child.cardIds - removedCardIds.toSet(),
                                isPendingSync = true
                            ))
                        }
                    }
                }
            }

            // Soft Remove deleted cards
            if (removedCardIds.isNotEmpty()) {
                val cardsToDelete = removedCardIds.filter { rid ->
                    localDecks.none { d -> d.id != id && d.cardIds.contains(rid) }
                }
                if (cardsToDelete.isNotEmpty()) {
                    if (isUserAnonymous.value) {
                        cardDao.hardDeleteCards(cardsToDelete)
                    } else {
                        cardDao.softDeleteCards(cardsToDelete, System.currentTimeMillis())
                    }
                }
                handleCardDeletionsInSessions(removedCardIds)
            }
        }
    }

    fun createSet(parentDeckId: String, setName: String, cardIds: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            deckDao.insertOrUpdate(Deck(UUID.randomUUID().toString(), setName, parentDeckId, cardIds = cardIds, isPendingSync = true))
        }
    }

    fun updateSet(setId: String, setName: String, cardIds: List<String>) {
        localDecks.find { it.id == setId }?.let {
            viewModelScope.launch(Dispatchers.IO) {
                deckDao.insertOrUpdate(it.copy(name = setName, cardIds = cardIds, updatedAt = System.currentTimeMillis(), isPendingSync = true))
            }
        }
    }

    fun createAutomaticSets(parentDeck: DeckWithCards, config: AutoSetConfig, startCardId: String? = null) {
        viewModelScope.launch(Dispatchers.Default) {
            var pool = cardUtils.getFilteredAndSortedCards(parentDeck, config)
            if (startCardId != null) pool = pool.dropWhile { it.id != startCardId }
            val chunks = when (config.mode) {
                AutoSetCreationMode.ONE -> listOf(pool.take(config.maxCardsPerSet));
                AutoSetCreationMode.MULTIPLE -> pool.take(config.numSets * config.maxCardsPerSet).chunked(config.maxCardsPerSet);
                AutoSetCreationMode.SPLIT_ALL -> pool.chunked(config.maxCardsPerSet);
            }
            val existing = localDecks.filter { it.parentDeckId == parentDeck.deck.id }
            val nextNum = (existing.mapNotNull { it.name.removePrefix("Set ").toIntOrNull() }.maxOrNull() ?: 0) + 1

            withContext(Dispatchers.IO) {
                chunks.forEachIndexed { i, chunk ->
                    if (chunk.isNotEmpty()) {
                        deckDao.insertOrUpdate(Deck(UUID.randomUUID().toString(), "Set ${nextNum + i}", parentDeck.deck.id, cardIds = chunk.map { it.id }, isPendingSync = true))
                    }
                }
            }
        }
    }

    /** Deletes [deckId] and every sub-deck/set under it, plus any card that becomes orphaned as a
     * result, and reports [onDeleted] with the exact pre-delete rows, so the caller can offer an
     * Undo snackbar that restores them via [restoreDeletedDeck]. */
    fun deleteDeck(deckId: String, onDeleted: (List<Deck>, List<Card>) -> Unit = { _, _ -> }) {
        val deck = localDecks.find { it.id == deckId } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val timestamp = System.currentTimeMillis()

            // 1. Bulk delete the parent deck and all its sets/sub-decks
            val subDecks = localDecks.filter { it.parentDeckId == deckId }.map { it.id }
            val decksToDelete = listOf(deckId) + subDecks

            // 2. Identify orphaned cards
            val cardsToDelete = deck.cardIds.filter { cid ->
                localDecks.none { d -> d.id !in decksToDelete && d.cardIds.contains(cid) }
            }

            val deckSnapshot = localDecks.filter { it.id in decksToDelete }
            val cardSnapshot = localCards.filter { it.id in cardsToDelete }

            // 3. Bulk delete based on Auth State
            if (isUserAnonymous.value) {
                deckDao.hardDeleteDecks(decksToDelete)
                if (cardsToDelete.isNotEmpty()) {
                    cardDao.hardDeleteCards(cardsToDelete)
                    handleCardDeletionsInSessions(cardsToDelete)
                }
            } else {
                deckDao.softDeleteDecks(decksToDelete, timestamp)
                if (cardsToDelete.isNotEmpty()) {
                    cardDao.softDeleteCards(cardsToDelete, timestamp)
                    handleCardDeletionsInSessions(cardsToDelete)
                }
            }
            withContext(Dispatchers.Main) { onDeleted(deckSnapshot, cardSnapshot) }
        }
    }

    /** [deleteDeck] for several decks/sets at once, as a single snapshot+delete pass so the
     * caller can offer one combined Undo covering all of them, rather than one per deck. */
    fun deleteDecks(deckIds: List<String>, onDeleted: (List<Deck>, List<Card>) -> Unit = { _, _ -> }) {
        val targets = localDecks.filter { it.id in deckIds }
        if (targets.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val timestamp = System.currentTimeMillis()
            val decksToDelete = (deckIds + localDecks.filter { it.parentDeckId in deckIds }.map { it.id }).distinct()
            val cardsToDelete = targets.flatMap { it.cardIds }.distinct().filter { cid ->
                localDecks.none { d -> d.id !in decksToDelete && d.cardIds.contains(cid) }
            }

            val deckSnapshot = localDecks.filter { it.id in decksToDelete }
            val cardSnapshot = localCards.filter { it.id in cardsToDelete }

            if (isUserAnonymous.value) {
                deckDao.hardDeleteDecks(decksToDelete)
                if (cardsToDelete.isNotEmpty()) {
                    cardDao.hardDeleteCards(cardsToDelete)
                    handleCardDeletionsInSessions(cardsToDelete)
                }
            } else {
                deckDao.softDeleteDecks(decksToDelete, timestamp)
                if (cardsToDelete.isNotEmpty()) {
                    cardDao.softDeleteCards(cardsToDelete, timestamp)
                    handleCardDeletionsInSessions(cardsToDelete)
                }
            }
            withContext(Dispatchers.Main) { onDeleted(deckSnapshot, cardSnapshot) }
        }
    }

    /** Undoes [deleteDeck]/[deleteDecks] — re-inserts the exact rows it snapshotted beforehand. */
    fun restoreDeletedDeck(snapshotDecks: List<Deck>, snapshotCards: List<Card>) {
        viewModelScope.launch(Dispatchers.IO) {
            database.withTransaction {
                deckDao.insertOrUpdateAll(snapshotDecks)
                if (snapshotCards.isNotEmpty()) cardDao.insertOrUpdateAll(snapshotCards)
            }
        }
    }

    /**
     * A true, independent duplicate of each deck/set in [deckIds] — including every nested child
     * set, to arbitrary depth — as new rows with new ids, landing as a sibling of whatever it was
     * cloned from (same `parentDeckId`). Review/scheduling progress resets to fresh on every
     * cloned card; everything else (content, tags, flags, pin/known state) carries over unchanged.
     * Distinct from [cloneDeckAsSet] ("Clone Parent" in Set Manager's creation menu), which makes
     * a *linked* set sharing the original's own card rows rather than a real copy.
     */
    fun cloneDecksForSelection(deckIds: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val allDecks = localDecks
            // The authoritative source for "this deck's cards" is its own cardIds list, not
            // ownerDeckId — a linked set's cardIds point at cards actually owned by its parent
            // (DeckLinkageResolver.resolveEffectiveDecks does the same lookup), so grouping by
            // ownerDeckId silently cloned zero cards for any linked set and could under/over-count
            // for a deck whose cardIds had drifted from ownerDeckId.
            val cardsById = localCards.associateBy { it.id }
            val newDecks = mutableListOf<Deck>()
            val newCards = mutableListOf<Card>()
            val now = System.currentTimeMillis()

            fun cloneSubtree(originalId: String, newParentId: String?) {
                val original = allDecks.find { it.id == originalId } ?: return
                val newId = UUID.randomUUID().toString()
                val originalCards = original.cardIds.mapNotNull { cardsById[it] }
                val idMap = originalCards.associate { it.id to UUID.randomUUID().toString() }
                newCards.addAll(originalCards.map { card ->
                    card.copy(
                        id = idMap.getValue(card.id), ownerDeckId = newId,
                        createdAt = now, updatedAt = now,
                        reviewedAt = null, reviewedCount = 0,
                        gradedAttempts = emptyList(), incorrectAttempts = emptyList(),
                        reviewLogs = emptyList(), absoluteDueDate = null,
                        fsrsStability = null, fsrsDifficulty = null, fsrsElapsedDays = null,
                        fsrsScheduledDays = null, fsrsState = FsrsState.NEW, fsrsLastReview = null,
                        fsrsLapses = 0, lastReviewDurationMs = 0L,
                        isPendingSync = true, isDeleted = false
                    )
                })
                newDecks.add(original.copy(
                    id = newId, parentDeckId = newParentId,
                    name = getApplication<Application>().getString(R.string.clone_name_format, original.name),
                    cardIds = original.cardIds.mapNotNull { idMap[it] },
                    createdAt = now, updatedAt = now,
                    isPendingSync = true, isDeleted = false
                ))
                // Children of the ORIGINAL, reparented under the NEW clone — preserves the
                // original's own hierarchy inside the cloned subtree.
                allDecks.filter { it.parentDeckId == originalId }.forEach { child -> cloneSubtree(child.id, newId) }
            }

            deckIds.forEach { id -> cloneSubtree(id, allDecks.find { it.id == id }?.parentDeckId) }

            database.withTransaction {
                deckDao.insertOrUpdateAll(newDecks)
                cardDao.insertOrUpdateAll(newCards)
            }
        }
    }

    /**
     * Combines [selectedIds] (2+ decks/sets sharing the same parent — same level, per
     * [onError]'s check) into one: the first-selected item survives (keeps its own name/settings)
     * and absorbs every other selected item's cards plus any of their own child sets (reparented
     * onto the survivor); the other selected items are soft-deleted. [lastMergeUndo] captures
     * everything needed to put it all back — see [revertLastMerge].
     */
    fun mergeDecks(selectedIds: List<String>, onMerged: (survivorId: String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val allDecks = localDecks
            val selected = selectedIds.mapNotNull { id -> allDecks.find { it.id == id } }
            if (selected.size < 2) return@launch
            if (selected.map { it.parentDeckId }.distinct().size > 1) {
                withContext(Dispatchers.Main) { onError(getApplication<Application>().getString(R.string.merge_same_level_required)) }
                return@launch
            }
            val survivor = selected.find { it.id == selectedIds.first() } ?: selected.first()
            val losers = selected.filter { it.id != survivor.id }
            if (losers.isEmpty()) return@launch

            val allCards = localCards
            val movedCardOriginalOwner = mutableMapOf<String, String>()
            losers.forEach { loser -> loser.cardIds.forEach { cardId -> movedCardOriginalOwner[cardId] = loser.id } }
            val childSets = allDecks.filter { it.parentDeckId in losers.map { loser -> loser.id } }
            val reparentedChildOriginalParent = childSets.associate { it.id to it.parentDeckId }

            val snapshot = MergeUndoSnapshot(
                survivorId = survivor.id,
                originalSurvivorCardIds = survivor.cardIds,
                mergedDecks = losers,
                movedCardOriginalOwner = movedCardOriginalOwner,
                reparentedChildOriginalParent = reparentedChildOriginalParent
            )

            val now = System.currentTimeMillis()
            database.withTransaction {
                movedCardOriginalOwner.keys.forEach { cardId ->
                    allCards.find { it.id == cardId }?.let { cardDao.insertOrUpdate(it.copy(ownerDeckId = survivor.id, isPendingSync = true)) }
                }
                childSets.forEach { child -> deckDao.insertOrUpdate(child.copy(parentDeckId = survivor.id, isPendingSync = true)) }
                deckDao.insertOrUpdate(survivor.copy(cardIds = survivor.cardIds + movedCardOriginalOwner.keys, updatedAt = now, isPendingSync = true))
                losers.forEach { loser -> deckDao.softDelete(loser.id, now) }
            }

            withContext(Dispatchers.Main) {
                lastMergeUndo = snapshot
                onMerged(survivor.id)
            }
        }
    }

    /** Undoes the most recent [mergeDecks] call — restores the merged-away decks/sets (undeleted,
     * exactly as they were), moves their cards' ownership back, reparents their child sets back,
     * and restores the survivor's original card list. Cleared after use. */
    fun revertLastMerge() {
        val snapshot = lastMergeUndo ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val allCards = localCards
            val allDecks = localDecks
            database.withTransaction {
                snapshot.movedCardOriginalOwner.forEach { (cardId, originalOwnerId) ->
                    allCards.find { it.id == cardId }?.let { cardDao.insertOrUpdate(it.copy(ownerDeckId = originalOwnerId, isPendingSync = true)) }
                }
                snapshot.reparentedChildOriginalParent.forEach { (childId, originalParentId) ->
                    allDecks.find { it.id == childId }?.let { deckDao.insertOrUpdate(it.copy(parentDeckId = originalParentId, isPendingSync = true)) }
                }
                deckDao.getDeckById(snapshot.survivorId)?.let {
                    deckDao.insertOrUpdate(it.copy(cardIds = snapshot.originalSurvivorCardIds, isPendingSync = true))
                }
                snapshot.mergedDecks.forEach { loser -> deckDao.insertOrUpdate(loser.copy(isDeleted = false, isPendingSync = true)) }
            }
            withContext(Dispatchers.Main) { lastMergeUndo = null }
        }
    }

    fun toggleDeckPinned(deck: Deck) {
        viewModelScope.launch(Dispatchers.IO) {
            deckDao.insertOrUpdate(deck.copy(isPinned = !deck.isPinned, updatedAt = System.currentTimeMillis(), isPendingSync = true))
        }
    }

    /** Sets pinned to an explicit value rather than toggling — used wherever the same [deck]
     * reference might be applied twice in a row (e.g. an unpin-with-undo snackbar), where two
     * toggles of a stale reference would cancel out instead of restoring the original state. */
    fun setDeckPinned(deck: Deck, pinned: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            deckDao.insertOrUpdate(deck.copy(isPinned = pinned, updatedAt = System.currentTimeMillis(), isPendingSync = true))
        }
    }

    /** Stamps every exported deck's lastExportedAt (shown in Deck Statistics), called once a
     * CSV/JSON/Anki export actually finishes writing. Doesn't touch updatedAt — exporting doesn't
     * change a deck's own content, so "Last Updated" shouldn't move just because it was exported. */
    fun markDecksExported(decks: List<DeckWithCards>) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            decks.forEach { deckWithCards ->
                deckDao.insertOrUpdate(deckWithCards.deck.copy(lastExportedAt = now, isPendingSync = true))
            }
        }
    }

    fun deleteAllSessionsForDeck(deckId: String) {
        val sessionsToDelete = _allActiveSessions.value.filter { it.deckId == deckId }
        viewModelScope.launch(Dispatchers.IO) {
            sessionsToDelete.forEach {
                if (isUserAnonymous.value) sessionDao.hardDelete(it.id)
                else sessionDao.softDelete(it.id)
            }
        }
    }

    fun deleteAllSetsForDeck(parentDeckId: String, onDeleted: (List<Deck>) -> Unit = {}) {
        val sets = localDecks.filter { it.parentDeckId == parentDeckId }
        if (sets.isEmpty()) return

        viewModelScope.launch(Dispatchers.IO) {
            val timestamp = System.currentTimeMillis()
            val setIds = sets.map { it.id }
            val setSnapshot = sets

            if (isUserAnonymous.value) {
                deckDao.hardDeleteDecks(setIds)
                val sessionsToDelete = _allActiveSessions.value.filter { it.deckId in setIds }
                sessionsToDelete.forEach { sessionDao.hardDelete(it.id) }
            } else {
                deckDao.softDeleteDecks(setIds, timestamp)
                val sessionsToDelete = _allActiveSessions.value.filter { it.deckId in setIds }
                sessionsToDelete.forEach { sessionDao.softDelete(it.id) }
            }
            withContext(Dispatchers.Main) { onDeleted(setSnapshot) }
        }
    }

    /** Undoes [deleteAllSetsForDeck] — re-inserts the exact set rows it snapshotted beforehand.
     * Sessions tied to those sets are not restored (same as every other delete-undo in the app,
     * which only ever restores the decks/cards themselves). */
    fun restoreDeletedSets(snapshot: List<Deck>) {
        viewModelScope.launch(Dispatchers.IO) {
            if (snapshot.isNotEmpty()) deckDao.insertOrUpdateAll(snapshot.map { it.copy(isPendingSync = true) })
        }
    }

    /** Deletes [cardId] (deck-agnostic — strips it from every deck that references it, unlike
     * [deleteSingleCard]'s single-deck removal) and reports [onDeleted] with the exact pre-delete
     * card row and the decks it was removed from, so the caller can offer an Undo snackbar that
     * restores both via [restoreDeletedCard]. */
    fun deleteCard(cardId: String, onDeleted: (Card, List<Deck>) -> Unit = { _, _ -> }) {
        val cardSnapshot = localCards.find { it.id == cardId } ?: return
        val affectedDecks = localDecks.filter { it.cardIds.contains(cardId) }
        viewModelScope.launch(Dispatchers.IO) {
            if (isUserAnonymous.value) {
                cardDao.hardDelete(cardId)
            } else {
                cardDao.softDelete(cardId, System.currentTimeMillis())
            }
            handleCardDeletionsInSessions(listOf(cardId))
            affectedDecks.forEach {
                deckDao.insertOrUpdate(it.copy(cardIds = it.cardIds - cardId, updatedAt = System.currentTimeMillis(), isPendingSync = true))
            }
            withContext(Dispatchers.Main) { onDeleted(cardSnapshot, affectedDecks) }
        }
    }

    /** Undoes [deleteCard] — restores the exact card row and re-adds it to every deck that
     * referenced it, both exactly as they were snapshotted before the delete. */
    fun restoreDeletedCard(card: Card, affectedDecks: List<Deck>) {
        viewModelScope.launch(Dispatchers.IO) {
            cardDao.insertOrUpdate(card.copy(isPendingSync = true))
            if (affectedDecks.isNotEmpty()) deckDao.insertOrUpdateAll(affectedDecks)
        }
    }

    private fun handleCardDeletionsInSessions(deletedIds: List<String>) {
        viewModelScope.launch {
            val updated = _allActiveSessions.value.mapNotNull { s ->
                if (s.shuffledCardIds.any { it in deletedIds }) {
                    val newIds = s.shuffledCardIds.filter { it !in deletedIds }
                    if (newIds.isEmpty()) {
                        null // Drop the session if it has no cards left
                    } else {
                        // Adjust the current index so we don't go out of bounds
                        val cardsRemovedBeforeCurrent = s.shuffledCardIds.take(s.currentCardIndex).count { it in deletedIds }
                        val newIndex = (s.currentCardIndex - cardsRemovedBeforeCurrent).coerceIn(0, kotlin.math.max(0, newIds.size - 1))
                        s.copy(
                            shuffledCardIds = newIds,
                            totalCards = newIds.size,
                            currentCardIndex = newIndex
                        )
                    }
                } else s
            }
            preferenceManager.saveActiveSessions(updated)
        }
    }

    fun updateCard(card: Card) {
        viewModelScope.launch(Dispatchers.IO) {
            val updatedCard = card.copy(updatedAt = System.currentTimeMillis(), isPendingSync = true)

            val finalCard = if (syncDecksAndCards.value && !syncReviewData.value) {
                // "Sync Review Data" is OFF. Preserve its review state from local cache.
                val oldCard = localCards.find { it.id == card.id }
                if (oldCard != null) {
                    updatedCard.copy(
                        reviewedAt = oldCard.reviewedAt,
                        isKnown = oldCard.isKnown,
                        gradedAttempts = oldCard.gradedAttempts,
                        incorrectAttempts = oldCard.incorrectAttempts,
                        reviewLogs = oldCard.reviewLogs,
                        absoluteDueDate = oldCard.absoluteDueDate,
                        fsrsStability = oldCard.fsrsStability,
                        fsrsDifficulty = oldCard.fsrsDifficulty,
                        fsrsElapsedDays = oldCard.fsrsElapsedDays,
                        fsrsScheduledDays = oldCard.fsrsScheduledDays,
                        fsrsState = oldCard.fsrsState,
                        fsrsLastReview = oldCard.fsrsLastReview,
                        fsrsLapses = oldCard.fsrsLapses
                    )
                } else updatedCard
            } else updatedCard

            cardDao.insertOrUpdate(finalCard)

            localDecks.filter { it.cardIds.contains(card.id) }.forEach {
                deckDao.insertOrUpdate(it.copy(updatedAt = System.currentTimeMillis(), isPendingSync = true))
            }

            withContext(Dispatchers.Main) {
                studyState?.let { state -> studyState = state.copy(shuffledCards = state.shuffledCards.map { if (it.id == card.id) updatedCard else it }, deckWithCards = state.deckWithCards.copy(cards = state.deckWithCards.cards.map { if (it.id == card.id) updatedCard else it })) }
            }
        }
    }

    fun cloneDeckAsSet(parentDeck: DeckWithCards, setName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val linkage = LinkageSettings() // Uses the new defaults: sync additions (true), don't sync deletions (false)

            deckDao.insertOrUpdate(Deck(
                id = UUID.randomUUID().toString(),
                name = setName,
                parentDeckId = parentDeck.deck.id,
                cardIds = parentDeck.cards.map { it.id }, // Clone all cards
                linkageSettings = linkage,
                isPendingSync = true
            ))
        }
    }

    // --- COLLECTION MANAGEMENT ---

    fun createCollection(name: String, description: String = "") {
        if (name.trim().equals("UNINITIALIZED", ignoreCase = true)) {
            toastMessage = "Collection cannot be named 'UNINITIALIZED'"
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val newCollection = DeckCollection(
                name = name,
                description = description,
                isPendingSync = true
            )
            deckCollectionDao.insertOrUpdate(newCollection)
        }
    }

    fun updateCollection(collectionId: String, newName: String) {
        if (newName.trim().equals("UNINITIALIZED", ignoreCase = true)) {
            toastMessage = "Collection cannot be named 'UNINITIALIZED'"
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val collectionsWithDecks = allCollectionsWithDecks.value
            val target = collectionsWithDecks.find { it.collection.id == collectionId }?.collection
            if (target != null) {
                deckCollectionDao.insertOrUpdate(target.copy(name = newName, updatedAt = System.currentTimeMillis(), isPendingSync = true))
            }
        }
    }

    /** Deletes the collection and reports [onDeleted] with the exact pre-delete row, so the
     * caller can offer an Undo snackbar that restores it via [restoreCollection]. */
    fun deleteCollection(collectionId: String, onDeleted: (DeckCollection) -> Unit = {}) {
        val snapshot = allCollectionsWithDecks.value.find { it.collection.id == collectionId }?.collection ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (isUserAnonymous.value) {
                deckCollectionDao.hardDelete(collectionId)
            } else {
                deckCollectionDao.softDelete(collectionId, System.currentTimeMillis())
            }
            // If the user deletes the collection they are currently viewing, reset to "All Decks"
            if (_selectedCollectionId.value == collectionId) {
                _selectedCollectionId.value = null
            }
            withContext(Dispatchers.Main) { onDeleted(snapshot) }
        }
    }

    /** Undoes [deleteCollection] — re-inserts the exact row it snapshotted beforehand. */
    fun restoreCollection(snapshot: DeckCollection) {
        viewModelScope.launch(Dispatchers.IO) {
            deckCollectionDao.insertOrUpdate(snapshot.copy(isDeleted = false, isPendingSync = true))
        }
    }

    fun toggleDeckInCollection(collectionId: String, deckId: String, isIncluded: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val crossRef = CollectionDeckCrossRef(collectionId, deckId)
            if (isIncluded) {
                deckCollectionDao.insertCrossRef(crossRef)
            } else {
                deckCollectionDao.deleteCrossRef(crossRef)
            }

            // Touch the collection to update its timestamp for syncing
            val collectionsWithDecks = allCollectionsWithDecks.value
            val target = collectionsWithDecks.find { it.collection.id == collectionId }?.collection
            if (target != null) {
                deckCollectionDao.insertOrUpdate(target.copy(updatedAt = System.currentTimeMillis(), isPendingSync = true))
            }
        }
    }

    fun updateCardDifficulty(card: Card, diff: DifficultySetting) { updateCard(card.copy(difficulty = diff)) }
    fun toggleCardKnownStatus(card: Card) { val new = card.copy(isKnown = !card.isKnown, updatedAt = System.currentTimeMillis()); updateCard(new); if (new.isKnown) handleCardDeletionsInSessions(listOf(card.id)) }
    fun toggleCardPinnedStatus(card: Card) { updateCard(card.copy(isPinned = !card.isPinned, updatedAt = System.currentTimeMillis())) }
    /** Explicit-value counterpart to [toggleCardPinnedStatus] — see [setDeckPinned] for why. */
    fun setCardPinned(card: Card, pinned: Boolean) { updateCard(card.copy(isPinned = pinned, updatedAt = System.currentTimeMillis())) }

    // --- Tag Operations (Delegated to Room) ---
    fun saveTagDefinition(tag: TagDefinition) {
        val normalizedName = normalizeTagName(tag.name)
        // Normalization can turn two distinct typed names into the same string (e.g. "Spanish"
        // and "spanish" both normalizing to "Spanish") even though the caller's own duplicate-name
        // check already passed against the raw, pre-normalization name — skip rather than insert
        // a second TagDefinition row the rest of the app assumes can't exist.
        if (tags.value.any { it.id != tag.id && it.name == normalizedName }) return
        viewModelScope.launch(Dispatchers.IO) { tagDao.insertOrUpdate(tag.copy(name = normalizedName, isPendingSync = true)) }
    }

    fun deleteTagDefinition(tag: TagDefinition) {
        viewModelScope.launch(Dispatchers.IO) { tagDao.softDelete(tag.id) }
    }

    // --- Template Set Operations (Delegated to Room) ---
    /** Upserts (by [id]) a shared, global [TemplateSet] — one row, editable from any deck, rather
     * than a deck-private copy. Used for both "Save" (same id as whatever's already being edited)
     * and "Save As"/first-time creation (a freshly generated id) by `AdvancedDeckEditorDialog`. */
    fun upsertDeckTemplateSet(id: String, name: String, frontFields: List<NoteField>, backFields: List<NoteField>) {
        viewModelScope.launch(Dispatchers.IO) {
            templateSetDao.insertOrUpdate(TemplateSet(id = id, name = name.trim(), frontFields = frontFields, backFields = backFields))
        }
    }


    /** Soft-deletes the template, then sweeps every deck still linked to it (by
     * `activeTemplateSetId`) and clears that link the same way [removeDeckTemplate] does for one
     * deck at a time. Without this, any OTHER deck using this template (not just the one open in
     * the editor that triggered the delete, which the dialog already handles locally via its own
     * "Remove" callback) would keep pointing at a now-nonexistent template id and its now-stale
     * seed fields forever — showing the deleted template's name as blank (not found in the active
     * list) but still seeding/displaying its fields. */
    fun deleteTemplateSet(templateSet: TemplateSet, onDeleted: (TemplateSet, List<Deck>) -> Unit = { _, _ -> }) {
        val affectedDecks = localDecks.filter { it.activeTemplateSetId == templateSet.id }
        viewModelScope.launch(Dispatchers.IO) {
            templateSetDao.softDelete(templateSet.id)
            if (affectedDecks.isNotEmpty()) {
                val now = System.currentTimeMillis()
                deckDao.insertOrUpdateAll(affectedDecks.map {
                    it.copy(
                        activeTemplateSetId = null,
                        seedNewCardsFromTemplate = false,
                        frontNoteTemplates = emptyList(),
                        backNoteTemplates = emptyList(),
                        updatedAt = now,
                        isPendingSync = true
                    )
                })
            }
            withContext(Dispatchers.Main) { onDeleted(templateSet, affectedDecks) }
        }
    }

    /** Undoes [deleteTemplateSet] — restores the template set itself and re-links every deck
     * that was using it, exactly as it was before the delete. */
    fun restoreDeletedTemplateSet(templateSet: TemplateSet, affectedDecks: List<Deck>) {
        viewModelScope.launch(Dispatchers.IO) {
            templateSetDao.insertOrUpdate(templateSet.copy(isPendingSync = true))
            if (affectedDecks.isNotEmpty()) deckDao.insertOrUpdateAll(affectedDecks.map { it.copy(isPendingSync = true) })
        }
    }

    /** Clears this deck's link to whatever shared [TemplateSet] it's currently using, and its own
     * default seed fields — the Template Editor's "Remove" action. Never touches any card's
     * existing fields; the template itself (shared, possibly still used elsewhere) is untouched
     * too, only this one deck's reference to it. Reports [onRemoved] with the exact pre-removal
     * row, so the caller can offer an Undo snackbar that restores it via [restoreDeckTemplate]. */
    fun removeDeckTemplate(deck: DeckWithCards, onRemoved: (Deck) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            deckDao.insertOrUpdate(
                deck.deck.copy(
                    activeTemplateSetId = null,
                    seedNewCardsFromTemplate = false,
                    frontNoteTemplates = emptyList(),
                    backNoteTemplates = emptyList(),
                    updatedAt = System.currentTimeMillis(),
                    isPendingSync = true
                )
            )
            withContext(Dispatchers.Main) { onRemoved(deck.deck) }
        }
    }

    /** Undoes [removeDeckTemplate] — re-inserts the exact row it snapshotted beforehand. */
    fun restoreDeckTemplate(snapshot: Deck) {
        viewModelScope.launch(Dispatchers.IO) {
            deckDao.insertOrUpdate(snapshot.copy(isPendingSync = true))
        }
    }

    /** Links+seeds the given decks to this shared [TemplateSet] — same "Apply to New" semantics
     * `AdvancedDeckEditorDialog`'s own split button uses for whichever one deck it's open on, just
     * across however many decks were picked here (Settings' global Templates list has no single
     * "current deck" to default to). Never touches any card's existing fields — only each deck's
     * own link/seed-shape, exactly like [removeDeckTemplate] only ever touches one deck's link. */
    fun applyTemplateToDecks(templateSet: TemplateSet, deckIds: Set<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val targets = localDecks.filter { it.id in deckIds }
            if (targets.isEmpty()) return@launch
            val now = System.currentTimeMillis()
            deckDao.insertOrUpdateAll(targets.map {
                it.copy(
                    activeTemplateSetId = templateSet.id,
                    frontNoteTemplates = templateSet.frontFields,
                    backNoteTemplates = templateSet.backFields,
                    seedNewCardsFromTemplate = true,
                    updatedAt = now,
                    isPendingSync = true
                )
            })
        }
    }

    /** Card-level counterpart to [applyTemplateToDecks] — backs Settings' power-user bulk
     * picker's "add" side for templates. A field counts as already present if a card already has
     * one of the same name+type (matching [TemplateMatchStatus]'s own notion of "same field"), in
     * which case it's left untouched rather than duplicated; this mirrors the per-card merge
     * `DeckEditorScreen`'s own "Apply to All" sweep does to a deck's cards, just written straight
     * to the DB for cards picked from a dialog with no open editor behind it. */
    fun addTemplateFieldsToCards(templateSet: TemplateSet, cardIds: Collection<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val cardsToUpdate = localCards.filter { it.id in cardIds }.mapNotNull { card ->
                val currentFrontKeys = card.frontNotes.map { it.name to it.type }
                val currentBackKeys = card.backNotes.map { it.name to it.type }
                val missingFront = templateSet.frontFields.filter { (it.name to it.type) !in currentFrontKeys }.map { it.copy(content = "") }
                val missingBack = templateSet.backFields.filter { (it.name to it.type) !in currentBackKeys }.map { it.copy(content = "") }
                if (missingFront.isEmpty() && missingBack.isEmpty()) null
                else card.copy(
                    frontNotes = card.frontNotes + missingFront,
                    backNotes = card.backNotes + missingBack,
                    updatedAt = System.currentTimeMillis(),
                    isPendingSync = true
                )
            }
            if (cardsToUpdate.isNotEmpty()) cardDao.insertOrUpdateAll(cardsToUpdate)
        }
    }

    /** [addTemplateFieldsToCards]'s inverse — strips exactly the fields (matched by name+type)
     * [templateSet] defines from each card. Never touches a field the card has that the template
     * doesn't define, even if its name happens to collide after the card was edited independently. */
    fun removeTemplateFieldsFromCards(templateSet: TemplateSet, cardIds: Collection<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val templateFrontKeys = templateSet.frontFields.map { it.name to it.type }.toSet()
            val templateBackKeys = templateSet.backFields.map { it.name to it.type }.toSet()
            val cardsToUpdate = localCards.filter { it.id in cardIds }.mapNotNull { card ->
                val newFront = card.frontNotes.filterNot { (it.name to it.type) in templateFrontKeys }
                val newBack = card.backNotes.filterNot { (it.name to it.type) in templateBackKeys }
                if (newFront.size == card.frontNotes.size && newBack.size == card.backNotes.size) null
                else card.copy(frontNotes = newFront, backNotes = newBack, updatedAt = System.currentTimeMillis(), isPendingSync = true)
            }
            if (cardsToUpdate.isNotEmpty()) cardDao.insertOrUpdateAll(cardsToUpdate)
        }
    }

    fun renameTag(tag: TagDefinition, oldName: String) {
        val normalizedName = normalizeTagName(tag.name.trim())
        if (normalizedName == oldName) {
            saveTagDefinition(tag.copy(name = normalizedName))
            return
        }
        // See the matching guard in saveTagDefinition — normalization can collapse this rename
        // onto another tag's existing name.
        if (tags.value.any { it.id != tag.id && it.name == normalizedName }) return

        viewModelScope.launch(Dispatchers.IO) {
            // 1. Save the renamed tag to Room
            tagDao.insertOrUpdate(tag.copy(name = normalizedName, isPendingSync = true))

            // 2. Update any cards that had the old tag name
            val cardsToUpdate = localCards.filter { it.tags.contains(oldName) }.map { card ->
                card.copy(
                    tags = card.tags.map { if (it == oldName) normalizedName else it },
                    updatedAt = System.currentTimeMillis(),
                    isPendingSync = true
                )
            }
            if (cardsToUpdate.isNotEmpty()) {
                cardDao.insertOrUpdateAll(cardsToUpdate)
            }
        }
    }

    fun removeTagFromCards(tagName: String, cardIds: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val cardsToUpdate = localCards.filter { it.id in cardIds }.map { card ->
                card.copy(tags = card.tags - tagName, updatedAt = System.currentTimeMillis(), isPendingSync = true)
            }
            if (cardsToUpdate.isNotEmpty()) cardDao.insertOrUpdateAll(cardsToUpdate)
        }
    }

    /** [removeTagFromCards]'s counterpart — backs Settings' power-user bulk picker's "add"
     * side. Skips any card that already has the tag rather than writing a no-op update. */
    fun addTagToCards(tagName: String, cardIds: Collection<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val cardsToUpdate = localCards.filter { it.id in cardIds && tagName !in it.tags }.map { card ->
                card.copy(tags = card.tags + tagName, updatedAt = System.currentTimeMillis(), isPendingSync = true)
            }
            if (cardsToUpdate.isNotEmpty()) cardDao.insertOrUpdateAll(cardsToUpdate)
        }
    }

    /** [addTagToCards] + [removeTagFromCards] combined into one DB pass, reporting [onComplete]
     * with the pre-change snapshot of every affected card so the caller can offer an Undo snackbar
     * that restores them exactly via [restoreCardsSnapshot]. Backs Settings' "Manage Cards" bulk
     * tag picker, whose single Apply button can add and remove in the same action. */
    fun applyTagChangesToCards(tagName: String, cardIdsToAdd: Collection<String>, cardIdsToRemove: Collection<String>, onComplete: (List<Card>) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val affectedIds = cardIdsToAdd.toSet() + cardIdsToRemove.toSet()
            val snapshot = localCards.filter { it.id in affectedIds }
            val updated = snapshot.map { card ->
                var tags = card.tags
                if (card.id in cardIdsToAdd && tagName !in tags) tags = tags + tagName
                if (card.id in cardIdsToRemove) tags = tags - tagName
                card.copy(tags = tags, updatedAt = System.currentTimeMillis(), isPendingSync = true)
            }
            if (updated.isNotEmpty()) cardDao.insertOrUpdateAll(updated)
            withContext(Dispatchers.Main) { onComplete(snapshot) }
        }
    }

    /** [addTemplateFieldsToCards] + [removeTemplateFieldsFromCards] combined into one DB pass,
     * same shape as [applyTagChangesToCards] — backs Settings' "Manage Cards" bulk template-field
     * picker. */
    fun applyTemplateFieldChangesToCards(templateSet: TemplateSet, cardIdsToAdd: Collection<String>, cardIdsToRemove: Collection<String>, onComplete: (List<Card>) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val affectedIds = cardIdsToAdd.toSet() + cardIdsToRemove.toSet()
            val snapshot = localCards.filter { it.id in affectedIds }
            val templateFrontKeys = templateSet.frontFields.map { it.name to it.type }.toSet()
            val templateBackKeys = templateSet.backFields.map { it.name to it.type }.toSet()
            val updated = snapshot.map { card ->
                var frontNotes = card.frontNotes
                var backNotes = card.backNotes
                if (card.id in cardIdsToAdd) {
                    val currentFrontKeys = frontNotes.map { it.name to it.type }
                    val currentBackKeys = backNotes.map { it.name to it.type }
                    frontNotes = frontNotes + templateSet.frontFields.filter { (it.name to it.type) !in currentFrontKeys }.map { it.copy(content = "") }
                    backNotes = backNotes + templateSet.backFields.filter { (it.name to it.type) !in currentBackKeys }.map { it.copy(content = "") }
                }
                if (card.id in cardIdsToRemove) {
                    frontNotes = frontNotes.filterNot { (it.name to it.type) in templateFrontKeys }
                    backNotes = backNotes.filterNot { (it.name to it.type) in templateBackKeys }
                }
                card.copy(frontNotes = frontNotes, backNotes = backNotes, updatedAt = System.currentTimeMillis(), isPendingSync = true)
            }
            if (updated.isNotEmpty()) cardDao.insertOrUpdateAll(updated)
            withContext(Dispatchers.Main) { onComplete(snapshot) }
        }
    }

    /** Shared Undo primitive for [applyTagChangesToCards]/[applyTemplateFieldChangesToCards] —
     * re-inserts the exact rows they snapshotted beforehand. */
    fun restoreCardsSnapshot(cards: List<Card>) {
        viewModelScope.launch(Dispatchers.IO) {
            if (cards.isNotEmpty()) cardDao.insertOrUpdateAll(cards)
        }
    }

    fun getCardsForTag(tagName: String): List<DeckWithCards> {
        return _allDecksWithCards.value?.mapNotNull { d -> val tagged = d.cards.filter { it.tags.contains(tagName) }; if (tagged.isNotEmpty()) d.copy(cards = tagged) else null } ?: emptyList()
    }

    // --- Update updateLinkageSettings to clear metadata if unlinked ---
    fun updateLinkageSettings(setId: String, newSettings: LinkageSettings) {
        viewModelScope.launch(Dispatchers.IO) {
            val set = localDecks.find { it.id == setId } ?: return@launch
            val parent = localDecks.find { it.id == set.parentDeckId }

            var updatedSet = set.copy(linkageSettings = newSettings, updatedAt = System.currentTimeMillis(), isPendingSync = true)

            if (parent != null) {
                // 1. Deck-Level Snapshot: Fields
                if (set.linkageSettings.linkFieldConfig && !newSettings.linkFieldConfig) {
                    updatedSet = updatedSet.copy(
                        frontLanguage = parent.frontLanguage,
                        backLanguage = parent.backLanguage,
                        frontNoteTemplates = parent.frontNoteTemplates,
                        backNoteTemplates = parent.backNoteTemplates
                    )
                }

                // 2. Deck-Level Snapshot: Normalization
                if (set.linkageSettings.linkNormalization && !newSettings.linkNormalization) {
                    updatedSet = updatedSet.copy(
                        normalizationType = parent.normalizationType,
                        textCorrections = parent.textCorrections
                    )
                }

                // 3. Deck-Level Snapshot: Metadata
                if (set.linkageSettings.linkMetadata && !newSettings.linkMetadata) {
                    updatedSet = updatedSet.copy(
                        createdAt = parent.createdAt,
                        updatedAt = parent.updatedAt
                    )
                }

                // 4. Deck-Level Snapshot: Scoring (Missed this previously!)
                if (set.linkageSettings.linkScoring && !newSettings.linkScoring) {
                    updatedSet = updatedSet.copy(
                        fsrsEnabled = parent.fsrsEnabled,
                        fsrsWeights = parent.fsrsWeights,
                        dailyNewCardLimit = parent.dailyNewCardLimit,
                        dailyReviewLimit = parent.dailyReviewLimit,
                        averageQuizScore = parent.averageQuizScore
                    )
                }

                // --- DEEP UNLINK: Clone cards to sever the database relationship ---
                val needsCardCloning = (set.linkageSettings.linkCardData && !newSettings.linkCardData) ||
                        (set.linkageSettings.linkScoring && !newSettings.linkScoring) ||
                        (set.linkageSettings.linkMetadata && !newSettings.linkMetadata)

                if (needsCardCloning) {
                    val currentCards = localCards.filter { it.id in set.cardIds }
                    val clonedCards = mutableListOf<Card>()
                    val newCardIds = mutableListOf<String>()

                    // We wipe review/score data if EITHER Scoring or Metadata is unlinked
                    val stripData = (set.linkageSettings.linkMetadata && !newSettings.linkMetadata) ||
                            (set.linkageSettings.linkScoring && !newSettings.linkScoring)

                    currentCards.forEach { card ->
                        val newId = UUID.randomUUID().toString()
                        newCardIds.add(newId)

                        // 4. Card-Level Wipe
                        clonedCards.add(card.copy(
                            id = newId,
                            ownerDeckId = setId, // Take ownership of the clone
                            isPendingSync = true,
                            createdAt = if (stripData) System.currentTimeMillis() else card.createdAt,
                            updatedAt = System.currentTimeMillis(),
                            // Wipe the metadata clean so the new set starts completely fresh
                            reviewLogs = if (stripData) emptyList() else card.reviewLogs,
                            absoluteDueDate = if (stripData) null else card.absoluteDueDate,
                            lastReviewDurationMs = if (stripData) 0L else card.lastReviewDurationMs,
                            fsrsStability = if (stripData) null else card.fsrsStability,
                            fsrsDifficulty = if (stripData) null else card.fsrsDifficulty,
                            fsrsElapsedDays = if (stripData) null else card.fsrsElapsedDays,
                            fsrsScheduledDays = if (stripData) null else card.fsrsScheduledDays,
                            fsrsState = if (stripData) FsrsState.NEW else card.fsrsState,
                            fsrsLastReview = if (stripData) null else card.fsrsLastReview,
                            fsrsLapses = if (stripData) 0 else card.fsrsLapses,
                            reviewedCount = if (stripData) 0 else card.reviewedCount,
                            gradedAttempts = if (stripData) emptyList() else card.gradedAttempts,
                            incorrectAttempts = if (stripData) emptyList() else card.incorrectAttempts,
                            reviewedAt = if (stripData) null else card.reviewedAt,
                            isKnown = if (stripData) false else card.isKnown,
                            isSuspended = if (stripData) false else card.isSuspended,
                            flag = if (stripData) CardFlag.NONE else card.flag
                        ))
                    }

                    if (clonedCards.isNotEmpty()) {
                        cardDao.insertOrUpdateAll(clonedCards)
                        updatedSet = updatedSet.copy(cardIds = newCardIds)
                    }
                }
            }

            deckDao.insertOrUpdate(updatedSet)
        }
    }

}

/** Snapshot [FlashcardViewModel.mergeDecks] captures right before merging, so
 * [FlashcardViewModel.revertLastMerge] can put everything back exactly as it was. */
data class MergeUndoSnapshot(
    val survivorId: String,
    val originalSurvivorCardIds: List<String>,
    val mergedDecks: List<Deck>,
    val movedCardOriginalOwner: Map<String, String>,
    val reparentedChildOriginalParent: Map<String, String?>
)

class FlashcardViewModelFactory(private val application: Application) : androidx.lifecycle.ViewModelProvider.Factory {
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FlashcardViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return FlashcardViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}