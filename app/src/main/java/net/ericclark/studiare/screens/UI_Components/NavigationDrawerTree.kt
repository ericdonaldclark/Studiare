package net.ericclark.studiare.screens.UI_Components

import net.ericclark.studiare.screens.UI_Components.SessionInfoDialog
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.onRightClick
import net.ericclark.studiare.highlightFlash
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.*
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import net.ericclark.studiare.withShortcut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import androidx.compose.foundation.combinedClickable
import net.ericclark.studiare.ConfirmationDialog
import net.ericclark.studiare.data.ActiveSession
import net.ericclark.studiare.data.DeckWithCards
import net.ericclark.studiare.data.asString
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import net.ericclark.studiare.LocalWindowWidthSizeClass
import net.ericclark.studiare.screens.Dialogs.CreateSetOptionsDialog
import net.ericclark.studiare.screens.Dialogs.ManualSetEditorDialog
import net.ericclark.studiare.screens.Dialogs.SetCreationAction
import net.ericclark.studiare.screens.Dialogs.SetCreationDialogHost
import net.ericclark.studiare.screens.Dialogs.studyRouteFor

@Composable
fun DeckHierarchyTree(
    decks: List<DeckWithCards>,
    sessions: List<ActiveSession>,
    isLoading: Boolean,
    navController: NavController,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    onNavigateAction: () -> Unit,
    // Deck ids in the order (and with the collection filter) the grid view uses.
    orderedRootIds: List<String>? = null,
    orderedSetIds: Map<String, List<String>> = emptyMap(),
    // Settings: the desktop column browser (off = original accordion) and loading indicator (off = skeleton).
    useLargeScreenLayout: Boolean = true,
    useLoadingIndicator: Boolean = true,
    selection: SelectionController,
    snackbarHostState: SnackbarHostState,
    onBackupData: () -> Unit
) {
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val motionScheme = MaterialTheme.motionScheme
    val dimensions = LocalStudiareDimensions.current

    val rootDecks = if (orderedRootIds != null) {
        val byId = decks.associateBy { it.deck.id }
        orderedRootIds.mapNotNull { byId[it] }
    } else decks.filter { it.deck.parentDeckId == null }

    // Universal search's "jump to deck" hand-off — same pendingHighlight mechanism
    // DeckSetGrid uses (consumePendingHighlight("deckList")), so whichever view (grid or tree)
    // happens to be mounted when a search result is picked is the one that consumes it.
    val lazyListState = rememberLazyListState()
    var highlightedId by remember { mutableStateOf<String?>(null) }
    val pendingHighlightVersion by viewModel.pendingHighlightVersion.collectAsState()
    val useColumns = useLargeScreenLayout && windowWidthSizeClass != WindowWidthSizeClass.Compact
    LaunchedEffect(pendingHighlightVersion, useColumns) {
        val targetId = viewModel.consumePendingHighlight("deckList") ?: return@LaunchedEffect
        // Root-to-target chain (inclusive), walked up via parentDeckId — needed either way: the
        // desktop column browser needs every ancestor selected to open the chain of columns down
        // to the target; the mobile accordion needs every ancestor *expanded* for the same reason.
        val byId = decks.associateBy { it.deck.id }
        val chain = buildList {
            var current: String? = targetId
            while (current != null) {
                add(0, current)
                current = byId[current]?.deck?.parentDeckId
            }
        }
        if (chain.isEmpty()) return@LaunchedEffect
        if (useColumns) {
            viewModel.treeSelectedPath.clear()
            viewModel.treeSelectedPath.addAll(chain)
        } else {
            chain.dropLast(1).forEach { viewModel.treeExpandedNodeIds.add(it) }
            val rootIndex = rootDecks.indexOfFirst { it.deck.id == chain.first() }
            if (rootIndex >= 0) lazyListState.animateScrollToItem(rootIndex)
            highlightedId = targetId
        }
    }

    // Same gap to the app bar the grid view gets from its own content padding — this used to
    // come for free from a toggle row that sat above both views; now that it's moved into the
    // app bar itself, each view needs to supply its own top gap.
    Box(Modifier.fillMaxSize().padding(top = dimensions.paddingLarge)) {
    if (isLoading && useLoadingIndicator) {
        net.ericclark.studiare.DelayedLoadingIndicator(isLoading = isLoading)
    } else if (isLoading) {
        DrawerSkeletonLoader(
            modifier = Modifier.fillMaxWidth(),
            isWideScreen = useColumns
        )
    } else if (useColumns) {
        // Desktop: expanding a deck or set opens its content in a new column to the right
        // (a Miller-column browser) instead of accordion-expanding below it.
        DeckHierarchyColumns(
            rootDecks = rootDecks,
            allDecks = decks,
            allSessions = sessions,
            navController = navController,
            viewModel = viewModel,
            orderedSetIds = orderedSetIds,
            selection = selection,
            snackbarHostState = snackbarHostState,
            onBackupData = onBackupData
        )
    } else {
        // Cap the width and center it so the tree doesn't stretch across wide screens.
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(state = lazyListState, modifier = Modifier.widthIn(max = 960.dp).fillMaxWidth()) {
            itemsIndexed(rootDecks, key = { _, d -> d.deck.id }) { index, rootDeck ->
                DrawerDeckHierarchyNode(
                    deckWithCards = rootDeck,
                    allDecks = decks,
                    allSessions = sessions,
                    navController = navController,
                    viewModel = viewModel,
                    windowWidthSizeClass = windowWidthSizeClass,
                    onNavigateAction = onNavigateAction,
                    depth = 0,
                    orderedSetIds = orderedSetIds,
                    // 1-9 open root decks, matching the grid's own numbered shortcuts.
                    shortcutIndex = index,
                    selection = selection,
                    highlightedDeckId = highlightedId,
                    snackbarHostState = snackbarHostState,
                    onBackupData = onBackupData,
                    modifier = Modifier.animateItem(
                        fadeInSpec = motionScheme.defaultEffectsSpec(),
                        fadeOutSpec = motionScheme.defaultEffectsSpec(),
                        placementSpec = motionScheme.defaultSpatialSpec()
                    )
                )
            }
        }
        }
    }
    }
}

/**
 * Desktop tree layout: a Miller-column browser. Column 0 lists root decks; selecting one opens a
 * new column to its right showing that deck's actions, saved sessions and child sets; selecting a
 * child does the same one level deeper, and so on. Clicking the already-selected row again closes
 * it (and anything deeper).
 */
@Composable
internal fun DeckHierarchyColumns(
    rootDecks: List<DeckWithCards>,
    allDecks: List<DeckWithCards>,
    allSessions: List<ActiveSession>,
    navController: NavController,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    orderedSetIds: Map<String, List<String>>,
    selection: SelectionController,
    snackbarHostState: SnackbarHostState,
    onBackupData: () -> Unit
) {
    // selectedPath[d] = the id selected in column d; column d+1 (if present) shows its content.
    // Lives on the ViewModel (not remember) so it survives navigating to another screen and back.
    val selectedPath = viewModel.treeSelectedPath

    fun childrenOf(parentId: String?): List<DeckWithCards> {
        val children = if (parentId == null) rootDecks else allDecks.filter { it.deck.parentDeckId == parentId }
        val order = if (parentId == null) null else orderedSetIds[parentId]
        return if (order == null) children else {
            val rank = order.withIndex().associate { it.value to it.index }
            children.sortedBy { rank[it.deck.id] ?: Int.MAX_VALUE }
        }
    }

    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(selectedPath.size) {
        scope.launch { scrollState.animateScrollTo(scrollState.maxValue) }
    }

    // Column width: with just the root list open, it's half the screen, centered. Opening a
    // deck splits the available 2/3 of the screen into two 1/3-wide columns, still centered.
    // A third column fills the rest of the screen (three 1/3-wide columns). Beyond that, columns
    // stay 1/3-wide and the row scrolls horizontally instead of shrinking further.
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val totalColumns = 1 + selectedPath.size
        val targetColumnWidth = maxWidth / minOf(totalColumns + 1, 3)
        val targetBlockWidth = targetColumnWidth * totalColumns
        val targetViewportWidth = targetBlockWidth.coerceAtMost(maxWidth)

        // M3 Expressive fluid motion: existing columns resize smoothly (rather than snapping)
        // whenever a column opens or closes elsewhere in the row.
        val motionScheme = MaterialTheme.motionScheme
        val columnWidth by androidx.compose.animation.core.animateDpAsState(
            targetValue = targetColumnWidth,
            animationSpec = motionScheme.defaultSpatialSpec(),
            label = "treeColumnWidth"
        )
        val viewportWidth by androidx.compose.animation.core.animateDpAsState(
            targetValue = targetViewportWidth,
            animationSpec = motionScheme.defaultSpatialSpec(),
            label = "treeViewportWidth"
        )

        Box(
            modifier = Modifier
                .width(viewportWidth)
                .fillMaxHeight()
                .horizontalScroll(scrollState)
        ) {
            Row(modifier = Modifier.fillMaxHeight()) {
                TreeColumn(
                    node = null,
                    children = childrenOf(null),
                    selectedChildId = selectedPath.getOrNull(0),
                    width = columnWidth,
                    allDecks = allDecks,
                    allSessions = allSessions,
                    navController = navController,
                    viewModel = viewModel,
                    onSelectChild = { id ->
                        if (selectedPath.getOrNull(0) == id) selectedPath.clear()
                        else { selectedPath.clear(); selectedPath.add(id) }
                    },
                    selection = selection,
                    snackbarHostState = snackbarHostState,
                    onBackupData = onBackupData
                )
                // Columns still composed for this frame: everything selectedPath wants, plus any
                // column that was just removed (closed, or replaced by a sibling at the same
                // depth) but hasn't finished its own exit animation yet. Deriving the rendered
                // list directly from selectedPath would drop a closed column from composition the
                // instant it's deselected, which never gives its AnimatedVisibility a chance to
                // play — it would just vanish. depthKey ties each entry to its position so a
                // sibling swap at the same depth is treated as "close this one, open that one"
                // rather than reusing the old column's exit state for the new id.
                val renderedColumns = remember { androidx.compose.runtime.mutableStateListOf<TreeColumnEntry>() }
                LaunchedEffect(selectedPath.toList()) {
                    val wanted = selectedPath.withIndex().map { (i, id) -> i to id }
                    for ((i, id) in wanted) {
                        if (renderedColumns.none { it.depthKey == i && it.deckId == id }) {
                            renderedColumns.add(TreeColumnEntry(deckId = id, depthKey = i))
                        }
                    }
                    val wantedSet = wanted.toSet()
                    for (entry in renderedColumns) {
                        // Also revives an entry that's reselected while still mid-exit (rapid
                        // close-then-reopen of the same column) instead of leaving it stuck
                        // animating out forever.
                        entry.visibleState.targetState = (entry.depthKey to entry.deckId) in wantedSet
                    }
                }
                // Prune columns once their exit animation has actually finished.
                LaunchedEffect(renderedColumns.size) {
                    snapshotFlow {
                        renderedColumns.filter { !it.visibleState.targetState && it.visibleState.isIdle }
                    }.collect { done ->
                        if (done.isNotEmpty()) renderedColumns.removeAll(done)
                    }
                }

                for (entry in renderedColumns.sortedBy { it.depthKey }) {
                    val node = allDecks.find { it.deck.id == entry.deckId }
                    if (node == null) continue
                    val atDepth = entry.depthKey
                    key(entry.deckId, atDepth) {
                        // Newly opened columns fade and slide in from the right, alongside their
                        // divider; closed ones fade and slide back out the same way, instead of
                        // popping in or out abruptly.
                        androidx.compose.animation.AnimatedVisibility(
                            visibleState = entry.visibleState,
                            enter = androidx.compose.animation.fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) +
                                    androidx.compose.animation.slideInHorizontally(
                                        animationSpec = motionScheme.defaultSpatialSpec(),
                                        initialOffsetX = { fullWidth -> fullWidth / 3 }
                                    ),
                            exit = androidx.compose.animation.fadeOut(animationSpec = motionScheme.defaultEffectsSpec()) +
                                    androidx.compose.animation.slideOutHorizontally(
                                        animationSpec = motionScheme.defaultSpatialSpec(),
                                        targetOffsetX = { fullWidth -> fullWidth / 3 }
                                    )
                        ) {
                            Row {
                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                TreeColumn(
                                    node = node,
                                    children = childrenOf(node.deck.id),
                                    selectedChildId = selectedPath.getOrNull(atDepth + 1),
                                    width = columnWidth,
                                    allDecks = allDecks,
                                    allSessions = allSessions,
                                    navController = navController,
                                    viewModel = viewModel,
                                    onSelectChild = { id ->
                                        if (selectedPath.getOrNull(atDepth + 1) == id) {
                                            while (selectedPath.size > atDepth + 1) selectedPath.removeAt(selectedPath.size - 1)
                                        } else {
                                            while (selectedPath.size > atDepth + 1) selectedPath.removeAt(selectedPath.size - 1)
                                            selectedPath.add(id)
                                        }
                                    },
                                    selection = selection,
                                    snackbarHostState = snackbarHostState,
                                    onBackupData = onBackupData
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * One rendered tree column's identity and animation state. [depthKey] is its position in
 * selectedPath (not [TreeColumn]'s own node depth concept) so a sibling swap at the same depth
 * is recognized as closing the old entry and opening a new one, each animating independently,
 * rather than one entry silently changing which deck it points at mid-animation.
 */
private class TreeColumnEntry(val deckId: String, val depthKey: Int) {
    val visibleState = androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true }
}

/**
 * One column of the desktop tree browser. When [node] is null this is the root deck list (no
 * header/actions). Otherwise it shows [node]'s own action buttons and saved sessions above a list
 * of its children, each of which opens the next column when tapped.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TreeColumn(
    node: DeckWithCards?,
    children: List<DeckWithCards>,
    selectedChildId: String?,
    width: androidx.compose.ui.unit.Dp,
    allDecks: List<DeckWithCards>,
    allSessions: List<ActiveSession>,
    navController: NavController,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    onSelectChild: (String) -> Unit,
    selection: SelectionController,
    snackbarHostState: SnackbarHostState,
    onBackupData: () -> Unit
) {
    val motionScheme = MaterialTheme.motionScheme
    Column(modifier = Modifier.width(width).fillMaxHeight()) {
        if (node != null) {
            Text(
                text = node.deck.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
            )
            TreeNodeDetail(node = node, allDecks = allDecks, allSessions = allSessions, navController = navController, viewModel = viewModel, selection = selection, snackbarHostState = snackbarHostState, onBackupData = onBackupData)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (children.isEmpty() && node != null) {
                item {
                    Text(
                        text = getText(R.string.no_sub_sets),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            } else {
                itemsIndexed(children, key = { _, c -> c.deck.id }) { index, child ->
                    TreeChildRow(
                        deckWithCards = child,
                        allDecks = allDecks,
                        viewModel = viewModel,
                        isSelected = child.deck.id == selectedChildId,
                        onClick = { onSelectChild(child.deck.id) },
                        // 1-9 open the root deck list's items, matching the grid's own shortcuts;
                        // deeper columns don't reuse the same keys.
                        shortcutIndex = if (node == null) index else -1,
                        modifier = Modifier.animateItem(
                            fadeInSpec = motionScheme.defaultEffectsSpec(),
                            fadeOutSpec = motionScheme.defaultEffectsSpec(),
                            placementSpec = motionScheme.defaultSpatialSpec()
                        ),
                        multiSelected = selection.isSelected(child.deck.id),
                        selectionMode = selection.inSelectionMode,
                        onToggleSelect = { selection.toggle(child.deck.id) },
                        onLongClick = { selection.enterWith(child.deck.id) },
                        snackbarHostState = snackbarHostState,
                        onBackupData = onBackupData
                    )
                }
            }
        }
    }
}

/** Action buttons, saved sessions and their dialogs for whichever node a column's header represents. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TreeNodeDetail(
    node: DeckWithCards,
    allDecks: List<DeckWithCards>,
    allSessions: List<ActiveSession>,
    navController: NavController,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    selection: SelectionController,
    snackbarHostState: SnackbarHostState,
    onBackupData: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    var showNewSessionDialog by remember(node.deck.id) { mutableStateOf(false) }
    var showSetEditor by remember(node.deck.id) { mutableStateOf(false) }
    var pendingResume by remember(node.deck.id) { mutableStateOf<ActiveSession?>(null) }
    var sessionMenuId by remember(node.deck.id) { mutableStateOf<String?>(null) }
    var sessionToRestart by remember(node.deck.id) { mutableStateOf<ActiveSession?>(null) }
    var sessionForDetails by remember(node.deck.id) { mutableStateOf<ActiveSession?>(null) }
    var sessionToDelete by remember(node.deck.id) { mutableStateOf<ActiveSession?>(null) }

    val activeStudyState = viewModel.studyState
    LaunchedEffect(activeStudyState?.sessionId, pendingResume) {
        val pending = pendingResume
        if (pending != null && activeStudyState?.sessionId == pending.id) {
            navController.navigate(studyRouteFor(pending.mode))
            pendingResume = null
        }
    }

    val isDeck = node.deck.parentDeckId == null
    val deckSessions = allSessions.filter { it.deckId == node.deck.id }.sortedByDescending { it.lastAccessed }

    sessionForDetails?.let { session -> SessionInfoDialog(session = session, onDismiss = { sessionForDetails = null }) }
    sessionToRestart?.let { session ->
        ConfirmationDialog(
            title = getText(R.string.restart_session_title),
            text = getText(R.string.restart_session_desc),
            onConfirm = {
                val reset = viewModel.restartSession(session)
                sessionToRestart = null
                pendingResume = reset
                viewModel.resumeStudySession(reset)
            },
            onDismiss = { sessionToRestart = null }
        )
    }
    sessionToDelete?.let { session ->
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
                sessionToDelete = null
            },
            onDismiss = { sessionToDelete = null },
            onBackupData = onBackupData
        )
    }
    if (showSetEditor) {
        val parentDeck = allDecks.find { it.deck.id == node.deck.parentDeckId }
        if (parentDeck != null) {
            ManualSetEditorDialog(
                navController = navController,
                parentDeck = parentDeck,
                setForEditing = node,
                viewModel = viewModel,
                onDismiss = { showSetEditor = false }
            )
        }
    }
    LaunchedEffect(showNewSessionDialog) {
        if (!showNewSessionDialog) return@LaunchedEffect
        // Falls back to the same last-used category the Study Hub's own FAB defaults to.
        viewModel.requestCreateSession(node, viewModel.lastStudyCategory.value)
        showNewSessionDialog = false
    }

    if (node.cards.isNotEmpty() || isDeck) {
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReversedActionButton(Icons.Default.Edit, "Edit") {
                if (isDeck) navController.navigate(viewModel.deckEditRoute(node.deck.id)) else showSetEditor = true
            }
            val latestSession = deckSessions.firstOrNull()
            ReversedActionButton(
                Icons.Default.PlayArrow,
                getText(R.string.resume_last_session),
                enabled = latestSession != null
            ) {
                latestSession?.let { session -> pendingResume = session; viewModel.resumeStudySession(session) }
            }
            ReversedActionButton(
                Icons.Default.Refresh,
                getText(R.string.restart_last_session),
                enabled = latestSession != null
            ) {
                latestSession?.let { session -> sessionToRestart = session }
            }
            ReversedActionButton(Icons.Default.Add, getText(R.string.new_study_session)) {
                showNewSessionDialog = true
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (deckSessions.isNotEmpty()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(deckSessions) { session ->
                val sessionInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val sessionKey = "session-${session.id}"
                var showRenameDialog by remember { mutableStateOf(false) }
                var showPinDialog by remember { mutableStateOf(false) }
                if (showRenameDialog) {
                    RenameDialog(
                        title = getText(R.string.rename_session_title),
                        currentName = session.name,
                        onDismiss = { showRenameDialog = false },
                        onConfirm = { newName -> showRenameDialog = false; viewModel.renameSession(session, newName) }
                    )
                }
                if (showPinDialog) {
                    PinNamingDialog(
                        defaultName = defaultSessionPinName(context, session.mode, node.deck.name),
                        onDismiss = { showPinDialog = false },
                        onConfirm = { name -> showPinDialog = false; viewModel.pinSession(session, name) }
                    )
                }
                Box {
                    SelectableTileOverlay(selected = selection.isSelected(sessionKey), shape = RoundedCornerShape(12.dp)) {
                    ElevatedCard(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .onRightClick { sessionMenuId = session.id }
                            .combinedClickable(
                                interactionSource = sessionInteractionSource,
                                indication = androidx.compose.foundation.LocalIndication.current,
                                onClick = {
                                    if (selection.inSelectionMode) selection.toggle(sessionKey)
                                    else { pendingResume = session; viewModel.resumeStudySession(session) }
                                },
                                onLongClick = { selection.enterWith(sessionKey) }
                            ),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        // width(IntrinsicSize.Min) keeps the tile hugging the row's own content
                        // width; a plain fillMaxWidth() here would stretch the whole tile to the
                        // LazyRow's full available width instead of staying compact.
                        Column(modifier = Modifier.width(IntrinsicSize.Min)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    sessionModeIcon(session),
                                    contentDescription = sessionModeDescription(session),
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(session.mode.asString(), style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    net.ericclark.studiare.components.formatTimeAgo(session.lastAccessed),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            // Experimental: a thin progress line under the session tile. May be reverted.
                            // A hand-drawn bar (not LinearProgressIndicator) so it has no library-imposed
                            // minimum width and stays exactly as wide as the row above it.
                            val sessionProgress = if (session.totalCards > 0) session.currentCardIndex.toFloat() / session.totalCards else 0f
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(sessionProgress.coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(1.5.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                    }
                    DropdownMenu(expanded = sessionMenuId == session.id, onDismissRequest = { sessionMenuId = null }) {
                        DropdownMenuItem(
                            text = { Text(getText(R.string.details)) },
                            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                            onClick = { sessionMenuId = null; sessionForDetails = session }
                        )
                        DropdownMenuItem(
                            text = { Text(getText(R.string.copy)) },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                            onClick = { sessionMenuId = null; viewModel.copySession(session) }
                        )
                        DropdownMenuItem(
                            text = { Text(getText(R.string.restart)) },
                            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                            onClick = { sessionMenuId = null; sessionToRestart = session }
                        )
                        DropdownMenuItem(
                            text = { Text(getText(R.string.rename)) },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = { sessionMenuId = null; showRenameDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text(if (session.isPinned) getText(R.string.unpin) else getText(R.string.pin)) },
                            leadingIcon = {
                                Icon(
                                    if (session.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                sessionMenuId = null
                                if (session.isPinned) viewModel.unpinSession(session) else showPinDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(getText(R.string.delete), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { sessionMenuId = null; sessionToDelete = session }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** A single selectable row in a desktop tree column; opens the next column when tapped. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TreeChildRow(
    deckWithCards: DeckWithCards,
    allDecks: List<DeckWithCards>,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    isSelected: Boolean,
    onClick: () -> Unit,
    shortcutIndex: Int = -1,
    modifier: Modifier = Modifier,
    multiSelected: Boolean = false,
    selectionMode: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onLongClick: () -> Unit = {},
    snackbarHostState: SnackbarHostState,
    onBackupData: () -> Unit
) {
    var showOverflow by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCreateSetOptions by remember { mutableStateOf(false) }
    var setCreationAction by remember { mutableStateOf<SetCreationAction?>(null) }
    val isDeck = deckWithCards.deck.parentDeckId == null
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    fun deleteDeckWithUndo() {
        viewModel.deleteDeck(deckWithCards.deck.id) { snapshotDecks, snapshotCards ->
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
    }

    if (showDeleteConfirm) {
        if (isDeck) {
            ConfirmationDialog(
                title = getText(R.string.delete_deck_question),
                text = stringResource(R.string.delete_deck_confirm, deckWithCards.deck.name),
                icon = { Icon(Icons.Default.DeleteForever, contentDescription = null) },
                confirmButtonText = getText(R.string.delete),
                confirmButtonColors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                onConfirm = { deleteDeckWithUndo(); showDeleteConfirm = false },
                onDismiss = { showDeleteConfirm = false },
                onBackupData = onBackupData
            )
        } else {
            ConfirmationDialog(
                title = getText(R.string.delete_set_question),
                text = stringResource(R.string.delete_set_confirm, deckWithCards.deck.name),
                onConfirm = { deleteDeckWithUndo(); showDeleteConfirm = false },
                onDismiss = { showDeleteConfirm = false },
                onBackupData = onBackupData
            )
        }
    }
    if (showCreateSetOptions) {
        CreateSetOptionsDialog(
            onSelect = { showCreateSetOptions = false; setCreationAction = it },
            onDismiss = { showCreateSetOptions = false }
        )
    }
    SetCreationDialogHost(
        parentDeck = deckWithCards,
        action = setCreationAction,
        viewModel = viewModel,
        onDismiss = { setCreationAction = null },
        snackbarHostState = snackbarHostState,
        onBackupData = onBackupData
    )

    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val keyMap = listOf(
        Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
        Key.Six, Key.Seven, Key.Eight, Key.Nine
    )
    Box(modifier = modifier.fillMaxWidth()) {
    SelectableTileOverlay(selected = multiSelected, shape = RoundedCornerShape(12.dp)) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .let {
                if (shortcutIndex in 0..8) it.withShortcut(keyMap[shortcutIndex], "${shortcutIndex + 1}") { onClick() } else it
            }
            .clip(RoundedCornerShape(12.dp))
            .onRightClick { showOverflow = true }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                onLongClick = onLongClick
            ) { if (selectionMode) onToggleSelect() else onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = deckWithCards.deck.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = pluralStringResource(R.plurals.cards_count, deckWithCards.cards.size, deckWithCards.cards.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Box {
                TooltipIconButton(description = getText(R.string.options_more), onClick = { showOverflow = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = getText(R.string.options_more))
                }
                // Rendered as two separate floating menu surfaces with a real gap between them
                // (not a divider line) so the destructive actions read as visually distinct from
                // "Create Set"/"Pin" — the outer DropdownMenu itself is made transparent/flat so
                // only the two inner Surfaces (each styled like a normal menu) are visible.
                DropdownMenu(
                    expanded = showOverflow,
                    onDismissRequest = { showOverflow = false },
                    containerColor = Color.Transparent,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    val pinned = deckWithCards.deck.isPinned
                    Surface(
                        shape = MenuDefaults.shape,
                        color = MenuDefaults.containerColor,
                        tonalElevation = MenuDefaults.TonalElevation,
                        shadowElevation = MenuDefaults.ShadowElevation
                    ) {
                        Column {
                            DropdownMenuItem(
                                text = { Text(getText(R.string.set_create)) },
                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                onClick = { showOverflow = false; showCreateSetOptions = true }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isDeck) getText(if (pinned) R.string.unpin_deck else R.string.pin_deck)
                                        else getText(if (pinned) R.string.unpin_set else R.string.pin_set)
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        tint = if (pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current
                                    )
                                },
                                onClick = { showOverflow = false; viewModel.toggleDeckPinned(deckWithCards.deck) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = MenuDefaults.shape,
                        color = MenuDefaults.containerColor,
                        tonalElevation = MenuDefaults.TonalElevation,
                        shadowElevation = MenuDefaults.ShadowElevation
                    ) {
                        Column {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isDeck) getText(R.string.delete_deck) else getText(R.string.delete_set),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { showOverflow = false; showDeleteConfirm = true }
                            )
                            if (allDecks.any { it.deck.parentDeckId == deckWithCards.deck.id }) {
                                DropdownMenuItem(
                                    text = { Text(getText(R.string.delete_all_sets), color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { showOverflow = false; setCreationAction = SetCreationAction.DELETE_ALL }
                                )
                            }
                        }
                    }
                }
            }
            // Its own tappable target, independent of the row's own click (which toggles
            // selection while selectionMode is on) — the only way left to open a still-closed
            // column for a row while selecting, since the row itself can't do both at once.
            TooltipIconButton(description = getText(R.string.open), onClick = onClick, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = getText(R.string.open),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    }
    // Overlaid, not laid out as Row content, so it never shifts the card count/overflow/open
    // button the way adding it to the Row's own content would. The 12.dp end padding here matches
    // the card's own end-inset (see its .padding(horizontal = 12.dp) above) plus a little extra
    // so the icon sits inside the card's right edge instead of floating past it.
    if (deckWithCards.deck.isPinned) {
        Icon(
            imageVector = Icons.Rounded.PushPin,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 20.dp)
                .size(18.dp)
        )
    }
    }
}
