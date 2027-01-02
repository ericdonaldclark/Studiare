package net.ericclark.studiare.screens.Screens
import net.ericclark.studiare.*
import net.ericclark.studiare.R

import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import net.ericclark.studiare.ui.theme.LocalReducedMotion
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigation.NavController
import java.util.*
import kotlinx.coroutines.flow.first
import androidx.compose.ui.res.stringResource
import net.ericclark.studiare.screens.*
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.components.getText
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.livedata.observeAsState
import net.ericclark.studiare.screens.Dialogs.studyRouteFor
import net.ericclark.studiare.screens.UI_Components.CategoryPickerContent
import net.ericclark.studiare.screens.UI_Components.categoryIcon
import net.ericclark.studiare.screens.UI_Components.PresetCarousel
import net.ericclark.studiare.screens.UI_Components.SessionSection
import net.ericclark.studiare.screens.UI_Components.modeOrderToStoredString
import net.ericclark.studiare.screens.UI_Components.parseModeOrder
import net.ericclark.studiare.screens.UI_Components.SessionTileCarousel
import net.ericclark.studiare.screens.UI_Components.SessionTileGrid
import net.ericclark.studiare.screens.UI_Components.StudyHubFocusTarget
import net.ericclark.studiare.screens.UI_Components.StudyHubNavResult
import net.ericclark.studiare.screens.UI_Components.TileGridKeyDispatcher
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.defaultSessionPinName
import net.ericclark.studiare.screens.UI_Components.PinNamingDialog
import net.ericclark.studiare.screens.UI_Components.RenameDialog
import net.ericclark.studiare.screens.UI_Components.SessionInfoDialog
import net.ericclark.studiare.screens.UI_Components.stepStudyHubFocus
import net.ericclark.studiare.screens.UI_Components.sortedCategories
import net.ericclark.studiare.screens.UI_Components.sortedSections
import net.ericclark.studiare.screens.UI_Components.sortedTiles

/**
 * A screen that displays all active study sessions for a specific deck,
 * grouped by study mode. It allows users to resume, copy, restart, or delete sessions.
 * @param navController The NavController for navigating to study screens.
 * @param deck The deck for which to display study sessions.
 * @param viewModel The ViewModel providing data and business logic.
 */
@Composable
fun StudyModeSelectionScreen(
    navController: NavController,
    deck: DeckWithCards,
    viewModel: FlashcardViewModel,
    autoOpen: String? = null,
    isPane: Boolean = false,
    showBreadcrumbsInPane: Boolean = false,
    onNavigateHomeInPane: () -> Unit = {},
    onNavigateToDeckInPane: (String) -> Unit = {},
    onChromeChanged: (PaneChrome) -> Unit = {},
    externalKeyDispatcher: TileGridKeyDispatcher? = null,
    isKeyboardPaneActive: Boolean = true,
    onMoveFocusLeftOut: (() -> Unit)? = null,
    autoFocusOnMount: Boolean = false
) {
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current

    val dimensions = LocalStudiareDimensions.current
    val navigateToCreateSession: (StudyCategory) -> Unit = { category ->
        viewModel.requestCreateSession(deck, category)
    }
    val allActiveSessionsOrNull by viewModel.allActiveSessionsOrNull.collectAsState()
    val sessionsLoaded = allActiveSessionsOrNull != null
    val activeSessions = remember(allActiveSessionsOrNull, deck.deck.id) {
        allActiveSessionsOrNull.orEmpty().filter { it.deckId == deck.deck.id }
    }

    // NEW: State for synchronized navigation
    var pendingNavigationRoute by remember { mutableStateOf<String?>(null) }
    var pendingSessionId by remember { mutableStateOf<String?>(null) }
    val currentStudyState = viewModel.studyState

    LaunchedEffect(currentStudyState?.sessionId, pendingNavigationRoute, pendingSessionId) {
        // Wait until the ViewModel has successfully loaded the requested session
        if (pendingNavigationRoute != null && currentStudyState?.sessionId == pendingSessionId) {
            navController.navigate(pendingNavigationRoute!!)
            pendingNavigationRoute = null
            pendingSessionId = null
        }
    }

    // Handle Auto Open on first load from Split Button
    var hasAutoOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(autoOpen) {
        if (!hasAutoOpened && autoOpen != null) {
            when(autoOpen) {
                "learn" -> navigateToCreateSession(StudyCategory.LEARN)
                "study" -> navigateToCreateSession(StudyCategory.PRACTICE)
                "quiz" -> navigateToCreateSession(StudyCategory.QUIZ)
                "game" -> navigateToCreateSession(StudyCategory.GAMES)
                "fsrs" -> navigateToCreateSession(StudyCategory.GUIDED)
            }
            hasAutoOpened = true
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val sections = listOf(
        // Flashcard is also offered as a Learn mode (modesForCategory) - an ungraded Flashcard
        // session used to have no stored field saying which screen it was started from, so these
        // two necessarily showed the exact same sessions (deleting one via its tile made both
        // disappear, since there was really only ever one underlying session). Now disambiguated
        // by ActiveSession.startedCategory, the category button actually tapped to start it.
        SessionSection("flashcards_learn", stringResource(R.string.section_flashcards_learn), StudyCategory.LEARN) { it.mode == SessionMode.FLASHCARD && !it.isGraded && it.startedCategory == StudyCategory.LEARN },
        SessionSection("flashcards_practice", stringResource(R.string.section_flashcards_practice), StudyCategory.PRACTICE) { it.mode == SessionMode.FLASHCARD && !it.isGraded && it.startedCategory == StudyCategory.PRACTICE },
        SessionSection("flashcards_quiz", stringResource(R.string.section_flashcards_quiz), StudyCategory.QUIZ) { it.mode == SessionMode.FLASHCARD && it.isGraded },
        SessionSection("freeform", stringResource(R.string.section_freeform), StudyCategory.LEARN) { it.mode == SessionMode.FREEFORM },
        SessionSection("picking_practice", stringResource(R.string.section_picking_practice), StudyCategory.PRACTICE) { it.mode == SessionMode.LIST && !it.isGraded },
        SessionSection("picking_quiz", stringResource(R.string.section_picking_quiz), StudyCategory.QUIZ) { it.mode == SessionMode.LIST && it.isGraded },
        SessionSection("mc_practice", stringResource(R.string.section_mc_practice), StudyCategory.PRACTICE) { it.mode == SessionMode.MULTIPLE_CHOICE && !it.isGraded },
        SessionSection("mc_quiz", stringResource(R.string.section_mc_quiz), StudyCategory.QUIZ) { it.mode == SessionMode.MULTIPLE_CHOICE && it.isGraded },
        SessionSection("matching_practice", stringResource(R.string.section_matching_practice), StudyCategory.PRACTICE) { it.mode == SessionMode.MATCHING && !it.isGraded },
        SessionSection("matching_quiz", stringResource(R.string.section_matching_quiz), StudyCategory.QUIZ) { it.mode == SessionMode.MATCHING && it.isGraded },
        SessionSection("typing", stringResource(R.string.section_typing), StudyCategory.LEARN) { it.mode == SessionMode.TYPING },
        SessionSection("typing_practice", stringResource(R.string.section_typing_practice), StudyCategory.PRACTICE) { it.mode == SessionMode.TYPING_SCORED && it.showCorrectLetters },
        SessionSection("typing_quiz", stringResource(R.string.section_typing_quiz), StudyCategory.QUIZ) { it.mode == SessionMode.TYPING_SCORED && !it.showCorrectLetters },
        SessionSection("audio", stringResource(R.string.section_audio), StudyCategory.LEARN) { it.mode == SessionMode.AUDIO },
        SessionSection("listening_practice", stringResource(R.string.section_listening_practice), StudyCategory.PRACTICE) { it.mode == SessionMode.LISTEN_TYPE && !it.isGraded },
        SessionSection("listening_quiz", stringResource(R.string.section_listening_quiz), StudyCategory.QUIZ) { it.mode == SessionMode.LISTEN_TYPE && it.isGraded },
        SessionSection("speaking_practice", stringResource(R.string.section_speaking_practice), StudyCategory.PRACTICE) { it.mode == SessionMode.SEE_SPEAK && !it.isGraded },
        SessionSection("speaking_quiz", stringResource(R.string.section_speaking_quiz), StudyCategory.QUIZ) { it.mode == SessionMode.SEE_SPEAK && it.isGraded },
        SessionSection("hear_match_practice", stringResource(R.string.section_hear_match_practice), StudyCategory.PRACTICE) { it.mode == SessionMode.HEAR_MATCH && !it.isGraded },
        SessionSection("hear_match_quiz", stringResource(R.string.section_hear_match_quiz), StudyCategory.QUIZ) { it.mode == SessionMode.HEAR_MATCH && it.isGraded },
        SessionSection("anagram", stringResource(R.string.section_anagram), StudyCategory.GAMES) { it.mode == SessionMode.ANAGRAM },
        SessionSection("hangman", stringResource(R.string.section_hangman), StudyCategory.GAMES) { it.mode == SessionMode.HANGMAN },
        SessionSection("memory", stringResource(R.string.section_memory), StudyCategory.GAMES) { it.mode == SessionMode.MEMORY },
        SessionSection("crossword", stringResource(R.string.section_crossword), StudyCategory.GAMES) { it.mode == SessionMode.CROSSWORD },
        SessionSection("word_search", stringResource(R.string.section_word_search), StudyCategory.GAMES) { it.mode == SessionMode.WORD_SEARCH }
    )

    // Display order for the new outer category rows in the populated grid view.
    val categoryOrder = listOf(StudyCategory.LEARN, StudyCategory.PRACTICE, StudyCategory.QUIZ, StudyCategory.GAMES)

    // Sort/grouping settings for the populated grid view (global, same for every deck).
    val groupByCategory by viewModel.groupByCategory.collectAsState()
    val groupByMode by viewModel.groupByMode.collectAsState()
    val categorySortMode by viewModel.categorySortMode.collectAsState()
    val categorySortDirection by viewModel.categorySortDirection.collectAsState()
    val modeSortMode by viewModel.modeSortMode.collectAsState()
    val modeSortDirection by viewModel.modeSortDirection.collectAsState()
    val sessionTileSortMode by viewModel.sessionTileSortMode.collectAsState()
    val sessionTileSortDirection by viewModel.sessionTileSortDirection.collectAsState()
    val useCustomCategoryOrder by viewModel.useCustomCategoryOrder.collectAsState()
    val customCategoryOrder by viewModel.customCategoryOrder.collectAsState()
    val presetPosition by viewModel.presetPosition.collectAsState()
    val useCustomModeOrder by viewModel.useCustomModeOrder.collectAsState()
    val customModeOrderRaw by viewModel.customModeOrderRaw.collectAsState()
    val customModeOrder = remember(customModeOrderRaw, sections) { parseModeOrder(customModeOrderRaw, sections) }

    // Dialog States
    var showRestartDialog by remember { mutableStateOf<ActiveSession?>(null) }
    var showDeleteDialog by remember { mutableStateOf<ActiveSession?>(null) }
    var studyHubSheetTab by remember { mutableStateOf<net.ericclark.studiare.screens.UI_Components.SortShortcutsSheetTab?>(null) }
    var showUnpinPresetDialog by remember { mutableStateOf<SessionPreset?>(null) }
    var sessionForInfo by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToRename by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToPin by remember { mutableStateOf<ActiveSession?>(null) }
    var presetToRename by remember { mutableStateOf<SessionPreset?>(null) }
    var presetForChangeDeck by remember { mutableStateOf<SessionPreset?>(null) }

    var expandedStates by remember { mutableStateOf(mapOf<String, Boolean>()) }
    var showBulkDeleteDialog by remember { mutableStateOf<List<ActiveSession>?>(null) }
    var showBulkRestartDialog by remember { mutableStateOf<List<ActiveSession>?>(null) }

    // Multi-select (see the roadmap plan file's "App-wide multi-select" section). Mixed-type
    // (session + preset) selection is allowed, same as Pinned — the action bar just narrows to
    // whatever's common (only "unpin" — a preset's own "unpin" already deletes it outright, so it
    // doubles as that type's only bulk action).
    val selection = net.ericclark.studiare.screens.UI_Components.rememberSelectionController()
    BackHandler(enabled = selection.inSelectionMode) { selection.exit() }

    val context = LocalContext.current

    val toastMessage = viewModel.toastMessage
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            Toast.makeText(context, toastMessage, Toast.LENGTH_LONG).show()
            viewModel.clearToastMessage()
        }
    }

    // Confirmation Dialogs
    showRestartDialog?.let { session ->
        ConfirmationDialog(
            title = getText(R.string.restart_session_title),
            text = getText(R.string.restart_session_desc),
            onConfirm = {
                val reset = viewModel.restartSession(session)
                showRestartDialog = null
                pendingSessionId = reset.id
                pendingNavigationRoute = studyRouteFor(reset.mode)
                viewModel.resumeStudySession(reset)
            },
            onDismiss = { showRestartDialog = null }
        )
    }

    var showBackupExport by remember { mutableStateOf(false) }
    net.ericclark.studiare.screens.Dialogs.ExportDecksLauncher(show = showBackupExport, onDismiss = { showBackupExport = false }, viewModel = viewModel)

    showDeleteDialog?.let { session ->
        ConfirmationDialog(
            title = getText(R.string.delete_session_title),
            text = getText(R.string.delete_session_desc),
            onConfirm = {
                viewModel.deleteSession(session)
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = getText(context, R.string.session_deleted),
                        actionLabel = getText(context, R.string.undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restoreDeletedSession(session)
                    }
                }
                showDeleteDialog = null
            },
            onDismiss = { showDeleteDialog = null }
        )
    }

    showUnpinPresetDialog?.let { preset ->
        ConfirmationDialog(
            title = getText(R.string.unpin_preset_title),
            text = getText(R.string.unpin_preset_desc),
            onConfirm = { viewModel.unpinPreset(preset); showUnpinPresetDialog = null },
            onDismiss = { showUnpinPresetDialog = null }
        )
    }

    sessionForInfo?.let { session ->
        SessionInfoDialog(session = session, onDismiss = { sessionForInfo = null })
    }

    sessionToRename?.let { session ->
        RenameDialog(
            title = getText(R.string.rename_session_title),
            currentName = session.name,
            onDismiss = { sessionToRename = null },
            onConfirm = { newName -> sessionToRename = null; viewModel.renameSession(session, newName) }
        )
    }

    presetToRename?.let { preset ->
        RenameDialog(
            title = getText(R.string.rename_preset_title),
            currentName = preset.name,
            onDismiss = { presetToRename = null },
            onConfirm = { newName -> presetToRename = null; viewModel.renamePreset(preset, newName) }
        )
    }

    showBulkRestartDialog?.let { sessions ->
        ConfirmationDialog(
            title = getText(R.string.restart_session_title),
            text = getText(R.string.restart_session_desc),
            onConfirm = {
                sessions.forEach { viewModel.restartSession(it) }
                showBulkRestartDialog = null
                selection.exit()
            },
            onDismiss = { showBulkRestartDialog = null }
        )
    }

    showBulkDeleteDialog?.let { sessions ->
        ConfirmationDialog(
            title = getText(R.string.delete_session_title),
            text = stringResource(R.string.delete_sessions_confirm_format, sessions.size),
            onConfirm = {
                sessions.forEach { viewModel.deleteSession(it) }
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.sessions_deleted_format, sessions.size),
                        actionLabel = getText(context, R.string.undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        sessions.forEach { viewModel.restoreDeletedSession(it) }
                    }
                }
                showBulkDeleteDialog = null
                selection.exit()
            },
            onDismiss = { showBulkDeleteDialog = null },
            onBackupData = { showBackupExport = true }
        )
    }

    val groupedSessions by produceState(initialValue = emptyMap<String, List<ActiveSession>>(), activeSessions, sessionTileSortMode, sessionTileSortDirection) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val displayed = activeSessions.filter { it.schedulingMode != SchedulingMode.FSRS }
            sections.associate { section ->
                section.key to sortedTiles(displayed.filter(section.filter), sessionTileSortMode, sessionTileSortDirection)
            }
        }
    }


    // The Sort tab's content for the Study Hub side sheet (collects live state from viewModel
    // directly inside SessionSortContent so it stays reactive even when held by PaneChrome).
    val studyHubSortContent: @Composable () -> Unit = {
        net.ericclark.studiare.screens.UI_Components.SessionSortContent(
            viewModel = viewModel,
            sections = sections
        )
    }

    val isDataLoaded by viewModel.isInitialDataLoaded.collectAsState()

    // isDataLoaded/the active-sessions flow below are both long-lived ViewModel state that's
    // already populated by the time a user navigates here a second time, so without this gate
    // the STATE 2 branch's session carousel/grid composes immediately on entry — its real cost
    // (24 possible sections, tile grid/carousel layout) is enough to outlast NavHost's own
    // enterTransition, producing a zero-frame cut on arrival instead of a visible slide. Same
    // root cause/fix as SimpleEditorScreen's grid and DecksScreen's own deck grid.
    //
    // DEBUG-only — see SimpleEditorScreen.kt's matching mainContentReady comment for why: a
    // release build's AOT-compiled hot paths (baseline profile) were confirmed on-device not to
    // need this safety net, while debug is always JIT-interpreted regardless. (Unlike
    // DecksScreen.kt's transitionSettled, this one has no other, correctness-only use elsewhere
    // in this file — safe to bypass directly, no separate derived value needed.)
    val navAnimatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    var transitionSettled by remember { mutableStateOf(!BuildConfig.DEBUG || navAnimatedVisibilityScope == null) }
    LaunchedEffect(navAnimatedVisibilityScope) {
        if (!BuildConfig.DEBUG) return@LaunchedEffect
        val transition = navAnimatedVisibilityScope?.transition ?: return@LaunchedEffect
        snapshotFlow { transition.currentState }.first { it == EnterExitState.Visible }
        transitionSettled = true
    }

    val allDecksState by viewModel.allDecks.observeAsState(emptyList())
    // `deck` is a set (child deck) when it has a parentDeckId — in that case its own `name` is
    // the set's name, and the real deck name has to be looked up from its parent.
    val sessionTileSetName = if (deck.deck.parentDeckId != null) deck.deck.name else null
    val sessionTileDeckName = if (deck.deck.parentDeckId != null) {
        allDecksState.find { it.deck.id == deck.deck.parentDeckId }?.deck?.name ?: ""
    } else {
        deck.deck.name
    }
    val presets by viewModel.presets.collectAsState()
    val deckPresets = remember(presets, deck.deck.id) { presets.filter { it.deckId == deck.deck.id } }

    sessionToPin?.let { session ->
        PinNamingDialog(
            defaultName = defaultSessionPinName(context, session.mode, sessionTileDeckName),
            onDismiss = { sessionToPin = null },
            onConfirm = { name -> sessionToPin = null; viewModel.pinSession(session, name) }
        )
    }

    presetForChangeDeck?.let { preset ->
        val presetTitleText = preset.name?.takeIf { it.isNotBlank() } ?: run {
            if (!sessionTileSetName.isNullOrBlank()) {
                if (sessionTileDeckName.isNotBlank()) "$sessionTileDeckName · $sessionTileSetName" else sessionTileSetName
            } else {
                sessionTileDeckName
            }
        }
        net.ericclark.studiare.screens.Dialogs.ChangePresetDeckDialog(
            decks = allDecksState,
            initialSelectedDeckId = preset.deckId,
            defaultPinName = presetTitleText,
            onDismiss = { presetForChangeDeck = null },
            onStartSession = { newDeckId ->
                presetForChangeDeck = null
                allDecksState.find { it.deck.id == newDeckId }?.let { newDeck ->
                    viewModel.startSessionFromPreset(preset, newDeck) { navController.navigate(studyRouteFor(preset.sessionMode)) }
                }
            },
            onSave = { newDeckId -> presetForChangeDeck = null; viewModel.updatePresetDeck(preset, newDeckId) },
            onPinAsNew = { newDeckId, name -> presetForChangeDeck = null; viewModel.pinPresetWithNewDeck(preset, newDeckId, name) },
            onUnpin = { presetForChangeDeck = null; showUnpinPresetDialog = preset }
        )
    }
    val navigateUp = {
        if (isPane) {
            viewModel.closePane("study:${deck.deck.id}")
        } else {
            val parentId = deck.deck.parentDeckId
            if (parentId == null) {
                // It's a top-level deck, go back to Home
                navController.navigate("deckList") { popUpTo(0) }
            } else {
                // It's a set, go back to its parent's Set Manager
                navController.navigate("setManager/$parentId") {
                    popUpTo("setManager/$parentId") { inclusive = true }
                }
            }
        }
    }

    BackHandler(enabled = !isPane, onBack = navigateUp)

    val sessionsSortTabLabel = getText(R.string.sessions_sort_tab_label)
    if (isPane) {
        // Keyed on activeSessions.isNotEmpty() too (not just the deck name) so the overflow menu
        // in `actions` appears/disappears correctly as sessions are created or deleted, instead of
        // freezing at whatever it was when this effect last ran.
        LaunchedEffect(deck.deck.name, activeSessions.isNotEmpty()) {
            onChromeChanged(PaneChrome(
                title = { Text(deck.deck.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                suppressShortcutsButton = true,
                screenId = ShortcutScreen.STUDY_HUB,
                sortContent = studyHubSortContent,
                sortTabLabel = sessionsSortTabLabel
            ))
        }
    }

    val paneContent: @Composable (PaddingValues) -> Unit = { padding ->
        val focusRequester = remember { FocusRequester() }
        val localKeyDispatcher = remember { TileGridKeyDispatcher() }
        val effectiveKeyDispatcher = externalKeyDispatcher ?: localKeyDispatcher
        val reducedMotion = LocalReducedMotion.current
        val lazyListState = rememberLazyListState()
        var focusTarget by remember { mutableStateOf<StudyHubFocusTarget?>(null) }
        var focusedCategoryIndex by remember { mutableStateOf<Int?>(null) }
        var openMenuSessionId by remember { mutableStateOf<String?>(null) }
        var openMenuPresetId by remember { mutableStateOf<String?>(null) }
        var flatGridColumns by remember { mutableIntStateOf(1) }
        var suppressQuickStartKeyUp by remember { mutableStateOf<Key?>(null) }

        val remaps = LocalShortcutRemaps.current
        val startLearnKey = resolveShortcutKey(remaps, "study_hub.start_learn", Key.L)
        val startStudyKey = resolveShortcutKey(remaps, "study_hub.start_study", Key.P)
        val startQuizKey = resolveShortcutKey(remaps, "study_hub.start_quiz", Key.Q)
        val startGameKey = resolveShortcutKey(remaps, "study_hub.start_game", Key.G)
        val startSpacedRepKey = resolveShortcutKey(remaps, "study_hub.start_spaced_repetition", Key.S)

        val onResumeSession: (ActiveSession) -> Unit = { session ->
            val route = studyRouteFor(session.mode)
            pendingSessionId = session.id
            pendingNavigationRoute = route
            viewModel.resumeStudySession(session)
        }
        val onCopySession: (ActiveSession) -> Unit = { session -> viewModel.copySession(session) }
        val onRestartSession: (ActiveSession) -> Unit = { session -> showRestartDialog = session }
        val onDeleteSession: (ActiveSession) -> Unit = { session -> showDeleteDialog = session }
        val onPinSession: (ActiveSession, String) -> Unit = { session, name -> viewModel.pinSession(session, name) }
        val onUnpinSession: (ActiveSession) -> Unit = { session -> viewModel.unpinSession(session) }
        val onRenameSession: (ActiveSession, String?) -> Unit = { session, name -> viewModel.renameSession(session, name) }
        val triggerPinSession: (ActiveSession) -> Unit = { session ->
            when {
                session.isPinned -> viewModel.unpinSession(session)
                !session.name.isNullOrBlank() -> viewModel.pinSession(session, session.name)
                else -> sessionToPin = session
            }
        }

        // Non-empty mode-sections per category, in the user's chosen mode order.
        fun sectionsFor(category: StudyCategory): List<SessionSection> {
            val nonEmpty = sections.filter { it.category == category }.filter { (groupedSessions[it.key] ?: emptyList()).isNotEmpty() }
            return if (useCustomModeOrder) {
                val order = customModeOrder[category].orEmpty()
                nonEmpty.sortedBy { section -> order.indexOf(section.key).let { if (it < 0) Int.MAX_VALUE else it } }
            } else {
                sortedSections(nonEmpty, modeSortMode, modeSortDirection, groupedSessions)
            }
        }

        val sessionsByCategory = categoryOrder.associateWith { category -> sectionsFor(category).flatMap { groupedSessions[it.key] ?: emptyList() } }
        val categoriesToShow = (
            if (useCustomCategoryOrder) customCategoryOrder.filter { it in categoryOrder }
            else sortedCategories(categoryOrder, categorySortMode, categorySortDirection, sessionsByCategory, context)
        ).filter { (sessionsByCategory[it] ?: emptyList()).isNotEmpty() }

        val firstVisibleSessionId = categoriesToShow
            .firstNotNullOfOrNull { cat -> sessionsByCategory[cat]?.firstOrNull()?.id }

        val hasVisiblePresets = deckPresets.isNotEmpty() && presetPosition != PresetPosition.HIDE
        val hubContentReady = transitionSettled && isDataLoaded && sessionsLoaded

        // Build the exact visible tile rows and corresponding LazyColumn item indices so arrow
        // navigation and vertical auto-scrolling stay in lockstep across all 4 layout modes.
        val visibleRowsAndIndices = remember(
            activeSessions,
            deckPresets,
            presetPosition,
            groupByCategory,
            groupByMode,
            categoriesToShow,
            groupedSessions,
            expandedStates,
            flatGridColumns,
            useCustomModeOrder,
            customModeOrder,
            modeSortMode,
            modeSortDirection
        ) {
            val rows = mutableListOf<List<StudyHubFocusTarget>>()
            val lazyIndexByTarget = mutableMapOf<StudyHubFocusTarget, Int>()
            if (activeSessions.isEmpty()) {
                if (hasVisiblePresets) {
                    rows.add(deckPresets.map { StudyHubFocusTarget.Preset(it.id) })
                }
            } else {
                var lazyIdx = 0
                fun addPresetsRow() {
                    if (hasVisiblePresets) {
                        lazyIdx++ // PresetSectionHeader
                        val carouselIdx = lazyIdx++
                        val row = deckPresets.map { StudyHubFocusTarget.Preset(it.id) }
                        rows.add(row)
                        row.forEach { lazyIndexByTarget[it] = carouselIdx }
                    }
                }
                if (presetPosition != PresetPosition.LAST) addPresetsRow()
                if (groupByCategory) {
                    categoriesToShow.forEach { category ->
                        val orderedSections = sectionsFor(category)
                        val isCategoryExpanded = expandedStates["category:${category.name}"] ?: true
                        lazyIdx++ // categoryHeaderItem
                        if (isCategoryExpanded) {
                            if (groupByMode) {
                                orderedSections.forEach { section ->
                                    val sessionsInSection = groupedSessions[section.key] ?: emptyList()
                                    val isExpanded = expandedStates[section.key] ?: true
                                    lazyIdx++ // modeHeaderItem
                                    val carouselIdx = lazyIdx++ // carouselItem (always emitted with AnimatedVisibility)
                                    if (isExpanded && sessionsInSection.isNotEmpty()) {
                                        val row = sessionsInSection.map { StudyHubFocusTarget.Session(it.id) }
                                        rows.add(row)
                                        row.forEach { lazyIndexByTarget[it] = carouselIdx }
                                    }
                                }
                            } else {
                                val merged = orderedSections.flatMap { groupedSessions[it.key] ?: emptyList() }
                                val carouselIdx = lazyIdx++
                                if (merged.isNotEmpty()) {
                                    val row = merged.map { StudyHubFocusTarget.Session(it.id) }
                                    rows.add(row)
                                    row.forEach { lazyIndexByTarget[it] = carouselIdx }
                                }
                            }
                        }
                    }
                } else if (groupByMode) {
                    categoriesToShow.forEach { category ->
                        sectionsFor(category).forEach { section ->
                            val sessionsInSection = groupedSessions[section.key] ?: emptyList()
                            val isExpanded = expandedStates[section.key] ?: true
                            lazyIdx++ // modeHeaderItem
                            val carouselIdx = lazyIdx++
                            if (isExpanded && sessionsInSection.isNotEmpty()) {
                                val row = sessionsInSection.map { StudyHubFocusTarget.Session(it.id) }
                                rows.add(row)
                                row.forEach { lazyIndexByTarget[it] = carouselIdx }
                            }
                        }
                    }
                } else {
                    val merged = categoriesToShow.flatMap { category -> sectionsFor(category).flatMap { groupedSessions[it.key] ?: emptyList() } }
                    val gridIdx = lazyIdx++
                    if (merged.isNotEmpty()) {
                        val cols = flatGridColumns.coerceAtLeast(1)
                        merged.map { StudyHubFocusTarget.Session(it.id) }.chunked(cols).forEach { chunk ->
                            rows.add(chunk)
                            chunk.forEach { lazyIndexByTarget[it] = gridIdx }
                        }
                    }
                }
                if (presetPosition == PresetPosition.LAST) addPresetsRow()
            }
            rows to lazyIndexByTarget
        }
        val visibleRows = visibleRowsAndIndices.first
        val lazyIndexByTarget = visibleRowsAndIndices.second
        val flatVisibleTargets = remember(visibleRows) { visibleRows.flatten() }

        LaunchedEffect(isKeyboardPaneActive) {
            if (!isKeyboardPaneActive) {
                focusTarget = null
                focusedCategoryIndex = null
                openMenuSessionId = null
                openMenuPresetId = null
            }
        }

        // Auto-focus first tile when pushed via keyboard Enter in 2-column split.
        var didAutoFocus by remember(deck.deck.id) { mutableStateOf(false) }
        LaunchedEffect(autoFocusOnMount, hubContentReady, isKeyboardPaneActive, visibleRows) {
            if (autoFocusOnMount && !didAutoFocus && hubContentReady && isKeyboardPaneActive && visibleRows.isNotEmpty()) {
                didAutoFocus = true
                focusTarget = visibleRows.first().firstOrNull()
            }
        }

        // Keep focus valid when sessions/presets change or sections collapse.
        LaunchedEffect(flatVisibleTargets) {
            if (flatVisibleTargets.isNotEmpty()) {
                focusedCategoryIndex = null
            }
            val cur = focusTarget ?: return@LaunchedEffect
            if (cur !in flatVisibleTargets) {
                focusTarget = null
            }
        }

        // Scroll outer LazyColumn to keep the focused carousel/grid visible.
        LaunchedEffect(focusTarget, lazyIndexByTarget) {
            val target = focusTarget ?: return@LaunchedEffect
            val itemIdx = lazyIndexByTarget[target] ?: return@LaunchedEffect
            val isVisible = lazyListState.layoutInfo.visibleItemsInfo.any { it.index == itemIdx }
            if (!isVisible) {
                if (reducedMotion) lazyListState.scrollToItem(itemIdx)
                else lazyListState.animateScrollToItem(itemIdx)
            }
        }

        val sessionById = remember(activeSessions) { activeSessions.associateBy { it.id } }
        val presetById = remember(deckPresets) { deckPresets.associateBy { it.id } }
        val latestRows = rememberUpdatedState(visibleRows)
        val latestFlatTargets = rememberUpdatedState(flatVisibleTargets)
        val latestSessionById = rememberUpdatedState(sessionById)
        val latestPresetById = rememberUpdatedState(presetById)
        val latestPaneActive = rememberUpdatedState(isKeyboardPaneActive)
        val latestMoveLeftOut = rememberUpdatedState(onMoveFocusLeftOut)
        val latestStartKeys = rememberUpdatedState(
            listOf(startLearnKey, startStudyKey, startQuizKey, startGameKey, startSpacedRepKey)
        )

        DisposableEffect(effectiveKeyDispatcher) {
            val owner = Any()
            effectiveKeyDispatcher.register(
                owner = owner,
                onActivateFocus = {
                    val first = latestRows.value.firstOrNull()?.firstOrNull()
                    if (first != null) {
                        openMenuSessionId = null
                        openMenuPresetId = null
                        focusedCategoryIndex = null
                        focusTarget = first
                    } else {
                        openMenuSessionId = null
                        openMenuPresetId = null
                        focusTarget = null
                        focusedCategoryIndex = 0
                    }
                },
                onClearFocus = {
                    focusTarget = null
                    focusedCategoryIndex = null
                    openMenuSessionId = null
                    openMenuPresetId = null
                },
                onKeyEvent = handler@{ event ->
                    if (!latestPaneActive.value) return@handler false
                    if (DialogTracker.openCount.intValue > 0 || studyHubSheetTab != null) return@handler false
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@handler false

                    if (event.type == KeyEventType.KeyUp) {
                        if (suppressQuickStartKeyUp == event.key) {
                            suppressQuickStartKeyUp = null
                            return@handler true
                        }
                        return@handler when (event.key) {
                            Key.Backspace -> { navigateUp(); true }
                            else -> false
                        }
                    }

                    if (event.type != KeyEventType.KeyDown) return@handler false

                    if (event.key == Key.Tab) return@handler true

                    if (event.key == Key.Escape) {
                        return@handler when {
                            openMenuSessionId != null -> { openMenuSessionId = null; true }
                            openMenuPresetId != null -> { openMenuPresetId = null; true }
                            focusTarget != null -> { focusTarget = null; true }
                            focusedCategoryIndex != null -> { focusedCategoryIndex = null; true }
                            else -> false
                        }
                    }
                    if (openMenuSessionId != null || openMenuPresetId != null) return@handler false

                    val navDir = when (event.key) {
                        Key.DirectionLeft -> TileNavDirection.LEFT
                        Key.DirectionRight -> TileNavDirection.RIGHT
                        Key.DirectionUp -> TileNavDirection.UP
                        Key.DirectionDown -> TileNavDirection.DOWN
                        else -> null
                    }
                    if (navDir != null) {
                        if (latestFlatTargets.value.isEmpty()) {
                            when (navDir) {
                                TileNavDirection.DOWN -> {
                                    focusedCategoryIndex = ((focusedCategoryIndex ?: -1) + 1).coerceAtMost(4)
                                }
                                TileNavDirection.UP -> {
                                    focusedCategoryIndex = if (focusedCategoryIndex == null) 4 else (focusedCategoryIndex!! - 1).coerceAtLeast(0)
                                }
                                TileNavDirection.LEFT -> {
                                    val moveOut = latestMoveLeftOut.value
                                    if (moveOut != null) {
                                        focusedCategoryIndex = null
                                        moveOut()
                                    }
                                }
                                TileNavDirection.RIGHT -> Unit
                            }
                            return@handler true
                        }
                        when (val step = stepStudyHubFocus(focusTarget, navDir, latestRows.value)) {
                            is StudyHubNavResult.MoveTo -> focusTarget = step.target
                            StudyHubNavResult.BoundaryLeft -> {
                                val moveOut = latestMoveLeftOut.value
                                if (moveOut != null) {
                                    focusTarget = null
                                    moveOut()
                                }
                            }
                            StudyHubNavResult.Stay -> Unit
                        }
                        return@handler true
                    }

                    if (latestFlatTargets.value.isEmpty() && focusedCategoryIndex != null &&
                        (event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Spacebar)
                    ) {
                        val cat = when (focusedCategoryIndex) {
                            0 -> StudyCategory.LEARN
                            1 -> StudyCategory.PRACTICE
                            2 -> StudyCategory.QUIZ
                            3 -> StudyCategory.GAMES
                            else -> StudyCategory.GUIDED
                        }
                        navigateToCreateSession(cat)
                        return@handler true
                    }

                    val digitIndex = when (event.key) {
                        Key.One, Key.NumPad1 -> 0
                        Key.Two, Key.NumPad2 -> 1
                        Key.Three, Key.NumPad3 -> 2
                        Key.Four, Key.NumPad4 -> 3
                        Key.Five, Key.NumPad5 -> 4
                        Key.Six, Key.NumPad6 -> 5
                        Key.Seven, Key.NumPad7 -> 6
                        Key.Eight, Key.NumPad8 -> 7
                        Key.Nine, Key.NumPad9 -> 8
                        else -> -1
                    }
                    if (digitIndex in latestFlatTargets.value.indices) {
                        val picked = latestFlatTargets.value[digitIndex]
                        if (focusTarget == picked) {
                            when (picked) {
                                is StudyHubFocusTarget.Session -> latestSessionById.value[picked.sessionId]?.let(onResumeSession)
                                is StudyHubFocusTarget.Preset -> latestPresetById.value[picked.presetId]?.let { preset ->
                                    viewModel.startSessionFromPreset(preset, deck) { navController.navigate(studyRouteFor(preset.sessionMode)) }
                                }
                            }
                        } else {
                            focusTarget = picked
                        }
                        return@handler true
                    } else if (latestFlatTargets.value.isEmpty() && digitIndex in 0..4) {
                        val cat = when (digitIndex) {
                            0 -> StudyCategory.LEARN
                            1 -> StudyCategory.PRACTICE
                            2 -> StudyCategory.QUIZ
                            3 -> StudyCategory.GAMES
                            else -> StudyCategory.GUIDED
                        }
                        navigateToCreateSession(cat)
                        return@handler true
                    }

                    val active = focusTarget ?: return@handler false
                    when (active) {
                        is StudyHubFocusTarget.Session -> {
                            val session = latestSessionById.value[active.sessionId] ?: return@handler false
                            val key = "session-${session.id}"
                            when (event.key) {
                                Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                                    if (selection.inSelectionMode) selection.toggle(key)
                                    else onResumeSession(session)
                                    true
                                }
                                Key.I -> { sessionForInfo = session; true }
                                Key.C -> { onCopySession(session); true }
                                Key.R -> { onRestartSession(session); true }
                                Key.E -> { sessionToRename = session; true }
                                Key.P -> {
                                    suppressQuickStartKeyUp = Key.P
                                    triggerPinSession(session)
                                    true
                                }
                                Key.D, Key.Delete -> { onDeleteSession(session); true }
                                Key.M -> { openMenuSessionId = session.id; true }
                                Key.X -> {
                                    if (selection.inSelectionMode) selection.toggle(key)
                                    else selection.enterWith(key)
                                    true
                                }
                                else -> false
                            }
                        }
                        is StudyHubFocusTarget.Preset -> {
                            val preset = latestPresetById.value[active.presetId] ?: return@handler false
                            val key = "preset-${preset.id}"
                            when (event.key) {
                                Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                                    if (selection.inSelectionMode) selection.toggle(key)
                                    else viewModel.startSessionFromPreset(preset, deck) {
                                        navController.navigate(studyRouteFor(preset.sessionMode))
                                    }
                                    true
                                }
                                Key.E -> { presetToRename = preset; true }
                                Key.R -> { viewModel.requestCreateSession(deck, preset.displayCategory(), preset.id); true }
                                Key.C -> { presetForChangeDeck = preset; true }
                                Key.P -> {
                                    suppressQuickStartKeyUp = Key.P
                                    showUnpinPresetDialog = preset
                                    true
                                }
                                Key.D, Key.Delete -> { showUnpinPresetDialog = preset; true }
                                Key.M -> { openMenuPresetId = preset.id; true }
                                Key.X -> {
                                    if (selection.inSelectionMode) selection.toggle(key)
                                    else selection.enterWith(key)
                                    true
                                }
                                else -> false
                            }
                        }
                    }
                }
            )
            onDispose {
                effectiveKeyDispatcher.unregister(owner)
            }
        }

        val dockedSheetHasFocus = net.ericclark.studiare.LocalDockedSheetHasFocus.current
        val visibleFocusTarget = if (dockedSheetHasFocus) null else focusTarget
        val focusedSessionId = (visibleFocusTarget as? StudyHubFocusTarget.Session)?.sessionId
        val focusedPresetId = (visibleFocusTarget as? StudyHubFocusTarget.Preset)?.presetId

        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .clearKeyboardFocusOnPointerDown { effectiveKeyDispatcher.clearFocus() }
                .let { if (!isPane) it.autoFocusable(focusRequester) else it }
                .onPreviewKeyEvent { event ->
                    if (!isPane && !dockedSheetHasFocus) {
                        if (localKeyDispatcher.dispatch(event)) {
                            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                                EscapeKeyGuard.suppressNextKeyUp = true
                            }
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                }
        ) {

            val seenInAppTipGroups by viewModel.seenInAppTipGroups.collectAsState()
            val showPresetTip = seenInAppTipGroups != null &&
                hubContentReady &&
                !selection.inSelectionMode &&
                hasVisiblePresets &&
                "study_hub_preset_menu" !in (seenInAppTipGroups ?: emptySet())
            val showSessionTip = seenInAppTipGroups != null &&
                hubContentReady &&
                !selection.inSelectionMode &&
                !showPresetTip &&
                activeSessions.isNotEmpty() &&
                "study_hub_session_menu" !in (seenInAppTipGroups ?: emptySet())
            val studyHubCoachTipController = when {
                showPresetTip -> net.ericclark.studiare.screens.UI_Components.CoachTipController(
                    steps = listOf(
                        net.ericclark.studiare.screens.UI_Components.CoachTipStep(
                            id = "study_hub_preset_menu",
                            title = getText(R.string.tip_study_hub_preset_title),
                            body = getText(R.string.tip_study_hub_preset_body)
                        )
                    ),
                    activeStepIndex = 0,
                    onPrevious = {},
                    onNext = { viewModel.markInAppTipGroupSeen("study_hub_preset_menu") },
                    onDismissAll = { viewModel.dismissAllInAppTips() },
                    onDismissOutside = { viewModel.markInAppTipGroupSeen("study_hub_preset_menu") }
                )
                showSessionTip -> net.ericclark.studiare.screens.UI_Components.CoachTipController(
                    steps = listOf(
                        net.ericclark.studiare.screens.UI_Components.CoachTipStep(
                            id = "study_hub_session_menu",
                            title = getText(R.string.tip_study_hub_session_title),
                            body = getText(R.string.tip_study_hub_session_body)
                        )
                    ),
                    activeStepIndex = 0,
                    onPrevious = {},
                    onNext = { viewModel.markInAppTipGroupSeen("study_hub_session_menu") },
                    onDismissAll = { viewModel.dismissAllInAppTips() },
                    onDismissOutside = { viewModel.markInAppTipGroupSeen("study_hub_session_menu") }
                )
                else -> null
            }

            // --- STATE SWITCHER: Handles Loading, Empty, and Populated Lists ---
            AnimatedContent(
                targetState = when {
                    !transitionSettled || !isDataLoaded || !sessionsLoaded -> 0 // STATE 0: Loading
                    activeSessions.isEmpty() -> 1                  // STATE 1: Empty
                    else -> 2                                         // STATE 2: Populated
                },
                transitionSpec = {
                    // Pure fade, no expand/shrink — this was the actual source of "sessions slide
                    // in from the top": switching from STATE 0 (Loading) to STATE 2 (Populated)
                    // played an 800ms expandVertically/shrinkVertically here, which reads as a
                    // vertical slide/reveal, not Android's fade-through standard (see
                    // MainActivity.kt's NavHost comment). Matches that same pure-fade timing.
                    fadeIn(animationSpec = androidx.compose.animation.core.tween(300)).togetherWith(
                        fadeOut(animationSpec = androidx.compose.animation.core.tween(200))
                    )
                },
                label = "sessionsScreenTransition"
            ) { targetState ->
                when (targetState) {
                    0 -> {
                        // STATE 0: Loading. isLoading is read live here (not frozen per-branch), so the
                        // spinner hides immediately once data arrives even during AnimatedContent's own
                        // exit transition, instead of lingering for its length.
                        DelayedLoadingIndicator(isLoading = !transitionSettled || !isDataLoaded || !sessionsLoaded)
                    }
                    1 -> {
                        // STATE 1: Empty State — the preset carousel still shows here (decision D:
                        // presets are most useful exactly when there's nothing in progress yet),
                        // composing nothing extra when this deck has none (or "Preset position" is
                        // set to Hide — same sort-dialog setting the populated list below honors).
                        @Composable
                        fun EmptyStatePresets() {
                            if (deckPresets.isNotEmpty() && presetPosition != PresetPosition.HIDE) {
                                PresetSectionHeader()
                                PresetCarousel(
                                    presets = deckPresets,
                                    deckName = sessionTileDeckName,
                                    setName = sessionTileSetName,
                                    decks = allDecksState,
                                    onCreateSession = { preset -> viewModel.startSessionFromPreset(preset, deck) { navController.navigate(studyRouteFor(preset.sessionMode)) } },
                                    onEditSettings = { preset -> viewModel.requestCreateSession(deck, preset.displayCategory(), preset.id) },
                                    onUnpin = { preset -> showUnpinPresetDialog = preset },
                                    onRename = { preset, newName -> viewModel.renamePreset(preset, newName) },
                                    onChangeDeckStartSession = { preset, newDeckId ->
                                        allDecksState.find { it.deck.id == newDeckId }?.let { newDeck ->
                                            viewModel.startSessionFromPreset(preset, newDeck) { navController.navigate(studyRouteFor(preset.sessionMode)) }
                                        }
                                    },
                                    onChangeDeckSave = { preset, newDeckId -> viewModel.updatePresetDeck(preset, newDeckId) },
                                    onChangeDeckPinAsNew = { preset, newDeckId, name -> viewModel.pinPresetWithNewDeck(preset, newDeckId, name) },
                                    modifier = Modifier.padding(dimensions.paddingMedium),
                                    selection = selection,
                                    focusedPresetId = focusedPresetId,
                                    openMenuPresetId = openMenuPresetId,
                                    onPresetMenuExpandedChange = { id, open -> openMenuPresetId = if (open) id else null },
                                    onRenamePresetRequest = { presetToRename = it },
                                    onChangeDeckPresetRequest = { presetForChangeDeck = it },
                                    coachTipController = studyHubCoachTipController
                                )
                            }
                        }

                        Column(modifier = Modifier.fillMaxSize()) {
                            if (presetPosition != PresetPosition.LAST) EmptyStatePresets()
                            CategoryPickerContent(
                                title = getText(R.string.no_active_sessions),
                                subtitle = getText(R.string.no_active_sessions_description),
                                onCategorySelected = { category -> navigateToCreateSession(category) },
                                onGuidedSelected = { navigateToCreateSession(StudyCategory.GUIDED) },
                                enableNumberShortcuts = isKeyboardPaneActive && !hasVisiblePresets,
                                focusedCategoryIndex = if (isKeyboardPaneActive && !dockedSheetHasFocus) focusedCategoryIndex else null,
                                modifier = Modifier.weight(1f)
                            )
                            if (presetPosition == PresetPosition.LAST) EmptyStatePresets()
                        }
                    }
                    2 -> {
                        // STATE 2: Populated List
                        fun LazyListScope.categoryHeaderItem(category: StudyCategory, isExpanded: Boolean, totalSessions: Int) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(dimensions.cornerRadiusSmall))
                                        .clickable {
                                            expandedStates = expandedStates + ("category:${category.name}" to !isExpanded)
                                        }
                                        .padding(horizontal = dimensions.paddingSmall),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        // Was headlineMedium/bold — now the mode header's old text
                                        // style (the two swapped: mode headers took on the Pinned
                                        // tab's SectionHeader look, so category headers took on
                                        // mode headers' previous one), with the same chevron/
                                        // collapse/count behavior this header already had.
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = categoryIcon(category),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = category.asString(),
                                                style = MaterialTheme.typography.headlineSmall
                                            )
                                        }
                                        if (!isExpanded) {
                                            Text(
                                                text = "$totalSessions Sessions",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    val iconRotation by animateFloatAsState(
                                        targetValue = if (isExpanded) 180f else 0f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                                        label = "categoryChevronRotation"
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                                        modifier = Modifier.graphicsLayer { rotationZ = iconRotation }
                                    )
                                }
                            }
                        }

                        fun LazyListScope.modeHeaderItem(section: SessionSection, isExpanded: Boolean, sessionCount: Int) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(dimensions.cornerRadiusSmall))
                                        .clickable {
                                            expandedStates = expandedStates + (section.key to !isExpanded)
                                        }
                                        .padding(vertical = dimensions.paddingSmall, horizontal = dimensions.paddingSmall),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        // Section titles no longer carry a "- Practice"/"- Quiz" suffix
                                        // (the category header above already says "Practice"/"Quiz").
                                        val modeTitle = section.title
                                        // Same text style as the Pinned tab's own section headers
                                        // (SectionHeader, PinnedScreen.kt) — chevron/collapse/count
                                        // behavior unchanged, just restyled per the user's request.
                                        Text(
                                            text = modeTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (!isExpanded) {
                                            Text(
                                                text = "$sessionCount Sessions",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    val iconRotation by animateFloatAsState(
                                        targetValue = if (isExpanded) 180f else 0f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                                        label = "chevronRotation"
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                                        modifier = Modifier.graphicsLayer { rotationZ = iconRotation }
                                    )
                                }
                            }
                        }

                        fun LazyListScope.carouselItem(sessions: List<ActiveSession>, showModeLabel: Boolean, showCategoryIcon: Boolean, animatedVisible: Boolean? = null) {
                            item {
                                if (animatedVisible != null) {
                                    AnimatedVisibility(visible = animatedVisible) {
                                        SessionTileCarousel(
                                            sessions = sessions,
                                            deck = deck,
                                            deckName = sessionTileDeckName,
                                            setName = sessionTileSetName,
                                            showModeName = showModeLabel,
                                            showCategoryNameIcon = showCategoryIcon,
                                            onResume = onResumeSession,
                                            onCopy = onCopySession,
                                            onRestart = onRestartSession,
                                            onDelete = onDeleteSession,
                                            onPin = onPinSession,
                                            onUnpin = onUnpinSession,
                                            onRename = onRenameSession,
                                            selection = selection,
                                            focusedSessionId = focusedSessionId,
                                            openMenuSessionId = openMenuSessionId,
                                            onSessionMenuExpandedChange = { id, open -> openMenuSessionId = if (open) id else null },
                                            onShowSessionInfoRequest = { sessionForInfo = it },
                                            onRenameSessionRequest = { sessionToRename = it },
                                            onPinSessionRequest = triggerPinSession,
                                            coachTipController = studyHubCoachTipController,
                                            anchorSessionId = firstVisibleSessionId
                                        )
                                    }
                                } else {
                                    SessionTileCarousel(
                                        sessions = sessions,
                                        deck = deck,
                                        deckName = sessionTileDeckName,
                                        setName = sessionTileSetName,
                                        showModeName = showModeLabel,
                                        showCategoryNameIcon = showCategoryIcon,
                                        onResume = onResumeSession,
                                        onCopy = onCopySession,
                                        onRestart = onRestartSession,
                                        onDelete = onDeleteSession,
                                        onPin = onPinSession,
                                        onUnpin = onUnpinSession,
                                        onRename = onRenameSession,
                                        selection = selection,
                                        focusedSessionId = focusedSessionId,
                                        openMenuSessionId = openMenuSessionId,
                                        onSessionMenuExpandedChange = { id, open -> openMenuSessionId = if (open) id else null },
                                        onShowSessionInfoRequest = { sessionForInfo = it },
                                        onRenameSessionRequest = { sessionToRename = it },
                                        onPinSessionRequest = triggerPinSession,
                                        coachTipController = studyHubCoachTipController,
                                        anchorSessionId = firstVisibleSessionId
                                    )
                                }
                            }
                        }

                        fun LazyListScope.gridItem(sessions: List<ActiveSession>, showModeLabel: Boolean, showCategoryIcon: Boolean) {
                            item {
                                SessionTileGrid(
                                    sessions = sessions,
                                    deck = deck,
                                    deckName = sessionTileDeckName,
                                    setName = sessionTileSetName,
                                    showModeName = showModeLabel,
                                    showCategoryNameIcon = showCategoryIcon,
                                    onResume = onResumeSession,
                                    onCopy = onCopySession,
                                    onRestart = onRestartSession,
                                    onDelete = onDeleteSession,
                                    onPin = onPinSession,
                                    onUnpin = onUnpinSession,
                                    onRename = onRenameSession,
                                    selection = selection,
                                    focusedSessionId = focusedSessionId,
                                    openMenuSessionId = openMenuSessionId,
                                    onSessionMenuExpandedChange = { id, open -> openMenuSessionId = if (open) id else null },
                                    onShowSessionInfoRequest = { sessionForInfo = it },
                                    onRenameSessionRequest = { sessionToRename = it },
                                    onPinSessionRequest = triggerPinSession,
                                    onColumnsChanged = { cols -> if (flatGridColumns != cols) flatGridColumns = cols },
                                    coachTipController = studyHubCoachTipController,
                                    anchorSessionId = firstVisibleSessionId
                                )
                            }
                        }

                        // "Preset position" (sort dialog) - Hide drops the carousel entirely; First/Last
                        // just move this same pair of items to the top or bottom of the LazyColumn.
                        fun LazyListScope.presetItems() {
                            if (deckPresets.isNotEmpty() && presetPosition != PresetPosition.HIDE) {
                                item { PresetSectionHeader() }
                                item {
                                    PresetCarousel(
                                        presets = deckPresets,
                                        deckName = sessionTileDeckName,
                                        setName = sessionTileSetName,
                                        decks = allDecksState,
                                        onCreateSession = { preset -> viewModel.startSessionFromPreset(preset, deck) { navController.navigate(studyRouteFor(preset.sessionMode)) } },
                                        onEditSettings = { preset -> viewModel.requestCreateSession(deck, preset.displayCategory(), preset.id) },
                                        onUnpin = { preset -> showUnpinPresetDialog = preset },
                                        onRename = { preset, newName -> viewModel.renamePreset(preset, newName) },
                                        onChangeDeckStartSession = { preset, newDeckId ->
                                            allDecksState.find { it.deck.id == newDeckId }?.let { newDeck ->
                                                viewModel.startSessionFromPreset(preset, newDeck) { navController.navigate(studyRouteFor(preset.sessionMode)) }
                                            }
                                        },
                                        onChangeDeckSave = { preset, newDeckId -> viewModel.updatePresetDeck(preset, newDeckId) },
                                        onChangeDeckPinAsNew = { preset, newDeckId, name -> viewModel.pinPresetWithNewDeck(preset, newDeckId, name) },
                                        selection = selection,
                                        focusedPresetId = focusedPresetId,
                                        openMenuPresetId = openMenuPresetId,
                                        onPresetMenuExpandedChange = { id, open -> openMenuPresetId = if (open) id else null },
                                        onRenamePresetRequest = { presetToRename = it },
                                        onChangeDeckPresetRequest = { presetForChangeDeck = it },
                                        coachTipController = studyHubCoachTipController
                                    )
                                }
                            }
                        }

                        LazyColumn(
                            state = lazyListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = dimensions.paddingMedium,
                                top = dimensions.paddingMedium,
                                end = dimensions.paddingMedium,
                                bottom = 80.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                        ) {
                            if (presetPosition != PresetPosition.LAST) presetItems()
                            if (groupByCategory) {
                                categoriesToShow.forEach { category ->
                                    val orderedSections = sectionsFor(category)
                                    val totalSessionsInCategory = orderedSections.sumOf { (groupedSessions[it.key] ?: emptyList()).size }
                                    val isCategoryExpanded = expandedStates["category:${category.name}"] ?: true
                                    categoryHeaderItem(category, isCategoryExpanded, totalSessionsInCategory)

                                    if (isCategoryExpanded) {
                                        if (groupByMode) {
                                            // Case 1: nested category > mode > tiles (today's behavior).
                                            orderedSections.forEach { section ->
                                                val sessionsInSection = groupedSessions[section.key] ?: emptyList()
                                                val isExpanded = expandedStates[section.key] ?: true
                                                modeHeaderItem(section, isExpanded, sessionsInSection.size)
                                                carouselItem(sessionsInSection, showModeLabel = false, showCategoryIcon = false, animatedVisible = isExpanded)
                                            }
                                        } else {
                                            // Case 2: category header stays, modes flattened into one
                                            // carousel (mode-sort groups same-mode tiles together).
                                            val merged = orderedSections.flatMap { groupedSessions[it.key] ?: emptyList() }
                                            carouselItem(merged, showModeLabel = true, showCategoryIcon = false)
                                        }
                                    }
                                }
                            } else if (groupByMode) {
                                // Case 3: no category headers; mode-section blocks render flat,
                                // ordered by category-sort then mode-sort so same-category modes
                                // stay adjacent even without a wrapping header.
                                categoriesToShow.forEach { category ->
                                    sectionsFor(category).forEach { section ->
                                        val sessionsInSection = groupedSessions[section.key] ?: emptyList()
                                        val isExpanded = expandedStates[section.key] ?: true
                                        modeHeaderItem(section, isExpanded, sessionsInSection.size)
                                        // The mode header still fully identifies the mode, but with no
                                        // category header, the category icon is the only remaining clue
                                        // to which category this mode belongs to.
                                        carouselItem(sessionsInSection, showModeLabel = false, showCategoryIcon = true, animatedVisible = isExpanded)
                                    }
                                }
                            } else {
                                // Case 4: no headers at all — one fully flat grid (not a scrolling
                                // carousel, since there's no mode/category grouping left to browse by),
                                // ordered by category-sort → mode-sort → tile-sort (already applied
                                // per-section).
                                val merged = categoriesToShow.flatMap { category -> sectionsFor(category).flatMap { groupedSessions[it.key] ?: emptyList() } }
                                gridItem(merged, showModeLabel = true, showCategoryIcon = true)
                            }
                            if (presetPosition == PresetPosition.LAST) presetItems()
                        }
                }
            }
            } // closes AnimatedContent's trailing lambda

            if (selection.inSelectionMode) {
                val selectedSessions = remember(selection.selected, activeSessions) {
                    activeSessions.filter { "session-${it.id}" in selection.selected }
                }
                val selectedPresets = remember(selection.selected, deckPresets) {
                    deckPresets.filter { "preset-${it.id}" in selection.selected }
                }
                val allVisibleKeys = remember(activeSessions, deckPresets) {
                    activeSessions.map { "session-${it.id}" }.toSet() + deckPresets.map { "preset-${it.id}" }.toSet()
                }
                val selectAll = net.ericclark.studiare.screens.UI_Components.SelectionAction(
                    id = "selectAll",
                    icon = Icons.Default.SelectAll,
                    label = getText(context, R.string.select_all),
                    onClick = { selection.toggleAllWithin(allVisibleKeys) }
                )
                val cardActions = remember(selection.selected, activeSessions, deckPresets) {
                    if (selection.selected.isEmpty()) {
                        listOf(selectAll)
                    } else {
                        // Sessions support the full set; a preset only supports "unpin" (which
                        // deletes it outright) — a mixed selection narrows to just that, the one
                        // concept both types share.
                        val onlyPresetsSelected = selectedSessions.isEmpty() && selectedPresets.isNotEmpty()
                        val sessionOnlyActions = if (onlyPresetsSelected) emptyList() else listOf(
                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                id = "copy",
                                icon = Icons.Default.ContentCopy,
                                label = getText(context, R.string.copy),
                                onClick = { selectedSessions.forEach { viewModel.copySession(it) }; selection.exit() }
                            ),
                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                id = "restart",
                                icon = Icons.Default.RestartAlt,
                                label = getText(context, R.string.restart),
                                onClick = { showBulkRestartDialog = selectedSessions }
                            ),
                            if (net.ericclark.studiare.screens.UI_Components.allSelectedHaveAttribute(selectedSessions) { it.isPinned }) {
                                net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                    id = "unpin",
                                    icon = Icons.Outlined.PushPin,
                                    label = getText(context, R.string.unpin),
                                    onClick = {
                                        selectedSessions.forEach { viewModel.unpinSession(it) }
                                        selectedPresets.forEach { viewModel.unpinPreset(it) }
                                        selection.exit()
                                    }
                                )
                            } else {
                                net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                    id = "pin",
                                    icon = Icons.Default.PushPin,
                                    label = getText(context, R.string.pin),
                                    onClick = { selectedSessions.forEach { viewModel.pinSession(it, it.name ?: "") } }
                                )
                            },

                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                id = "delete",
                                icon = Icons.Default.Delete,
                                label = getText(context, R.string.delete),
                                isDestructive = true,
                                onClick = { showBulkDeleteDialog = selectedSessions }
                            )
                        )
                        // Pin/unpin kept adjacent (see the roadmap plan's action-ordering
                        // convention, also followed by Decks/Set Manager's own bars) rather than
                        // separated by Delete. A preset-only/mixed selection still narrows to just
                        // "unpin" via the fallback below.
                        if (onlyPresetsSelected) {
                            listOf(
                                net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                    id = "unpin",
                                    icon = Icons.Outlined.PushPin,
                                    label = getText(context, R.string.unpin),
                                    onClick = {
                                        selectedSessions.forEach { viewModel.unpinSession(it) }
                                        selectedPresets.forEach { viewModel.unpinPreset(it) }
                                        selection.exit()
                                    }
                                )
                            ) + selectAll
                        } else {
                            sessionOnlyActions + selectAll
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .fillMaxWidth()
                        .padding(dimensions.paddingMedium),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                ) {
                    net.ericclark.studiare.screens.UI_Components.SelectionActionBar(
                        actions = cardActions,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        FloatingActionButton(
                            onClick = { selection.exit() },
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ) {
                            Icon(Icons.Default.Close, contentDescription = getText(R.string.cancel))
                        }
                        net.ericclark.studiare.screens.UI_Components.SelectionCountTile(
                            selectedCount = selection.selected.size,
                            totalCount = allVisibleKeys.size,
                            modifier = Modifier.align(Alignment.TopCenter).offset(y = (-32).dp)
                        )
                    }
                }
            } else {
            // --- FLOATING ACTION BUTTON: opens the full-page category picker directly ---
            // Axis-based expand/collapse from the bottom (where this FAB is anchored), not
            // scale — matches M3's Android enter/exit guidance. Exit uses the fast spec so the
            // FAB clears quickly instead of cross-fading at full duration.
            val fabMotionScheme = MaterialTheme.motionScheme
            AnimatedVisibility(
                visible = activeSessions.isNotEmpty(),
                enter = androidx.compose.animation.expandVertically(expandFrom = Alignment.Bottom, animationSpec = fabMotionScheme.defaultSpatialSpec()) +
                    fadeIn(animationSpec = fabMotionScheme.defaultEffectsSpec()),
                exit = androidx.compose.animation.shrinkVertically(shrinkTowards = Alignment.Bottom, animationSpec = fabMotionScheme.fastSpatialSpec()) +
                    fadeOut(animationSpec = fabMotionScheme.fastEffectsSpec()),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(dimensions.paddingMedium)
            ) {
                ExtendedFloatingActionButton(
                    onClick = { navigateToCreateSession(viewModel.lastStudyCategory.value) },
                    modifier = Modifier.let { m ->
                        if (isKeyboardPaneActive) {
                            m.withShortcut(Key.N, "N") { navigateToCreateSession(viewModel.lastStudyCategory.value) }
                        } else m
                    },
                    shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    icon = {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                    },
                    text = {
                        Text(
                            getText(R.string.create_session_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                )
            }
            }
        }
    }

    if (isPane) {
        // Title lives in the shared app bar (via PaneChrome), not in the pane. The breadcrumb
        // trail is a separate concern from that title, though - it's only worth the space on a
        // narrow/single-pane layout (showBreadcrumbsInPane, set by the caller), since the wide
        // multi-pane layout already shows the ancestor decks as their own side-by-side panes.
        Column(Modifier.fillMaxSize()) {
            if (showBreadcrumbsInPane) {
                val paneStack by viewModel.paneStack.collectAsState()
                BreadcrumbsBar(
                    currentDeck = deck.deck,
                    ancestorDecks = net.ericclark.studiare.paneStackSetManagerAncestors(paneStack, allDecksState.map { it.deck }, deck.deck.id),
                    onNavigateHome = onNavigateHomeInPane,
                    onNavigateToDeck = onNavigateToDeckInPane
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                paneContent(PaddingValues(0.dp))
            }
        }
    } else {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    CustomTopAppBar(
                        viewModel = viewModel,
                        screenId = ShortcutScreen.STUDY_HUB,
                        title = { Text(deck.deck.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        navigationIcon = {
                            TooltipIconButton(description = getText(R.string.back), onClick = navigateUp) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                            }
                        },
                        sheetButton = {
                            net.ericclark.studiare.screens.UI_Components.SortShortcutsSheetButton(
                                onClick = { studyHubSheetTab = if (studyHubSheetTab != null) null else net.ericclark.studiare.screens.UI_Components.SortShortcutsSheetTab.SORT }
                            )
                        },
                        suppressShortcutsButton = true
                    )
                    BreadcrumbsBar(
                        currentDeck = deck.deck,
                        ancestorDecks = navController.realSetManagerAncestors(allDecksState.map { it.deck }, deck.deck.id),
                        onNavigateHome = { navController.navigate("deckList") { popUpTo(0) } },
                        onNavigateToDeck = { deckId -> navController.navigateBreadcrumbTo(deckId) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        ) { padding ->
            net.ericclark.studiare.screens.UI_Components.SortShortcutsSheetHost(
                viewModel = viewModel,
                screenId = ShortcutScreen.STUDY_HUB,
                sheetTab = studyHubSheetTab,
                onTabChange = { studyHubSheetTab = it },
                onDismiss = { studyHubSheetTab = null },
                padding = padding,
                sortContent = studyHubSortContent,
                title = getText(R.string.study_sessions)
            ) { innerPadding -> paneContent(innerPadding) }
        }
    }
}

/**
 * The "Presets" label above [PresetCarousel] — same look/size as a mode section's own header
 * (`modeHeaderItem`'s `Text(..., style = MaterialTheme.typography.headlineSmall)`), but static:
 * presets aren't an expand/collapse section like category/mode groups are, so no chevron/count.
 */
@Composable
private fun PresetSectionHeader() {
    val dimensions = LocalStudiareDimensions.current
    Text(
        text = getText(R.string.presets),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.fillMaxWidth().padding(vertical = dimensions.paddingSmall, horizontal = dimensions.paddingSmall)
    )
}
