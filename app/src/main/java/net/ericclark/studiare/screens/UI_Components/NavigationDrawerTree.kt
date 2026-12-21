package net.ericclark.studiare.screens.UI_Components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import net.ericclark.studiare.BreadcrumbsBar
import net.ericclark.studiare.screens.UI_Components.SessionInfoDialog
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.onRightClick
import net.ericclark.studiare.highlightFlash
import androidx.compose.foundation.background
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
import net.ericclark.studiare.ui.theme.LocalReducedMotion
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.MaxHorizontalSlideOffset
import net.ericclark.studiare.ui.theme.cappedSlideOffsetPx
import androidx.compose.foundation.combinedClickable
import net.ericclark.studiare.ConfirmationDialog
import net.ericclark.studiare.data.ActiveSession
import net.ericclark.studiare.data.DeckWithCards
import net.ericclark.studiare.data.TreeLayoutMode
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
    layoutMode: TreeLayoutMode = TreeLayoutMode.VERTICAL,
    userInitiatedLayoutChange: Boolean = false,
    selection: SelectionController,
    snackbarHostState: SnackbarHostState,
    onBackupData: () -> Unit
) {
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val motionScheme = MaterialTheme.motionScheme
    val dimensions = LocalStudiareDimensions.current
    val reducedMotion = LocalReducedMotion.current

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
    LaunchedEffect(pendingHighlightVersion, layoutMode) {
        val targetId = viewModel.consumePendingHighlight("deckList") ?: return@LaunchedEffect
        // Root-to-target chain (inclusive), walked up via parentDeckId — needed either way: the
        // panes browser needs every ancestor selected to open the path down to the target; the
        // vertical/horizontal tree needs every ancestor *expanded* for the same reason.
        val byId = decks.associateBy { it.deck.id }
        val chain = buildList {
            var current: String? = targetId
            while (current != null) {
                add(0, current)
                current = byId[current]?.deck?.parentDeckId
            }
        }
        if (chain.isEmpty()) return@LaunchedEffect
        when (layoutMode) {
            TreeLayoutMode.PANES -> {
                viewModel.treeSelectedPath.clear()
                viewModel.treeSelectedPath.addAll(chain)
            }
            TreeLayoutMode.VERTICAL -> {
                chain.dropLast(1).forEach { viewModel.treeExpandedNodeIds.add(it) }
                val rootIndex = rootDecks.indexOfFirst { it.deck.id == chain.first() }
                if (rootIndex >= 0) lazyListState.animateScrollToItem(rootIndex)
                highlightedId = targetId
            }
            TreeLayoutMode.HORIZONTAL -> {
                chain.dropLast(1).forEach { viewModel.treeExpandedNodeIds.add(it) }
                highlightedId = targetId
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
    if (isLoading) {
        net.ericclark.studiare.DelayedLoadingIndicator(isLoading = isLoading)
    } else {
        AnimatedContent(
            targetState = layoutMode,
            transitionSpec = {
                if (!userInitiatedLayoutChange) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (reducedMotion) {
                    fadeIn(tween(100)) togetherWith fadeOut(tween(100))
                } else {
                    fadeIn(tween(300, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(200, easing = FastOutLinearInEasing))
                }
            },
            label = "treeLayoutModeTransition"
        ) { activeLayoutMode ->
        when (activeLayoutMode) {
            TreeLayoutMode.PANES -> {
                // Panes (Miller-column browser), available on all widths (single-pane + breadcrumbs
                // on Compact, width-driven pinned-root columns + breadcrumbs on Medium/Expanded).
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
            }
            TreeLayoutMode.HORIZONTAL -> {
                // Left-to-right branching tree canvas (Expanded widths only, resolved by caller).
                HorizontalDeckTree(
                    rootDecks = rootDecks,
                    allDecks = decks,
                    allSessions = sessions,
                    navController = navController,
                    viewModel = viewModel,
                    orderedSetIds = orderedSetIds,
                    selection = selection,
                    highlightedDeckId = highlightedId,
                    snackbarHostState = snackbarHostState,
                    onBackupData = onBackupData
                )
            }
            TreeLayoutMode.VERTICAL -> {
                // Cap the width and center it so the tree doesn't stretch across wide screens.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = dimensions.paddingLarge),
                    contentAlignment = Alignment.TopCenter
                ) {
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
    }
    }
}

/**
 * Determines how many panes can be displayed simultaneously in Panes mode:
 * - Strictly `1` on `WindowWidthSizeClass.Compact` (<600dp).
 * - Mirrors Tiles view's [computeColumns] (`availableWidth / deckTileWidth`) on Medium and
 *   Expanded widths, with a floor of `2` so non-Compact screens always support multi-pane browsing.
 */
internal fun computeMaxVisibleTreePanes(
    availableWidth: androidx.compose.ui.unit.Dp,
    deckTileWidth: androidx.compose.ui.unit.Dp,
    isCompactWidth: Boolean
): Int = if (isCompactWidth) 1 else computeColumns(availableWidth, deckTileWidth).coerceAtLeast(2)

/**
 * Selects which 0-based logical levels (`0` = root deck list, `d >= 1` = `selectedPath[d - 1]`)
 * are currently visible given [totalLevels] and [maxVisiblePanes]:
 * - `maxVisiblePanes == 1` (Compact): only the deepest active level (`[totalLevels - 1]`).
 * - `totalLevels <= maxVisiblePanes`: all levels (`0 until totalLevels`).
 * - Otherwise: locks Level 1 (`0`) on the left and shows the last `maxVisiblePanes - 1` levels
 *   on the right (e.g., 3 panes at depth 4 -> `[0, 2, 3]`, hiding level 1).
 */
internal fun computeVisibleTreePaneLevels(
    totalLevels: Int,
    maxVisiblePanes: Int
): List<Int> {
    val safeTotal = totalLevels.coerceAtLeast(1)
    val safeMax = maxVisiblePanes.coerceAtLeast(1)
    if (safeMax == 1) return listOf(safeTotal - 1)
    if (safeTotal <= safeMax) return (0 until safeTotal).toList()
    val rightStart = safeTotal - (safeMax - 1)
    return buildList(safeMax) {
        add(0)
        for (level in rightStart until safeTotal) add(level)
    }
}

/**
 * Panes (Miller-column) tree browser, available on all window widths:
 * - Shows [BreadcrumbsBar] across all screen sizes whenever drilled into a deck/set.
 * - On `WindowWidthSizeClass.Compact`, renders a single full-width pane at a time with
 *   directional slide+fade transitions.
 * - On `Medium`/`Expanded`, computes visible pane capacity via [computeMaxVisibleTreePanes],
 *   locks Level 1 (root) in the leftmost pane, and displays the most recently accessed levels on
 *   the right via [computeVisibleTreePaneLevels].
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
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val dimensions = LocalStudiareDimensions.current
    val motionScheme = MaterialTheme.motionScheme
    val reducedMotion = LocalReducedMotion.current
    val maxSlideOffsetPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        MaxHorizontalSlideOffset.roundToPx()
    }

    // selectedPath[d] = the id selected at level d (0-based); level d + 1 displays its content.
    // Lives on the ViewModel (not remember) so it survives navigating to another screen and back.
    val selectedPath = viewModel.treeSelectedPath
    val deckById = remember(allDecks) { allDecks.associateBy { it.deck.id } }

    // Prune stale ids if a deck or set on the active path was deleted.
    LaunchedEffect(deckById) {
        val firstMissing = selectedPath.indexOfFirst { it !in deckById }
        if (firstMissing >= 0) {
            while (selectedPath.size > firstMissing) selectedPath.removeAt(selectedPath.lastIndex)
        }
    }

    // Step back one pane on system Back (matches BreadcrumbsBar across all screen sizes).
    BackHandler(enabled = selectedPath.isNotEmpty()) {
        selectedPath.removeAt(selectedPath.lastIndex)
    }

    fun childrenOf(parentId: String?): List<DeckWithCards> {
        val children = if (parentId == null) rootDecks else allDecks.filter { it.deck.parentDeckId == parentId }
        val order = if (parentId == null) null else orderedSetIds[parentId]
        return if (order == null) children else {
            val rank = order.withIndex().associate { it.value to it.index }
            children.sortedBy { rank[it.deck.id] ?: Int.MAX_VALUE }
        }
    }

    val pathDecks = selectedPath.mapNotNull { deckById[it]?.deck }

    Column(modifier = Modifier.fillMaxSize()) {
        // BreadcrumbsBar shown across all widths whenever drilled into any deck/set so hidden
        // intermediate levels (and root) remain directly reachable.
        AnimatedVisibility(visible = pathDecks.isNotEmpty()) {
            if (pathDecks.isNotEmpty()) {
                BreadcrumbsBar(
                    currentDeck = pathDecks.last(),
                    ancestorDecks = pathDecks.dropLast(1),
                    onNavigateHome = { selectedPath.clear() },
                    onNavigateToDeck = { deckId ->
                        val idx = selectedPath.indexOf(deckId)
                        if (idx >= 0) {
                            while (selectedPath.size > idx + 1) selectedPath.removeAt(selectedPath.lastIndex)
                        }
                    }
                )
            }
        }

        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = if (pathDecks.isEmpty()) dimensions.paddingLarge else 0.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            val maxVisiblePanes = computeMaxVisibleTreePanes(
                availableWidth = maxWidth,
                deckTileWidth = dimensions.deckTileWidth,
                isCompactWidth = windowWidthSizeClass == WindowWidthSizeClass.Compact
            )

            if (maxVisiblePanes == 1) {
                // Compact: single pane at full width with directional slide+fade transitions.
                AnimatedContent(
                    targetState = selectedPath.toList(),
                    contentKey = { it.lastOrNull() },
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(100)) togetherWith fadeOut(tween(100))
                        } else if (targetState.size > initialState.size) {
                            (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> cappedSlideOffsetPx(w, maxSlideOffsetPx) }) togetherWith
                                (fadeOut(tween(200, easing = FastOutLinearInEasing)) +
                                    slideOutHorizontally(tween(200, easing = FastOutLinearInEasing)) { w -> -cappedSlideOffsetPx(w, maxSlideOffsetPx) })
                        } else if (targetState.size < initialState.size) {
                            (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> -cappedSlideOffsetPx(w, maxSlideOffsetPx) }) togetherWith
                                (fadeOut(tween(200, easing = FastOutLinearInEasing)) +
                                    slideOutHorizontally(tween(200, easing = FastOutLinearInEasing)) { w -> cappedSlideOffsetPx(w, maxSlideOffsetPx) })
                        } else {
                            fadeIn(tween(300, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(200, easing = FastOutLinearInEasing))
                        }
                    },
                    label = "compactTreePanesTransition"
                ) { pathSnapshot ->
                    val activeId = pathSnapshot.lastOrNull()
                    val activeNode = activeId?.let { deckById[it] }
                    TreeColumn(
                        node = activeNode,
                        children = childrenOf(activeNode?.deck?.id),
                        selectedChildId = null,
                        width = maxWidth,
                        allDecks = allDecks,
                        allSessions = allSessions,
                        navController = navController,
                        viewModel = viewModel,
                        onSelectChild = { id -> selectedPath.add(id) },
                        selection = selection,
                        snackbarHostState = snackbarHostState,
                        onBackupData = onBackupData
                    )
                }
            } else {
                // Medium/Expanded: Level 1 pinned on the left + trailing (maxVisiblePanes - 1)
                // accessed levels on the right.
                val totalLevels = 1 + selectedPath.size
                val visibleLevels = computeVisibleTreePaneLevels(totalLevels, maxVisiblePanes)
                val rightSlots = visibleLevels.drop(1).mapNotNull { level ->
                    selectedPath.getOrNull(level - 1)?.let { deckId -> level to deckId }
                }
                val visibleCount = 1 + rightSlots.size
                val targetColumnWidth = if (visibleCount < maxVisiblePanes) {
                    maxWidth / minOf(visibleCount + 1, maxVisiblePanes)
                } else {
                    maxWidth / maxVisiblePanes
                }
                val targetViewportWidth = (targetColumnWidth * visibleCount).coerceAtMost(maxWidth)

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

                Row(
                    modifier = Modifier
                        .width(viewportWidth)
                        .fillMaxHeight()
                ) {
                    // Pinned Level 1 (root deck list)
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

                    // Right-side trailing levels (up to maxVisiblePanes - 1)
                    AnimatedContent(
                        targetState = rightSlots,
                        contentKey = { slots -> slots.joinToString("|") { "${it.first}:${it.second}" } },
                        transitionSpec = {
                            val prevDepth = initialState.lastOrNull()?.first ?: 0
                            val nextDepth = targetState.lastOrNull()?.first ?: 0
                            if (reducedMotion) {
                                fadeIn(tween(100)) togetherWith fadeOut(tween(100))
                            } else if (nextDepth > prevDepth) {
                                (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> cappedSlideOffsetPx(w, maxSlideOffsetPx) }) togetherWith
                                    (fadeOut(tween(200, easing = FastOutLinearInEasing)) +
                                        slideOutHorizontally(tween(200, easing = FastOutLinearInEasing)) { w -> -cappedSlideOffsetPx(w, maxSlideOffsetPx) })
                            } else if (nextDepth < prevDepth) {
                                (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> -cappedSlideOffsetPx(w, maxSlideOffsetPx) }) togetherWith
                                    (fadeOut(tween(200, easing = FastOutLinearInEasing)) +
                                        slideOutHorizontally(tween(200, easing = FastOutLinearInEasing)) { w -> cappedSlideOffsetPx(w, maxSlideOffsetPx) })
                            } else {
                                fadeIn(tween(300, easing = FastOutSlowInEasing)) togetherWith
                                    fadeOut(tween(200, easing = FastOutLinearInEasing))
                            }
                        },
                        label = "wideTreeRightPanesTransition"
                    ) { slots ->
                        Row(modifier = Modifier.fillMaxHeight()) {
                            slots.forEach { (level, deckId) ->
                                val node = deckById[deckId]
                                if (node != null) {
                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    TreeColumn(
                                        node = node,
                                        children = childrenOf(node.deck.id),
                                        selectedChildId = selectedPath.getOrNull(level),
                                        width = columnWidth,
                                        allDecks = allDecks,
                                        allSessions = allSessions,
                                        navController = navController,
                                        viewModel = viewModel,
                                        onSelectChild = { id ->
                                            if (selectedPath.getOrNull(level) == id) {
                                                while (selectedPath.size > level) selectedPath.removeAt(selectedPath.lastIndex)
                                            } else {
                                                while (selectedPath.size > level) selectedPath.removeAt(selectedPath.lastIndex)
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
            ReversedActionButton(Icons.Default.Edit, getText(R.string.edit)) {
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
