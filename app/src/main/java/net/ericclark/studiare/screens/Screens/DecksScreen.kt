package net.ericclark.studiare.screens.Screens

import android.annotation.SuppressLint
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import java.util.*
import net.ericclark.studiare.*
import net.ericclark.studiare.R
import net.ericclark.studiare.components.*
import net.ericclark.studiare.ui.theme.*
import net.ericclark.studiare.data.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import net.ericclark.studiare.screens.Dialogs.AnkiFieldMappingDialog
import net.ericclark.studiare.screens.Dialogs.DuplicateWarningDialog
import net.ericclark.studiare.screens.Dialogs.ImportSelectionDialog
import net.ericclark.studiare.screens.UI_Components.ConnectedButtonGroup
import net.ericclark.studiare.screens.UI_Components.DeckGridContent
import net.ericclark.studiare.screens.UI_Components.DeckHierarchyTree
import net.ericclark.studiare.screens.UI_Components.LoadingOverlay
import net.ericclark.studiare.screens.UI_Components.StaggeredFabMenuItem
import net.ericclark.studiare.screens.UI_Components.shouldUseFlowLayout

enum class DeckViewMode { GRID, TREE }

/**
 * Returns every deck/set in [allDecks] whose top-most root ancestor belongs to [rootDeckIds],
 * preserving arbitrary nesting depth (depth 0, 1, 2, ...) while honoring the active collection
 * filter.
 */
internal fun filterDecksInRootCollection(
    allDecks: List<DeckWithCards>,
    rootDeckIds: Set<String>
): List<DeckWithCards> {
    if (rootDeckIds.isEmpty()) return emptyList()
    val byId = allDecks.associateBy { it.deck.id }
    val memo = HashMap<String, Boolean>(allDecks.size)
    fun belongs(id: String): Boolean {
        memo[id]?.let { return it }
        val visited = HashSet<String>()
        var current: String? = id
        var result = false
        while (current != null && visited.add(current)) {
            val cached = memo[current]
            if (cached != null) {
                result = cached
                break
            }
            val parentId = byId[current]?.deck?.parentDeckId
            if (parentId == null) {
                result = current in rootDeckIds
                break
            }
            current = parentId
        }
        visited.forEach { memo[it] = result }
        return result
    }
    return allDecks.filter { belongs(it.deck.id) }
}

/**
 * The main screen of the app, redesigned with Material 3 Expressive principles.
 * Features bolder shapes (28dp corners), large FABs, and elevated card hierarchies.
 */
@OptIn(androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi::class, ExperimentalMaterial3ExpressiveApi::class)
@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun DeckListScreen(
    navController: NavController,
    deckGroups: List<Pair<DeckSummary, List<DeckSummary>>>,
    viewModel: FlashcardViewModel
) {
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val windowHeightSizeClass = LocalWindowHeightSizeClass.current

    // State for managing dialogs and menus
    var activePaneChrome by remember { mutableStateOf(PaneChrome()) }
    var showDeleteDialog by remember { mutableStateOf<DeckSummary?>(null) }
    var showBulkDeleteDialog by remember { mutableStateOf<List<DeckSummary>?>(null) }
    // Tree-only: the bulk-selection bar's session actions, when the current selection is made
    // entirely of "session-..." keys rather than deck/set ids — see Study Hub's StudyScreens.kt
    // for the pattern these two mirror.
    var showBulkRestartSessionsDialog by remember { mutableStateOf<List<net.ericclark.studiare.data.ActiveSession>?>(null) }
    var showBulkDeleteSessionsDialog by remember { mutableStateOf<List<net.ericclark.studiare.data.ActiveSession>?>(null) }
    var showBulkDeleteMixedDialog by remember { mutableStateOf<Pair<List<DeckSummary>, List<net.ericclark.studiare.data.ActiveSession>>?>(null) }
    var setToEditFromSelection by remember { mutableStateOf<DeckSummary?>(null) }
    var sessionToPinFromSelection by remember { mutableStateOf<net.ericclark.studiare.data.ActiveSession?>(null) }
    var showAdvancedSelectionDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    // Whether the merged Options sheet (one icon, far right of the app bar - see
    // ModalOptionsSheet below) is open. Replaces separate per-column sheet state now that Decks'
    // own sort and whatever pane is open share a single sheet instead of each drawing its own.
    var optionsSheetOpen by remember { mutableStateOf(false) }
    var optionsSheetInitialTabId by remember { mutableStateOf<String?>(null) }
    var fabMenuExpanded by rememberSaveable { mutableStateOf(false) }
    BackHandler(fabMenuExpanded) { fabMenuExpanded = false }
    DisposableEffect(Unit) { onDispose { fabMenuExpanded = false } }

    // Multi-select (see the roadmap plan file's "App-wide multi-select" section) — Grid, the
    // accordion Tree view (DrawerDeckHierarchyNode), and the desktop Miller-column Tree layout
    // (DeckHierarchyColumns) all share this one controller, so a selection survives switching
    // between any of them.
    val selection = net.ericclark.studiare.screens.UI_Components.rememberSelectionController()
    BackHandler(selection.inSelectionMode) { selection.exit() }

    val currentViewModeInt by viewModel.deckViewMode.collectAsState()
    val currentViewMode = if (currentViewModeInt == 1) DeckViewMode.TREE else DeckViewMode.GRID
    // currentViewMode's own collectAsState seeds from the DataStore flow's default before the
    // real persisted value has loaded, so on a cold start where that persisted value is Tree,
    // currentViewMode genuinely flips Grid->Tree moments after first composition - with nothing
    // to otherwise tell that apart from an actual tap, the content area's transition below would
    // play for it too. Set true only when changed interactively (e.g. from the side sheet Layout
    // tab), and cleared again once observed.
    var userInitiatedDeckViewModeChange by remember { mutableStateOf(false) }
    LaunchedEffect(currentViewMode) { userInitiatedDeckViewModeChange = false }

    // State for Anki Mapping
    var showAnkiMapper by remember { mutableStateOf(false) }
    var pendingAnkiDecks by remember {
        mutableStateOf<List<Pair<String, List<Pair<String, net.ericclark.studiare.data.MediaType>>>>>(
            emptyList()
        )
    }
    var currentAnkiDeckIndex by remember { mutableStateOf(0) }
    var pendingAnkiHasMedia by remember { mutableStateOf(false) }
    var completedAnkiConfigs by remember {
        mutableStateOf<List<net.ericclark.studiare.screens.Dialogs.AnkiMappingConfig>>(
            emptyList()
        )
    }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var totalDecksNeedingMapping by remember { mutableIntStateOf(0) }
    var subDecksDetectedCount by remember { mutableIntStateOf(0) }
    var decksSkippedMappingCount by remember { mutableIntStateOf(0) }
    val coroutineScope = rememberCoroutineScope()

    var isLocalProcessing by remember { mutableStateOf(false) }
    var showDelayedLoading by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel.isProcessing, isLocalProcessing) {
        if (viewModel.isProcessing || isLocalProcessing) {
            kotlinx.coroutines.delay(1000)
            showDelayedLoading = true
        } else {
            showDelayedLoading = false
        }
    }

    // Universal search
    var showUniversalSearch by remember { mutableStateOf(false) }
    var tutorialTopicToShow by remember { mutableStateOf<String?>(null) }

    // Collection States
    var showCollectionDialog by remember { mutableStateOf(false) }
    val selectedCollectionId by viewModel.selectedCollectionId.collectAsState()
    val allCollections by viewModel.allCollectionsWithDecks.collectAsState()

    val deckSortMode by viewModel.deckSortMode.collectAsState()
    val showPinnedDecksFirst by viewModel.showPinnedDecksFirst.collectAsState()
    // Hoisted out of the tree-view branch below (it used to be declared only inside the
    // view-mode AnimatedContent's TREE branch) so the bulk-selection bar further down — which
    // sits outside that AnimatedContent — can resolve selected session ids too.
    val activeSessions by viewModel.allActiveSessions.collectAsState()

    // State for theme and data
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val importDuplicateQueue by viewModel.importDuplicateQueue.collectAsState()
    val overwriteConfirmation by viewModel.overwriteConfirmation.collectAsState()
    val ensureMediaFolder = net.ericclark.studiare.LocalEnsureMediaFolder.current

    // Anki packages can carry media. If none of this package's fields do, importing never calls
    // ensureMediaFolder, so no folder prompt appears — matching the "only ask when it matters"
    // behavior DynamicNoteEditor already uses for attaching media by hand.
    fun importAnkiPackageMaybePromptingForFolder(
        hasMedia: Boolean,
        startImport: () -> Unit
    ) {
        if (hasMedia) {
            ensureMediaFolder { startImport() }
        } else {
            startImport()
        }
    }

    // A Studiare archive always bundles its own media (unlike the Anki case above, which may or
    // may not carry any), so it always goes through ensureMediaFolder first. A declined/cancelled
    // grant must stop the import here — proceeding without a folder would leave every media
    // reference as the raw, unusable "media/<deck>/<file>" archive path with no way to fix it later.
    fun importStudiareArchive(uri: Uri, isTarGz: Boolean) {
        ensureMediaFolder { grantedUri ->
            if (grantedUri != null) {
                coroutineScope.launch {
                    viewModel.importFromStudiareArchive(context, uri, isTarGz)
                }
            } else {
                viewModel.reportImportError(context.getString(R.string.media_folder_required))
            }
        }
    }

    // Customization States
    val spacingMode by viewModel.spacingMode.collectAsState()
    val storedDeckSetsDisplayMode by viewModel.deckSetsDisplayMode.collectAsState()
    val deckSetsDisplayMode = DeckSetsDisplayMode.resolve(storedDeckSetsDisplayMode, windowWidthSizeClass, windowHeightSizeClass)
    val displaySetsUnderDecks = deckSetsDisplayMode != DeckSetsDisplayMode.OFF
    val gridLargeScreenLayout = deckSetsDisplayMode == DeckSetsDisplayMode.BESIDE_DECKS
    val treeLayoutPrefState by viewModel.treeLayoutModeState.collectAsState()
    val storedTreeLayoutMode = (treeLayoutPrefState as? FlashcardViewModel.TreeLayoutPrefState.Loaded)?.mode
    val resolvedTreeLayoutMode = TreeLayoutMode.resolve(storedTreeLayoutMode, windowWidthSizeClass, windowHeightSizeClass)
    var userInitiatedTreeLayoutChange by remember { mutableStateOf(false) }
    LaunchedEffect(resolvedTreeLayoutMode) { userInitiatedTreeLayoutChange = false }
    val deckSetCountsSnapshot by viewModel.deckSetCountsSnapshot.collectAsState()

    // Map spacing mode to Dimensions
    val dimensions = LocalStudiareDimensions.current

    // --- Dialogs ---
    // The Sort tab's content for the Sort + Shortcuts side sheet below.
    val deckSortContent: @Composable () -> Unit = {
        val showPinnedFirst by viewModel.showPinnedDecksFirst.collectAsState()
        val treeSessionSortMode by viewModel.treeSessionSortMode.collectAsState()
        val treeSessionSortDirection by viewModel.treeSessionSortDirection.collectAsState()
        val treeShowPinnedSessionsFirst by viewModel.treeShowPinnedSessionsFirst.collectAsState()
        val isTreeMode = currentViewMode == DeckViewMode.TREE
        net.ericclark.studiare.screens.Dialogs.DeckSortContent(
            currentSortMode = deckSortMode,
            showPinnedFirst = showPinnedFirst,
            onDismiss = { optionsSheetOpen = false },
            onSortModeSelected = { viewModel.setDeckSortMode(it) },
            onShowPinnedFirstChange = { viewModel.setShowPinnedDecksFirst(it) },
            extraContent = if (isTreeMode) {
                {
                    net.ericclark.studiare.screens.UI_Components.TreeSessionSortSection(
                        sortMode = treeSessionSortMode,
                        onSortModeChange = { viewModel.setTreeSessionSortMode(it) },
                        sortDirection = treeSessionSortDirection,
                        onSortDirectionChange = { viewModel.setTreeSessionSortDirection(it) },
                        showPinnedFirst = treeShowPinnedSessionsFirst,
                        onShowPinnedFirstChange = { viewModel.setTreeShowPinnedSessionsFirst(it) }
                    )
                }
            } else null
        )
    }

    if (importDuplicateQueue.isNotEmpty()) {
        DuplicateWarningDialog(
            result = importDuplicateQueue.first(),
            onDismiss = { viewModel.dismissImportDuplicateWarning() },
            onConfirmRemove = { viewModel.saveImportWithDuplicatesRemoved() },
            onConfirmSaveAnyway = { viewModel.saveImportIgnoringDuplicates() }
        )
    }

    overwriteConfirmation?.let { data ->
        ImportSelectionDialog(
            data = data,
            onDismiss = { viewModel.cancelImport() },
            onConfirm = { toImport, toOverwrite -> viewModel.proceedWithImport(toImport, toOverwrite) }
        )
    }

    if (showAnkiMapper && pendingImportUri != null && currentAnkiDeckIndex < pendingAnkiDecks.size) {
        val currentDeckData = pendingAnkiDecks[currentAnkiDeckIndex]
        val hasNext = currentAnkiDeckIndex < pendingAnkiDecks.size - 1

        AnkiFieldMappingDialog(
            ankiFields = currentDeckData.second,
            originalAnkiName = currentDeckData.first,
            hasNextDeck = hasNext,
            currentDeckMappingIndex = currentAnkiDeckIndex + 1,
            totalDecksToMap = totalDecksNeedingMapping,
            subDecksDetected = subDecksDetectedCount,
            decksSkippedMapping = decksSkippedMappingCount,
            onDismiss = {
                showAnkiMapper = false
                pendingImportUri = null
            },
            onSaveMapping = { newConfigsForThisDeck -> // This is now a List again
                val updatedConfigs = completedAnkiConfigs + newConfigsForThisDeck

                if (hasNext) {
                    completedAnkiConfigs = updatedConfigs
                    currentAnkiDeckIndex++
                } else {
                    showAnkiMapper = false
                    val uriToImport = pendingImportUri
                    if (uriToImport != null) {
                        importAnkiPackageMaybePromptingForFolder(pendingAnkiHasMedia) {
                            coroutineScope.launch {
                                viewModel.importFromAnkiPackage(context, uriToImport, updatedConfigs)
                            }
                        }
                        pendingImportUri = null
                    }
                }
            }
        )
    }

    if (showDelayedLoading) {
        LoadingOverlay("Processing...")
    } else if (viewModel.isProcessing) {
        LoadingOverlay()
    }

    val allDecksWithCards by viewModel.allDecks.observeAsState(emptyList())
    net.ericclark.studiare.screens.Dialogs.ExportDecksLauncher(
        show = showExportDialog,
        onDismiss = { showExportDialog = false },
        viewModel = viewModel
    )

    var showShortcutsDialogFromSearch by remember { mutableStateOf(false) }
    if (showUniversalSearch) {
        val searchCandidates = net.ericclark.studiare.screens.UI_Components.rememberSearchCandidates(viewModel) +
            net.ericclark.studiare.screens.UI_Components.rememberCommandSearchCandidates(viewModel) +
            net.ericclark.studiare.screens.UI_Components.rememberStaticSearchCandidates()
        val recentSearches by viewModel.recentSearches.collectAsState()
        val recentSearchItems by viewModel.recentSearchItems.collectAsState()
        val systemIsDark = androidx.compose.foundation.isSystemInDarkTheme()
        net.ericclark.studiare.screens.UI_Components.UniversalSearchOverlay(
            candidates = searchCandidates,
            recentItems = recentSearchItems,
            onClearRecentItems = { viewModel.clearRecentSearchItems() },
            onItemSelected = { result -> viewModel.addRecentSearchItem(result.type, result.id) },
            recentSearches = recentSearches,
            onClearRecentSearches = { viewModel.clearRecentSearches() },
            onSearchCommitted = { query -> viewModel.addRecentSearch(query) },
            onNavigate = { result ->
                net.ericclark.studiare.screens.UI_Components.navigateToSearchResult(
                    result = result,
                    viewModel = viewModel,
                    navController = navController,
                    allDecks = allDecksWithCards.map { it.deck },
                    onOpenTutorialTopic = { topicId -> tutorialTopicToShow = topicId },
                    allDecksWithCards = allDecksWithCards,
                    onOpenExportDecks = { showExportDialog = true },
                    onOpenKeyboardShortcuts = { showShortcutsDialogFromSearch = true },
                    systemIsDark = systemIsDark
                )
            },
            onQuickAction = { result, actionId ->
                net.ericclark.studiare.screens.UI_Components.executeSearchQuickAction(
                    result = result,
                    actionId = actionId,
                    viewModel = viewModel,
                    navController = navController,
                    allDecksWithCards = allDecksWithCards
                )
            },
            onDismiss = { showUniversalSearch = false }
        )
    }

    if (showShortcutsDialogFromSearch) {
        KeyboardShortcutsDialog(
            onDismiss = { showShortcutsDialogFromSearch = false },
            viewModel = viewModel,
            currentScreen = ShortcutScreen.DECKS
        )
    }

    tutorialTopicToShow?.let { topicId ->
        net.ericclark.studiare.screens.Dialogs.TutorialDialog(
            onDismiss = { tutorialTopicToShow = null },
            startTopicId = topicId
        )
    }

    if (showCollectionDialog) {
        CollectionPickerDialog(
            selectedCollectionId = selectedCollectionId,
            allCollections = allCollections,
            onSelectCollection = { collectionId ->
                viewModel.selectCollection(collectionId)
                showCollectionDialog = false
            },
            onEditCollections = {
                showCollectionDialog = false
                navController.navigate("collectionManager")
            },
            onDismiss = { showCollectionDialog = false }
        )
    }

    // Shared by both of a zip's possible destinies below: a ".apkg"/".colpkg" extension always
    // means Anki, but a plain ".zip" could be either an Anki package or a Studiare archive (both
    // are zip files) — see detectZipArchiveKind's peek in the launcher below. Either way, once
    // something is confirmed to be an Anki package, the rest of the flow (field-mapping detection,
    // the mapper dialog, or an immediate import) is identical.
    suspend fun handleAnkiImport(ankiUri: Uri) {
        isLocalProcessing = true
        pendingImportUri = ankiUri
        val analysisList = viewModel.analyzeAnkiPackage(context, ankiUri)
                        pendingAnkiHasMedia = analysisList.any { (_, fields) ->
                            fields.any { (_, type) ->
                                type == net.ericclark.studiare.data.MediaType.IMAGE ||
                                    type == net.ericclark.studiare.data.MediaType.VIDEO ||
                                    type == net.ericclark.studiare.data.MediaType.AUDIO
                            }
                        }

                        val decksToMap =
                            mutableListOf<Pair<String, List<Pair<String, net.ericclark.studiare.data.MediaType>>>>()
                        val autoMappedConfigs =
                            mutableListOf<net.ericclark.studiare.screens.Dialogs.AnkiMappingConfig>()
                        var subDecks = 0

                        val groupedByRoot = analysisList.groupBy { it.first.split("::").first() }

                        for ((rootName, deckEntries) in groupedByRoot) {
                            val subdecksInRoot = deckEntries.count { it.first.contains("::") }
                            subDecks += subdecksInRoot

                            val combinedFields =
                                deckEntries.flatMap { it.second }.distinctBy { it.first }

                            val hasStandardFields = combinedFields.size == 2 &&
                                    combinedFields.any { f ->
                                        f.first.equals(
                                            "Front",
                                            true
                                        ) || f.first.equals("Question", true)
                                    } &&
                                    combinedFields.any { f ->
                                        f.first.equals(
                                            "Back",
                                            true
                                        ) || f.first.equals("Answer", true)
                                    }

                            if (combinedFields.size > 2 || (!hasStandardFields && combinedFields.isNotEmpty())) {
                                decksToMap.add(Pair(rootName, combinedFields))
                            } else if (combinedFields.isNotEmpty()) {
                                val mapping =
                                    mutableMapOf<net.ericclark.studiare.screens.Dialogs.MapperDestination, List<net.ericclark.studiare.screens.Dialogs.MapperItem>>()
                                combinedFields.forEach { (text, type) ->
                                    val dest = if (text.equals("Front", true) || text.equals(
                                            "Question",
                                            true
                                        )
                                    ) net.ericclark.studiare.screens.Dialogs.MapperDestination.FRONT else net.ericclark.studiare.screens.Dialogs.MapperDestination.BACK
                                    val list =
                                        mapping.getOrPut(dest) { mutableListOf() } as MutableList<net.ericclark.studiare.screens.Dialogs.MapperItem>
                                    list.add(
                                        net.ericclark.studiare.screens.Dialogs.MapperItem(
                                            text = text,
                                            type = type,
                                            destination = dest
                                        )
                                    )
                                }
                                autoMappedConfigs.add(
                                    net.ericclark.studiare.screens.Dialogs.AnkiMappingConfig(
                                        originalAnkiName = rootName,
                                        deckName = rootName,
                                        mapping = mapping
                                    )
                                )
                            }
                        }

                        if (decksToMap.isNotEmpty()) {
                            pendingAnkiDecks = decksToMap
                            totalDecksNeedingMapping = decksToMap.size
                            subDecksDetectedCount = subDecks
                            decksSkippedMappingCount = autoMappedConfigs.size
                            currentAnkiDeckIndex = 0
                            completedAnkiConfigs = autoMappedConfigs
                            isLocalProcessing = false
                            showAnkiMapper = true
                        } else {
                            // All decks were standard, import immediately
                            isLocalProcessing = false
                            importAnkiPackageMaybePromptingForFolder(pendingAnkiHasMedia) {
                                viewModel.importFromAnkiPackage(
                                    context,
                                    ankiUri,
                                    autoMappedConfigs.takeIf { c -> c.isNotEmpty() })
                            }
                            pendingImportUri = null
                        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri: Uri? ->
            uri?.let {
                val contentResolver = context.contentResolver
                val mimeType = contentResolver.getType(it)

                // Securely extract the filename from the URI to check the extension
                var filename = ""
                contentResolver.query(it, null, null, null, null)?.use { cursor ->
                    val nameIndex =
                        cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIndex != -1) {
                        filename = cursor.getString(nameIndex)
                    }
                }

                when {
                    // Unambiguous: nothing else in the app uses this extension.
                    filename.endsWith(".tar.gz", ignoreCase = true) || filename.endsWith(".tgz", ignoreCase = true) -> {
                        importStudiareArchive(it, isTarGz = true)
                    }
                    // Unambiguous by extension; the loose application/octet-stream+filename check
                    // below is for pickers that report a generic mime type for these extensions.
                    filename.endsWith(".apkg", ignoreCase = true) ||
                        filename.endsWith(".colpkg", ignoreCase = true) ||
                        (mimeType == "application/octet-stream" && (filename.contains(".apkg") || filename.contains(".colpkg"))) -> {
                        coroutineScope.launch { handleAnkiImport(it) }
                    }
                    // A ".zip" (by extension or mime type) is ambiguous — both an Anki package and
                    // a Studiare archive are zip files, and either could have been renamed — so
                    // peek its entries before committing to a branch.
                    filename.endsWith(".zip", ignoreCase = true) || mimeType == "application/zip" -> {
                        coroutineScope.launch {
                            isLocalProcessing = true
                            val kind = viewModel.detectZipArchiveKind(context, it)
                            isLocalProcessing = false
                            when (kind) {
                                net.ericclark.studiare.components.ImportArchiveKind.ANKI -> handleAnkiImport(it)
                                net.ericclark.studiare.components.ImportArchiveKind.STUDIARE_ARCHIVE -> importStudiareArchive(it, isTarGz = false)
                                net.ericclark.studiare.components.ImportArchiveKind.UNKNOWN -> AppLogger.e("DeckListScreen", "Unrecognized zip import: $filename")
                            }
                        }
                    }
                    else -> {
                        // Standard JSON/CSV processing
                        try {
                            val content = contentResolver.openInputStream(it)?.bufferedReader()
                                .use { reader -> reader?.readText() }
                            if (!content.isNullOrBlank()) {
                                viewModel.importDecksFromString(content, mimeType)
                            }
                        } catch (e: Exception) {
                            AppLogger.e("DeckListScreen", "Failed to read import file", e)
                        }
                    }
                }
            }
        }
    )


    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current

    val pendingAnkiMediaConflict by viewModel.pendingAnkiMediaConflict.collectAsState()
    pendingAnkiMediaConflict?.let { conflict ->
        net.ericclark.studiare.AnkiMediaConflictDialog(
            conflictCount = conflict.conflictCount,
            onSkip = { viewModel.resolveAnkiMediaConflict(net.ericclark.studiare.components.MediaStorageUtils.ConflictResolution.SKIP) },
            onOverwrite = { viewModel.resolveAnkiMediaConflict(net.ericclark.studiare.components.MediaStorageUtils.ConflictResolution.OVERWRITE) },
            onRename = { viewModel.resolveAnkiMediaConflict(net.ericclark.studiare.components.MediaStorageUtils.ConflictResolution.RENAME) },
            // Cancelling (the dedicated button) or backing out any other way (system back) both
            // stop the import entirely — null tells ImportExportManager not to pick a resolution
            // at all, which aborts before anything is written.
            onCancel = {
                viewModel.resolveAnkiMediaConflict(null)
                coroutineScope.launch { snackbarHostState.showSnackbar(getText(context, R.string.import_cancelled)) }
            }
        )
    }

    LaunchedEffect(viewModel.importError) {
        viewModel.importError?.let { error ->
            val result = snackbarHostState.showSnackbar(
                message = "Import failed",
                actionLabel = "Copy Error",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(error))
            }
            viewModel.clearImportError()
        }
    }

    LaunchedEffect(viewModel.importCompleted) {
        if (viewModel.importCompleted) {
            viewModel.clearImportCompleted()
            snackbarHostState.showSnackbar(getText(context, R.string.import_completed))
        }
    }

    // Returning to this screen via NavHost's popEnterTransition re-disposes and freshly
    // recomposes this whole composable — and since deckGroups is already cached in the
    // long-lived ViewModel, stableScreenState below resolves straight to 2 (loading
    // indicator skipped) on the very first frame, before the real grid has actually been
    // measured/laid out. That first real layout pass is expensive enough (same class of
    // issue diagnosed for SimpleEditorScreen's grid) to outlast NavHost's own transition
    // duration, producing a true zero-frame cut instead of a visible slide. Held back
    // until the transition visually settles so the loading indicator (already built for
    // exactly this "not ready yet" gap) covers the real grid's layout cost too, not just
    // data loading.
    val navAnimatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    var transitionSettled by remember { mutableStateOf(navAnimatedVisibilityScope == null) }
    LaunchedEffect(navAnimatedVisibilityScope) {
        val transition = navAnimatedVisibilityScope?.transition ?: return@LaunchedEffect
        snapshotFlow { transition.currentState }.first { it == EnterExitState.Visible }
        transitionSettled = true
    }

    // transitionSettled itself is NOT gated to debug-only, unlike the other screens' versions of
    // this pattern — it's dual-purpose here: Layer 1's composition gate below (safe to bypass in
    // release, same reasoning as SimpleEditorScreen.kt's mainContentReady) AND the pane-stack
    // AnimatedContent's double-animation guard further down (`enteringDeckList && !transitionSettled`),
    // which must stay accurate in every build — it's not a performance workaround, it's what
    // stops the DeckList pane's own entrance animation from stacking on top of a NavHost
    // popEnterTransition that's still genuinely mid-flight. Bypassing transitionSettled itself in
    // release would silently reintroduce that double-animation bug. layer1CompositionReady is the
    // separate, composition-gate-only value release builds can skip.
    //
    // Waiting for the full real transition to settle (debugTransitionSettled below, up to ~500ms
    // for a top-level nav-tab switch) gave debug's JIT-interpreted composition the whole transition
    // to finish in before ever showing anything — safe, but confirmed (user testing, full bypass)
    // to hold Layer 1 back far longer than debug composition actually needs. Capping the wait at a
    // flat 200ms instead — whichever comes first, the real settle or this timeout — still gives
    // debug's heavier composition a head start before Layer 1 has to show up, without tying the
    // wait to the full, sometimes much longer, nav transition duration.
    var debugCompositionTimeoutElapsed by remember { mutableStateOf(!BuildConfig.DEBUG) }
    LaunchedEffect(Unit) {
        if (BuildConfig.DEBUG) {
            kotlinx.coroutines.delay(200)
            debugCompositionTimeoutElapsed = true
        }
    }
    val layer1CompositionReady = transitionSettled || debugCompositionTimeoutElapsed

    // ── Stable-state guard ────────────────────────────────────────────────────
    // Problem: when the app first opens, viewModel.isLoading flips to false
    // before deckGroups has received its first DB emission.  That one-frame gap
    // causes a visible flash of the "no decks" empty state even when the user
    // has many decks.
    //
    // Fix: We now use the snapshot to guarantee we never flash the empty state
    // if we already know decks exist for this collection.
    // By intelligently initializing this state instead of blindly starting at 0,
    // we prevent the loading indicator from flashing when navigating back to this screen
    // (since the cached data from the ViewModel is already present).
    //
    // Deliberately NOT gated on transitionSettled (unlike Layer 1's own composition below) —
    // the loading indicator should only ever appear when we genuinely don't know yet whether
    // decks exist (a true cold start), never just because the NavHost transition into this
    // screen hasn't visually settled. Forcing state 0 whenever !transitionSettled used to
    // make the loading indicator flash on every return to this screen even though deckGroups
    // was already cached — gating Layer 1's composition (below) is what actually protects the
    // transition from being swallowed; this state machine should reflect real data readiness.
    var stableScreenState by remember {
        mutableStateOf(
            if (viewModel.isLoading || selectedCollectionId == "UNINITIALIZED" || deckSetCountsSnapshot == null) {
                0
            } else if (deckGroups.isNotEmpty()) {
                2
            } else if (!deckSetCountsSnapshot.isNullOrEmpty()) {
                0
            } else {
                0 // Start at 0 to allow the LaunchedEffect's 200ms grace period to verify true emptiness
            }
        )
    }
    LaunchedEffect(
        viewModel.isLoading,
        deckGroups.size,
        deckSetCountsSnapshot?.size,
        selectedCollectionId
    ) {
        if (viewModel.isLoading || selectedCollectionId == "UNINITIALIZED" || deckSetCountsSnapshot == null) {
            stableScreenState = 0
        } else if (deckGroups.isNotEmpty()) {
            stableScreenState = 2          // conclusive — switch immediately
        } else if (!deckSetCountsSnapshot.isNullOrEmpty()) {
            // Snapshot says there are decks, but Room hasn't emitted deckGroups yet
            stableScreenState = 0
        } else {
            // Possibly a transient empty before first DB emit; wait and re-check.
            kotlinx.coroutines.delay(200)
            stableScreenState =
                if (deckGroups.isNotEmpty() || !deckSetCountsSnapshot.isNullOrEmpty()) {
                    if (deckGroups.isNotEmpty()) 2 else 0
                } else 1
        }
    }

    // While stableScreenState == 0 we don't yet know for sure whether decks exist —
    // it covers both "loading, but the snapshot says we have some" and "loading, snapshot
    // says empty, quietly confirming before showing the empty state". Only the former
    // should show deck-list chrome (grid/tree toggle, "Create Deck" FAB); otherwise that
    // chrome flashes on screen right before the empty state replaces it.
    val expectDecks = stableScreenState == 2 || !deckSetCountsSnapshot.isNullOrEmpty()

    // Hoisted above BoxWithConstraints & Scaffold (both SubcomposeLayouts) so cold start never
    // deadlocks with SplashScreen's OnPreDrawListener blocking dispatchDraw() before those
    // SubcomposeLayouts can run their first subcomposition pass.
    val layer1WouldBeVisible = stableScreenState != 1 && layer1CompositionReady
    var deckTilesSettled by remember { mutableStateOf(false) }
    LaunchedEffect(layer1WouldBeVisible) {
        if (layer1WouldBeVisible) {
            withFrameNanos { }
            withFrameNanos { }
            deckTilesSettled = true
            // Only meaningful the first time (a cold launch) — MainActivity's splash
            // screen has already dismissed on every later visit, so this is a no-op then.
            viewModel.decksScreenContentReady = true
        } else {
            deckTilesSettled = false
            // stableScreenState == 1 means confirmed-empty (Layer 2, not Layer 1, is what
            // will show) — deckTilesSettled above never fires in that case since there are
            // no tiles, so this would otherwise hold the splash on screen forever for a
            // user with zero decks.
            if (stableScreenState == 1) {
                viewModel.decksScreenContentReady = true
            }
        }
    }

    val focusRequester = remember { FocusRequester() }

    // --- UI Structure ---
    // Desktop-width 2-column split state, shared between the top app bar (split into two headers
    // side by side, no visible divider between them) and the body's Row further down (the real
    // divider/drag handle lives there) - computed once here so both agree on exactly the same
    // column 1 width at every instant, including mid-drag and mid-animation.
    val isDesktopWidth = net.ericclark.studiare.LocalIsDesktopWidth.current
    val motionScheme = MaterialTheme.motionScheme
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val minPaneWidth = 320.dp // matches DeckGridContent's own GridCells.Adaptive minSize
        val dividerThickness = androidx.compose.material3.DividerDefaults.Thickness
        // Snap stops for column 1's width: stop k shows exactly k whole deck-tile columns
        // (mirrors DeckSetGrid's own width->column formula in DecksScreenLayouts.kt, run in
        // reverse), generated only while column 2 still keeps at least minPaneWidth - "the other
        // side has at least one column of content" per the user's own framing of the requirement.
        val deckTileMetrics = net.ericclark.studiare.screens.UI_Components.rememberDeckTileMetrics(dimensions)
        val column1SnapWidths = remember(screenWidth, deckTileMetrics.fullActionsDeckWidth, dimensions.spacingLarge, dimensions.paddingLarge) {
            net.ericclark.studiare.screens.UI_Components.computeDecksColumnSnapWidths(
                screenWidth = screenWidth,
                dimensions = dimensions,
                minPaneWidth = minPaneWidth,
                dividerThickness = dividerThickness,
                columnTileWidth = deckTileMetrics.fullActionsDeckWidth
            )
        }
        // Persisted as a stop *index* (not a raw width) so a later window resize re-snaps to the
        // same relative stop instead of landing on an oddball width - see
        // decksColumnSplitStopFlow's own doc comment. -1 collapses the split to a single column.
        val savedStop by viewModel.decksColumnSplitStop.collectAsState()
        // Desktop width, and wide enough for a real split - otherwise Decks just fills the
        // screen, same as the narrow/phone layout.
        val canSplitColumns = isDesktopWidth && column1SnapWidths.isNotEmpty()
        // Multi-column split applies exclusively to Tiles view — Tree view always gets the full
        // window width (its own Vertical / Horizontal / Panes setting manages Tree layout).
        val showSplitColumns = currentViewMode == DeckViewMode.GRID &&
            canSplitColumns && savedStop != null && savedStop != -1
        var userInitiatedColumnModeChange by remember { mutableStateOf(false) }
        LaunchedEffect(showSplitColumns) {
            userInitiatedColumnModeChange = false
        }
        val activeStopIndex = if (column1SnapWidths.isEmpty()) 0
            else (savedStop?.takeIf { it >= 0 } ?: 1).coerceIn(0, column1SnapWidths.lastIndex)
        val column1Width = if (column1SnapWidths.isEmpty()) minPaneWidth else column1SnapWidths[activeStopIndex]
        // The REAL box width used on screen is a separate animated value (animatedColumn1Width
        // further down) - content (availableWidth passed to PaneContent) is sized off this stable
        // TARGET, not that live/animating value, so DeckSetGrid reflows exactly once per stop
        // change instead of on every spring frame; clipToBounds() in PaneContent crops the gap
        // cleanly while the box finishes springing.
        val column2Width = (screenWidth - dividerThickness - column1Width).coerceAtLeast(minPaneWidth)
        val density = androidx.compose.ui.platform.LocalDensity.current
        val maxSlideOffsetPx = with(density) { MaxHorizontalSlideOffset.roundToPx() }

        val seenInAppTipGroups by viewModel.seenInAppTipGroups.collectAsState()
        val showFirstTimeSetup by viewModel.showFirstTimeSetup.collectAsState()
        val hasSeenFirstTimeSetup by viewModel.hasSeenFirstTimeSetup.collectAsState()
        val showTutorial by viewModel.showTutorial.collectAsState()
        val paneStackForTips by viewModel.paneStack.collectAsState()
        val hasHardwareKeyboard = androidx.compose.ui.platform.LocalConfiguration.current.keyboard ==
            android.content.res.Configuration.KEYBOARD_QWERTY

        val canShowHomeTips = seenInAppTipGroups != null &&
            !showFirstTimeSetup &&
            !showTutorial &&
            !optionsSheetOpen &&
            paneStackForTips.size == 1 &&
            !selection.inSelectionMode

        val showAltHintTip = canShowHomeTips &&
            hasHardwareKeyboard &&
            hasSeenFirstTimeSetup == true &&
            "home_keyboard_alt" !in (seenInAppTipGroups ?: emptySet())

        val treeRootVisible = !(
            currentViewMode == DeckViewMode.TREE &&
                resolvedTreeLayoutMode == TreeLayoutMode.PANES &&
                windowWidthSizeClass == WindowWidthSizeClass.Compact &&
                viewModel.treeSelectedPath.isNotEmpty()
        )

        val showFirstDeckTips = canShowHomeTips &&
            !showAltHintTip &&
            stableScreenState == 2 &&
            deckGroups.isNotEmpty() &&
            treeRootVisible &&
            "home_first_deck" !in (seenInAppTipGroups ?: emptySet())

        val optionsTipBody = getText(
            if (hasHardwareKeyboard) R.string.tip_home_options_body_keyboard
            else R.string.tip_home_options_body
        )
        val setsTipBody = getText(
            if (currentViewMode == DeckViewMode.GRID) R.string.tip_home_sets_body
            else R.string.tip_home_sets_tree_body
        )
        val firstDeckTipSteps = listOf(
            net.ericclark.studiare.screens.UI_Components.CoachTipStep(
                id = "home_first_deck_sets",
                title = getText(R.string.tip_home_sets_title),
                body = setsTipBody
            ),
            net.ericclark.studiare.screens.UI_Components.CoachTipStep(
                id = "home_first_deck_options",
                title = getText(R.string.tip_home_options_title),
                body = optionsTipBody
            ),
            net.ericclark.studiare.screens.UI_Components.CoachTipStep(
                id = "home_first_deck_multiselect",
                title = getText(R.string.tip_home_multiselect_title),
                body = getText(R.string.tip_home_multiselect_body)
            )
        )

        var firstDeckStepIndex by remember { mutableIntStateOf(0) }
        LaunchedEffect(showFirstDeckTips, firstDeckTipSteps.size) {
            if (!showFirstDeckTips) {
                firstDeckStepIndex = 0
            } else if (firstDeckStepIndex > firstDeckTipSteps.lastIndex) {
                firstDeckStepIndex = 0
            }
        }

        // Group 1 (hardware keyboard Alt hint) is unanchored and shown centered on screen.
        if (showAltHintTip) {
            net.ericclark.studiare.screens.UI_Components.CoachCenteredTipDialog(
                title = getText(R.string.tip_home_alt_title),
                body = getText(R.string.tip_home_alt_body),
                icon = Icons.Default.Keyboard,
                onGotIt = { viewModel.markInAppTipGroupSeen("home_keyboard_alt") },
                onDismissAll = { viewModel.dismissAllInAppTips() }
            )
        }

        val homeCoachTipController = if (showFirstDeckTips) {
            net.ericclark.studiare.screens.UI_Components.CoachTipController(
                steps = firstDeckTipSteps,
                activeStepIndex = firstDeckStepIndex.coerceIn(0, firstDeckTipSteps.lastIndex),
                onPrevious = { firstDeckStepIndex = (firstDeckStepIndex - 1).coerceAtLeast(0) },
                onNext = {
                    if (firstDeckStepIndex >= firstDeckTipSteps.lastIndex) {
                        viewModel.markInAppTipGroupSeen("home_first_deck")
                    } else {
                        firstDeckStepIndex++
                    }
                },
                onDismissAll = { viewModel.dismissAllInAppTips() },
                onDismissOutside = { viewModel.markInAppTipGroupSeen("home_first_deck") }
            )
        } else null

        val showTreeSessionTip = canShowHomeTips &&
            currentViewMode == DeckViewMode.TREE &&
            !showAltHintTip &&
            !showFirstDeckTips &&
            stableScreenState == 2 &&
            activeSessions.isNotEmpty() &&
            "study_hub_session_menu" !in (seenInAppTipGroups ?: emptySet())

        val treeSessionCoachTipController = if (showTreeSessionTip) {
            net.ericclark.studiare.screens.UI_Components.CoachTipController(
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
        } else null

        // The single shared Options sheet button - always part of whichever single, full-width
        // app bar is currently showing (DecksChromeBar's own slot when no pane is open,
        // PaneChromeBar's when one is) - never a separate floating element outside the bar.
        @Composable
        fun OptionsSheetButton() {
            net.ericclark.studiare.screens.UI_Components.CoachTooltipAnchor(
                stepId = "home_first_deck_options",
                controller = homeCoachTipController,
                positioning = TooltipAnchorPosition.Below,
                highlightShape = androidx.compose.foundation.shape.CircleShape,
                highlightContainerAlpha = 0.4f
            ) {
                net.ericclark.studiare.screens.UI_Components.SortShortcutsSheetButton(
                    onClick = {
                        optionsSheetInitialTabId = null
                        optionsSheetOpen = !optionsSheetOpen
                    },
                    enableOptionsShortcut = false,
                    modifier = Modifier
                        .withCtrlShortcut(
                            Key.O,
                            "Ctrl+O",
                            aliasKeys = listOf(Key.Backslash),
                            id = "decks.sort"
                        ) {
                            optionsSheetInitialTabId = null
                            optionsSheetOpen = !optionsSheetOpen
                        }
                        .withCtrlShortcut(
                            Key.Slash,
                            "Ctrl+/",
                            id = "global.show_dialog",
                            showBadge = false
                        ) {
                            if (optionsSheetOpen && optionsSheetInitialTabId == "shortcuts") {
                                optionsSheetOpen = false
                            } else {
                                optionsSheetInitialTabId = "shortcuts"
                                optionsSheetOpen = true
                            }
                        }
                )
            }
        }

        // The Decks-screen chrome (collection switcher, search, sort/layout/shortcuts)
        // - this is the single, full-width top app bar shown whenever no pane is open (swapped
        // for PaneChromeBar below via AnimatedContent when one is - there is only ever one bar).
        @Composable
        fun DecksChromeBar() {
                    CustomTopAppBar(
                        viewModel = viewModel,
                        screenId = ShortcutScreen.DECKS,
                        title = {
                            // Tappable collection switcher, used at every width class (the
                            // per-pane collection header was removed).
                            run {
                                val currentCollectionName =
                                    if (viewModel.isLoading || selectedCollectionId == "UNINITIALIZED") {
                                        ""
                                    } else if (selectedCollectionId == null) {
                                        getText(R.string.decks_all)
                                    } else {
                                        allCollections.find { it.collection.id == selectedCollectionId }?.collection?.name
                                            ?: getText(R.string.decks_all)
                                    }
                                if (currentCollectionName.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showCollectionDialog = true }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = currentCollectionName,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Icon(
                                            Icons.Default.ArrowDropDown,
                                            contentDescription = getText(R.string.switch_collection),
                                            modifier = Modifier.padding(start = 4.dp)
                                        )
                                    }
                                }
                            }
                        },
                        // Universal search sits just ahead of the combined Sort + Shortcuts side
                        // sheet button, on compact widths as its own icon (expanded+ widths get a
                        // small docked bar in the actions slot below instead) — both move with
                        // the side sheet to whichever edge LocalSideSheetOnLeft picks. Suppressed
                        // entirely on desktop-width windows: that's handled by the navigation
                        // rail's own search entry now (see MainActivity.kt), which is reachable
                        // from every screen, not just this one.
                        actions = {
                            if (windowWidthSizeClass != WindowWidthSizeClass.Compact && !net.ericclark.studiare.LocalIsDesktopWidth.current) {
                                net.ericclark.studiare.screens.UI_Components.UniversalSearchBar(
                                    onClick = { showUniversalSearch = true },
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                            }
                        },
                        // Import/Export moved into the Add Deck FAB's menu; the shared Options
                        // sheet button stays directly in the app bar on every layout (no more
                        // overflow menu).
                        sheetButton = {
                            if (windowWidthSizeClass == WindowWidthSizeClass.Compact) {
                                net.ericclark.studiare.screens.UI_Components.UniversalSearchIcon(onClick = { showUniversalSearch = true })
                            }
                            OptionsSheetButton()
                        },
                        suppressShortcutsButton = true
                    )
        }

        // The active pane's own chrome (back button, title, actions) - factored out the same way
        // as DecksChromeBar above. There is only ever ONE app bar, spanning the full screen width
        // regardless of whether the body is split into two columns - it swaps between this and
        // DecksChromeBar via AnimatedContent below, the same way it already did on narrow width.
        // (An earlier attempt split the bar itself into two side-by-side boxes matching the
        // body's column split - that left a blank gap whenever column 2 had nothing open, so it
        // was dropped in favor of always using this single full-width swap.)
        @Composable
        fun PaneChromeBar() {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = activePaneChrome.screenId,
                title = activePaneChrome.title,
                navigationIcon = {
                    TooltipIconButton(description = getText(R.string.back), onClick = { viewModel.popPane() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                    }
                },
                actions = activePaneChrome.actions,
                suppressShortcutsButton = activePaneChrome.suppressShortcutsButton,
                sheetButton = {
                    activePaneChrome.sheetButton()
                    OptionsSheetButton()
                }
            )
        }

        // --- UI Structure ---
        Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            val paneStackForChrome by viewModel.paneStack.collectAsState()
            val reducedMotionForChrome = LocalReducedMotion.current
            // Was a bare `if`, swapping chrome instantly with no animation at all — invisible
            // regardless of how the pane body itself animated (confirmed via a real on-device
            // PerfDebug check: entering Study Hub by button press goes through this pane path,
            // and its app-bar swap was the one piece not sliding, while the keyboard-shortcut
            // path — the real NavHost route, bypassing this entirely — already slid correctly).
            // Mirrors the pane body's own proven AnimatedContent transitionSpec above exactly
            // (same durations/easing/direction), so the chrome now moves with the body instead
            // of cutting ahead of it.
            AnimatedContent(
                targetState = paneStackForChrome.size > 1,
                transitionSpec = {
                    if (!targetState && !transitionSettled) {
                        // NavHost itself is still mid-transition into this screen — that
                        // transition already owns this motion; don't double it with our own
                        // slide (same reasoning as the pane body's own AnimatedContent above).
                        androidx.compose.animation.EnterTransition.None togetherWith ExitTransition.None
                    } else if (reducedMotionForChrome) {
                        fadeIn(animationSpec = tween(100)) togetherWith fadeOut(animationSpec = tween(100))
                    } else if (targetState) {
                        // Forward: a deeper pane becomes active — slide + fade in from the right.
                        (fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                            slideInHorizontally(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) }) togetherWith
                            (fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) +
                                slideOutHorizontally(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { fullWidth -> -cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) })
                    } else {
                        // Backward: returning to the deck-list chrome — slide + fade in from the left.
                        (fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                            slideInHorizontally(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> -cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) }) togetherWith
                            (fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) +
                                slideOutHorizontally(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { fullWidth -> cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) })
                    }
                },
                label = "decksTopBarChromeTransition"
            ) { deep ->
                if (deep) {
                    PaneChromeBar()
                } else {
                    DecksChromeBar()
                }
            }
        }
    ) { padding ->
        // The merged Options sheet - shows only the tabs relevant to what is currently visible on
        // screen (Decks/Sets vs Study Hub/Sessions). Always exposes a single "Sort" tab; when both
        // Decks and Study Hub are visible side by side in 2-column mode, a ConnectedButtonGroup at
        // the top of the Sort tab switches between Decks and Sessions sort.
        run {
            val paneStackForSheet by viewModel.paneStack.collectAsState()
            val topPane = paneStackForSheet.lastOrNull()
            val paneOpen = paneStackForSheet.size > 1
            val decksVisible = !paneOpen || showSplitColumns
            val setsVisible = paneOpen && topPane is net.ericclark.studiare.PaneDestination.SetManager
            val sessionsVisible = paneOpen && topPane is net.ericclark.studiare.PaneDestination.StudyModeSelection
            val decksOrSetsVisible = decksVisible || setsVisible
            val paneSortContent = activePaneChrome.sortContent
            val hasDecksSort = decksOrSetsVisible
            val hasSessionsSort = sessionsVisible && paneSortContent != null

            // When both Decks and Study Hub are visible side by side in 2-column mode, default the
            // Sort tab's gate to Sessions (1) whenever Study Hub opens in column 2.
            var selectedSortDomain by rememberSaveable { mutableIntStateOf(1) }
            LaunchedEffect(sessionsVisible) {
                if (sessionsVisible) selectedSortDomain = 1
            }

            val sortTab = if (hasDecksSort || hasSessionsSort) {
                net.ericclark.studiare.screens.UI_Components.SideSheetTabSpec(
                    id = "sort",
                    icon = Icons.Default.Sort,
                    label = getText(R.string.sort_shortcuts_sheet_tab_sort),
                    content = {
                        when {
                            hasDecksSort && hasSessionsSort -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    ConnectedButtonGroup(
                                        items = listOf(0, 1),
                                        selected = selectedSortDomain,
                                        onSelected = { selectedSortDomain = it },
                                        labelFor = { domain ->
                                            if (domain == 0) getText(R.string.decks)
                                            else getText(R.string.sort_section_cards)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(dimensions.spacingMedium))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Spacer(Modifier.height(dimensions.spacingMedium))
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        AnimatedContent(
                                            targetState = selectedSortDomain,
                                            transitionSpec = {
                                                fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(150))
                                            },
                                            label = "mergedSortDomainContent"
                                        ) { domain ->
                                            if (domain == 0) deckSortContent() else paneSortContent()
                                        }
                                    }
                                }
                            }
                            hasSessionsSort -> paneSortContent()
                            else -> deckSortContent()
                        }
                    }
                )
            } else null

            val layoutTab = if (decksOrSetsVisible) {
                net.ericclark.studiare.screens.UI_Components.SideSheetTabSpec(
                    id = "layout",
                    icon = Icons.Default.ViewQuilt,
                    label = getText(R.string.layout_header),
                    content = {
                    val canUseHorizontalTree = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Home View picker: Tiles vs Tree — gates the controls below.
                        net.ericclark.studiare.screens.UI_Components.SideSheetSection(
                            title = getText(R.string.home_view),
                            description = getText(R.string.home_view_desc),
                            showDivider = true
                        ) {
                            ConnectedButtonGroup(
                                items = listOf(DeckViewMode.GRID, DeckViewMode.TREE),
                                selected = currentViewMode,
                                onSelected = { newMode ->
                                    if (newMode != currentViewMode) {
                                        userInitiatedDeckViewModeChange = true
                                        viewModel.setDeckViewMode(if (newMode == DeckViewMode.GRID) 0 else 1)
                                    }
                                },
                                labelFor = { mode ->
                                    if (mode == DeckViewMode.GRID) getText(R.string.tiles_view_label)
                                    else getText(R.string.tree_view_label)
                                },
                                alwaysShowIcon = true,
                                iconFor = { mode, checked ->
                                    val isGrid = mode == DeckViewMode.GRID
                                    net.ericclark.studiare.components.MaterialSymbol(
                                        codepoint = if (isGrid) net.ericclark.studiare.components.MaterialSymbols.CARDS_STACK
                                        else net.ericclark.studiare.components.MaterialSymbols.ACCOUNT_TREE,
                                        contentDescription = null,
                                        fill = if (checked) 1f else 0f,
                                        size = ToggleButtonDefaults.IconSize
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        AnimatedContent(
                            targetState = currentViewMode,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(150))
                            },
                            label = "homeSideSheetLayoutGatedControls"
                        ) { selectedViewMode ->
                            if (selectedViewMode == DeckViewMode.GRID) {
                                val showColumnLayout = canSplitColumns && savedStop != null
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    // Display Sets (Tiles-only)
                                    net.ericclark.studiare.screens.UI_Components.SideSheetSection(
                                        title = getText(R.string.display_sets),
                                        description = getText(R.string.display_sets_desc),
                                        showDivider = showColumnLayout
                                    ) {
                                        ConnectedButtonGroup(
                                            items = listOf(
                                                DeckSetsDisplayMode.OFF,
                                                DeckSetsDisplayMode.UNDER_DECKS,
                                                DeckSetsDisplayMode.BESIDE_DECKS
                                            ),
                                            selected = deckSetsDisplayMode,
                                            onSelected = { viewModel.setDeckSetsDisplayMode(it) },
                                            labelFor = { it.asString() },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            equalWidth = false,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    // Column Layout (Tiles-only, desktop widths where a split fits)
                                    if (showColumnLayout) {
                                        net.ericclark.studiare.screens.UI_Components.SideSheetSection(
                                            title = getText(R.string.decks_column_layout_title),
                                            description = getText(R.string.decks_column_layout_desc),
                                            showDivider = false
                                        ) {
                                            net.ericclark.studiare.screens.UI_Components.ColumnLayoutSnapPicker(
                                                snapStops = column1SnapWidths,
                                                screenWidth = screenWidth,
                                                selectedStopIndex = if (savedStop == -1) -1 else activeStopIndex,
                                                onSelectStop = { idx ->
                                                    val wantsSplit = idx >= 0
                                                    if (wantsSplit != showSplitColumns) {
                                                        userInitiatedColumnModeChange = true
                                                    }
                                                    viewModel.setDecksColumnSplitStop(idx)
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                showContainer = false,
                                                includeSingleOption = true,
                                                showTitle = false,
                                                wrapFlow = false,
                                                horizontalAlignment = Alignment.Start,
                                                fillWidthColumns = 2
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Tree Layout (Tree-only; Horizontal offered on Expanded widths only)
                                val treeOptions = if (canUseHorizontalTree) {
                                    listOf(TreeLayoutMode.VERTICAL, TreeLayoutMode.HORIZONTAL, TreeLayoutMode.PANES)
                                } else {
                                    listOf(TreeLayoutMode.VERTICAL, TreeLayoutMode.PANES)
                                }
                                net.ericclark.studiare.screens.UI_Components.SideSheetSection(
                                    title = getText(R.string.tree_layout),
                                    description = getText(R.string.tree_layout_desc),
                                    showDivider = false
                                ) {
                                    ConnectedButtonGroup(
                                        items = treeOptions,
                                        selected = resolvedTreeLayoutMode,
                                        onSelected = { mode ->
                                            if (mode != resolvedTreeLayoutMode) {
                                                userInitiatedTreeLayoutChange = true
                                                viewModel.setTreeLayoutMode(mode)
                                            }
                                        },
                                        labelFor = { mode ->
                                            when (mode) {
                                                TreeLayoutMode.VERTICAL -> getText(R.string.tree_layout_vertical)
                                                TreeLayoutMode.HORIZONTAL -> getText(R.string.tree_layout_horizontal)
                                                TreeLayoutMode.PANES -> getText(R.string.tree_layout_panes)
                                            }
                                        },
                                        alwaysShowIcon = true,
                                        stackIconAboveLabel = true,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        equalWidth = false,
                                        iconFor = { mode, checked ->
                                            val codepoint = when (mode) {
                                                TreeLayoutMode.VERTICAL -> net.ericclark.studiare.components.MaterialSymbols.LAN
                                                TreeLayoutMode.HORIZONTAL -> net.ericclark.studiare.components.MaterialSymbols.ACCOUNT_TREE
                                                TreeLayoutMode.PANES -> net.ericclark.studiare.components.MaterialSymbols.VIEW_WEEK
                                            }
                                            net.ericclark.studiare.components.MaterialSymbol(
                                                codepoint = codepoint,
                                                contentDescription = null,
                                                fill = if (checked) 1f else 0f,
                                                size = ToggleButtonDefaults.IconSize
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
                )
            } else null
            val shortcutsTab = net.ericclark.studiare.screens.UI_Components.SideSheetTabSpec(
                id = "shortcuts",
                icon = Icons.Default.Keyboard,
                label = getText(R.string.session_sheet_tab_keyboard),
                content = {
                    val primaryScreen = if (decksVisible) ShortcutScreen.DECKS else activePaneChrome.screenId
                    val extraScreens = if (decksVisible && paneOpen && activePaneChrome.screenId != ShortcutScreen.DECKS) {
                        listOf(activePaneChrome.screenId)
                    } else {
                        emptyList()
                    }
                    KeyboardShortcutsContent(
                        viewModel = viewModel,
                        currentScreen = primaryScreen,
                        extraScreens = extraScreens,
                        listMaxHeight = 2000.dp
                    )
                }
            )
            net.ericclark.studiare.screens.UI_Components.ModalOptionsSheet(
                isOpen = optionsSheetOpen,
                onDismiss = { optionsSheetOpen = false },
                tabs = listOfNotNull(layoutTab, sortTab, shortcutsTab),
                initialTabId = optionsSheetInitialTabId
            )
        }

        val shortcutRegistry = LocalShortcutRegistry.current
        DisposableEffect(shortcutRegistry, currentViewModeInt) {
            val toggleView: () -> Unit = {
                viewModel.setDeckViewMode(if (currentViewModeInt == 0) 1 else 0)
            }
            shortcutRegistry?.register(Key.V, toggleView)
            onDispose { shortcutRegistry?.unregister(Key.V, toggleView) }
        }
        val column1KeyDispatcher = remember { net.ericclark.studiare.screens.UI_Components.TileGridKeyDispatcher() }
        val column2KeyDispatcher = remember { net.ericclark.studiare.screens.UI_Components.TileGridKeyDispatcher() }
        val treeKeyDispatcher = remember { net.ericclark.studiare.screens.UI_Components.TileGridKeyDispatcher() }
        var activeKeyboardPaneIndex by remember { mutableIntStateOf(0) }
        var autoFocusColumn2OnPush by remember { mutableStateOf(false) }
        val currentPaneStack by viewModel.paneStack.collectAsState()
        val currentNavBackStackEntry by navController.currentBackStackEntryAsState()
        val isAtDeckListRoute = currentNavBackStackEntry?.destination?.route == "deckList" ||
            currentNavBackStackEntry == null
        LaunchedEffect(currentPaneStack.size, currentPaneStack.lastOrNull()?.paneKey) {
            if (currentPaneStack.size > 1) {
                activeKeyboardPaneIndex = 1
            } else {
                activeKeyboardPaneIndex = 0
                autoFocusColumn2OnPush = false
            }
        }
        Column(
            modifier = Modifier
                .padding(padding)
                .autoFocusable(
                    focusRequester = focusRequester,
                    enabled = !showUniversalSearch && !optionsSheetOpen && !fabMenuExpanded && isAtDeckListRoute,
                    reclaimKey = listOf(currentViewMode, resolvedTreeLayoutMode, currentPaneStack.size, currentNavBackStackEntry?.id)
                )
                .onPreviewKeyEvent { event ->
                    val canDispatchGridKeys = !showUniversalSearch &&
                        !optionsSheetOpen &&
                        !fabMenuExpanded &&
                        DialogTracker.openCount.intValue == 0
                    if (canDispatchGridKeys) {
                        val routeToColumn2 = currentPaneStack.size > 1 &&
                            (!showSplitColumns || activeKeyboardPaneIndex == 1)
                        val handled = if (routeToColumn2) {
                            column2KeyDispatcher.dispatch(event)
                        } else if (currentViewMode == DeckViewMode.GRID) {
                            column1KeyDispatcher.dispatch(event)
                        } else {
                            treeKeyDispatcher.dispatch(event)
                        }
                        if (handled) {
                            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                                EscapeKeyGuard.suppressNextKeyUp = true
                            }
                            return@onPreviewKeyEvent true
                        }
                    }
                    if (event.type == KeyEventType.KeyUp && event.key == Key.Slash && !event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed) {
                        showUniversalSearch = true
                        return@onPreviewKeyEvent true
                    }
                    false
                }
        ) {

            // ─────────────────────────────────────────────────────────────────────────

            // ── Three-layer overlay ───────────────────────────────────────────────────
            // Bottom → top stacking order:
            //   1. Deck grid/tree  — always composed, even during loading (deckGroups is empty
            //                   then so it's free). Pre-measuring means cards are ready the
            //                   instant the loading indicator clears — no gap.
            //   2. Empty state — fades independently of the other layers.
            //   3. Loading indicator — starts opaque, fades OUT with EnterTransition.None so it
            //                   can never accidentally flash back in on recomposition.
            // (layer1WouldBeVisible / deckTilesSettled / decksScreenContentReady are hoisted above
            // BoxWithConstraints & Scaffold so they aren't gated behind SubcomposeLayout.)

            Box(modifier = Modifier.fillMaxSize()) {

                // ── Layer 1: real deck layout ─────────────────────────────────────────
                // Also gated on layer1CompositionReady (see its own declaration above, and the
                // comment above stableScreenState's declaration) — without this, the heavy
                // grid/tree composition still happens immediately regardless of the loading
                // indicator drawn on top of it, since the indicator is just a visual overlay, not
                // a composition gate; the actual CPU cost is what swallows the NavHost transition's
                // frame budget. DEBUG-only (via layer1CompositionReady) — a release build's
                // AOT-compiled hot paths (baseline profile) were confirmed on-device not to need
                // this safety net, while debug is always JIT-interpreted regardless.
                //
                // Wrapped in AnimatedVisibility (not a plain if) with fadeIn, same pattern as
                // RecentsScreen's mainContentReady gate — now that stableScreenState no longer
                // forces the loading indicator to show on a returning visit (see above), this is
                // what covers that gap: once layer1CompositionReady flips true, the grid/tree
                // fades in instead of popping in instantly.
                androidx.compose.animation.AnimatedVisibility(
                    visible = layer1WouldBeVisible && deckTilesSettled,
                    enter = fadeIn(),
                    exit = ExitTransition.None,
                    modifier = Modifier.fillMaxSize()
                ) {
                    val selectedDeckId by viewModel.currentDeckId.collectAsState()
                    val selectedSetId by viewModel.currentSetId.collectAsState()

                    val paneStack by viewModel.paneStack.collectAsState()

                    // One back-handler pops the deepest layer, regardless of what it is.
                    androidx.activity.compose.BackHandler(enabled = paneStack.size > 1) {
                        viewModel.popPane()
                    }

                    // Renders a single pane's content. Factored out so it can be called both from
                    // the wide-layout 2-column Row below and from the narrow-layout AnimatedContent
                    // further down (exactly one pane on screen, crossfading to the next) without
                    // duplicating this ~230-line block. isActivePane/visiblePaneCount/availableWidth
                    // replace what used to be direct references to the Row's own state, since this
                    // doesn't always run inside that Row's scope.
                    @Composable
                    fun PaneContent(
                        dest: net.ericclark.studiare.PaneDestination,
                        isActivePane: Boolean,
                        visiblePaneCount: Int,
                        availableWidth: androidx.compose.ui.unit.Dp,
                        animateTileBounds: Boolean = true
                    ) {
                        // clipToBounds(): column 1's width animates (animatedColumn1Width) while
                        // this content is pinned to the *target* width via requiredWidth below, so
                        // the grid reflows to its final column count immediately rather than
                        // waiting for the box to finish resizing - this clip crops the difference
                        // cleanly instead of letting it bleed into column 2.
                        Box(Modifier.fillMaxSize().clipToBounds()) {
                            when (dest) {
                                is net.ericclark.studiare.PaneDestination.DeckList -> {
                                    // Pane-1 content. The grid/tree toggle used to
                                    // live here, above the content; it's now in the
                                    // top app bar's navigationIcon slot instead (see
                                    // the Scaffold's topBar above), so this is just
                                    // the grid/tree content itself.
                                    Box(Modifier.fillMaxHeight().requiredWidth(availableWidth)) {
                                        // Was a bare if/else — an instant, unanimated cut between
                                        // two entirely different composables (confirmed via reading
                                        // the code directly; the "grid<->flow crossfade" mentioned
                                        // in DeckGridContent's own comment below is an unrelated
                                        // animation inside that composable, not this toggle).
                                        // Material's "shared axis X" pattern instead of a plain
                                        // cross-fade: incoming content slides in (and fades in) from
                                        // whichever side the newly-selected toggle button sits on
                                        // relative to the previous one (items ordered Grid, Tree, so
                                        // Grid->Tree moves leftward, Tree->Grid rightward), while the
                                        // outgoing content slides a shorter distance the opposite way
                                        // and fades out faster - standard shared-axis timing/distance
                                        // asymmetry (exit fade finishes well before the slide ends).
                                        AnimatedContent(
                                            targetState = currentViewMode,
                                            transitionSpec = {
                                                // currentViewMode's own collectAsState seeds from
                                                // the DataStore flow's default before the real
                                                // persisted value has loaded, so a cold start whose
                                                // persisted mode differs from that default flips
                                                // this exact same targetState moments after first
                                                // composition - with nothing else to tell that
                                                // apart from an actual tap, play no transition at
                                                // all unless the toggle button itself was what
                                                // caused this change (see its own comment).
                                                if (!userInitiatedDeckViewModeChange) {
                                                    EnterTransition.None togetherWith ExitTransition.None
                                                } else {
                                                    val forward = targetState.ordinal > initialState.ordinal
                                                    val enterSpec = tween<androidx.compose.ui.unit.IntOffset>(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                                    val exitSpec = tween<androidx.compose.ui.unit.IntOffset>(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                                    if (forward) {
                                                        (slideInHorizontally(animationSpec = enterSpec) { width -> width / 3 } +
                                                            fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing))) togetherWith
                                                            (slideOutHorizontally(animationSpec = exitSpec) { width -> -width / 3 } +
                                                                fadeOut(animationSpec = tween(90, easing = androidx.compose.animation.core.FastOutLinearInEasing)))
                                                    } else {
                                                        (slideInHorizontally(animationSpec = enterSpec) { width -> -width / 3 } +
                                                            fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing))) togetherWith
                                                            (slideOutHorizontally(animationSpec = exitSpec) { width -> width / 3 } +
                                                                fadeOut(animationSpec = tween(90, easing = androidx.compose.animation.core.FastOutLinearInEasing)))
                                                    }
                                                }
                                            },
                                            modifier = Modifier.fillMaxSize(),
                                            label = "deckViewModeTransition"
                                        ) { mode ->
                                            if (mode == DeckViewMode.GRID) {
                                                DeckGridContent(
                                                    deckGroups,
                                                    dimensions,
                                                    navController,
                                                    viewModel,
                                                    displaySetsUnderDecks,
                                                    onDeleteRequested = { showDeleteDialog = it },
                                                    selection = selection,
                                                    useFlowLayout = shouldUseFlowLayout(gridLargeScreenLayout, windowWidthSizeClass),
                                                    // The *settled* pane width, not the live `paneWidth` this content actually
                                                    // sits inside (that one is still mid-spring right when a pane opens/closes).
                                                    // Column/flow math keyed off the live width forced a full relayout on every
                                                    // single frame of that spring *in addition to* the grid<->flow crossfade
                                                    // already running — two animations fighting over the same layout at once,
                                                    // which is what actually read as dropped frames/items jumping. Sizing off
                                                    // the stable target instead means only the outer AnimatedVisibility's width
                                                    // animates; the content underneath doesn't reflow mid-transition.
                                                    availableWidth = availableWidth,
                                                    animateTileBounds = animateTileBounds,
                                                    // Preserves this screen's existing behavior exactly - these three used to be
                                                    // hardcoded inside DeckGridContent/DeckSetGrid itself. They're now caller-
                                                    // supplied so Set Manager's own screen can call this same grid with its own
                                                    // (different) navigation, instead of maintaining a second, hand-copied grid
                                                    // that kept drifting out of sync on column count/tile width.
                                                    onStudyTopLevel = { deck, autoOpen ->
                                                        viewModel.pushPaneAfter("deckList", net.ericclark.studiare.PaneDestination.StudyModeSelection(deck.deck.id, autoOpen))
                                                    },
                                                    onEditTopLevel = { deck -> navController.navigate(viewModel.deckEditRoute(deck.deck.id)) },
                                                    onManageSetsTopLevel = { deck ->
                                                        viewModel.setCurrentDeckId(deck.deck.id)
                                                        viewModel.setCurrentSetId(null)
                                                    },
                                                    highlightScreenId = "deckList",
                                                    coachTipController = homeCoachTipController,
                                                    keyDispatcher = column1KeyDispatcher,
                                                    isKeyboardPaneActive = (visiblePaneCount == 1 && isActivePane) ||
                                                        (visiblePaneCount == 2 && (paneStack.size <= 1 || activeKeyboardPaneIndex == 0)),
                                                    onMoveFocusRightOut = if (visiblePaneCount == 2 && paneStack.size > 1) {
                                                        {
                                                            activeKeyboardPaneIndex = 1
                                                            column2KeyDispatcher.activateFocus()
                                                        }
                                                    } else null,
                                                    onKeyboardOpenPane = { autoFocusColumn2OnPush = true }
                                                )
                                            } else {
                                                // Map every parent deck/set id (at any nesting depth) to its sorted child set ids
                                                // using the same comparator as root decks and Set Manager so depth >= 2 sub-sets
                                                // also respect deckSortMode and showPinnedDecksFirst.
                                                val allOrderedSetIds = remember(allDecksWithCards, deckSortMode, showPinnedDecksFirst) {
                                                    val comparator = viewModel.getDeckComparator(deckSortMode, showPinnedDecksFirst)
                                                    allDecksWithCards
                                                        .filter { it.deck.parentDeckId != null }
                                                        .map { DeckSummary(it.deck, it.cards.size) }
                                                        .groupBy { it.deck.parentDeckId!! }
                                                        .mapValues { (_, children) -> children.sortedWith(comparator).map { it.deck.id } }
                                                }
                                                DeckHierarchyTree(
                                                    decks = allDecksWithCards,
                                                    sessions = activeSessions,
                                                    navController = navController,
                                                    viewModel = viewModel,
                                                    orderedRootIds = deckGroups.map { it.first.deck.id },
                                                    orderedSetIds = allOrderedSetIds,
                                                    layoutMode = resolvedTreeLayoutMode,
                                                    userInitiatedLayoutChange = userInitiatedTreeLayoutChange,
                                                    selection = selection,
                                                    snackbarHostState = snackbarHostState,
                                                    snackbarScope = coroutineScope,
                                                    blockBackNavigation = fabMenuExpanded,
                                                    onBackupData = { showExportDialog = true },
                                                    coachTipController = homeCoachTipController,
                                                    sessionCoachTipController = treeSessionCoachTipController,
                                                    keyDispatcher = treeKeyDispatcher
                                                )
                                            }
                                        }


                                        // Scrim overlay to click-away and close the menu
                                        if (fabMenuExpanded) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.3f))
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) { fabMenuExpanded = false }
                                            )
                                        }

                                        if (selection.inSelectionMode) {
                                            // Grid shows a deck plus its immediate sets, while Tree can
                                            // show sets nested arbitrarily deep — either way, scope
                                            // Select All, SelectionCountTile, and AdvancedSelectionDialog
                                            // to the currently selected collection (root decks in
                                            // deckGroups + all of their nested descendants).
                                            val collectionScopedDecksWithCards = remember(deckGroups, allDecksWithCards) {
                                                val rootIds = deckGroups.map { it.first.deck.id }.toSet()
                                                filterDecksInRootCollection(allDecksWithCards, rootIds)
                                            }
                                            val allVisibleDeckSummaries = remember(deckGroups, collectionScopedDecksWithCards, currentViewMode) {
                                                if (currentViewMode == DeckViewMode.TREE) {
                                                    collectionScopedDecksWithCards.map { DeckSummary(it.deck, it.cards.size) }
                                                } else {
                                                    deckGroups.flatMap { (main, sets) -> listOf(main) + sets }
                                                }
                                            }
                                            // Resolves the current selection against the *full* deck
                                            // collection so an item picked via Advanced Selection or a
                                            // deep set always resolves cleanly for Pin/Unpin/Delete.
                                            val resolvedSelectedDecks = remember(selection.selected, allDecksWithCards) {
                                                allDecksWithCards.filter { it.deck.id in selection.selected }
                                                    .map { DeckSummary(it.deck, it.cards.size) }
                                            }
                                            // Tree-only: sessions use "session-<id>" selection keys.
                                            val selectedSessions = remember(selection.selected, activeSessions) {
                                                activeSessions.filter { "session-${it.id}" in selection.selected }
                                            }
                                            val onlySessionsSelected = selection.selected.isNotEmpty() &&
                                                selectedSessions.size == selection.selected.size
                                            val isMixedSelection = resolvedSelectedDecks.isNotEmpty() &&
                                                selectedSessions.isNotEmpty()

                                            fun pinSessionWithDefaultName(session: net.ericclark.studiare.data.ActiveSession) {
                                                val deckName = allDecksWithCards.find { it.deck.id == session.deckId }?.deck?.name.orEmpty()
                                                val pinName = session.name?.takeIf { it.isNotBlank() }
                                                    ?: net.ericclark.studiare.screens.UI_Components.defaultSessionPinName(context, session.mode, deckName)
                                                viewModel.pinSession(session, pinName)
                                            }

                                            val cardActions = when {
                                                onlySessionsSelected -> remember(selectedSessions, allDecksWithCards) {
                                                    listOf(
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
                                                            onClick = { showBulkRestartSessionsDialog = selectedSessions }
                                                        ),
                                                        if (net.ericclark.studiare.screens.UI_Components.allSelectedHaveAttribute(selectedSessions) { it.isPinned }) {
                                                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                                id = "unpin",
                                                                icon = Icons.Outlined.PushPin,
                                                                label = getText(context, R.string.unpin),
                                                                onClick = { selectedSessions.forEach { viewModel.unpinSession(it) } }
                                                            )
                                                        } else {
                                                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                                id = "pin",
                                                                icon = Icons.Default.PushPin,
                                                                label = getText(context, R.string.pin),
                                                                onClick = {
                                                                    val single = selectedSessions.singleOrNull()
                                                                    if (single != null && single.name.isNullOrBlank()) {
                                                                        sessionToPinFromSelection = single
                                                                    } else {
                                                                        selectedSessions.forEach { pinSessionWithDefaultName(it) }
                                                                    }
                                                                }
                                                            )
                                                        },
                                                        net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                            id = "delete",
                                                            icon = Icons.Default.Delete,
                                                            label = getText(context, R.string.delete),
                                                            isDestructive = true,
                                                            onClick = { showBulkDeleteSessionsDialog = selectedSessions }
                                                        )
                                                    )
                                                }
                                                isMixedSelection -> remember(resolvedSelectedDecks, selectedSessions, allDecksWithCards) {
                                                    val allPinned =
                                                        net.ericclark.studiare.screens.UI_Components.allSelectedHaveAttribute(resolvedSelectedDecks) { it.deck.isPinned } &&
                                                            net.ericclark.studiare.screens.UI_Components.allSelectedHaveAttribute(selectedSessions) { it.isPinned }
                                                    listOf(
                                                        if (allPinned) {
                                                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                                id = "unpin",
                                                                icon = Icons.Outlined.PushPin,
                                                                label = getText(context, R.string.unpin),
                                                                onClick = {
                                                                    resolvedSelectedDecks.forEach { viewModel.setDeckPinned(it.deck, false) }
                                                                    selectedSessions.forEach { viewModel.unpinSession(it) }
                                                                }
                                                            )
                                                        } else {
                                                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                                id = "pin",
                                                                icon = Icons.Filled.PushPin,
                                                                label = getText(context, R.string.pin),
                                                                onClick = {
                                                                    resolvedSelectedDecks.forEach { viewModel.setDeckPinned(it.deck, true) }
                                                                    selectedSessions.forEach { pinSessionWithDefaultName(it) }
                                                                }
                                                            )
                                                        },
                                                        net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                            id = "delete",
                                                            icon = Icons.Default.Delete,
                                                            label = getText(context, R.string.delete),
                                                            isDestructive = true,
                                                            onClick = { showBulkDeleteMixedDialog = resolvedSelectedDecks to selectedSessions }
                                                        )
                                                    )
                                                }
                                                else -> remember(selection.selected, allVisibleDeckSummaries, resolvedSelectedDecks) {
                                                    val selectedDeckIds = resolvedSelectedDecks.map { it.deck.id }
                                                    val selectAll = net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                        id = "selectAll",
                                                        icon = Icons.Default.SelectAll,
                                                        label = getText(context, R.string.select_all),
                                                        onClick = { selection.toggleAllWithin(allVisibleDeckSummaries.map { it.deck.id }.toSet()) }
                                                    )
                                                    val advancedSelection = net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                        id = "advancedSelection",
                                                        icon = Icons.Default.AccountTree,
                                                        label = getText(context, R.string.advanced_selection),
                                                        onClick = { showAdvancedSelectionDialog = true }
                                                    )
                                                    val clone = net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                        id = "clone",
                                                        icon = Icons.Default.ContentCopy,
                                                        label = getText(context, R.string.clone),
                                                        onClick = {
                                                            viewModel.cloneDecksForSelection(selectedDeckIds)
                                                            selection.exit()
                                                        }
                                                    )
                                                    val merge = net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                        id = "merge",
                                                        icon = Icons.Default.CallMerge,
                                                        label = getText(context, R.string.merge),
                                                        onClick = {
                                                            viewModel.mergeDecks(
                                                                selectedIds = selectedDeckIds,
                                                                onMerged = { survivorId ->
                                                                    selection.exit()
                                                                    navController.navigate("deckEditor?deckId=$survivorId&cameFromMerge=true")
                                                                },
                                                                onError = { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
                                                            )
                                                        }
                                                    )
                                                    if (resolvedSelectedDecks.isEmpty()) {
                                                        listOf(advancedSelection, selectAll)
                                                    } else {
                                                        val canMerge = resolvedSelectedDecks.size >= 2 &&
                                                            resolvedSelectedDecks.map { it.deck.parentDeckId }.distinct().size == 1
                                                        val cloneMerge = listOfNotNull(clone, merge.takeIf { canMerge })
                                                        val pinAction = if (net.ericclark.studiare.screens.UI_Components.allSelectedHaveAttribute(resolvedSelectedDecks) { it.deck.isPinned }) {
                                                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                                id = "unpin",
                                                                icon = Icons.Outlined.PushPin,
                                                                label = getText(context, R.string.unpin),
                                                                onClick = {
                                                                    resolvedSelectedDecks.forEach { viewModel.setDeckPinned(it.deck, false) }
                                                                }
                                                            )
                                                        } else {
                                                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                                id = "pin",
                                                                icon = Icons.Filled.PushPin,
                                                                label = getText(context, R.string.pin),
                                                                onClick = {
                                                                    resolvedSelectedDecks.forEach { viewModel.setDeckPinned(it.deck, true) }
                                                                }
                                                            )
                                                        }
                                                        val others = listOf(
                                                            pinAction,
                                                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                                id = "edit",
                                                                icon = Icons.Default.Edit,
                                                                label = getText(context, R.string.edit),
                                                                onClick = {
                                                                    val target = resolvedSelectedDecks.singleOrNull()
                                                                    selection.exit()
                                                                    if (target != null) {
                                                                        if (target.deck.parentDeckId == null) {
                                                                            navController.navigate(viewModel.deckEditRoute(target.deck.id))
                                                                        } else {
                                                                            setToEditFromSelection = target
                                                                        }
                                                                    }
                                                                }
                                                            ),
                                                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                                id = "delete",
                                                                icon = Icons.Default.Delete,
                                                                label = getText(context, R.string.delete),
                                                                isDestructive = true,
                                                                onClick = {
                                                                    showBulkDeleteDialog = resolvedSelectedDecks
                                                                }
                                                            )
                                                        )
                                                        listOf(advancedSelection) + cloneMerge + others.filter { it.id != "edit" || resolvedSelectedDecks.size == 1 } + selectAll
                                                    }
                                                }
                                            }
                                            val selectionTotalCount: Int? = when {
                                                isMixedSelection -> null
                                                onlySessionsSelected -> {
                                                    val maxVisiblePanes = net.ericclark.studiare.screens.UI_Components.computeMaxVisibleTreePanes(
                                                        availableWidth = availableWidth,
                                                        deckTileWidth = dimensions.deckTileWidth,
                                                        isCompactWidth = windowWidthSizeClass == WindowWidthSizeClass.Compact
                                                    )
                                                    val visibleSessionDeckIds = net.ericclark.studiare.screens.UI_Components.computeVisibleTreeSessionDeckIds(
                                                        layoutMode = resolvedTreeLayoutMode,
                                                        collectionScopedDecks = collectionScopedDecksWithCards,
                                                        expandedNodeIds = viewModel.treeExpandedNodeIds.toSet(),
                                                        selectedPath = viewModel.treeSelectedPath.toList(),
                                                        maxVisiblePanes = maxVisiblePanes
                                                    )
                                                    activeSessions
                                                        .count { it.deckId in visibleSessionDeckIds }
                                                        .coerceAtLeast(selectedSessions.size)
                                                }
                                                else -> allVisibleDeckSummaries.size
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
                                                        totalCount = selectionTotalCount,
                                                        modifier = Modifier.align(Alignment.TopCenter).offset(y = (-32).dp)
                                                    )
                                                }
                                            }
                                            if (showAdvancedSelectionDialog) {
                                                net.ericclark.studiare.screens.Dialogs.AdvancedSelectionDialog(
                                                    decks = collectionScopedDecksWithCards,
                                                    selection = selection,
                                                    actions = cardActions,
                                                    onDismiss = { showAdvancedSelectionDialog = false }
                                                )
                                            }
                                        } else {
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = (stableScreenState != 1 && expectDecks) || fabMenuExpanded,
                                            enter = expandVertically(expandFrom = Alignment.Bottom, animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()) +
                                                fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
                                            exit = shrinkVertically(shrinkTowards = Alignment.Bottom, animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) +
                                                fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(dimensions.paddingMedium)
                                        ) {
                                            // Add Deck / Import / Export live together in one FAB menu —
                                            // Sort and Settings stay as their own app bar buttons instead.
                                            Box(contentAlignment = Alignment.BottomEnd) {
                                                Column(
                                                    horizontalAlignment = Alignment.End,
                                                    verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
                                                    // Clears the main toggle FAB's larger (Medium, 80dp) unchecked size.
                                                    modifier = Modifier.padding(bottom = 80.dp + dimensions.spacingSmall)
                                                ) {
                                                    StaggeredFabMenuItem(
                                                        visible = fabMenuExpanded,
                                                        revealOrder = 2,
                                                        onClick = {
                                                            fabMenuExpanded = false
                                                            showExportDialog = true
                                                        },
                                                        icon = { Icon(Icons.Default.Upload, contentDescription = null) },
                                                        text = { Text(getText(R.string.decks_export)) },
                                                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                                                    )
                                                    StaggeredFabMenuItem(
                                                        visible = fabMenuExpanded,
                                                        revealOrder = 1,
                                                        onClick = {
                                                            fabMenuExpanded = false
                                                            importLauncher.launch(arrayOf("*/*"))
                                                        },
                                                        icon = { Icon(Icons.Default.Download, contentDescription = null) },
                                                        text = { Text(getText(R.string.decks_import)) },
                                                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                                                    )
                                                    StaggeredFabMenuItem(
                                                        visible = fabMenuExpanded,
                                                        revealOrder = 0,
                                                        onClick = {
                                                            fabMenuExpanded = false
                                                            navController.navigate("deckEditor")
                                                        },
                                                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                                                        text = { Text(getText(R.string.deck_create)) },
                                                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                                                    )
                                                }

                                                val isDecksPaneActiveForFab = currentPaneStack.size <= 1 || (showSplitColumns && activeKeyboardPaneIndex == 0)
                                                TooltipBox(
                                                    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                                                        if (fabMenuExpanded) TooltipAnchorPosition.Start else TooltipAnchorPosition.Above
                                                    ),
                                                    tooltip = { PlainTooltip { Text(getText(R.string.deck_create)) } },
                                                    state = rememberTooltipState()
                                                ) {
                                                    ToggleFloatingActionButton(
                                                        checked = fabMenuExpanded,
                                                        onCheckedChange = { fabMenuExpanded = it },
                                                        containerSize = ToggleFloatingActionButtonDefaults.containerSizeMedium(),
                                                        containerCornerRadius = ToggleFloatingActionButtonDefaults.containerCornerRadiusMedium(),
                                                        // Default TopEnd anchors the shrink-to-X animation at the top-right
                                                        // corner of the (larger) unchecked bounding box; BottomEnd keeps it
                                                        // anchored where the FAB visually sits, at the bottom-right.
                                                        contentAlignment = Alignment.BottomEnd,
                                                        modifier = if (isDecksPaneActiveForFab) {
                                                            Modifier.withShortcut(
                                                                Key.N,
                                                                "N",
                                                                id = "decks.create_new"
                                                            ) { navController.navigate("deckEditor") }
                                                        } else Modifier
                                                    ) {
                                                        val imageVector by remember {
                                                            derivedStateOf {
                                                                if (checkedProgress > 0.5f) Icons.Filled.Close else Icons.Filled.Layers
                                                            }
                                                        }
                                                        Icon(
                                                            painter = rememberVectorPainter(imageVector),
                                                            contentDescription = getText(R.string.deck_actions),
                                                            modifier = Modifier.animateIcon(
                                                                { checkedProgress },
                                                                size = ToggleFloatingActionButtonDefaults.iconSizeMedium()
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        }
                                    } // closes the new outer Box(Modifier.fillMaxSize())
                                }

                                is net.ericclark.studiare.PaneDestination.SetManager -> {
                                    val parentDeck =
                                        allDecksWithCards.find { it.deck.id == dest.deckId }
                                    if (parentDeck != null) {
                                        val setsForDeck = allDecksWithCards
                                            .filter { it.deck.parentDeckId == dest.deckId }
                                            .map { DeckSummary(it.deck, it.cards.size) }
                                        SetManagerScreen(
                                            navController = navController,
                                            parentDeck = parentDeck,
                                            sets = setsForDeck,
                                            viewModel = viewModel,
                                            isPane = true,
                                            // Sets can nest arbitrarily deep, so a multi-level
                                            // jump-back matters whenever this pane's own ancestors
                                            // aren't each visible as their own column: always true
                                            // on a narrow phone (exactly one pane visible), and
                                            // also true in the wide 2-column layout whenever this
                                            // is column 2 and there's at least one hidden
                                            // intermediate pane between it and column 1 (the
                                            // Decks root) - paneStack.size > 2 means exactly that,
                                            // since column 1/2 only ever show paneStack's first
                                            // and last entries (paneStackSetManagerAncestors walks
                                            // the full logical paneStack regardless).
                                            showBreadcrumbsInPane = visiblePaneCount == 1 || paneStack.size > 2,
                                            onNavigateHomeInPane = { viewModel.popToPane("deckList") },
                                            onNavigateToDeckInPane = { deckId -> viewModel.popToPane("set:$deckId") },
                                            onChromeChanged = { chrome ->
                                                if (isActivePane) activePaneChrome =
                                                    chrome
                                            },
                                            availableWidth = availableWidth,
                                            externalKeyDispatcher = column2KeyDispatcher,
                                            isKeyboardPaneActive = (visiblePaneCount == 1 && isActivePane) ||
                                                (visiblePaneCount == 2 && activeKeyboardPaneIndex == 1),
                                            onMoveFocusLeftOut = if (visiblePaneCount == 2) {
                                                {
                                                    activeKeyboardPaneIndex = 0
                                                    column1KeyDispatcher.activateFocus()
                                                }
                                            } else null,
                                            autoFocusOnMount = autoFocusColumn2OnPush
                                        )
                                    }
                                }

                                is net.ericclark.studiare.PaneDestination.StudyModeSelection -> {
                                    val studyDeck =
                                        allDecksWithCards.find { it.deck.id == dest.deckId }
                                    if (studyDeck != null) {
                                        StudyModeSelectionScreen(
                                            navController = navController,
                                            deck = studyDeck,
                                            viewModel = viewModel,
                                            autoOpen = dest.autoOpen,
                                            isPane = true,
                                            // See the SetManager branch above for why this isn't
                                            // just visiblePaneCount == 1.
                                            showBreadcrumbsInPane = visiblePaneCount == 1 || paneStack.size > 2,
                                            onNavigateHomeInPane = { viewModel.popToPane("deckList") },
                                            onNavigateToDeckInPane = { deckId -> viewModel.popToPane("set:$deckId") },
                                            onChromeChanged = { chrome ->
                                                if (isActivePane) activePaneChrome =
                                                    chrome
                                            },
                                            externalKeyDispatcher = column2KeyDispatcher,
                                            isKeyboardPaneActive = (visiblePaneCount == 1 && isActivePane) ||
                                                (visiblePaneCount == 2 && activeKeyboardPaneIndex == 1),
                                            onMoveFocusLeftOut = if (visiblePaneCount == 2) {
                                                {
                                                    activeKeyboardPaneIndex = 0
                                                    column1KeyDispatcher.activateFocus()
                                                }
                                            } else null,
                                            autoFocusOnMount = autoFocusColumn2OnPush
                                        )
                                    }
                                }

                                is net.ericclark.studiare.PaneDestination.SavedSessions -> {
                                    // Wire up your saved-sessions screen here the same way,
                                    // once it exists — pushPane(PaneDestination.SavedSessions(deckId))
                                    // from wherever the user taps "Saved Sessions".
                                }
                            }
                        }
                    }

                    Box(Modifier.fillMaxSize()) {
                        val reducedMotion = LocalReducedMotion.current
                        // Shared direction-aware transition spec for both single-pane mode and
                        // desktop Column 2. Keyed on the full paneStack (with contentKey = top
                        // paneKey) so initialState still holds the pre-navigation stack — comparing
                        // stack sizes and ancestor membership accurately distinguishes push, pop,
                        // and lateral/cross-branch switches instead of inspecting an already-mutated
                        // paneStack.
                        val paneStackTransitionSpec: androidx.compose.animation.AnimatedContentTransitionScope<List<net.ericclark.studiare.PaneDestination>>.() -> androidx.compose.animation.ContentTransform = {
                            val targetTop = targetState.lastOrNull()
                            val enteringDeckList = targetTop is net.ericclark.studiare.PaneDestination.DeckList
                            val isPoppingToAncestor = targetState.size < initialState.size &&
                                (enteringDeckList || initialState.any { it.paneKey == targetTop?.paneKey })
                            if (enteringDeckList && !transitionSettled) {
                                // NavHost itself is still mid-transition into this screen (e.g.
                                // popping back from an editor or study mode) — that transition
                                // already owns this motion; don't stack our own slide on top.
                                EnterTransition.None togetherWith ExitTransition.None
                            } else if (reducedMotion) {
                                fadeIn(animationSpec = tween(100)) togetherWith fadeOut(animationSpec = tween(100))
                            } else if (targetState.size > initialState.size) {
                                // Forward: drilling deeper — slide + fade in from the right.
                                (fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                                    slideInHorizontally(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) }) togetherWith
                                    (fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) +
                                        slideOutHorizontally(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { fullWidth -> -cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) })
                            } else if (isPoppingToAncestor) {
                                // Backward: popping back to an ancestor pane (or root) — slide + fade in from the left.
                                (fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                                    slideInHorizontally(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> -cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) }) togetherWith
                                    (fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) +
                                        slideOutHorizontally(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { fullWidth -> cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) })
                            } else {
                                // Same-depth lateral or cross-branch switch (e.g. picking a
                                // different deck in Column 1 while Column 2 already has one open) —
                                // pure fade rather than a directional slide.
                                fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) togetherWith
                                    fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing))
                            }
                        }

                        // Compact, desktop too narrow to split (!canSplitColumns), and desktop
                        // explicitly toggled to 1-column mode (!showSplitColumns) all use the same
                        // single-pane AnimatedContent below. Only active 2-column mode uses the
                        // split Row, so 1-column navigation never runs a competing column-width
                        // spring or feeds live shrinking widths into DeckSetGrid. Switching between
                        // 1 and 2 columns crossfades cleanly when initiated by the toggle button.
                        AnimatedContent(
                            targetState = showSplitColumns,
                            transitionSpec = {
                                if (!userInitiatedColumnModeChange && !userInitiatedDeckViewModeChange) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else if (reducedMotion) {
                                    fadeIn(animationSpec = tween(100)) togetherWith fadeOut(animationSpec = tween(100))
                                } else {
                                    fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) togetherWith
                                        fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing))
                                }
                            },
                            label = "decksColumnModeTransition"
                        ) { splitColumns ->
                            if (!splitColumns) {
                                val currentTop = paneStack.lastOrNull()
                                AnimatedContent(
                                    targetState = paneStack,
                                    contentKey = { it.lastOrNull()?.paneKey },
                                    transitionSpec = paneStackTransitionSpec,
                                    label = "singlePaneTransition"
                                ) { stack ->
                                    val dest = stack.lastOrNull()
                                    if (dest != null) {
                                        PaneContent(
                                            dest = dest,
                                            isActivePane = dest.paneKey == currentTop?.paneKey,
                                            visiblePaneCount = 1,
                                            availableWidth = screenWidth
                                        )
                                    }
                                }
                            } else {
                                // Desktop 2-column split: Column 1 is permanently DeckList sized
                                // from its stable snap width (column1Width, never collapsing to
                                // 0.dp), separated by a plain divider from Column 2
                                // (paneStack.last(), showing the placeholder + column layout
                                // picker at root).
                                val animatedColumn1Width by androidx.compose.animation.core.animateDpAsState(
                                    targetValue = column1Width,
                                    animationSpec = motionScheme.defaultSpatialSpec(),
                                    label = "column1Width"
                                )
                                val minCol1 = column1SnapWidths.firstOrNull() ?: minPaneWidth
                                val maxCol1 = (column1SnapWidths.lastOrNull() ?: screenWidth).coerceAtLeast(minCol1)
                                val clampedColumn1Width = animatedColumn1Width.coerceIn(minCol1, maxCol1)
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Box(Modifier.width(clampedColumn1Width).fillMaxHeight()) {
                                        PaneContent(
                                            dest = net.ericclark.studiare.PaneDestination.DeckList,
                                            isActivePane = paneStack.last() is net.ericclark.studiare.PaneDestination.DeckList,
                                            visiblePaneCount = 2,
                                            availableWidth = column1Width
                                        )
                                    }

                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    Box(Modifier.weight(1f).fillMaxHeight()) {
                                        val currentTop = paneStack.lastOrNull()
                                        AnimatedContent(
                                            targetState = paneStack,
                                            contentKey = { it.lastOrNull()?.paneKey },
                                            transitionSpec = paneStackTransitionSpec,
                                            label = "column2Transition"
                                        ) { stack ->
                                            val dest = stack.lastOrNull()
                                            if (dest == null || dest is net.ericclark.studiare.PaneDestination.DeckList) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .verticalScroll(rememberScrollState())
                                                        .padding(dimensions.paddingLarge),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.TouchApp,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(40.dp)
                                                        )
                                                        Spacer(Modifier.height(12.dp))
                                                        Text(
                                                            text = getText(R.string.decks_column2_placeholder),
                                                            style = MaterialTheme.typography.bodyLarge,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        if (column1SnapWidths.size > 1) {
                                                            Spacer(Modifier.height(28.dp))
                                                            net.ericclark.studiare.screens.UI_Components.ColumnLayoutSnapPicker(
                                                                snapStops = column1SnapWidths,
                                                                screenWidth = screenWidth,
                                                                selectedStopIndex = activeStopIndex,
                                                                onSelectStop = { idx -> viewModel.setDecksColumnSplitStop(idx) }
                                                            )
                                                        }
                                                    }
                                                }
                                            } else {
                                                PaneContent(
                                                    dest = dest,
                                                    isActivePane = dest.paneKey == currentTop?.paneKey,
                                                    visiblePaneCount = 2,
                                                    availableWidth = column2Width
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Layer 2: empty state ───────────────────────────────────────────────
                // animateFloatAsState is scope-agnostic (works in BoxScope unlike the
                // ColumnScope-only AnimatedVisibility overload). Asymmetric durations:
                // 350 ms fade-in feels deliberate; 200 ms fade-out is snappy.
                val emptyAlpha by animateFloatAsState(
                    targetValue = if (stableScreenState == 1) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = if (stableScreenState == 1) 350 else 200,
                        easing = EaseInOut
                    ),
                    label = "emptyStateFade"
                )
                if (emptyAlpha > 0f) {
                    androidx.compose.foundation.layout.BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 32.dp, vertical = 24.dp)
                            .graphicsLayer { alpha = emptyAlpha },
                        contentAlignment = Alignment.Center
                    ) {
                        val buttonColumnWidth = (maxWidth * (2f / 3f)).coerceAtLeast(280.dp).coerceAtMost(maxWidth)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, emptyStateBadgeShape()),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Style,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(Modifier.height(16.dp))

                            Text(
                                text = getText(R.string.no_decks_yet),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(Modifier.height(32.dp))

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(buttonColumnWidth)
                            ) {
                                FilledTonalButton(
                                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp),
                                    shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                    contentPadding = PaddingValues(horizontal = 24.dp)
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null,
                                            modifier = Modifier.align(Alignment.CenterStart)
                                        )
                                        Text(
                                            text = getText(R.string.decks_import),
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = getText(R.string.decks_import_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )

                                Spacer(Modifier.height(16.dp))

                                FilledTonalButton(
                                    onClick = { navController.navigate("settings") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp),
                                    shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                    contentPadding = PaddingValues(horizontal = 24.dp)
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = Icons.Default.Sync,
                                            contentDescription = null,
                                            modifier = Modifier.align(Alignment.CenterStart)
                                        )
                                        Text(
                                            text = getText(R.string.backup_sync_button),
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = getText(R.string.backup_sync_button_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )

                                Spacer(Modifier.height(16.dp))

                                Button(
                                    onClick = { navController.navigate("deckEditor") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp),
                                    shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                    contentPadding = PaddingValues(horizontal = 24.dp)
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.align(Alignment.CenterStart)
                                        )
                                        Text(
                                            text = getText(R.string.deck_create),
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = getText(R.string.deck_create_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // ── Layer 3: loading indicator ────────────────────────────────────────
                // targetValue = 1f while loading, 0f once done. On first composition the
                // state is already 0 (loading) so the indicator is immediately fully opaque
                // — equivalent to EnterTransition.None. The 500 ms exit gives the grid
                // below time to fully measure before it's uncovered.
                val loadingAlpha by animateFloatAsState(
                    targetValue = if (stableScreenState == 0) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = if (stableScreenState == 0) 0 else 500,
                        easing = EaseInOut
                    ),
                    label = "loadingFade"
                )
                if (loadingAlpha > 0f) {
                    DelayedLoadingIndicator(isLoading = stableScreenState == 0, modifier = Modifier.graphicsLayer { alpha = loadingAlpha })
                }
            }
        }
    }
    }

    showDeleteDialog?.let { deckToDelete ->
        ConfirmationDialog(
            title = getText(R.string.delete_deck_question),
            text = stringResource(R.string.delete_deck_confirm, deckToDelete.deck.name),
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null) },
            confirmButtonText = getText(R.string.delete),
            confirmButtonColors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            onConfirm = {
                viewModel.deleteDeck(deckToDelete.deck.id) { snapshotDecks, snapshotCards ->
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = getText(context, R.string.deck_deleted),
                            actionLabel = getText(context, R.string.undo),
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreDeletedDeck(snapshotDecks, snapshotCards)
                        }
                    }
                }
                showDeleteDialog = null
            },
            onDismiss = { showDeleteDialog = null },
            onBackupData = { showExportDialog = true }
        )
    }

    showBulkDeleteDialog?.let { toDelete ->
        ConfirmationDialog(
            title = getText(R.string.delete_deck_question),
            text = stringResource(R.string.delete_decks_confirm_format, toDelete.size),
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null) },
            confirmButtonText = getText(R.string.delete),
            confirmButtonColors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            onBackupData = { showExportDialog = true },
            onConfirm = {
                viewModel.deleteDecks(toDelete.map { it.deck.id }) { snapshotDecks, snapshotCards ->
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = context.getString(R.string.decks_deleted_format, toDelete.size),
                            actionLabel = getText(context, R.string.undo),
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreDeletedDeck(snapshotDecks, snapshotCards)
                        }
                    }
                }
                showBulkDeleteDialog = null
                selection.exit()
            },
            onDismiss = { showBulkDeleteDialog = null }
        )
    }

    showBulkRestartSessionsDialog?.let { sessions ->
        ConfirmationDialog(
            title = getText(R.string.restart_session_title),
            text = getText(R.string.restart_session_desc),
            onConfirm = {
                sessions.forEach { viewModel.restartSession(it) }
                showBulkRestartSessionsDialog = null
                selection.exit()
            },
            onDismiss = { showBulkRestartSessionsDialog = null }
        )
    }

    showBulkDeleteSessionsDialog?.let { sessions ->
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
                showBulkDeleteSessionsDialog = null
                selection.exit()
            },
            onDismiss = { showBulkDeleteSessionsDialog = null },
            onBackupData = { showExportDialog = true }
        )
    }

    showBulkDeleteMixedDialog?.let { (decksToDelete, sessionsToDelete) ->
        val totalToDelete = decksToDelete.size + sessionsToDelete.size
        ConfirmationDialog(
            title = getText(R.string.delete_items_question),
            text = stringResource(R.string.delete_decks_confirm_format, totalToDelete),
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null) },
            confirmButtonText = getText(R.string.delete),
            confirmButtonColors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            onBackupData = { showExportDialog = true },
            onConfirm = {
                sessionsToDelete.forEach { viewModel.deleteSession(it) }
                viewModel.deleteDecks(decksToDelete.map { it.deck.id }) { snapshotDecks, snapshotCards ->
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = context.getString(R.string.items_deleted_format, totalToDelete),
                            actionLabel = getText(context, R.string.undo),
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreDeletedDeck(snapshotDecks, snapshotCards)
                            sessionsToDelete.forEach { viewModel.restoreDeletedSession(it) }
                        }
                    }
                }
                showBulkDeleteMixedDialog = null
                selection.exit()
            },
            onDismiss = { showBulkDeleteMixedDialog = null }
        )
    }

    setToEditFromSelection?.let { summary ->
        val heavySet = allDecksWithCards.find { it.deck.id == summary.deck.id }
        val heavyParent = heavySet?.deck?.parentDeckId?.let { parentId ->
            allDecksWithCards.find { it.deck.id == parentId }
        }
        if (heavySet != null && heavyParent != null) {
            net.ericclark.studiare.screens.Dialogs.ManualSetEditorDialog(
                navController = navController,
                parentDeck = heavyParent,
                setForEditing = heavySet,
                viewModel = viewModel,
                onDismiss = { setToEditFromSelection = null }
            )
        } else {
            setToEditFromSelection = null
        }
    }

    sessionToPinFromSelection?.let { session ->
        val deckName = allDecksWithCards.find { it.deck.id == session.deckId }?.deck?.name.orEmpty()
        net.ericclark.studiare.screens.UI_Components.PinNamingDialog(
            defaultName = net.ericclark.studiare.screens.UI_Components.defaultSessionPinName(context, session.mode, deckName),
            onDismiss = { sessionToPinFromSelection = null },
            onConfirm = { name ->
                sessionToPinFromSelection = null
                viewModel.pinSession(session, name)
            }
        )
    }
}
