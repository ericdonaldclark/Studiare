package net.ericclark.studiare.screens.UI_Components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import net.ericclark.studiare.BreadcrumbsBar
import net.ericclark.studiare.TextWithOverflowTooltip
import net.ericclark.studiare.screens.UI_Components.SessionInfoDialog
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.onRightClick
import net.ericclark.studiare.highlightFlash
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import net.ericclark.studiare.DialogTracker
import net.ericclark.studiare.PaneDestination
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.type
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.*
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import net.ericclark.studiare.withShortcut
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import net.ericclark.studiare.ui.theme.pressSquish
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
    navController: NavController,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    // Deck ids in the order (and with the collection filter) the grid view uses.
    orderedRootIds: List<String>? = null,
    orderedSetIds: Map<String, List<String>> = emptyMap(),
    layoutMode: TreeLayoutMode = TreeLayoutMode.VERTICAL,
    userInitiatedLayoutChange: Boolean = false,
    selection: SelectionController,
    snackbarHostState: SnackbarHostState,
    snackbarScope: CoroutineScope = rememberCoroutineScope(),
    blockBackNavigation: Boolean = false,
    onBackupData: () -> Unit,
    coachTipController: CoachTipController? = null,
    sessionCoachTipController: CoachTipController? = null,
    keyDispatcher: TileGridKeyDispatcher? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val reducedMotion = LocalReducedMotion.current

    val rootDecks = if (orderedRootIds != null) {
        val byId = decks.associateBy { it.deck.id }
        orderedRootIds.mapNotNull { byId[it] }
    } else decks.filter { it.deck.parentDeckId == null }

    // Universal search's "jump to deck" hand-off — same pendingHighlight mechanism
    // DeckSetGrid uses (consumePendingHighlight("deckList")), so whichever view (grid or tree)
    // happens to be mounted when a search result is picked is the one that consumes it.
    val lazyListState = rememberLazyListState()
    val horizontalCanvasHScroll = rememberScrollState()
    val horizontalCanvasVScroll = rememberScrollState()
    val panesSavedScrollPositions = remember { mutableMapOf<String?, Pair<Int, Int>>() }

    // Prune deleted deck/set IDs from treeExpandedNodeIds so removed branches don't linger.
    LaunchedEffect(decks) {
        if (decks.isNotEmpty()) {
            val existingIds = decks.mapTo(HashSet()) { it.deck.id }
            viewModel.pruneTreeExpandedNodes(existingIds)
        }
    }

    // Sync open branch state when switching between Panes and Vertical/Horizontal Tree layouts.
    var previousLayoutMode by remember { mutableStateOf(layoutMode) }
    LaunchedEffect(layoutMode) {
        val prev = previousLayoutMode
        previousLayoutMode = layoutMode
        if (prev == layoutMode) return@LaunchedEffect
        if (prev == TreeLayoutMode.PANES && layoutMode != TreeLayoutMode.PANES) {
            viewModel.treeSelectedPath.forEach { viewModel.expandTreeNode(it) }
        } else if (prev != TreeLayoutMode.PANES && layoutMode == TreeLayoutMode.PANES) {
            val derived = derivePanesPathFromExpanded(
                rootDecks = rootDecks,
                allDecks = decks,
                orderedSetIds = orderedSetIds,
                expandedIds = viewModel.treeExpandedNodeIds.toSet(),
                expandedOrder = viewModel.treeExpandedOrder.toList()
            )
            viewModel.treeSelectedPath.clear()
            viewModel.treeSelectedPath.addAll(derived)
        }
    }

    var highlightedId by remember { mutableStateOf<String?>(null) }
    // Clear highlightedId once highlightFlash completes (~1.2s) so searching for the same deck/set
    // a second time triggers a fresh flash instead of being a no-op.
    LaunchedEffect(highlightedId) {
        if (highlightedId != null) {
            kotlinx.coroutines.delay(1400)
            highlightedId = null
        }
    }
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
        if (highlightedId == targetId) {
            highlightedId = null
            kotlinx.coroutines.yield()
        }
        when (layoutMode) {
            TreeLayoutMode.PANES -> {
                viewModel.treeSelectedPath.clear()
                viewModel.treeSelectedPath.addAll(chain)
                highlightedId = targetId
            }
            TreeLayoutMode.VERTICAL -> {
                chain.dropLast(1).forEach { viewModel.expandTreeNode(it) }
                val flattened = flattenVerticalTreeRows(
                    rootDecks = rootDecks,
                    allDecks = decks,
                    allSessions = sessions,
                    orderedSetIds = orderedSetIds,
                    expandedIds = viewModel.treeExpandedNodeIds.toSet()
                )
                val targetIndex = flattened.indexOfFirst { it.key == "node-$targetId" }
                if (targetIndex >= 0) lazyListState.animateScrollToItem(targetIndex)
                highlightedId = targetId
            }
            TreeLayoutMode.HORIZONTAL -> {
                chain.dropLast(1).forEach { viewModel.expandTreeNode(it) }
                highlightedId = targetId
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .clearKeyboardFocusOnPointerDown { keyDispatcher?.clearFocus() }
    ) {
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
        val treeSessionSortMode by viewModel.treeSessionSortMode.collectAsState()
        val treeSessionSortDirection by viewModel.treeSessionSortDirection.collectAsState()
        val treeShowPinnedSessionsFirst by viewModel.treeShowPinnedSessionsFirst.collectAsState()

        fun findFirstVisibleExpandedSessionId(nodes: List<DeckWithCards>): String? {
            for (node in nodes) {
                if (node.deck.id in viewModel.treeExpandedNodeIds) {
                    val deckSessions = sessions.filter { it.deckId == node.deck.id }
                    if (deckSessions.isNotEmpty()) {
                        return sortTreeSessions(
                            sessions = deckSessions,
                            mode = treeSessionSortMode,
                            direction = treeSessionSortDirection,
                            showPinnedFirst = treeShowPinnedSessionsFirst,
                            modeLabelFor = { it.asString(context) },
                            categoryLabelFor = { it.asString(context) }
                        ).firstOrNull()?.id
                    }
                    val childSets = decks.filter { it.deck.parentDeckId == node.deck.id }.let { children ->
                        val order = orderedSetIds[node.deck.id]
                        if (order == null) children else {
                            val rank = order.withIndex().associate { it.value to it.index }
                            children.sortedBy { rank[it.deck.id] ?: Int.MAX_VALUE }
                        }
                    }
                    val nested = findFirstVisibleExpandedSessionId(childSets)
                    if (nested != null) return nested
                }
            }
            return null
        }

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
                    highlightedDeckId = highlightedId,
                    snackbarHostState = snackbarHostState,
                    snackbarScope = snackbarScope,
                    blockBackNavigation = blockBackNavigation,
                    savedScrollPositions = panesSavedScrollPositions,
                    onBackupData = onBackupData,
                    coachTipController = coachTipController,
                    sessionCoachTipController = sessionCoachTipController,
                    keyDispatcher = keyDispatcher
                )
            }
            TreeLayoutMode.HORIZONTAL -> {
                val anchorSessionId = if (sessionCoachTipController != null) {
                    findFirstVisibleExpandedSessionId(rootDecks)
                } else null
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
                    snackbarScope = snackbarScope,
                    horizontalScrollState = horizontalCanvasHScroll,
                    verticalScrollState = horizontalCanvasVScroll,
                    onBackupData = onBackupData,
                    coachTipController = coachTipController,
                    sessionCoachTipController = sessionCoachTipController,
                    anchorSessionId = anchorSessionId,
                    keyDispatcher = keyDispatcher
                )
            }
            TreeLayoutMode.VERTICAL -> {
                val anchorSessionId = if (sessionCoachTipController != null) {
                    findFirstVisibleExpandedSessionId(rootDecks)
                } else null
                VerticalDeckTree(
                    rootDecks = rootDecks,
                    allDecks = decks,
                    allSessions = sessions,
                    navController = navController,
                    viewModel = viewModel,
                    orderedSetIds = orderedSetIds,
                    lazyListState = lazyListState,
                    selection = selection,
                    highlightedDeckId = highlightedId,
                    snackbarHostState = snackbarHostState,
                    snackbarScope = snackbarScope,
                    onBackupData = onBackupData,
                    coachTipController = coachTipController,
                    sessionCoachTipController = sessionCoachTipController,
                    anchorSessionId = anchorSessionId,
                    keyDispatcher = keyDispatcher
                )
            }
        }
        }
    }
}

/**
 * Derives a root-to-expanded-node path for Panes mode when switching from Vertical or Horizontal
 * Tree view, preferring the most recently expanded *visibly open* branch (from [expandedOrder],
 * oldest to newest). Falls back to display order if [expandedOrder] has no matching visible node.
 */
internal fun derivePanesPathFromExpanded(
    rootDecks: List<DeckWithCards>,
    allDecks: List<DeckWithCards>,
    orderedSetIds: Map<String, List<String>>,
    expandedIds: Set<String>,
    expandedOrder: List<String> = emptyList()
): List<String> {
    if (expandedIds.isEmpty()) return emptyList()
    val rootIds = rootDecks.mapTo(HashSet()) { it.deck.id }
    val deckById = allDecks.associateBy { it.deck.id }
    val recencyRank = expandedOrder.withIndex().associate { it.value to it.index }

    fun visibleChainTo(id: String): List<String>? {
        val chain = ArrayList<String>()
        var current: String? = id
        val visited = HashSet<String>()
        while (current != null) {
            if (!visited.add(current) || current !in expandedIds) return null
            val node = deckById[current] ?: return null
            chain.add(0, current)
            current = node.deck.parentDeckId
        }
        return chain.takeIf { it.isNotEmpty() && it.first() in rootIds }
    }

    fun extendDownward(basePath: MutableList<String>) {
        val visited = basePath.toHashSet()
        var currentId = basePath.last()
        while (true) {
            val children = allDecks.filter {
                it.deck.parentDeckId == currentId && it.deck.id in expandedIds && it.deck.id !in visited
            }
            if (children.isEmpty()) break
            val order = orderedSetIds[currentId]
            val orderRank = order?.withIndex()?.associate { it.value to it.index }
            val next = children.maxWithOrNull(
                compareBy<DeckWithCards> { recencyRank[it.deck.id] ?: -1 }
                    .thenByDescending { orderRank?.get(it.deck.id) ?: Int.MAX_VALUE }
            ) ?: break
            basePath.add(next.deck.id)
            visited.add(next.deck.id)
            currentId = next.deck.id
        }
    }

    // 1. Pick the most recently expanded node whose full ancestor chain is visibly open.
    for (candidateId in expandedOrder.asReversed()) {
        val chain = visibleChainTo(candidateId) ?: continue
        val path = chain.toMutableList()
        extendDownward(path)
        return path
    }

    // 2. Fallback: first expanded root in display order, walking down its first expanded child.
    val firstRoot = rootDecks.firstOrNull { it.deck.id in expandedIds } ?: return emptyList()
    val path = mutableListOf(firstRoot.deck.id)
    extendDownward(path)
    return path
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
 * Computes the set of deck/set IDs whose inline [TreeSessionTile]s are currently rendered on screen
 * in Tree view, scoped to [collectionScopedDecks]:
 * - In [TreeLayoutMode.PANES], only the visible non-root panes from [computeVisibleTreePaneLevels]
 *   display a header's saved sessions (hidden intermediate levels when drilled deeper than
 *   [maxVisiblePanes] are excluded).
 * - In [TreeLayoutMode.VERTICAL] and [TreeLayoutMode.HORIZONTAL], a node's sessions are rendered
 *   only when the node itself AND every ancestor up to a root deck in [collectionScopedDecks] are
 *   present in [expandedNodeIds].
 */
internal fun computeVisibleTreeSessionDeckIds(
    layoutMode: TreeLayoutMode,
    collectionScopedDecks: List<DeckWithCards>,
    expandedNodeIds: Set<String>,
    selectedPath: List<String>,
    maxVisiblePanes: Int
): Set<String> {
    val collectionIds = collectionScopedDecks.mapTo(HashSet()) { it.deck.id }
    if (layoutMode == TreeLayoutMode.PANES) {
        val validPath = selectedPath.filter { it in collectionIds }
        if (validPath.isEmpty()) return emptySet()
        val visibleLevels = computeVisibleTreePaneLevels(
            totalLevels = 1 + validPath.size,
            maxVisiblePanes = maxVisiblePanes
        )
        return visibleLevels
            .filter { it > 0 }
            .mapNotNull { level -> validPath.getOrNull(level - 1) }
            .toSet()
    }
    val parentById = collectionScopedDecks.associate { it.deck.id to it.deck.parentDeckId }
    val result = HashSet<String>()
    for (id in expandedNodeIds) {
        if (id !in collectionIds) continue
        var current: String? = id
        var allExpanded = true
        val visited = HashSet<String>()
        while (current != null) {
            if (!visited.add(current) || current !in collectionIds || current !in expandedNodeIds) {
                allExpanded = false
                break
            }
            current = parentById[current]
        }
        if (allExpanded) result.add(id)
    }
    return result
}

internal data class WideTreePaneWidths(
    val columnWidth: androidx.compose.ui.unit.Dp,
    val viewportWidth: androidx.compose.ui.unit.Dp
)

/**
 * Computes per-column and total viewport widths for Wide Panes, accounting for the
 * `(visibleCount - 1)` vertical dividers so the rightmost column is never clipped when all panes
 * are filled.
 */
internal fun computeWideTreePaneWidths(
    maxWidth: androidx.compose.ui.unit.Dp,
    visibleCount: Int,
    maxVisiblePanes: Int,
    dividerThickness: androidx.compose.ui.unit.Dp = 1.dp
): WideTreePaneWidths {
    val safeMax = maxVisiblePanes.coerceAtLeast(1)
    val safeVisible = visibleCount.coerceIn(1, safeMax)
    val layoutSlots = minOf(safeVisible + 1, safeMax)
    val layoutDividers = dividerThickness * (layoutSlots - 1)
    val columnWidth = ((maxWidth - layoutDividers) / layoutSlots).coerceAtLeast(0.dp)
    val visibleDividers = dividerThickness * (safeVisible - 1)
    val viewportWidth = (columnWidth * safeVisible + visibleDividers).coerceAtMost(maxWidth)
    return WideTreePaneWidths(columnWidth = columnWidth, viewportWidth = viewportWidth)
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
    highlightedDeckId: String? = null,
    snackbarHostState: SnackbarHostState,
    snackbarScope: CoroutineScope = rememberCoroutineScope(),
    blockBackNavigation: Boolean = false,
    savedScrollPositions: MutableMap<String?, Pair<Int, Int>> = remember { mutableMapOf() },
    onBackupData: () -> Unit,
    coachTipController: CoachTipController? = null,
    sessionCoachTipController: CoachTipController? = null,
    keyDispatcher: TileGridKeyDispatcher? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val dimensions = LocalStudiareDimensions.current
    val motionScheme = MaterialTheme.motionScheme
    val reducedMotion = LocalReducedMotion.current
    val treeSessionSortMode by viewModel.treeSessionSortMode.collectAsState()
    val treeSessionSortDirection by viewModel.treeSessionSortDirection.collectAsState()
    val treeShowPinnedSessionsFirst by viewModel.treeShowPinnedSessionsFirst.collectAsState()
    val maxSlideOffsetPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        MaxHorizontalSlideOffset.roundToPx()
    }

    // selectedPath[d] = the id selected at level d (0-based); level d + 1 displays its content.
    // Lives on the ViewModel (not remember) so it survives navigating to another screen and back.
    val selectedPath = viewModel.treeSelectedPath
    val deckById = remember(allDecks) { allDecks.associateBy { it.deck.id } }
    val rootIds = remember(rootDecks) { rootDecks.mapTo(HashSet()) { it.deck.id } }

    // Hoisted keyboard focus, overflow menus, and action dialogs so keyboard shortcuts and
    // click/right-click actions share one source of truth across all panes & Compact transitions.
    var panesFocus by remember { mutableStateOf<PanesFocusTarget?>(null) }
    var openOverflowKey by remember { mutableStateOf<String?>(null) }
    var openSessionMenuId by remember { mutableStateOf<String?>(null) }
    var deckToDelete by remember { mutableStateOf<DeckWithCards?>(null) }
    var deckForCreateSetOptions by remember { mutableStateOf<DeckWithCards?>(null) }
    var setCreationRequest by remember { mutableStateOf<Pair<DeckWithCards, SetCreationAction>?>(null) }
    var setToEdit by remember { mutableStateOf<DeckWithCards?>(null) }
    var pendingResume by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToRestart by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionForDetails by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToDelete by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToRename by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToPin by remember { mutableStateOf<Pair<ActiveSession, String>?>(null) }

    val layoutSnapshot = remember {
        object {
            var maxVisiblePanes: Int = 1
            var visibleLevels: List<Int> = listOf(0)
        }
    }

    val activeStudyState = viewModel.studyState
    LaunchedEffect(activeStudyState?.sessionId, pendingResume) {
        val pending = pendingResume
        if (pending != null && activeStudyState?.sessionId == pending.id) {
            navController.navigate(studyRouteFor(pending.mode))
            pendingResume = null
        }
    }

    val sortedSessionsByDeck = remember(
        allSessions,
        treeSessionSortMode,
        treeSessionSortDirection,
        treeShowPinnedSessionsFirst,
        context
    ) {
        allSessions.groupBy { it.deckId }.mapValues { (_, list) ->
            sortTreeSessions(
                sessions = list,
                mode = treeSessionSortMode,
                direction = treeSessionSortDirection,
                showPinnedFirst = treeShowPinnedSessionsFirst,
                modeLabelFor = { it.asString(context) },
                categoryLabelFor = { it.asString(context) }
            )
        }
    }

    LaunchedEffect(deckById) {
        savedScrollPositions.keys.retainAll { it == null || it in deckById }
    }

    // Prune stale ids if a deck/set on the active path was deleted, or clear the path if
    // switching collections removed the active root deck from the current view.
    LaunchedEffect(deckById, rootIds) {
        if (selectedPath.isNotEmpty() && selectedPath.first() !in rootIds) {
            selectedPath.clear()
        } else {
            val firstMissing = selectedPath.indexOfFirst { it !in deckById }
            if (firstMissing >= 0) {
                while (selectedPath.size > firstMissing) selectedPath.removeAt(selectedPath.lastIndex)
            }
        }
    }

    // Step back one pane on system Back (matches BreadcrumbsBar across all screen sizes),
    // yielding to higher-level overlays (FAB menu, multi-select) when they are active.
    BackHandler(enabled = selectedPath.isNotEmpty() && !selection.inSelectionMode && !blockBackNavigation) {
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

    fun triggerPinSession(session: ActiveSession, deckName: String) {
        when {
            session.isPinned -> viewModel.unpinSession(session)
            !session.name.isNullOrBlank() -> viewModel.pinSession(session, session.name)
            else -> sessionToPin = session to deckName
        }
    }

    fun openChildAndFocusNext(fromLevel: Int, childDeckId: String) {
        while (selectedPath.size > fromLevel) selectedPath.removeAt(selectedPath.lastIndex)
        selectedPath.add(childDeckId)
        val nextLevel = fromLevel + 1
        val nextChildren = childrenOf(childDeckId)
        panesFocus = if (nextChildren.isNotEmpty()) {
            PanesFocusTarget.Child(nextLevel, nextChildren.first().deck.id)
        } else {
            PanesFocusTarget.Header(nextLevel, childDeckId)
        }
    }

    fun handleRootNumberShortcut(rootIdx: Int) {
        val root = rootDecks.getOrNull(rootIdx) ?: return
        val target = PanesFocusTarget.Child(0, root.deck.id)
        openOverflowKey = null
        openSessionMenuId = null
        if (panesFocus == target) {
            openChildAndFocusNext(fromLevel = 0, childDeckId = root.deck.id)
        } else {
            if (layoutSnapshot.maxVisiblePanes == 1 && selectedPath.isNotEmpty()) {
                selectedPath.clear()
            }
            panesFocus = target
        }
    }

    // Keep panesFocus valid when decks/sessions are removed or panes collapse.
    val pathSnapshotForValidation = selectedPath.toList()
    LaunchedEffect(pathSnapshotForValidation, allDecks, rootDecks, sortedSessionsByDeck) {
        val current = panesFocus ?: return@LaunchedEffect
        val valid = when (current) {
            is PanesFocusTarget.Header ->
                current.level >= 1 && pathSnapshotForValidation.getOrNull(current.level - 1) == current.deckId &&
                    current.deckId in deckById
            is PanesFocusTarget.Session ->
                current.level >= 1 && pathSnapshotForValidation.getOrNull(current.level - 1) == current.ownerDeckId &&
                    sortedSessionsByDeck[current.ownerDeckId]?.any { it.id == current.sessionId } == true
            is PanesFocusTarget.Child -> {
                val ownerId = if (current.level == 0) null else pathSnapshotForValidation.getOrNull(current.level - 1)
                (current.level == 0 || ownerId != null) &&
                    childrenOf(ownerId).any { it.deck.id == current.deckId }
            }
        }
        if (!valid) {
            panesFocus = if (current is PanesFocusTarget.Session &&
                current.level >= 1 &&
                pathSnapshotForValidation.getOrNull(current.level - 1) == current.ownerDeckId
            ) {
                PanesFocusTarget.Header(current.level, current.ownerDeckId)
            } else {
                null
            }
        }
    }

    val latestRootDecks = rememberUpdatedState(rootDecks)
    val latestAllDecks = rememberUpdatedState(allDecks)
    val latestOrderedSetIds = rememberUpdatedState(orderedSetIds)
    val latestDeckById = rememberUpdatedState(deckById)
    val latestSortedSessions = rememberUpdatedState(sortedSessionsByDeck)

    fun liveChildrenOf(parentId: String?): List<DeckWithCards> {
        val children = if (parentId == null) {
            latestRootDecks.value
        } else {
            latestAllDecks.value.filter { it.deck.parentDeckId == parentId }
        }
        val order = if (parentId == null) null else latestOrderedSetIds.value[parentId]
        return if (order == null) children else {
            val rank = order.withIndex().associate { it.value to it.index }
            children.sortedBy { rank[it.deck.id] ?: Int.MAX_VALUE }
        }
    }

    DisposableEffect(keyDispatcher) {
        val owner = Any()
        if (keyDispatcher != null) {
            keyDispatcher.register(
                owner = owner,
                onActivateFocus = {
                    val startLevel = layoutSnapshot.visibleLevels.lastOrNull() ?: 0
                    val ownerId = if (startLevel == 0) null else selectedPath.getOrNull(startLevel - 1)
                    val firstChild = liveChildrenOf(ownerId).firstOrNull()
                    panesFocus = when {
                        firstChild != null -> PanesFocusTarget.Child(startLevel, firstChild.deck.id)
                        ownerId != null -> PanesFocusTarget.Header(startLevel, ownerId)
                        else -> null
                    }
                },
                onClearFocus = {
                    panesFocus = null
                    openOverflowKey = null
                    openSessionMenuId = null
                },
                onKeyEvent = handler@{ event ->
                if (event.type != KeyEventType.KeyDown) return@handler false
                if (DialogTracker.openCount.intValue > 0) return@handler false
                if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@handler false

                if (latestRootDecks.value.isEmpty()) return@handler false

                if (event.key == Key.Escape) {
                    return@handler when {
                        openOverflowKey != null -> { openOverflowKey = null; true }
                        openSessionMenuId != null -> { openSessionMenuId = null; true }
                        panesFocus is PanesFocusTarget.Session -> {
                            val s = panesFocus as PanesFocusTarget.Session
                            panesFocus = PanesFocusTarget.Header(s.level, s.ownerDeckId)
                            true
                        }
                        panesFocus != null -> { panesFocus = null; true }
                        else -> false
                    }
                }
                if (openOverflowKey != null || openSessionMenuId != null) return@handler false

                val navDir = when (event.key) {
                    Key.DirectionLeft -> TileNavDirection.LEFT
                    Key.DirectionRight -> TileNavDirection.RIGHT
                    Key.DirectionUp -> TileNavDirection.UP
                    Key.DirectionDown -> TileNavDirection.DOWN
                    else -> null
                }
                if (navDir != null) {
                    val pathCopy = selectedPath.toList()
                    val visibleLevels = computeVisibleTreePaneLevels(
                        totalLevels = 1 + pathCopy.size,
                        maxVisiblePanes = layoutSnapshot.maxVisiblePanes
                    )
                    when (
                        val step = stepPanesTreeFocus(
                            current = panesFocus,
                            direction = navDir,
                            selectedPath = pathCopy,
                            visibleLevels = visibleLevels,
                            maxVisiblePanes = layoutSnapshot.maxVisiblePanes,
                            childrenOf = ::liveChildrenOf,
                            sortedSessionsOf = { id -> latestSortedSessions.value[id].orEmpty() }
                        )
                    ) {
                        is PanesStepResult.MoveTo -> panesFocus = step.target
                        is PanesStepResult.OpenChild -> {
                            while (selectedPath.size > step.fromLevel) selectedPath.removeAt(selectedPath.lastIndex)
                            selectedPath.add(step.childDeckId)
                            val nextLevel = step.fromLevel + 1
                            val nextChildren = liveChildrenOf(step.childDeckId)
                            panesFocus = if (nextChildren.isNotEmpty()) {
                                PanesFocusTarget.Child(nextLevel, nextChildren.first().deck.id)
                            } else {
                                PanesFocusTarget.Header(nextLevel, step.childDeckId)
                            }
                        }
                        is PanesStepResult.PopAndFocus -> {
                            if (selectedPath.isNotEmpty()) selectedPath.removeAt(selectedPath.lastIndex)
                            panesFocus = step.parentTarget
                        }
                        PanesStepResult.Stay -> Unit
                    }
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
                if (digitIndex in latestRootDecks.value.indices) {
                    val root = latestRootDecks.value[digitIndex]
                    val target = PanesFocusTarget.Child(0, root.deck.id)
                    if (panesFocus == target) {
                        selectedPath.clear()
                        selectedPath.add(root.deck.id)
                        val nextChildren = liveChildrenOf(root.deck.id)
                        panesFocus = if (nextChildren.isNotEmpty()) {
                            PanesFocusTarget.Child(1, nextChildren.first().deck.id)
                        } else {
                            PanesFocusTarget.Header(1, root.deck.id)
                        }
                    } else {
                        if (layoutSnapshot.maxVisiblePanes == 1 && selectedPath.isNotEmpty()) {
                            selectedPath.clear()
                        }
                        panesFocus = target
                    }
                    return@handler true
                }

                val active = panesFocus ?: return@handler false
                when (active) {
                    is PanesFocusTarget.Header, is PanesFocusTarget.Child -> {
                        val targetDeckId = when (active) {
                            is PanesFocusTarget.Header -> active.deckId
                            is PanesFocusTarget.Child -> active.deckId
                            is PanesFocusTarget.Session -> return@handler false
                        }
                        val node = latestDeckById.value[targetDeckId] ?: return@handler false
                        val isDeck = node.deck.parentDeckId == null
                        when (event.key) {
                            Key.Enter, Key.NumPadEnter -> {
                                if (selection.inSelectionMode) {
                                    selection.toggle(node.deck.id)
                                } else if (node.cards.isNotEmpty()) {
                                    viewModel.pushPaneAfter("deckList", PaneDestination.StudyModeSelection(node.deck.id, null))
                                } else if (active is PanesFocusTarget.Child) {
                                    while (selectedPath.size > active.level) selectedPath.removeAt(selectedPath.lastIndex)
                                    selectedPath.add(node.deck.id)
                                    val nextLevel = active.level + 1
                                    val nextChildren = liveChildrenOf(node.deck.id)
                                    panesFocus = if (nextChildren.isNotEmpty()) {
                                        PanesFocusTarget.Child(nextLevel, nextChildren.first().deck.id)
                                    } else {
                                        PanesFocusTarget.Header(nextLevel, node.deck.id)
                                    }
                                }
                                true
                            }
                            Key.Spacebar -> {
                                if (selection.inSelectionMode) {
                                    selection.toggle(node.deck.id)
                                } else if (active is PanesFocusTarget.Child) {
                                    if (layoutSnapshot.maxVisiblePanes == 1) {
                                        while (selectedPath.size > active.level) selectedPath.removeAt(selectedPath.lastIndex)
                                        selectedPath.add(node.deck.id)
                                        val nextLevel = active.level + 1
                                        val nextChildren = liveChildrenOf(node.deck.id)
                                        panesFocus = if (nextChildren.isNotEmpty()) {
                                            PanesFocusTarget.Child(nextLevel, nextChildren.first().deck.id)
                                        } else {
                                            PanesFocusTarget.Header(nextLevel, node.deck.id)
                                        }
                                    } else if (selectedPath.getOrNull(active.level) == node.deck.id) {
                                        while (selectedPath.size > active.level) selectedPath.removeAt(selectedPath.lastIndex)
                                    } else {
                                        while (selectedPath.size > active.level) selectedPath.removeAt(selectedPath.lastIndex)
                                        selectedPath.add(node.deck.id)
                                    }
                                } else if (node.cards.isNotEmpty()) {
                                    viewModel.pushPaneAfter("deckList", PaneDestination.StudyModeSelection(node.deck.id, null))
                                }
                                true
                            }
                            Key.E -> {
                                if (isDeck) navController.navigate(viewModel.deckEditRoute(node.deck.id))
                                else setToEdit = node
                                true
                            }
                            Key.P -> { viewModel.toggleDeckPinned(node.deck); true }
                            Key.D, Key.Delete -> { deckToDelete = node; true }
                            Key.S -> { deckForCreateSetOptions = node; true }
                            Key.C -> {
                                if (node.cards.isNotEmpty()) {
                                    viewModel.requestCreateSession(node, viewModel.lastStudyCategory.value)
                                }
                                true
                            }
                            Key.M -> {
                                openOverflowKey = when (active) {
                                    is PanesFocusTarget.Header -> "header-${active.level}-${node.deck.id}"
                                    is PanesFocusTarget.Child -> "child-${active.level}-${node.deck.id}"
                                    is PanesFocusTarget.Session -> null
                                }
                                true
                            }
                            Key.X -> {
                                if (selection.inSelectionMode) selection.toggle(node.deck.id)
                                else selection.enterWith(node.deck.id)
                                true
                            }
                            else -> false
                        }
                    }
                    is PanesFocusTarget.Session -> {
                        val session = latestSortedSessions.value[active.ownerDeckId]?.find { it.id == active.sessionId }
                            ?: return@handler false
                        val deckName = latestDeckById.value[active.ownerDeckId]?.deck?.name.orEmpty()
                        val sessionKey = "session-${session.id}"
                        when (event.key) {
                            Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                                if (selection.inSelectionMode) selection.toggle(sessionKey)
                                else {
                                    pendingResume = session
                                    viewModel.resumeStudySession(session)
                                }
                                true
                            }
                            Key.E -> { sessionToRename = session; true }
                            Key.P -> { triggerPinSession(session, deckName); true }
                            Key.D, Key.Delete -> { sessionToDelete = session; true }
                            Key.R -> { sessionToRestart = session; true }
                            Key.C -> { viewModel.copySession(session); true }
                            Key.I -> { sessionForDetails = session; true }
                            Key.M -> { openSessionMenuId = session.id; true }
                            Key.X -> {
                                if (selection.inSelectionMode) selection.toggle(sessionKey)
                                else selection.enterWith(sessionKey)
                                true
                            }
                            else -> false
                        }
                    }
                }
            }
            )
        }
        onDispose {
            keyDispatcher?.unregister(owner)
        }
    }

    // Hoisted dialogs for deck, set, and session actions across all panes.
    deckToDelete?.let { target ->
        val isDeck = target.deck.parentDeckId == null
        ConfirmationDialog(
            title = getText(if (isDeck) R.string.delete_deck_question else R.string.delete_set_question),
            text = stringResource(
                if (isDeck) R.string.delete_deck_confirm else R.string.delete_set_confirm,
                target.deck.name
            ),
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null) },
            confirmButtonText = getText(R.string.delete),
            confirmButtonColors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            onConfirm = {
                val deletedMessage = getText(context, if (isDeck) R.string.deck_deleted else R.string.set_deleted)
                val undoLabel = getText(context, R.string.undo)
                viewModel.deleteDeck(target.deck.id) { snapshotDecks, snapshotCards ->
                    snackbarScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = deletedMessage,
                            actionLabel = undoLabel,
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreDeletedDeck(snapshotDecks, snapshotCards)
                        }
                    }
                }
                deckToDelete = null
            },
            onDismiss = { deckToDelete = null },
            onBackupData = onBackupData
        )
    }

    deckForCreateSetOptions?.let { target ->
        CreateSetOptionsDialog(
            onSelect = { action ->
                deckForCreateSetOptions = null
                setCreationRequest = target to action
            },
            onDismiss = { deckForCreateSetOptions = null }
        )
    }

    setCreationRequest?.let { (parentDeck, action) ->
        SetCreationDialogHost(
            parentDeck = parentDeck,
            action = action,
            viewModel = viewModel,
            onDismiss = { setCreationRequest = null },
            snackbarHostState = snackbarHostState,
            onBackupData = onBackupData
        )
    }

    setToEdit?.let { target ->
        val parentDeck = allDecks.find { it.deck.id == target.deck.parentDeckId }
        if (parentDeck != null) {
            ManualSetEditorDialog(
                navController = navController,
                parentDeck = parentDeck,
                setForEditing = target,
                viewModel = viewModel,
                onDismiss = { setToEdit = null }
            )
        } else {
            setToEdit = null
        }
    }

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
                val deletedMessage = getText(context, R.string.session_deleted)
                val undoLabel = getText(context, R.string.undo)
                viewModel.deleteSession(session)
                snackbarScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = deletedMessage,
                        actionLabel = undoLabel,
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

    sessionToRename?.let { session ->
        RenameDialog(
            title = getText(R.string.rename_session_title),
            currentName = session.name,
            onDismiss = { sessionToRename = null },
            onConfirm = { newName -> sessionToRename = null; viewModel.renameSession(session, newName) }
        )
    }

    sessionToPin?.let { (session, deckName) ->
        PinNamingDialog(
            defaultName = defaultSessionPinName(context, session.mode, deckName),
            onDismiss = { sessionToPin = null },
            onConfirm = { name -> sessionToPin = null; viewModel.pinSession(session, name) }
        )
    }

    val pathDecks = selectedPath.mapNotNull { deckById[it]?.deck }
    var lastNonEmptyPathDecks by remember { mutableStateOf(pathDecks) }
    if (pathDecks.isNotEmpty()) {
        lastNonEmptyPathDecks = pathDecks
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Reserve the exact BreadcrumbsBar height permanently so deck tiles sit at a constant Y
        // position and never shift vertically when transitioning between 1 and 2+ panes.
        Box(modifier = Modifier.fillMaxWidth()) {
            // Invisible height-holder mirroring BreadcrumbsBar's exact vertical metrics so the
            // reserved slot stays exact across all font scales.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = dimensions.paddingMedium, vertical = 4.dp)
                    .alpha(0f)
                    .clearAndSetSemantics {}
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = " ",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            // BreadcrumbsBar fades in/out in place inside the reserved slot (no vertical expand/shrink).
            androidx.compose.animation.AnimatedVisibility(
                visible = pathDecks.isNotEmpty(),
                enter = fadeIn(tween(if (reducedMotion) 100 else 200, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(if (reducedMotion) 100 else 150, easing = FastOutLinearInEasing))
            ) {
                val displayedPath = if (pathDecks.isNotEmpty()) pathDecks else lastNonEmptyPathDecks
                if (displayedPath.isNotEmpty()) {
                    BreadcrumbsBar(
                        currentDeck = displayedPath.last(),
                        ancestorDecks = displayedPath.dropLast(1),
                        onNavigateHome = { selectedPath.clear() },
                        onNavigateToDeck = { deckId ->
                            val idx = selectedPath.indexOf(deckId)
                            if (idx >= 0) {
                                while (selectedPath.size > idx + 1) selectedPath.removeAt(selectedPath.lastIndex)
                            }
                        },
                        containerColor = Color.Transparent
                    )
                }
            }
        }

        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            val maxVisiblePanes = computeMaxVisibleTreePanes(
                availableWidth = maxWidth,
                deckTileWidth = dimensions.deckTileWidth,
                isCompactWidth = windowWidthSizeClass == WindowWidthSizeClass.Compact
            )
            val liveVisibleLevels = computeVisibleTreePaneLevels(1 + selectedPath.size, maxVisiblePanes)
            layoutSnapshot.maxVisiblePanes = maxVisiblePanes
            layoutSnapshot.visibleLevels = liveVisibleLevels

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
                    val activeLevel = pathSnapshot.size
                    val activeId = pathSnapshot.lastOrNull()
                    val activeNode = activeId?.let { deckById[it] }
                    val nodeSessions = activeId?.let { sortedSessionsByDeck[it].orEmpty() }.orEmpty()
                    val compactAnchorSessionId = if (sessionCoachTipController != null) {
                        nodeSessions.firstOrNull()?.id
                    } else null
                    TreeColumn(
                        level = activeLevel,
                        node = activeNode,
                        children = childrenOf(activeNode?.deck?.id),
                        selectedChildId = null,
                        width = maxWidth,
                        savedScrollPosition = savedScrollPositions[activeNode?.deck?.id],
                        onScrollPositionChanged = { idx, offset -> savedScrollPositions[activeNode?.deck?.id] = idx to offset },
                        allDecks = allDecks,
                        sortedSessions = nodeSessions,
                        navController = navController,
                        viewModel = viewModel,
                        onSelectChild = { id -> selectedPath.add(id) },
                        onNumberShortcut = { idx -> handleRootNumberShortcut(idx) },
                        selection = selection,
                        highlightedDeckId = highlightedDeckId,
                        panesFocus = if (net.ericclark.studiare.LocalDockedSheetHasFocus.current) null else panesFocus,
                        openOverflowKey = openOverflowKey,
                        onOverflowKeyChange = { openOverflowKey = it },
                        openSessionMenuId = openSessionMenuId,
                        onSessionMenuIdChange = { openSessionMenuId = it },
                        onEditSet = { setToEdit = it },
                        onCreateSetRequest = { deckForCreateSetOptions = it },
                        onDeleteDeckRequest = { deckToDelete = it },
                        onResumeSession = { s -> pendingResume = s; viewModel.resumeStudySession(s) },
                        onShowSessionDetails = { sessionForDetails = it },
                        onRestartSessionRequest = { sessionToRestart = it },
                        onDeleteSessionRequest = { sessionToDelete = it },
                        onRenameSessionRequest = { sessionToRename = it },
                        onPinSessionRequest = { s, name -> triggerPinSession(s, name) },
                        coachTipController = if (activeNode == null) coachTipController else null,
                        sessionCoachTipController = sessionCoachTipController,
                        anchorSessionId = compactAnchorSessionId
                    )
                }
            } else {
                // Medium/Expanded: Level 1 pinned on the left + trailing (maxVisiblePanes - 1)
                // accessed levels on the right.
                val visibleLevels = liveVisibleLevels
                val rightSlots = visibleLevels.drop(1).mapNotNull { level ->
                    selectedPath.getOrNull(level - 1)?.let { deckId -> level to deckId }
                }
                val wideAnchorSessionId = if (sessionCoachTipController != null) {
                    rightSlots.firstNotNullOfOrNull { (_, deckId) ->
                        sortedSessionsByDeck[deckId]?.firstOrNull()?.id
                    }
                } else null
                val visibleCount = 1 + rightSlots.size
                val paneWidths = computeWideTreePaneWidths(
                    maxWidth = maxWidth,
                    visibleCount = visibleCount,
                    maxVisiblePanes = maxVisiblePanes
                )

                val animatedColumnWidth by androidx.compose.animation.core.animateDpAsState(
                    targetValue = paneWidths.columnWidth,
                    animationSpec = motionScheme.defaultSpatialSpec(),
                    label = "treeColumnWidth"
                )
                val animatedViewportWidth by androidx.compose.animation.core.animateDpAsState(
                    targetValue = paneWidths.viewportWidth,
                    animationSpec = motionScheme.defaultSpatialSpec(),
                    label = "treeViewportWidth"
                )
                val columnWidth = if (reducedMotion) paneWidths.columnWidth else animatedColumnWidth
                val viewportWidth = if (reducedMotion) paneWidths.viewportWidth else animatedViewportWidth

                val rightSlotCount = (maxVisiblePanes - 1).coerceAtLeast(0)
                Row(
                    modifier = Modifier
                        .width(viewportWidth)
                        .fillMaxHeight()
                ) {
                    // Pinned Level 1 (root deck list)
                    TreeColumn(
                        level = 0,
                        node = null,
                        children = childrenOf(null),
                        selectedChildId = selectedPath.getOrNull(0),
                        width = columnWidth,
                        savedScrollPosition = savedScrollPositions[null],
                        onScrollPositionChanged = { idx, offset -> savedScrollPositions[null] = idx to offset },
                        allDecks = allDecks,
                        sortedSessions = emptyList(),
                        navController = navController,
                        viewModel = viewModel,
                        onSelectChild = { id ->
                            if (selectedPath.getOrNull(0) == id) selectedPath.clear()
                            else { selectedPath.clear(); selectedPath.add(id) }
                        },
                        onNumberShortcut = { idx -> handleRootNumberShortcut(idx) },
                        selection = selection,
                        highlightedDeckId = highlightedDeckId,
                        panesFocus = if (net.ericclark.studiare.LocalDockedSheetHasFocus.current) null else panesFocus,
                        openOverflowKey = openOverflowKey,
                        onOverflowKeyChange = { openOverflowKey = it },
                        openSessionMenuId = openSessionMenuId,
                        onSessionMenuIdChange = { openSessionMenuId = it },
                        onEditSet = { setToEdit = it },
                        onCreateSetRequest = { deckForCreateSetOptions = it },
                        onDeleteDeckRequest = { deckToDelete = it },
                        onResumeSession = { s -> pendingResume = s; viewModel.resumeStudySession(s) },
                        onShowSessionDetails = { sessionForDetails = it },
                        onRestartSessionRequest = { sessionToRestart = it },
                        onDeleteSessionRequest = { sessionToDelete = it },
                        onRenameSessionRequest = { sessionToRename = it },
                        onPinSessionRequest = { s, name -> triggerPinSession(s, name) },
                        coachTipController = coachTipController
                    )

                    // Right-side trailing levels: each slot animates independently so drilling
                    // deeper or switching a deeper child never tears down or resets unchanged
                    // parent columns.
                    for (slotIndex in 0 until rightSlotCount) {
                        val slot = rightSlots.getOrNull(slotIndex)
                        AnimatedContent(
                            targetState = slot,
                            contentKey = { it },
                            transitionSpec = {
                                val prev = initialState
                                val next = targetState
                                if (reducedMotion) {
                                    fadeIn(tween(100)) togetherWith fadeOut(tween(100))
                                } else if (prev == null && next != null) {
                                    (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> cappedSlideOffsetPx(w, maxSlideOffsetPx) }) togetherWith
                                        fadeOut(tween(150, easing = FastOutLinearInEasing))
                                } else if (prev != null && next == null) {
                                    fadeIn(tween(150, easing = FastOutSlowInEasing)) togetherWith
                                        (fadeOut(tween(200, easing = FastOutLinearInEasing)) +
                                            slideOutHorizontally(tween(200, easing = FastOutLinearInEasing)) { w -> cappedSlideOffsetPx(w, maxSlideOffsetPx) })
                                } else if (prev != null && next != null && next.first > prev.first) {
                                    (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> cappedSlideOffsetPx(w, maxSlideOffsetPx) }) togetherWith
                                        (fadeOut(tween(200, easing = FastOutLinearInEasing)) +
                                            slideOutHorizontally(tween(200, easing = FastOutLinearInEasing)) { w -> -cappedSlideOffsetPx(w, maxSlideOffsetPx) })
                                } else if (prev != null && next != null && next.first < prev.first) {
                                    (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> -cappedSlideOffsetPx(w, maxSlideOffsetPx) }) togetherWith
                                        (fadeOut(tween(200, easing = FastOutLinearInEasing)) +
                                            slideOutHorizontally(tween(200, easing = FastOutLinearInEasing)) { w -> cappedSlideOffsetPx(w, maxSlideOffsetPx) })
                                } else {
                                    fadeIn(tween(300, easing = FastOutSlowInEasing)) togetherWith
                                        fadeOut(tween(200, easing = FastOutLinearInEasing))
                                }
                            },
                            label = "wideTreeRightPaneSlot_$slotIndex"
                        ) { activeSlot ->
                            val node = activeSlot?.second?.let { deckById[it] }
                            if (activeSlot != null && node != null) {
                                val level = activeSlot.first
                                Row(modifier = Modifier.fillMaxHeight()) {
                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    TreeColumn(
                                        level = level,
                                        node = node,
                                        children = childrenOf(node.deck.id),
                                        selectedChildId = selectedPath.getOrNull(level),
                                        width = columnWidth,
                                        savedScrollPosition = savedScrollPositions[node.deck.id],
                                        onScrollPositionChanged = { idx, offset -> savedScrollPositions[node.deck.id] = idx to offset },
                                        allDecks = allDecks,
                                        sortedSessions = sortedSessionsByDeck[node.deck.id].orEmpty(),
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
                                        onNumberShortcut = { idx -> handleRootNumberShortcut(idx) },
                                        selection = selection,
                                        highlightedDeckId = highlightedDeckId,
                                        panesFocus = if (net.ericclark.studiare.LocalDockedSheetHasFocus.current) null else panesFocus,
                                        openOverflowKey = openOverflowKey,
                                        onOverflowKeyChange = { openOverflowKey = it },
                                        openSessionMenuId = openSessionMenuId,
                                        onSessionMenuIdChange = { openSessionMenuId = it },
                                        onEditSet = { setToEdit = it },
                                        onCreateSetRequest = { deckForCreateSetOptions = it },
                                        onDeleteDeckRequest = { deckToDelete = it },
                                        onResumeSession = { s -> pendingResume = s; viewModel.resumeStudySession(s) },
                                        onShowSessionDetails = { sessionForDetails = it },
                                        onRestartSessionRequest = { sessionToRestart = it },
                                        onDeleteSessionRequest = { sessionToDelete = it },
                                        onRenameSessionRequest = { sessionToRename = it },
                                        onPinSessionRequest = { s, name -> triggerPinSession(s, name) },
                                        sessionCoachTipController = sessionCoachTipController,
                                        anchorSessionId = wideAnchorSessionId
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
    level: Int,
    node: DeckWithCards?,
    children: List<DeckWithCards>,
    selectedChildId: String?,
    width: androidx.compose.ui.unit.Dp,
    savedScrollPosition: Pair<Int, Int>? = null,
    onScrollPositionChanged: (Int, Int) -> Unit = { _, _ -> },
    allDecks: List<DeckWithCards>,
    sortedSessions: List<ActiveSession>,
    navController: NavController,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    onSelectChild: (String) -> Unit,
    onNumberShortcut: (Int) -> Unit = {},
    selection: SelectionController,
    highlightedDeckId: String? = null,
    panesFocus: PanesFocusTarget? = null,
    openOverflowKey: String? = null,
    onOverflowKeyChange: (String?) -> Unit = {},
    openSessionMenuId: String? = null,
    onSessionMenuIdChange: (String?) -> Unit = {},
    onEditSet: (DeckWithCards) -> Unit = {},
    onCreateSetRequest: (DeckWithCards) -> Unit = {},
    onDeleteDeckRequest: (DeckWithCards) -> Unit = {},
    onResumeSession: (ActiveSession) -> Unit = {},
    onShowSessionDetails: (ActiveSession) -> Unit = {},
    onRestartSessionRequest: (ActiveSession) -> Unit = {},
    onDeleteSessionRequest: (ActiveSession) -> Unit = {},
    onRenameSessionRequest: (ActiveSession) -> Unit = {},
    onPinSessionRequest: (ActiveSession, String) -> Unit = { _, _ -> },
    coachTipController: CoachTipController? = null,
    sessionCoachTipController: CoachTipController? = null,
    anchorSessionId: String? = null
) {
    val motionScheme = MaterialTheme.motionScheme
    val dimensions = LocalStudiareDimensions.current
    val reducedMotion = LocalReducedMotion.current
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = savedScrollPosition?.first ?: 0,
        initialFirstVisibleItemScrollOffset = savedScrollPosition?.second ?: 0
    )
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (idx, offset) -> onScrollPositionChanged(idx, offset) }
    }
    LaunchedEffect(highlightedDeckId, selectedChildId, children) {
        val target = highlightedDeckId ?: return@LaunchedEffect
        val directIdx = children.indexOfFirst { it.deck.id == target }
        if (directIdx >= 0) {
            listState.animateScrollToItem(directIdx)
        } else if (selectedChildId != null) {
            val ancestorIdx = children.indexOfFirst { it.deck.id == selectedChildId }
            if (ancestorIdx >= 0) listState.animateScrollToItem(ancestorIdx)
        }
    }

    val focusedChildDeckId = (panesFocus as? PanesFocusTarget.Child)
        ?.takeIf { it.level == level }
        ?.deckId
    LaunchedEffect(focusedChildDeckId, children) {
        val targetId = focusedChildDeckId ?: return@LaunchedEffect
        val idx = children.indexOfFirst { it.deck.id == targetId }
        if (idx >= 0) {
            val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == idx }
            if (!visible) {
                if (reducedMotion) listState.scrollToItem(idx)
                else listState.animateScrollToItem(idx)
            }
        }
    }

    val isHeaderKeyboardFocused = node != null &&
        panesFocus is PanesFocusTarget.Header &&
        panesFocus.level == level &&
        panesFocus.deckId == node.deck.id
    val focusedSessionId = (panesFocus as? PanesFocusTarget.Session)
        ?.takeIf { it.level == level && node != null && it.ownerDeckId == node.deck.id }
        ?.sessionId

    Column(modifier = Modifier.width(width).fillMaxHeight()) {
        if (node != null) {
            val headerOverflowKey = "header-$level-${node.deck.id}"
            val showHeaderOverflow = openOverflowKey == headerOverflowKey
            val isHeaderSelected = selection.isSelected(node.deck.id)
            val headerShape = RoundedCornerShape(dimensions.cornerRadiusSmall)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                SelectableTileOverlay(
                    selected = isHeaderSelected,
                    shape = headerShape,
                    showBadge = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .highlightFlash(highlightedDeckId == node.deck.id, dimensions.cornerRadiusSmall)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { m ->
                                if (isHeaderKeyboardFocused) {
                                    m.border(3.dp, MaterialTheme.colorScheme.primary, headerShape)
                                        .withShortcut(Key.P, "P", showBadge = false) { viewModel.toggleDeckPinned(node.deck) }
                                        .withShortcut(Key.D, "D", showBadge = false) { onDeleteDeckRequest(node) }
                                        .withShortcut(Key.S, "S", showBadge = false) { onCreateSetRequest(node) }
                                } else m
                            }
                            .clip(headerShape)
                            .onRightClick { onOverflowKeyChange(headerOverflowKey) }
                            .combinedClickable(
                                onClick = {
                                    if (selection.inSelectionMode) selection.toggle(node.deck.id)
                                },
                                onLongClick = { selection.enterWith(node.deck.id) }
                            )
                            .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedVisibility(
                            visible = isHeaderSelected,
                            enter = expandHorizontally() + fadeIn(),
                            exit = shrinkHorizontally() + fadeOut()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SelectionCheckBadge()
                                Spacer(Modifier.width(10.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            TextWithOverflowTooltip(
                                text = node.deck.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2
                            )
                            TreeNodeMetaSubtitle(
                                cardCount = node.cards.size,
                                setCount = children.size,
                                isPinned = node.deck.isPinned
                            )
                        }
                        Box {
                            TooltipIconButton(
                                description = getText(R.string.options_more),
                                onClick = { onOverflowKeyChange(headerOverflowKey) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .let { m ->
                                        if (isHeaderKeyboardFocused) {
                                            m.withShortcut(Key.M, "M") { onOverflowKeyChange(headerOverflowKey) }
                                        } else m
                                    }
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = getText(R.string.options_more))
                            }
                            TreeDeckOverflowDropdown(
                                deckWithCards = node,
                                navController = navController,
                                viewModel = viewModel,
                                expanded = showHeaderOverflow,
                                onDismissRequest = { onOverflowKeyChange(null) },
                                onEditSet = { onEditSet(node) },
                                onCreateSet = { onOverflowKeyChange(null); onCreateSetRequest(node) },
                                onDelete = { onOverflowKeyChange(null); onDeleteDeckRequest(node) }
                            )
                        }
                    }
                }
            }
            TreeNodeDetail(
                node = node,
                deckSessions = sortedSessions,
                navController = navController,
                viewModel = viewModel,
                selection = selection,
                isHeaderKeyboardFocused = isHeaderKeyboardFocused,
                focusedSessionId = focusedSessionId,
                openSessionMenuId = openSessionMenuId,
                onSessionMenuIdChange = onSessionMenuIdChange,
                onEditSet = { onEditSet(node) },
                onResumeSession = onResumeSession,
                onShowSessionDetails = onShowSessionDetails,
                onRestartSessionRequest = onRestartSessionRequest,
                onDeleteSessionRequest = onDeleteSessionRequest,
                onRenameSessionRequest = onRenameSessionRequest,
                onPinSessionRequest = { s -> onPinSessionRequest(s, node.deck.name) },
                sessionCoachTipController = sessionCoachTipController,
                anchorSessionId = anchorSessionId
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(top = 4.dp, bottom = fabBottomClearance(dimensions))
        ) {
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
                    val childOverflowKey = "child-$level-${child.deck.id}"
                    TreeChildRow(
                        deckWithCards = child,
                        allDecks = allDecks,
                        navController = navController,
                        viewModel = viewModel,
                        isSelected = child.deck.id == selectedChildId,
                        isKeyboardFocused = focusedChildDeckId == child.deck.id,
                        onClick = { onSelectChild(child.deck.id) },
                        onNumberShortcut = { onNumberShortcut(index) },
                        // 1-9 focus/open the root deck list's items, matching the grid's own shortcuts;
                        // deeper columns don't reuse the same keys.
                        shortcutIndex = if (node == null) index else -1,
                        modifier = if (reducedMotion) {
                            Modifier
                        } else {
                            Modifier.animateItem(
                                fadeInSpec = motionScheme.defaultEffectsSpec(),
                                fadeOutSpec = motionScheme.defaultEffectsSpec(),
                                placementSpec = motionScheme.defaultSpatialSpec()
                            )
                        },
                        multiSelected = selection.isSelected(child.deck.id),
                        selectionMode = selection.inSelectionMode,
                        onToggleSelect = { selection.toggle(child.deck.id) },
                        onLongClick = { selection.enterWith(child.deck.id) },
                        highlightedDeckId = highlightedDeckId,
                        overflowExpanded = openOverflowKey == childOverflowKey,
                        onOverflowExpandedChange = { open -> onOverflowKeyChange(if (open) childOverflowKey else null) },
                        onEditSet = { onEditSet(child) },
                        onCreateSetRequest = { onCreateSetRequest(child) },
                        onDeleteDeckRequest = { onDeleteDeckRequest(child) },
                        coachTipController = if (node == null && index == 0) coachTipController else null
                    )
                }
            }
        }
    }
}

/** Action buttons and saved sessions for whichever node a column's header represents. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TreeNodeDetail(
    node: DeckWithCards,
    deckSessions: List<ActiveSession>,
    navController: NavController,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    selection: SelectionController,
    isHeaderKeyboardFocused: Boolean = false,
    focusedSessionId: String? = null,
    openSessionMenuId: String? = null,
    onSessionMenuIdChange: (String?) -> Unit = {},
    onEditSet: () -> Unit = {},
    onResumeSession: (ActiveSession) -> Unit = {},
    onShowSessionDetails: (ActiveSession) -> Unit = {},
    onRestartSessionRequest: (ActiveSession) -> Unit = {},
    onDeleteSessionRequest: (ActiveSession) -> Unit = {},
    onRenameSessionRequest: (ActiveSession) -> Unit = {},
    onPinSessionRequest: (ActiveSession) -> Unit = {},
    sessionCoachTipController: CoachTipController? = null,
    anchorSessionId: String? = null
) {
    val reducedMotion = LocalReducedMotion.current
    val sessionRowState = rememberLazyListState()
    LaunchedEffect(focusedSessionId, deckSessions) {
        val targetId = focusedSessionId ?: return@LaunchedEffect
        val idx = deckSessions.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            if (reducedMotion) sessionRowState.scrollToItem(idx)
            else sessionRowState.animateScrollToItem(idx)
        }
    }

    val isDeck = node.deck.parentDeckId == null

    // Always show the action row so empty sets can still be edited to add cards; Study & New
    // Session are disabled whenever a deck or set has 0 cards.
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        val editAction = {
            if (isDeck) navController.navigate(viewModel.deckEditRoute(node.deck.id)) else onEditSet()
        }
        ReversedActionButton(
            icon = Icons.Default.Edit,
            text = getText(R.string.edit),
            modifier = Modifier.let { m ->
                if (isHeaderKeyboardFocused) m.withShortcut(Key.E, "E") { editAction() } else m
            },
            onClick = editAction
        )
        val latestSession = deckSessions.maxByOrNull { it.lastAccessed }
        val studyAction = {
            viewModel.pushPaneAfter(
                "deckList",
                PaneDestination.StudyModeSelection(node.deck.id, null)
            )
        }
        StudySplitButton(
            onStudyMain = studyAction,
            onResumeSession = latestSession?.let { session -> { onResumeSession(session) } },
            onRestartSession = latestSession?.let { session -> { onRestartSessionRequest(session) } },
            onCreateSession = null,
            enabled = node.cards.isNotEmpty(),
            modifier = Modifier.let { m ->
                if (isHeaderKeyboardFocused && node.cards.isNotEmpty()) {
                    m.withShortcut(Key.Enter, "↵") { studyAction() }
                } else m
            }
        )
        val newSessionAction = {
            viewModel.requestCreateSession(node, viewModel.lastStudyCategory.value)
        }
        ReversedActionButton(
            icon = Icons.Default.Add,
            text = getText(R.string.new_study_session),
            enabled = node.cards.isNotEmpty(),
            modifier = Modifier.let { m ->
                if (isHeaderKeyboardFocused && node.cards.isNotEmpty()) {
                    m.withShortcut(Key.C, "C") { newSessionAction() }
                } else m
            },
            onClick = newSessionAction
        )
    }
    Spacer(Modifier.height(8.dp))

    if (deckSessions.isNotEmpty()) {
        LazyRow(
            state = sessionRowState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(deckSessions, key = { it.id }) { session ->
                TreeSessionTile(
                    session = session,
                    deckName = node.deck.name,
                    viewModel = viewModel,
                    selection = selection,
                    menuExpanded = openSessionMenuId == session.id,
                    onMenuExpandedChange = { open -> onSessionMenuIdChange(if (open) session.id else null) },
                    onResume = { onResumeSession(session) },
                    onShowDetails = { onShowSessionDetails(session) },
                    onRestartRequest = { onRestartSessionRequest(session) },
                    onDeleteRequest = { onDeleteSessionRequest(session) },
                    onRenameRequest = { onRenameSessionRequest(session) },
                    onPinRequest = { onPinSessionRequest(session) },
                    isKeyboardFocused = focusedSessionId == session.id,
                    coachTipController = if (anchorSessionId != null && session.id == anchorSessionId) sessionCoachTipController else null
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * Shared two-surface floating overflow menu for decks and sets in Panes mode (used by both
 * [TreeColumn]'s drilled-in header and [TreeChildRow]).
 */
@Composable
internal fun TreeDeckOverflowDropdown(
    deckWithCards: DeckWithCards,
    navController: NavController,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onEditSet: () -> Unit,
    onCreateSet: () -> Unit,
    onDelete: () -> Unit
) {
    val isDeck = deckWithCards.deck.parentDeckId == null
    val hasCards = deckWithCards.cards.isNotEmpty()
    val pinned = deckWithCards.deck.isPinned
    val pinTint by animateColorAsState(
        targetValue = if (pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "treeOverflowPinTint"
    )
    // Distinct tonal tier above the tree's `surfaceContainer` deck/set cards + subtle hairline
    // border so floating menu surfaces never blend into the cards behind them.
    val menuContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val menuBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

    // Rendered as three separate floating menu surfaces with real gaps between them:
    // (1) Quick actions (Study / New Session / Edit), (2) Organize (Create Set / Pin), (3) Delete.
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Surface(
            shape = MenuDefaults.shape,
            color = menuContainerColor,
            border = menuBorder,
            tonalElevation = MenuDefaults.TonalElevation,
            shadowElevation = MenuDefaults.ShadowElevation
        ) {
            Column {
                DropdownMenuItem(
                    text = { Text(getText(R.string.study)) },
                    leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                    enabled = hasCards,
                    onClick = {
                        onDismissRequest()
                        viewModel.pushPaneAfter(
                            "deckList",
                            PaneDestination.StudyModeSelection(deckWithCards.deck.id, null)
                        )
                    }
                )
                DropdownMenuItem(
                    text = { Text(getText(R.string.new_study_session)) },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                    enabled = hasCards,
                    onClick = {
                        onDismissRequest()
                        viewModel.requestCreateSession(deckWithCards, viewModel.lastStudyCategory.value)
                    }
                )
                DropdownMenuItem(
                    text = { Text(getText(R.string.edit)) },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = {
                        onDismissRequest()
                        if (isDeck) navController.navigate(viewModel.deckEditRoute(deckWithCards.deck.id))
                        else onEditSet()
                    }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            shape = MenuDefaults.shape,
            color = menuContainerColor,
            border = menuBorder,
            tonalElevation = MenuDefaults.TonalElevation,
            shadowElevation = MenuDefaults.ShadowElevation
        ) {
            Column {
                DropdownMenuItem(
                    text = { Text(getText(R.string.set_create)) },
                    leadingIcon = {
                        net.ericclark.studiare.components.MaterialSymbol(
                            codepoint = net.ericclark.studiare.components.MaterialSymbols.NOTE_STACK_ADD,
                            contentDescription = null,
                            size = 24.dp
                        )
                    },
                    onClick = onCreateSet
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
                            tint = pinTint
                        )
                    },
                    onClick = { onDismissRequest(); viewModel.toggleDeckPinned(deckWithCards.deck) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            shape = MenuDefaults.shape,
            color = menuContainerColor,
            border = menuBorder,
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
                    onClick = onDelete
                )
            }
        }
    }
}

/** A single selectable row in a desktop tree column; opens the next column when tapped. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TreeChildRow(
    deckWithCards: DeckWithCards,
    allDecks: List<DeckWithCards>,
    navController: NavController,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    isSelected: Boolean,
    isKeyboardFocused: Boolean = false,
    onClick: () -> Unit,
    onNumberShortcut: () -> Unit = onClick,
    shortcutIndex: Int = -1,
    modifier: Modifier = Modifier,
    multiSelected: Boolean = false,
    selectionMode: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onLongClick: () -> Unit = {},
    highlightedDeckId: String? = null,
    overflowExpanded: Boolean = false,
    onOverflowExpandedChange: (Boolean) -> Unit = {},
    onEditSet: () -> Unit = {},
    onCreateSetRequest: () -> Unit = {},
    onDeleteDeckRequest: () -> Unit = {},
    coachTipController: CoachTipController? = null
) {
    val dimensions = LocalStudiareDimensions.current
    val cardShape = RoundedCornerShape(dimensions.cornerRadiusMedium)
    val isRootRow = deckWithCards.deck.parentDeckId == null
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val keyMap = listOf(
        Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
        Key.Six, Key.Seven, Key.Eight, Key.Nine
    )
    val childSetCount = remember(allDecks, deckWithCards.deck.id) {
        allDecks.count { it.deck.parentDeckId == deckWithCards.deck.id }
    }
    val rowContentColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    val rowSecondaryColor = if (isSelected) {
        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(modifier = modifier.fillMaxWidth()) {
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
    CoachTooltipAnchor(
        stepId = "home_first_deck_multiselect",
        controller = coachTipController,
        positioning = TooltipAnchorPosition.Below,
        highlightShape = cardShape
    ) {
    SelectableTileOverlay(
        selected = multiSelected,
        shape = cardShape,
        showBadge = false,
        modifier = Modifier
            .fillMaxWidth()
            // When isSelected is true in wide Panes, the opened column header already flashes for
            // this deck/set — skip the duplicate flash on the parent row so only one target flashes.
            .highlightFlash(highlightedDeckId == deckWithCards.deck.id && !isSelected, dimensions.cornerRadiusMedium)
    ) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .pressSquish(interactionSource, pressedScale = 0.98f)
            .let {
                if (shortcutIndex in 0..8) it.withShortcut(keyMap[shortcutIndex], "${shortcutIndex + 1}") { onNumberShortcut() } else it
            }
            .let { m ->
                if (isKeyboardFocused) {
                    m.border(3.dp, MaterialTheme.colorScheme.primary, cardShape)
                        .withShortcut(Key.Enter, "↵", showBadge = deckWithCards.cards.isNotEmpty()) {
                            if (deckWithCards.cards.isNotEmpty()) {
                                viewModel.pushPaneAfter("deckList", PaneDestination.StudyModeSelection(deckWithCards.deck.id, null))
                            } else {
                                onClick()
                            }
                        }
                        .withShortcut(Key.E, "E", showBadge = false) {
                            if (isRootRow) navController.navigate(viewModel.deckEditRoute(deckWithCards.deck.id))
                            else onEditSet()
                        }
                        .withShortcut(Key.P, "P", showBadge = false) { viewModel.toggleDeckPinned(deckWithCards.deck) }
                        .withShortcut(Key.D, "D", showBadge = false) { onDeleteDeckRequest() }
                        .withShortcut(Key.S, "S", showBadge = false) { onCreateSetRequest() }
                        .withShortcut(Key.C, "C", showBadge = false) {
                            if (deckWithCards.cards.isNotEmpty()) {
                                viewModel.requestCreateSession(deckWithCards, viewModel.lastStudyCategory.value)
                            }
                        }
                } else m
            }
            .clip(cardShape)
            .onRightClick { onOverflowExpandedChange(true) }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                onLongClick = onLongClick
            ) { if (selectionMode) onToggleSelect() else onClick() },
        shape = cardShape,
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            contentColor = rowContentColor
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(
                visible = multiSelected,
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SelectionCheckBadge()
                    Spacer(Modifier.width(12.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                TextWithOverflowTooltip(
                    text = deckWithCards.deck.name,
                    style = if (isRootRow) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    color = rowContentColor,
                    fontWeight = if (isRootRow || isSelected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 2
                )
                TreeNodeMetaSubtitle(
                    cardCount = deckWithCards.cards.size,
                    setCount = childSetCount,
                    isPinned = deckWithCards.deck.isPinned,
                    contentColor = rowSecondaryColor
                )
            }
            Box {
                CoachTooltipAnchor(
                    stepId = "home_first_deck_sets",
                    controller = coachTipController,
                    positioning = TooltipAnchorPosition.Below,
                    highlightShape = CircleShape,
                    highlightContainerAlpha = 0.4f
                ) {
                    TooltipIconButton(
                        description = getText(R.string.options_more),
                        onClick = { onOverflowExpandedChange(true) },
                        modifier = Modifier
                            .size(48.dp)
                            .let { m ->
                                if (isKeyboardFocused) m.withShortcut(Key.M, "M") { onOverflowExpandedChange(true) } else m
                            }
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = getText(R.string.options_more),
                            tint = rowSecondaryColor
                        )
                    }
                }
                TreeDeckOverflowDropdown(
                    deckWithCards = deckWithCards,
                    navController = navController,
                    viewModel = viewModel,
                    expanded = overflowExpanded,
                    onDismissRequest = { onOverflowExpandedChange(false) },
                    onEditSet = onEditSet,
                    onCreateSet = { onOverflowExpandedChange(false); onCreateSetRequest() },
                    onDelete = { onOverflowExpandedChange(false); onDeleteDeckRequest() }
                )
            }
            // Its own tappable target, independent of the row's own click (which toggles
            // selection while selectionMode is on) — the only way left to open a still-closed
            // column for a row while selecting, since the row itself can't do both at once.
            TooltipIconButton(
                description = getText(R.string.open),
                onClick = onClick,
                modifier = Modifier
                    .size(48.dp)
                    .let { m ->
                        if (isKeyboardFocused) m.withShortcut(Key.Spacebar, "Space") { onClick() } else m
                    }
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = getText(R.string.open),
                    tint = rowSecondaryColor
                )
            }
        }
    }
    }
    }
    }
    }
}
