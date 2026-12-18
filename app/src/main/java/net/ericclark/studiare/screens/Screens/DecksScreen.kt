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
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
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
    var showAdvancedSelectionDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    // Whether the merged Options sheet (one icon, far right of the app bar - see
    // ModalOptionsSheet below) is open. Replaces separate per-column sheet state now that Decks'
    // own sort and whatever pane is open share a single sheet instead of each drawing its own.
    var optionsSheetOpen by remember { mutableStateOf(false) }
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
    // The grid/tree toggle button's own connected-group shape/icon morph and the content area's
    // AnimatedContent crossfade (driven by the same currentViewMode) used to both start the instant
    // the button was tapped, competing for frame budget right as the button's own transition was
    // trying to run - both lost frames. Letting the button's local, immediate state drive its own
    // display, and only pushing that into the real (ViewModel-backed) currentViewMode once the
    // button's transition has had time to finish, means the content swap's own heavier recomposition
    // doesn't start until the button is done animating.
    var pendingDeckViewMode by remember { mutableStateOf<DeckViewMode?>(null) }
    val displayedDeckViewMode = pendingDeckViewMode ?: currentViewMode
    // Clears the override once the real (DataStore-backed) state has actually caught up to it -
    // not right after dispatching the change, which raced the DataStore write/flow re-emission and
    // very briefly fell back to displaying the stale currentViewMode in between.
    LaunchedEffect(currentViewMode) {
        if (pendingDeckViewMode == currentViewMode) pendingDeckViewMode = null
    }
    // currentViewMode's own collectAsState seeds from the DataStore flow's default before the
    // real persisted value has loaded, so on a cold start where that persisted value is Tree,
    // currentViewMode genuinely flips Grid->Tree moments after first composition - with nothing
    // to otherwise tell that apart from an actual tap, the content area's shared-axis transition
    // below played for it too. Set true only inside the toggle's own onSelected (the sole writer
    // of this state), so the transition only plays for a real tap; cleared again once that one
    // transition has been read, so a later non-tap change (if one ever existed) wouldn't wrongly
    // inherit a stale true from an earlier tap.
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
    val storedTreeLargeScreenLayout by viewModel.treeLargeScreenLayout.collectAsState()
    val treeLargeScreenLayout = DeckSetsDisplayMode.resolveTreeDirection(storedTreeLargeScreenLayout, windowWidthSizeClass, windowHeightSizeClass)
    val deckSetCountsSnapshot by viewModel.deckSetCountsSnapshot.collectAsState()

    // Map spacing mode to Dimensions
    val dimensions = LocalStudiareDimensions.current

    // --- Dialogs ---
    // The Sort tab's content for the Sort + Shortcuts side sheet below.
    val deckSortContent: @Composable () -> Unit = {
        val showPinnedFirst by viewModel.showPinnedDecksFirst.collectAsState()
        net.ericclark.studiare.screens.Dialogs.DeckSortContent(
            currentSortMode = deckSortMode,
            showPinnedFirst = showPinnedFirst,
            onDismiss = { optionsSheetOpen = false },
            onSortModeSelected = { viewModel.setDeckSortMode(it) },
            onShowPinnedFirstChange = { viewModel.setShowPinnedDecksFirst(it) }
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

    if (showUniversalSearch) {
        val searchCandidates = net.ericclark.studiare.screens.UI_Components.rememberSearchCandidates(viewModel) +
            net.ericclark.studiare.screens.UI_Components.rememberStaticSearchCandidates()
        val recentSearches by viewModel.recentSearches.collectAsState()
        net.ericclark.studiare.screens.UI_Components.UniversalSearchOverlay(
            candidates = searchCandidates,
            recentSearches = recentSearches,
            onClearRecentSearches = { viewModel.clearRecentSearches() },
            onSearchCommitted = { query -> viewModel.addRecentSearch(query) },
            onNavigate = { result ->
                net.ericclark.studiare.screens.UI_Components.navigateToSearchResult(
                    result = result,
                    viewModel = viewModel,
                    navController = navController,
                    allDecks = allDecksWithCards.map { it.deck },
                    onOpenTutorialTopic = { topicId -> tutorialTopicToShow = topicId }
                )
            },
            onDismiss = { showUniversalSearch = false }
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
        val column1SnapWidths = remember(screenWidth, dimensions.deckTileWidth, dimensions.spacingLarge, dimensions.paddingLarge) {
            buildList {
                var k = 1
                while (true) {
                    val width = dimensions.deckTileWidth * k + dimensions.spacingLarge * (k - 1) + dimensions.paddingLarge * 2
                    if (screenWidth - dividerThickness - width < minPaneWidth) break
                    add(width)
                    k++
                }
            }
        }
        // Persisted as a stop *index* (not a raw width) so a later window resize re-snaps to the
        // same relative stop instead of landing on an oddball width - see
        // decksColumnSplitStopFlow's own doc comment. -1 is the user's explicit choice, via the
        // app bar's column-count toggle, to collapse the split to a single column outright.
        val savedStop by viewModel.decksColumnSplitStop.collectAsState()
        // Desktop width, and wide enough for a real split - otherwise Decks just fills the
        // screen, same as the narrow/phone layout. This is the toggle's own visibility gate too:
        // there's no point offering a column-count choice when there isn't room for 2 anyway.
        val canSplitColumns = isDesktopWidth && column1SnapWidths.isNotEmpty()
        val showSplitColumns = canSplitColumns && savedStop != -1
        // The column-count toggle's own checked-state shape/icon morph plays out first (its
        // selected= binds to this local, immediate override), and only once that's settled does
        // showSplitColumns (ViewModel-backed, below) actually move - same reasoning, and same
        // pattern, as pendingDeckViewMode/displayedDeckViewMode above for the grid/tree toggle:
        // the heavier layout transition this drives (see effectiveColumn1Width further down)
        // shouldn't start competing with the button's own animation for frame budget.
        var pendingShowSplitColumns by remember { mutableStateOf<Boolean?>(null) }
        val displayedShowSplitColumns = pendingShowSplitColumns ?: showSplitColumns
        LaunchedEffect(showSplitColumns) {
            if (pendingShowSplitColumns == showSplitColumns) pendingShowSplitColumns = null
        }
        var column1Width by remember(column1SnapWidths) {
            val clampedStop = savedStop.coerceIn(0, column1SnapWidths.lastIndex.coerceAtLeast(0))
            mutableStateOf(if (column1SnapWidths.isEmpty()) minPaneWidth else column1SnapWidths[clampedStop])
        }
        // column1Width itself is only ever written by the drag handle below, so it survives a
        // round trip through 1-column mode untouched - toggling the split back on returns to
        // wherever it was left, not a reset. The REAL box width used on screen is a separate
        // animated value (effectiveColumn1Width/animatedColumn1Width further down) - but content
        // (availableWidth passed to PaneContent) is sized off this stable TARGET, not that live/
        // animating value. This is deliberate, not an oversight: feeding a live spring value
        // straight into grid/column math is exactly the bug this screen's transition jank came
        // from before (the spring briefly overshoots its target, and since column count is a
        // plain width/deckTileWidth division with no hysteresis, that overshoot could cross a
        // column boundary and back, reflowing the grid several times instead of once). Sizing
        // content off the stable target instead still lets it reflow immediately rather than
        // waiting for the box to finish resizing, but with exactly one column-count change per
        // drag/resize instead of several - clipToBounds() in PaneContent crops whatever gap this
        // leaves between content and the real, still-animating box underneath it.
        val column2Width = (screenWidth - dividerThickness - column1Width).coerceAtLeast(minPaneWidth)
        val density = androidx.compose.ui.platform.LocalDensity.current

        // The single shared Options sheet button - always part of whichever single, full-width
        // app bar is currently showing (DecksChromeBar's own slot when no pane is open,
        // PaneChromeBar's when one is) - never a separate floating element outside the bar.
        @Composable
        fun OptionsSheetButton() {
            net.ericclark.studiare.screens.UI_Components.SortShortcutsSheetButton(
                onClick = { optionsSheetOpen = !optionsSheetOpen },
                modifier = Modifier.withShortcut(Key.A, "A", id = "decks.sort") {
                    optionsSheetOpen = !optionsSheetOpen
                }
            )
        }

        // The column-count toggle - same bar-agnostic treatment as OptionsSheetButton above, so
        // it stays on screen whether DecksChromeBar or PaneChromeBar is currently showing (i.e.
        // whether or not column 2 actually has a pane open), rather than only being reachable
        // when column 2 is blank. Kept separate from the grid/tree toggle in DecksChromeBar's own
        // navigationIcon: that one picks how deck-list *content* displays, this one picks the
        // window's *layout*, so they're not read as one 3-way group.
        @Composable
        fun ColumnModeToggle() {
            if (!viewModel.isLoading && expectDecks && canSplitColumns) {
                ConnectedButtonGroup(
                    items = listOf(false, true),
                    selected = displayedShowSplitColumns,
                    labelFor = null,
                    alwaysShowIcon = true,
                    onSelected = { wantsTwoColumns ->
                        pendingShowSplitColumns = wantsTwoColumns
                        coroutineScope.launch {
                            // Give the button's own checked-state shape/icon morph time to finish
                            // before the real (ViewModel-backed) value flips and the heavier
                            // column-width transition starts - see pendingShowSplitColumns's own
                            // comment above.
                            kotlinx.coroutines.delay(300)
                            viewModel.setDecksColumnSplitStop(if (wantsTwoColumns) 1 else -1)
                        }
                    },
                    iconFor = { wantsTwoColumns, checked ->
                        net.ericclark.studiare.components.MaterialSymbol(
                            codepoint = if (wantsTwoColumns) net.ericclark.studiare.components.MaterialSymbols.VIEW_COLUMN
                                else net.ericclark.studiare.components.MaterialSymbols.VIEW_AGENDA,
                            contentDescription = if (wantsTwoColumns) getText(R.string.decks_two_columns) else getText(R.string.decks_one_column),
                            fill = if (checked) 1f else 0f,
                            size = ToggleButtonDefaults.IconSize
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    uncheckedShape = RoundedCornerShape(dimensions.cornerRadiusButton),
                    modifier = Modifier
                        .width(IntrinsicSize.Min)
                        .padding(end = 4.dp)
                )
            }
        }

        // The Decks-screen chrome (grid/tree toggle, collection switcher, search, sort/shortcuts)
        // - this is the single, full-width top app bar shown whenever no pane is open (swapped
        // for PaneChromeBar below via AnimatedContent when one is - there is only ever one bar).
        @Composable
        fun DecksChromeBar() {
                    CustomTopAppBar(
                        viewModel = viewModel,
                        screenId = ShortcutScreen.DECKS,
                        navigationIcon = {
                            // Grid/Tree view toggle — moved here from above the deck grid so it reads as
                            // a persistent app-bar control rather than screen content. Kept compact (a
                            // tight contentPadding override, not the group's normal full-size default)
                            // so it fits the app bar's existing height and stays narrow enough to leave
                            // the title room on any screen width.
                            if (!viewModel.isLoading && expectDecks) {
                                // Desktop and Expanded widths have enough room in this slot for the
                                // toggle to carry its own text instead of relying on the icon alone.
                                val showViewModeLabels = windowWidthSizeClass == WindowWidthSizeClass.Expanded ||
                                    net.ericclark.studiare.LocalIsDesktopWidth.current
                                ConnectedButtonGroup(
                                    items = listOf(DeckViewMode.GRID, DeckViewMode.TREE),
                                    selected = displayedDeckViewMode,
                                    labelFor = if (showViewModeLabels) {
                                        { mode -> if (mode == DeckViewMode.GRID) getText(R.string.tiles_view_label) else getText(R.string.tree_view_label) }
                                    } else null,
                                    alwaysShowIcon = true,
                                    onSelected = { newMode ->
                                        pendingDeckViewMode = newMode
                                        userInitiatedDeckViewModeChange = true
                                        coroutineScope.launch {
                                            // Approximates how long the connected group's own
                                            // checked-state shape/icon morph takes to settle - see
                                            // pendingDeckViewMode's own comment above.
                                            kotlinx.coroutines.delay(300)
                                            viewModel.setDeckViewMode(if (newMode == DeckViewMode.GRID) 0 else 1)
                                            // pendingDeckViewMode itself is cleared below, once
                                            // currentViewMode (DataStore-backed, so this dispatch
                                            // above doesn't land synchronously) actually catches up
                                            // to it - not here, which raced the DataStore write and
                                            // very briefly flipped the toggle back to the old value.
                                        }
                                    },
                                    iconFor = { mode, checked ->
                                        val isGrid = mode == DeckViewMode.GRID
                                        // Icons.Filled.GridView renders identically to its outlined
                                        // counterpart (no distinct filled glyph) - the Material Symbols
                                        // variable font's own FILL axis actually morphs the glyph, so use
                                        // that instead to get a real outline/filled difference on toggle.
                                        net.ericclark.studiare.components.MaterialSymbol(
                                            codepoint = if (isGrid) net.ericclark.studiare.components.MaterialSymbols.CARDS_STACK
                                                else net.ericclark.studiare.components.MaterialSymbols.ACCOUNT_TREE,
                                            contentDescription = if (isGrid) getText(R.string.tiles_view) else getText(R.string.tree_view),
                                            fill = if (checked) 1f else 0f,
                                            size = ToggleButtonDefaults.IconSize
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    // The unselected button otherwise gets the connected group's default
                                    // asymmetric leading/trailing shape (one rounded corner, one square
                                    // corner) meant for a longer row of buttons - looks like a mismatched
                                    // pill/rectangle pairing with only two buttons, so use one uniform
                                    // rounded rectangle for whichever button isn't selected instead.
                                    uncheckedShape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                    // CenterAlignedTopAppBar gives the navigationIcon slot a surprisingly
                                    // wide constraint (to keep the title symmetrically centered against
                                    // the actions on the other side) — ConnectedButtonGroup's ToggleButtons
                                    // use weight(1f) internally, so without this they stretched to fill
                                    // that whole slot instead of their own compact size. IntrinsicSize.Min
                                    // caps the width to what the content actually needs.
                                    modifier = Modifier
                                        .width(IntrinsicSize.Min)
                                        .padding(start = 4.dp)
                                )
                            }
                        },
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
                            ColumnModeToggle()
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
                    ColumnModeToggle()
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
                    } else if (targetState) {
                        // Forward: a deeper pane becomes active — slide + fade in from the right.
                        (fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                            slideInHorizontally(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> fullWidth / 4 }) togetherWith
                            (fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) +
                                slideOutHorizontally(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { fullWidth -> -fullWidth / 4 })
                    } else {
                        // Backward: returning to the deck-list chrome — slide + fade in from the left.
                        (fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                            slideInHorizontally(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> -fullWidth / 4 }) togetherWith
                            (fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) +
                                slideOutHorizontally(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { fullWidth -> fullWidth / 4 })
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
        // The merged Options sheet - Home's own sort always, the active pane's sort when one is
        // open (labeled per PaneChrome.sortTabLabel), and one Shortcuts tab covering both
        // screens' bindings. Built here (rather than per-column) since it's one sheet shared by
        // the whole screen, opened by the one button in the app bar above.
        run {
            val paneStackForSheet by viewModel.paneStack.collectAsState()
            val paneOpen = paneStackForSheet.size > 1
            val homeTab = net.ericclark.studiare.screens.UI_Components.SideSheetTabSpec(
                id = "home",
                icon = Icons.Default.Sort,
                label = getText(R.string.home_sort_tab_label),
                content = deckSortContent
            )
            val paneSortContent = activePaneChrome.sortContent
            val paneTab = if (paneOpen && paneSortContent != null) {
                net.ericclark.studiare.screens.UI_Components.SideSheetTabSpec(
                    id = "pane",
                    icon = Icons.Default.Sort,
                    label = activePaneChrome.sortTabLabel,
                    content = paneSortContent
                )
            } else null
            val shortcutsTab = net.ericclark.studiare.screens.UI_Components.SideSheetTabSpec(
                id = "shortcuts",
                icon = Icons.Default.Keyboard,
                label = getText(R.string.session_sheet_tab_keyboard),
                content = {
                    KeyboardShortcutsContent(
                        viewModel = viewModel,
                        currentScreen = ShortcutScreen.DECKS,
                        extraScreens = if (paneTab != null) listOf(activePaneChrome.screenId) else emptyList(),
                        listMaxHeight = 2000.dp
                    )
                }
            )
            net.ericclark.studiare.screens.UI_Components.ModalOptionsSheet(
                isOpen = optionsSheetOpen,
                onDismiss = { optionsSheetOpen = false },
                tabs = listOfNotNull(homeTab, paneTab, shortcutsTab)
            )
        }

        val createDeckKey = resolveShortcutKey(LocalShortcutRemaps.current, "decks.create_new", Key.N)
        Column(
            modifier = Modifier
                .padding(padding)
                .autoFocusable(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyUp) {
                        when {
                            event.key == createDeckKey -> {
                                navController.navigate("deckEditor")
                                return@onPreviewKeyEvent true
                            }

                            (event.isCtrlPressed && event.key == Key.F) || event.key == Key.Slash -> {
                                showUniversalSearch = true
                                return@onPreviewKeyEvent true
                            }

                            event.isAltPressed -> {
                                val num = when (event.key) {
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
                                if (num in deckGroups.indices) {
                                    val deckId = deckGroups[num].first.deck.id
                                    navController.navigate("studyModeSelection/$deckId")
                                    return@onPreviewKeyEvent true
                                }
                            }
                        }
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

            // Deck tiles decide which of two text styles their name renders at (see
            // DeckListItem's own nameStyle logic) by measuring against their real, laid-out
            // width — that measurement only lands a frame or two after a tile's very first
            // composition, same as any BoxWithConstraints-driven decision. Every tile that was
            // hidden behind the loading indicator already had that frame or two to settle while
            // invisible (deckGroups being non-empty is exactly what first gives them real content
            // to measure), but a *returning* visit to this screen skips the loading indicator
            // entirely (stableScreenState seeds straight to 2 from already-cached data, see its
            // own comment below) — so those tiles' settling was instead happening in full view,
            // visibly resizing/reflowing a beat after the screen appeared. Holding Layer 1's
            // reveal back by a couple of frames after it would otherwise show covers that
            // settling window the same way the loading indicator already covers the cold-start
            // case, regardless of which visit type this is.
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
                                                    highlightScreenId = "deckList"
                                                )
                                            } else {
                                                DeckHierarchyTree(
                                                    decks = allDecksWithCards,
                                                    sessions = activeSessions,
                                                    isLoading = viewModel.isLoading,
                                                    navController = navController,
                                                    viewModel = viewModel,
                                                    onNavigateAction = { },
                                                    orderedRootIds = deckGroups.map { it.first.deck.id },
                                                    orderedSetIds = deckGroups.associate { (main, sets) -> main.deck.id to sets.map { it.deck.id } },
                                                    useLargeScreenLayout = treeLargeScreenLayout,
                                                    selection = selection,
                                                    snackbarHostState = snackbarHostState,
                                                    onBackupData = { showExportDialog = true }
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
                                            // Grid only ever shows (and lets you select) a deck plus
                                            // its own immediate sets, so deckGroups' flatten is the
                                            // right "visible" scope there. Tree can select a set
                                            // nested arbitrarily deep, which deckGroups doesn't cover
                                            // at all — using the full collection here isn't just a
                                            // nicer Select All scope, it's required so a selected
                                            // deep-nested id actually resolves to a Deck for
                                            // pin/delete instead of silently doing nothing.
                                            val allVisibleDeckSummaries = remember(deckGroups, allDecksWithCards, currentViewMode) {
                                                if (currentViewMode == DeckViewMode.TREE) {
                                                    allDecksWithCards.map { DeckSummary(it.deck, it.cards.size) }
                                                } else {
                                                    deckGroups.flatMap { (main, sets) -> listOf(main) + sets }
                                                }
                                            }
                                            // Resolves the current selection against the *full* deck
                                            // collection, not just allVisibleDeckSummaries (which is
                                            // Grid-scoped) — needed so an item picked via the
                                            // Advanced Selection dialog (which can reach arbitrarily
                                            // deep-nested sets regardless of the current view) still
                                            // resolves correctly for Pin/Unpin/Delete.
                                            val resolvedSelectedDecks = remember(selection.selected, allDecksWithCards) {
                                                allDecksWithCards.filter { it.deck.id in selection.selected }
                                                    .map { DeckSummary(it.deck, it.cards.size) }
                                            }
                                            // Tree-only: sessions use "session-<id>" selection keys (see
                                            // DeckHierarchyTree's session cards). A selection made entirely of
                                            // those keys gets Study Hub's own session action set
                                            // (StudyScreens.kt:804-872) instead of the deck/set actions below —
                                            // there's no single "all visible sessions" scope on this screen the
                                            // way Study Hub has per-deck, so unlike deck/set selection this
                                            // doesn't offer a Select All of its own.
                                            val selectedSessions = remember(selection.selected, activeSessions) {
                                                activeSessions.filter { "session-${it.id}" in selection.selected }
                                            }
                                            val onlySessionsSelected = selection.selected.isNotEmpty() &&
                                                selectedSessions.size == selection.selected.size
                                            val cardActions = if (onlySessionsSelected) remember(selectedSessions) {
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
                                                            onClick = { selectedSessions.forEach { viewModel.unpinSession(it) }; selection.exit() }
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
                                                        onClick = { showBulkDeleteSessionsDialog = selectedSessions }
                                                    )
                                                )
                                            } else remember(selection.selected, allVisibleDeckSummaries, resolvedSelectedDecks) {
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
                                                        viewModel.cloneDecksForSelection(selection.selected.toList())
                                                        selection.exit()
                                                    }
                                                )
                                                val merge = net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                                    id = "merge",
                                                    icon = Icons.Default.CallMerge,
                                                    label = getText(context, R.string.merge),
                                                    onClick = {
                                                        val ids = selection.selected.toList()
                                                        viewModel.mergeDecks(
                                                            selectedIds = ids,
                                                            onMerged = { survivorId ->
                                                                selection.exit()
                                                                navController.navigate("deckEditor?deckId=$survivorId&cameFromMerge=true")
                                                            },
                                                            onError = { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
                                                        )
                                                    }
                                                )
                                                if (selection.selected.isEmpty()) {
                                                    listOf(advancedSelection, selectAll)
                                                } else {
                                                    val canMerge = selection.selected.size >= 2 &&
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
                                                                val targetId = selection.selected.firstOrNull()
                                                                selection.exit()
                                                                if (targetId != null) navController.navigate(viewModel.deckEditRoute(targetId))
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
                                                    listOf(advancedSelection) + cloneMerge + others.filter { it.id != "edit" || selection.selected.size == 1 } + selectAll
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
                                                        totalCount = allVisibleDeckSummaries.size,
                                                        modifier = Modifier.align(Alignment.TopCenter).offset(y = (-32).dp)
                                                    )
                                                }
                                            }
                                            if (showAdvancedSelectionDialog) {
                                                net.ericclark.studiare.screens.Dialogs.AdvancedSelectionDialog(
                                                    decks = allDecksWithCards,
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
                                                        modifier = Modifier.withShortcut(
                                                            Key.N,
                                                            "N"
                                                        ) { navController.navigate("deckEditor") }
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
                                            }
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
                                            }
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
                        // isDesktopWidth/screenWidth/column1SnapWidths/showSplitColumns/
                        // column1Width/animatedColumn1Width/column2Width/coroutineScope/density
                        // are all hoisted above the Scaffold call (shared with the split top app
                        // bar) - see that declaration block's own comment for why.
                        if (!isDesktopWidth) {
                            // Narrow/phone layout: exactly one pane is ever on screen.
                            // AnimatedContent instead of the Row below — both the outgoing and
                            // incoming pane's content are composed in the SAME Box bounds during
                            // the crossfade (not divided side-by-side the way Row would split
                            // them), and the outgoing pane stays composed for its own exit
                            // animation's duration instead of vanishing the instant it's popped
                            // from paneStack. The Row + per-pane AnimatedVisibility approach below
                            // can't do that: a popped pane simply stops being emitted into the Row
                            // at all, so its "exit" transition never gets a chance to play — which
                            // is exactly why Study Hub's own fade+slide-out wasn't appearing.
                            val currentTop = paneStack.lastOrNull()
                            AnimatedContent(
                                targetState = currentTop,
                                transitionSpec = {
                                    val enteringDeckList = targetState is net.ericclark.studiare.PaneDestination.DeckList
                                    if (enteringDeckList && !transitionSettled) {
                                        // NavHost itself is still mid-transition into this screen
                                        // (e.g. popping back from Simple Editor) — that transition
                                        // already owns this motion; don't double it with our own
                                        // slide (same reasoning as isRootDeckListPane below).
                                        androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                                    } else if (enteringDeckList) {
                                        // Backward: closing a pane, returning to the deck list —
                                        // slide + fade in from the LEFT, mirroring the forward
                                        // direction's from-the-right.
                                        (fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                                            slideInHorizontally(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> -fullWidth / 4 }) togetherWith
                                            (fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) +
                                                slideOutHorizontally(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { fullWidth -> fullWidth / 4 })
                                    } else {
                                        // Forward: opening a new pane — slide + fade in from the right.
                                        (fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                                            slideInHorizontally(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> fullWidth / 4 }) togetherWith
                                            (fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) +
                                                slideOutHorizontally(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { fullWidth -> -fullWidth / 4 })
                                    }
                                },
                                label = "singlePaneTransition"
                            ) { dest ->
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
                        // Desktop width: always exactly 2 columns, per Material 3's own
                        // list-detail guidance (it caps at 2 panes, deeper navigation stays inside
                        // the detail pane's own back-stack/breadcrumb trail rather than spawning a
                        // 3rd+ column) - this is also what let the per-pane width/column-count jank
                        // this session spent so long on just go away: column 1 is permanently
                        // PaneDestination.DeckList and never enters/exits/resizes-due-to-a-sibling,
                        // and column 2 is always paneStack.last() - a placeholder when that's still
                        // just DeckList (nothing drilled into yet), real content otherwise - both
                        // crossfading in place via a single AnimatedContent exactly like the
                        // narrow-layout single-pane branch above. No more N simultaneous
                        // side-by-side panes each needing to react to every other one's width
                        // animation, and column 2 never disappears, so there's no layout this
                        // screen can be in where a user sees only column 1 at desktop width.
                        if (!canSplitColumns) {
                            // Window's too narrow for a real 2-column split at this density -
                            // Decks fills the width with whatever's on top of the stack, same as
                            // the narrow layout.
                            PaneContent(
                                dest = paneStack.last(),
                                isActivePane = true,
                                visiblePaneCount = 1,
                                availableWidth = screenWidth
                            )
                        } else {
                            // Always the Row below, whether or not the column-count toggle is
                            // currently on - 1-column mode is reached by animating column 1's
                            // width to 0 (if column 2 already holds a real drilled-in pane, so
                            // that pane is what's left on screen) or to the full width (if column
                            // 2 is still just the "nothing selected" placeholder, so DeckList is
                            // what's left), rather than swapping to a structurally different
                            // single-pane composable. That gives the toggle (and a plain drill-
                            // in/out while already collapsed, which crosses the same boundary) a
                            // real width transition instead of an instant jump, and means
                            // "leaving column mode" always lands on whatever was open in column 2
                            // - never a reset back to the deck list.
                            val column2IsBlank = paneStack.last() is net.ericclark.studiare.PaneDestination.DeckList
                            val effectiveColumn1Width = when {
                                showSplitColumns -> column1Width
                                column2IsBlank -> screenWidth
                                else -> 0.dp
                            }
                            val animatedColumn1Width by androidx.compose.animation.core.animateDpAsState(
                                targetValue = effectiveColumn1Width,
                                animationSpec = motionScheme.defaultSpatialSpec(),
                                label = "column1Width"
                            )
                            val animatedDividerWidth by androidx.compose.animation.core.animateDpAsState(
                                targetValue = if (showSplitColumns) 24.dp else 0.dp,
                                animationSpec = motionScheme.defaultSpatialSpec(),
                                label = "columnDividerWidth"
                            )
                            val clampedDividerWidth = animatedDividerWidth.coerceIn(0.dp, 24.dp)
                            // The spring settling at 0.dp (collapsing while column 2 holds a real
                            // pane) can overshoot slightly negative before it settles - Modifier.width
                            // then passes that straight to Constraints.fixed, which throws rather than
                            // clamping. coerceIn guards both ends; only the lower one is reachable in
                            // practice; the upper one is a no-cost safety match for it.
                            val clampedColumn1Width = animatedColumn1Width.coerceIn(0.dp, screenWidth)
                            // DeckSetGrid's own math (DecksScreenLayouts.kt) subtracts padding from
                            // availableWidth before computing tile positions fed to animateBounds/
                            // LookaheadScope, which goes negative (and crashes) below this. Gating
                            // on the STABLE effectiveColumn1Width (as everywhere else in this Row)
                            // would flip content off at the very first frame of a collapse, while
                            // the box itself - sized off the live, still-animating clampedColumn1Width
                            // - is still visibly large, leaving an empty box for the whole shrink.
                            // Only in this one case (shrinking toward a 0 target, i.e. column 2 holds
                            // a real pane) is content gated on the live width instead, so it shrinks
                            // away together with the box rather than vanishing out from under it;
                            // the other two cases (split, or growing toward a blank column 2's full
                            // width) keep the stable target like before - their targets are never
                            // small enough to risk this.
                            val minSafeDeckListWidth = dimensions.paddingLarge * 2
                            val collapsingToPane = !showSplitColumns && !column2IsBlank
                            val column1ContentWidth = if (collapsingToPane) clampedColumn1Width else effectiveColumn1Width
                            Row(modifier = Modifier.fillMaxSize()) {
                                Box(Modifier.width(clampedColumn1Width).fillMaxHeight()) {
                                    if (!collapsingToPane || column1ContentWidth > minSafeDeckListWidth) {
                                        PaneContent(
                                            dest = net.ericclark.studiare.PaneDestination.DeckList,
                                            isActivePane = paneStack.last() is net.ericclark.studiare.PaneDestination.DeckList,
                                            visiblePaneCount = if (showSplitColumns) 2 else 1,
                                            availableWidth = column1ContentWidth
                                        )
                                    }
                                }

                                // Draggable divider - same pattern as CrosswordMode's own side-sheet
                                // drag handle (CrosswordMode.kt): a generous full-height hit target
                                // for the gesture, but only a small centered pill is drawn, so it
                                // reads as "drag from that spot" rather than "drag the whole
                                // divider line." Drag previews a width anywhere between the first
                                // and last snap stop; releasing snaps to whichever stop is nearest,
                                // like Gmail's resizable list/reading-pane split. The hit box itself
                                // also animates away (24dp <-> 0) while collapsing - an earlier
                                // version kept it a constant 24dp to keep the Row's width math
                                // simpler, but a constant-width, empty Box with nothing drawn inside
                                // it is exactly a permanent blank gap next to column 2's content,
                                // which is the bug this was meant to avoid in the first place.
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(clampedDividerWidth)
                                        .then(
                                            if (showSplitColumns) {
                                                Modifier.draggable(
                                                    orientation = Orientation.Horizontal,
                                                    state = rememberDraggableState { delta ->
                                                        column1Width = (column1Width + with(density) { delta.toDp() })
                                                            .coerceIn(column1SnapWidths.first(), column1SnapWidths.last())
                                                    },
                                                    onDragStopped = {
                                                        val nearest = column1SnapWidths.minByOrNull { kotlin.math.abs((it - column1Width).value) }
                                                            ?: column1SnapWidths.first()
                                                        column1Width = nearest
                                                        val idx = column1SnapWidths.indexOf(nearest)
                                                        coroutineScope.launch { viewModel.setDecksColumnSplitStop(idx) }
                                                    }
                                                )
                                            } else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (showSplitColumns) {
                                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(48.dp)
                                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
                                        )
                                    }
                                }

                                Box(Modifier.weight(1f).fillMaxHeight()) {
                                    val lastDest = paneStack.last()
                                    AnimatedContent(
                                        targetState = lastDest,
                                        transitionSpec = {
                                            // Column 2 never shows DeckList's real grid/tree content
                                            // (that's always column 1) - when lastDest is DeckList,
                                            // the content lambda below renders the "nothing
                                            // selected" placeholder instead, so every transition
                                            // here is either into/out of that placeholder or a
                                            // genuine drill-in/drill-out between two non-root panes.
                                            val forward = targetState.paneKey != initialState.paneKey &&
                                                paneStack.indexOfFirst { it.paneKey == targetState.paneKey } >
                                                paneStack.indexOfFirst { it.paneKey == initialState.paneKey }
                                            if (forward) {
                                                (fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                                                    slideInHorizontally(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> fullWidth / 4 }) togetherWith
                                                    (fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) +
                                                        slideOutHorizontally(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { fullWidth -> -fullWidth / 4 })
                                            } else {
                                                (fadeIn(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                                                    slideInHorizontally(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullWidth -> -fullWidth / 4 }) togetherWith
                                                    (fadeOut(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) +
                                                        slideOutHorizontally(animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { fullWidth -> fullWidth / 4 })
                                            }
                                        },
                                        label = "column2Transition"
                                    ) { dest ->
                                        if (dest is net.ericclark.studiare.PaneDestination.DeckList) {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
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
                                            }
                                        } else {
                                            PaneContent(
                                                dest = dest,
                                                isActivePane = dest.paneKey == lastDest.paneKey,
                                                visiblePaneCount = if (showSplitColumns) 2 else 1,
                                                availableWidth = if (showSplitColumns) column2Width else screenWidth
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
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp)
                            .graphicsLayer { alpha = emptyAlpha },
                        contentAlignment = Alignment.Center
                    ) {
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
                // Tree view draws its own loading indicator, so this one is grid-only.
                if (loadingAlpha > 0f && currentViewMode == DeckViewMode.GRID) {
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
}
