package net.ericclark.studiare.screens.UI_Components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import net.ericclark.studiare.ConfirmationDialog
import net.ericclark.studiare.DialogTracker
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.PaneDestination
import net.ericclark.studiare.R
import net.ericclark.studiare.TextWithOverflowTooltip
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.components.MaterialSymbol
import net.ericclark.studiare.components.MaterialSymbols
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.ActiveSession
import net.ericclark.studiare.data.DeckWithCards
import net.ericclark.studiare.data.asString
import net.ericclark.studiare.highlightFlash
import net.ericclark.studiare.onRightClick
import net.ericclark.studiare.screens.Dialogs.CreateSetOptionsDialog
import net.ericclark.studiare.screens.Dialogs.ManualSetEditorDialog
import net.ericclark.studiare.screens.Dialogs.SetCreationAction
import net.ericclark.studiare.screens.Dialogs.SetCreationDialogHost
import net.ericclark.studiare.screens.Dialogs.studyRouteFor
import net.ericclark.studiare.ui.theme.LocalReducedMotion
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.pressSquish
import net.ericclark.studiare.withShortcut

/**
 * A single fixed-height row in the flattened Vertical Tree [LazyColumn].
 *
 * Flattening expanded subtrees into individual [LazyColumn] items avoids nesting dynamic-height
 * `AnimatedVisibility` subtrees inside an `animateItem`-animated item (which caused Compose's
 * `LazyLayoutItemAnimator` to compute stale placement offsets inside `SharedTransitionLayout`'s
 * `LookaheadScope`), gives every nesting depth smooth `animateItem` animations and lazy recycling,
 * and allows exact per-row IDE trunk/branch connector lines with zero overshoot.
 */
internal sealed class VerticalTreeRow {
    abstract val key: String
    abstract val depth: Int
    abstract val ancestorHasMore: List<Boolean>
    abstract val isLastInParent: Boolean

    data class NodeHeader(
        val deckWithCards: DeckWithCards,
        val childSetCount: Int,
        val shortcutIndex: Int,
        val isFirstRoot: Boolean,
        val isExpanded: Boolean,
        override val depth: Int,
        override val ancestorHasMore: List<Boolean>,
        override val isLastInParent: Boolean
    ) : VerticalTreeRow() {
        override val key: String = "node-${deckWithCards.deck.id}"
    }

    data class Actions(
        val deckWithCards: DeckWithCards,
        val sessions: List<ActiveSession>,
        override val depth: Int,
        override val ancestorHasMore: List<Boolean>,
        override val isLastInParent: Boolean
    ) : VerticalTreeRow() {
        override val key: String = "actions-${deckWithCards.deck.id}"
    }

    data class Sessions(
        val deckWithCards: DeckWithCards,
        val sessions: List<ActiveSession>,
        override val depth: Int,
        override val ancestorHasMore: List<Boolean>,
        override val isLastInParent: Boolean
    ) : VerticalTreeRow() {
        override val key: String = "sessions-${deckWithCards.deck.id}"
    }
}

/**
 * Pure flattening pass for Vertical Tree view: walks visible [rootDecks] and expands any node in
 * [expandedIds] into its [VerticalTreeRow.Actions], optional [VerticalTreeRow.Sessions], and
 * sorted child set subtrees, recording exact ancestor continuation flags for trunk lines.
 */
internal fun flattenVerticalTreeRows(
    rootDecks: List<DeckWithCards>,
    allDecks: List<DeckWithCards>,
    allSessions: List<ActiveSession>,
    orderedSetIds: Map<String, List<String>>,
    expandedIds: Set<String>
): List<VerticalTreeRow> {
    val childrenByParent = allDecks
        .filter { it.deck.parentDeckId != null }
        .groupBy { it.deck.parentDeckId!! }
    val sessionsByDeck = allSessions.groupBy { it.deckId }
    val rows = ArrayList<VerticalTreeRow>()

    fun sortedChildrenOf(parentId: String): List<DeckWithCards> {
        val children = childrenByParent[parentId].orEmpty()
        val order = orderedSetIds[parentId] ?: return children
        val rank = order.withIndex().associate { it.value to it.index }
        return children.sortedBy { rank[it.deck.id] ?: Int.MAX_VALUE }
    }

    fun visit(
        node: DeckWithCards,
        depth: Int,
        ancestorHasMore: List<Boolean>,
        isLastInParent: Boolean,
        shortcutIndex: Int,
        isFirstRoot: Boolean,
        visited: HashSet<String>
    ) {
        if (!visited.add(node.deck.id)) return
        val children = sortedChildrenOf(node.deck.id)
        val nodeSessions = sessionsByDeck[node.deck.id].orEmpty()
        val isExpanded = node.deck.id in expandedIds
        rows.add(
            VerticalTreeRow.NodeHeader(
                deckWithCards = node,
                childSetCount = children.size,
                shortcutIndex = shortcutIndex,
                isFirstRoot = isFirstRoot,
                isExpanded = isExpanded,
                depth = depth,
                ancestorHasMore = ancestorHasMore,
                isLastInParent = isLastInParent
            )
        )
        if (isExpanded) {
            val childAncestorHasMore = if (depth == 0) {
                emptyList()
            } else {
                ancestorHasMore + !isLastInParent
            }
            val hasSessions = nodeSessions.isNotEmpty()
            val hasChildren = children.isNotEmpty()
            rows.add(
                VerticalTreeRow.Actions(
                    deckWithCards = node,
                    sessions = nodeSessions,
                    depth = depth + 1,
                    ancestorHasMore = childAncestorHasMore,
                    isLastInParent = !hasSessions && !hasChildren
                )
            )
            if (hasSessions) {
                rows.add(
                    VerticalTreeRow.Sessions(
                        deckWithCards = node,
                        sessions = nodeSessions,
                        depth = depth + 1,
                        ancestorHasMore = childAncestorHasMore,
                        isLastInParent = !hasChildren
                    )
                )
            }
            children.forEachIndexed { idx, child ->
                visit(
                    node = child,
                    depth = depth + 1,
                    ancestorHasMore = childAncestorHasMore,
                    isLastInParent = idx == children.lastIndex,
                    shortcutIndex = -1,
                    isFirstRoot = false,
                    visited = visited
                )
            }
        }
    }

    val visited = HashSet<String>()
    rootDecks.forEachIndexed { index, root ->
        visit(
            node = root,
            depth = 0,
            ancestorHasMore = emptyList(),
            isLastInParent = index == rootDecks.lastIndex,
            shortcutIndex = index,
            isFirstRoot = index == 0,
            visited = visited
        )
    }
    return rows
}

/**
 * Draws the exact per-row vertical ancestor continuation lines, parent trunk segment (stopping
 * cleanly at the row's vertical midpoint when [isLastInParent] is true), horizontal branch tick,
 * and a short downward stem beneath an expanded node card so the trunk connects flush.
 */
private fun Modifier.drawVerticalTreeConnectors(
    depth: Int,
    ancestorHasMore: List<Boolean>,
    isLastInParent: Boolean,
    hasExpandedChildren: Boolean,
    outlineColor: Color
): Modifier = drawBehind {
    val stroke = 2.dp.toPx()
    // 1. Continuation trunks for ancestors that still have siblings below this row.
    for (d in 0 until (depth - 1)) {
        if (ancestorHasMore.getOrNull(d) == true) {
            val trunkX = (16 + d * 24 + 12).dp.toPx()
            drawLine(
                color = outlineColor,
                start = Offset(trunkX, 0f),
                end = Offset(trunkX, size.height),
                strokeWidth = stroke
            )
        }
    }
    // 2. Immediate parent's trunk + horizontal branch tick into this row.
    if (depth > 0) {
        val parentTrunkX = (16 + (depth - 1) * 24 + 12).dp.toPx()
        val rowLeftX = (16 + depth * 24).dp.toPx()
        val cy = size.height / 2f
        if (isLastInParent) {
            drawLine(
                color = outlineColor,
                start = Offset(parentTrunkX, 0f),
                end = Offset(parentTrunkX, cy),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        } else {
            drawLine(
                color = outlineColor,
                start = Offset(parentTrunkX, 0f),
                end = Offset(parentTrunkX, size.height),
                strokeWidth = stroke
            )
        }
        drawLine(
            color = outlineColor,
            start = Offset(parentTrunkX, cy),
            end = Offset(rowLeftX, cy),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
    // 3. Flush downward stem from the bottom of an expanded node's card across its 4dp bottom gap.
    if (hasExpandedChildren) {
        val ownTrunkX = (16 + depth * 24 + 12).dp.toPx()
        drawLine(
            color = outlineColor,
            start = Offset(ownTrunkX, (size.height - 4.dp.toPx()).coerceAtLeast(0f)),
            end = Offset(ownTrunkX, size.height),
            strokeWidth = stroke
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VerticalDeckTree(
    rootDecks: List<DeckWithCards>,
    allDecks: List<DeckWithCards>,
    allSessions: List<ActiveSession>,
    navController: NavController,
    viewModel: FlashcardViewModel,
    orderedSetIds: Map<String, List<String>>,
    lazyListState: LazyListState,
    selection: SelectionController,
    highlightedDeckId: String?,
    snackbarHostState: SnackbarHostState,
    snackbarScope: CoroutineScope = rememberCoroutineScope(),
    keyDispatcher: TileGridKeyDispatcher? = null,
    onBackupData: () -> Unit,
    coachTipController: CoachTipController? = null,
    sessionCoachTipController: CoachTipController? = null,
    anchorSessionId: String? = null
) {
    val context = LocalContext.current
    val dimensions = LocalStudiareDimensions.current
    val motionScheme = MaterialTheme.motionScheme
    val reducedMotion = LocalReducedMotion.current
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val treeSessionSortMode by viewModel.treeSessionSortMode.collectAsState()
    val treeSessionSortDirection by viewModel.treeSessionSortDirection.collectAsState()
    val treeShowPinnedSessionsFirst by viewModel.treeShowPinnedSessionsFirst.collectAsState()

    // Hoisted dialog, menu & keyboard focus state so dialogs stay alive even if rows recycle.
    var pendingResume by remember { mutableStateOf<ActiveSession?>(null) }
    var deckToDelete by remember { mutableStateOf<DeckWithCards?>(null) }
    var deckForCreateSetOptions by remember { mutableStateOf<DeckWithCards?>(null) }
    var setCreationRequest by remember { mutableStateOf<Pair<DeckWithCards, SetCreationAction>?>(null) }
    var setToEdit by remember { mutableStateOf<DeckWithCards?>(null) }
    var openOverflowDeckId by remember { mutableStateOf<String?>(null) }
    var openSessionMenuId by remember { mutableStateOf<String?>(null) }
    var sessionToRestart by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionForDetails by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToDelete by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToRename by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToPin by remember { mutableStateOf<Pair<ActiveSession, String>?>(null) }
    var focusTarget by remember { mutableStateOf<TreeFocusTarget?>(null) }
    val sessionRowStates = remember { mutableMapOf<String, LazyListState>() }

    val activeStudyState = viewModel.studyState
    LaunchedEffect(activeStudyState?.sessionId, pendingResume) {
        val pending = pendingResume
        if (pending != null && activeStudyState?.sessionId == pending.id) {
            navController.navigate(studyRouteFor(pending.mode))
            pendingResume = null
        }
    }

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

    sessionForDetails?.let { session ->
        SessionInfoDialog(session = session, onDismiss = { sessionForDetails = null })
    }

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

    val expandedSnapshot = viewModel.treeExpandedNodeIds.toSet()
    val rows = remember(rootDecks, allDecks, allSessions, orderedSetIds, expandedSnapshot) {
        flattenVerticalTreeRows(
            rootDecks = rootDecks,
            allDecks = allDecks,
            allSessions = allSessions,
            orderedSetIds = orderedSetIds,
            expandedIds = expandedSnapshot
        )
    }
    val deckById = remember(allDecks) { allDecks.associateBy { it.deck.id } }
    val parentById = remember(allDecks) { allDecks.associate { it.deck.id to it.deck.parentDeckId } }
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

    // Keep focus valid when decks/sessions are removed or collapsed.
    LaunchedEffect(rows, sortedSessionsByDeck) {
        val current = focusTarget ?: return@LaunchedEffect
        val valid = when (current) {
            is TreeFocusTarget.Node -> rows.any { it is VerticalTreeRow.NodeHeader && it.deckWithCards.deck.id == current.deckId }
            is TreeFocusTarget.Session -> sortedSessionsByDeck[current.deckId]?.any { it.id == current.sessionId } == true &&
                rows.any { it is VerticalTreeRow.Sessions && it.deckWithCards.deck.id == current.deckId }
        }
        if (!valid) {
            focusTarget = if (current is TreeFocusTarget.Session &&
                rows.any { it is VerticalTreeRow.NodeHeader && it.deckWithCards.deck.id == current.deckId }
            ) {
                TreeFocusTarget.Node(current.deckId)
            } else {
                null
            }
        }
    }

    // Auto-scroll LazyColumn (and horizontal sessions LazyRow) to keep the focused target in view.
    LaunchedEffect(focusTarget, rows) {
        val target = focusTarget ?: return@LaunchedEffect
        val rowIndex = when (target) {
            is TreeFocusTarget.Node -> rows.indexOfFirst { it is VerticalTreeRow.NodeHeader && it.deckWithCards.deck.id == target.deckId }
            is TreeFocusTarget.Session -> rows.indexOfFirst { it is VerticalTreeRow.Sessions && it.deckWithCards.deck.id == target.deckId }
        }
        if (rowIndex >= 0) {
            val visibleInfo = lazyListState.layoutInfo.visibleItemsInfo
            val isVisible = visibleInfo.any { it.index == rowIndex }
            if (!isVisible) {
                if (reducedMotion) lazyListState.scrollToItem(rowIndex)
                else lazyListState.animateScrollToItem(rowIndex)
            }
        }
        if (target is TreeFocusTarget.Session) {
            val sIdx = sortedSessionsByDeck[target.deckId]?.indexOfFirst { it.id == target.sessionId } ?: -1
            if (sIdx >= 0) {
                val rowState = sessionRowStates[target.deckId]
                if (rowState != null) {
                    if (reducedMotion) rowState.scrollToItem(sIdx)
                    else rowState.animateScrollToItem(sIdx)
                }
            }
        }
    }

    fun triggerPinSession(session: ActiveSession, deckName: String) {
        when {
            session.isPinned -> viewModel.unpinSession(session)
            !session.name.isNullOrBlank() -> viewModel.pinSession(session, session.name)
            else -> sessionToPin = session to deckName
        }
    }

    fun handleRootNumberShortcut(rootIdx: Int) {
        val root = rootDecks.getOrNull(rootIdx) ?: return
        val target = TreeFocusTarget.Node(root.deck.id)
        if (focusTarget == target) {
            if (root.deck.id in viewModel.treeExpandedNodeIds) viewModel.collapseTreeNode(root.deck.id)
            else viewModel.expandTreeNode(root.deck.id)
        } else {
            openOverflowDeckId = null
            openSessionMenuId = null
            focusTarget = target
        }
    }

    val latestRows = rememberUpdatedState(rows)
    val latestRoots = rememberUpdatedState(rootDecks)
    val latestDeckById = rememberUpdatedState(deckById)
    val latestParentById = rememberUpdatedState(parentById)
    val latestSortedSessions = rememberUpdatedState(sortedSessionsByDeck)

    DisposableEffect(keyDispatcher) {
        val owner = Any()
        if (keyDispatcher != null) {
            keyDispatcher.register(
                owner = owner,
                onActivateFocus = {
                    val first = latestRows.value.firstOrNull { it is VerticalTreeRow.NodeHeader } as? VerticalTreeRow.NodeHeader
                    if (first != null) focusTarget = TreeFocusTarget.Node(first.deckWithCards.deck.id)
                },
                onClearFocus = {
                    focusTarget = null
                    openOverflowDeckId = null
                    openSessionMenuId = null
                },
                onKeyEvent = handler@{ event ->
                if (event.type != KeyEventType.KeyDown) return@handler false
                if (DialogTracker.openCount.intValue > 0) return@handler false
                if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@handler false

                val curRows = latestRows.value
                val curRoots = latestRoots.value
                if (curRows.isEmpty()) return@handler false

                if (event.key == Key.Escape) {
                    return@handler when {
                        openOverflowDeckId != null -> { openOverflowDeckId = null; true }
                        openSessionMenuId != null -> { openSessionMenuId = null; true }
                        focusTarget is TreeFocusTarget.Session -> {
                            focusTarget = TreeFocusTarget.Node(focusTarget!!.deckId)
                            true
                        }
                        focusTarget != null -> { focusTarget = null; true }
                        else -> false
                    }
                }
                if (openOverflowDeckId != null || openSessionMenuId != null) return@handler false

                val navDir = when (event.key) {
                    Key.DirectionLeft -> TileNavDirection.LEFT
                    Key.DirectionRight -> TileNavDirection.RIGHT
                    Key.DirectionUp -> TileNavDirection.UP
                    Key.DirectionDown -> TileNavDirection.DOWN
                    else -> null
                }
                if (navDir != null) {
                    val firstVisibleNode = lazyListState.layoutInfo.visibleItemsInfo
                        .mapNotNull { info -> curRows.getOrNull(info.index) as? VerticalTreeRow.NodeHeader }
                        .firstOrNull()?.deckWithCards?.deck?.id
                    when (
                        val step = stepVerticalTreeFocus(
                            current = focusTarget,
                            direction = navDir,
                            rows = curRows,
                            sortedSessionsByDeck = latestSortedSessions.value,
                            expandedIds = viewModel.treeExpandedNodeIds.toSet(),
                            parentById = latestParentById.value,
                            firstVisibleNodeId = firstVisibleNode
                        )
                    ) {
                        is TreeStepResult.MoveTo -> focusTarget = step.target
                        is TreeStepResult.Expand -> viewModel.expandTreeNode(step.deckId)
                        is TreeStepResult.Collapse -> viewModel.collapseTreeNode(step.deckId)
                        TreeStepResult.Stay -> Unit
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
                if (digitIndex in curRoots.indices) {
                    handleRootNumberShortcut(digitIndex)
                    return@handler true
                }

                val active = focusTarget ?: return@handler false
                when (active) {
                    is TreeFocusTarget.Node -> {
                        val node = latestDeckById.value[active.deckId] ?: return@handler false
                        val isDeck = node.deck.parentDeckId == null
                        when (event.key) {
                            Key.Enter, Key.NumPadEnter -> {
                                if (selection.inSelectionMode) {
                                    selection.toggle(node.deck.id)
                                } else if (node.cards.isNotEmpty()) {
                                    viewModel.pushPaneAfter("deckList", PaneDestination.StudyModeSelection(node.deck.id, null))
                                } else {
                                    if (node.deck.id in viewModel.treeExpandedNodeIds) viewModel.collapseTreeNode(node.deck.id)
                                    else viewModel.expandTreeNode(node.deck.id)
                                }
                                true
                            }
                            Key.Spacebar -> {
                                if (selection.inSelectionMode) selection.toggle(node.deck.id)
                                else if (node.deck.id in viewModel.treeExpandedNodeIds) viewModel.collapseTreeNode(node.deck.id)
                                else viewModel.expandTreeNode(node.deck.id)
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
                            Key.M -> { openOverflowDeckId = node.deck.id; true }
                            Key.X -> {
                                if (selection.inSelectionMode) selection.toggle(node.deck.id)
                                else selection.enterWith(node.deck.id)
                                true
                            }
                            else -> false
                        }
                    }
                    is TreeFocusTarget.Session -> {
                        val session = latestSortedSessions.value[active.deckId]?.find { it.id == active.sessionId }
                            ?: return@handler false
                        val deckName = latestDeckById.value[active.deckId]?.deck?.name.orEmpty()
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

    // Cap the width and center it so the tree doesn't stretch across wide screens.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = dimensions.paddingLarge),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = lazyListState,
            modifier = Modifier.widthIn(max = 960.dp).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = fabBottomClearance(dimensions))
        ) {
            items(
                items = rows,
                key = { it.key },
                contentType = { row ->
                    when (row) {
                        is VerticalTreeRow.NodeHeader -> "node"
                        is VerticalTreeRow.Actions -> "actions"
                        is VerticalTreeRow.Sessions -> "sessions"
                    }
                }
            ) { row ->
                val itemModifier = if (reducedMotion) {
                    Modifier
                } else {
                    Modifier.animateItem(
                        fadeInSpec = motionScheme.defaultEffectsSpec(),
                        fadeOutSpec = motionScheme.defaultEffectsSpec(),
                        placementSpec = motionScheme.defaultSpatialSpec()
                    )
                }

                val visibleFocusTarget = if (net.ericclark.studiare.LocalDockedSheetHasFocus.current) null else focusTarget
                when (row) {
                    is VerticalTreeRow.NodeHeader -> {
                        val nodeId = row.deckWithCards.deck.id
                        VerticalTreeNodeHeaderRow(
                            row = row,
                            navController = navController,
                            viewModel = viewModel,
                            selection = selection,
                            isHighlighted = highlightedDeckId == nodeId,
                            isKeyboardFocused = visibleFocusTarget == TreeFocusTarget.Node(nodeId),
                            overflowExpanded = openOverflowDeckId == nodeId,
                            onOverflowExpandedChange = { open ->
                                openOverflowDeckId = if (open) nodeId else if (openOverflowDeckId == nodeId) null else openOverflowDeckId
                            },
                            onNumberShortcut = { handleRootNumberShortcut(row.shortcutIndex) },
                            onEditSet = { setToEdit = row.deckWithCards },
                            outlineColor = outlineColor,
                            reducedMotion = reducedMotion,
                            coachTipController = if (row.isFirstRoot) coachTipController else null,
                            onCreateSetRequest = { deckForCreateSetOptions = row.deckWithCards },
                            onDeleteRequest = { deckToDelete = row.deckWithCards },
                            modifier = itemModifier
                        )
                    }
                    is VerticalTreeRow.Actions -> {
                        VerticalTreeActionsRow(
                            row = row,
                            navController = navController,
                            viewModel = viewModel,
                            outlineColor = outlineColor,
                            isParentKeyboardFocused = visibleFocusTarget == TreeFocusTarget.Node(row.deckWithCards.deck.id),
                            onEditSet = { setToEdit = row.deckWithCards },
                            onResumeSession = { session ->
                                pendingResume = session
                                viewModel.resumeStudySession(session)
                            },
                            onRestartSessionRequest = { session -> sessionToRestart = session },
                            onNewSessionRequest = {
                                viewModel.requestCreateSession(row.deckWithCards, viewModel.lastStudyCategory.value)
                            },
                            modifier = itemModifier
                        )
                    }
                    is VerticalTreeRow.Sessions -> {
                        val deckId = row.deckWithCards.deck.id
                        val focusedSessionId = (visibleFocusTarget as? TreeFocusTarget.Session)
                            ?.takeIf { it.deckId == deckId }?.sessionId
                        VerticalTreeSessionsRow(
                            row = row,
                            viewModel = viewModel,
                            selection = selection,
                            outlineColor = outlineColor,
                            focusedSessionId = focusedSessionId,
                            sessionRowStates = sessionRowStates,
                            openSessionMenuId = openSessionMenuId,
                            onSessionMenuExpandedChange = { sessionId, open ->
                                openSessionMenuId = if (open) sessionId else null
                            },
                            onResumeSession = { session ->
                                pendingResume = session
                                viewModel.resumeStudySession(session)
                            },
                            onShowDetails = { session -> sessionForDetails = session },
                            onRestartRequest = { session -> sessionToRestart = session },
                            onDeleteRequest = { session -> sessionToDelete = session },
                            onRenameRequest = { session -> sessionToRename = session },
                            onPinRequest = { session -> triggerPinSession(session, row.deckWithCards.deck.name) },
                            sessionCoachTipController = sessionCoachTipController,
                            anchorSessionId = anchorSessionId,
                            modifier = itemModifier
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VerticalTreeNodeHeaderRow(
    row: VerticalTreeRow.NodeHeader,
    navController: NavController,
    viewModel: FlashcardViewModel,
    selection: SelectionController,
    isHighlighted: Boolean,
    isKeyboardFocused: Boolean,
    overflowExpanded: Boolean,
    onOverflowExpandedChange: (Boolean) -> Unit,
    onNumberShortcut: () -> Unit,
    onEditSet: () -> Unit,
    outlineColor: Color,
    reducedMotion: Boolean,
    coachTipController: CoachTipController?,
    onCreateSetRequest: () -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val deckWithCards = row.deckWithCards
    val depth = row.depth
    val expanded = row.isExpanded
    val isDeck = deckWithCards.deck.parentDeckId == null
    val dimensions = LocalStudiareDimensions.current
    val cardShape = RoundedCornerShape(dimensions.cornerRadiusMedium)
    val isSelected = selection.isSelected(deckWithCards.deck.id)
    val pinTint by animateColorAsState(
        targetValue = if (deckWithCards.deck.isPinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "verticalPinTint"
    )

    fun setExpanded(value: Boolean) {
        if (value) viewModel.expandTreeNode(deckWithCards.deck.id)
        else viewModel.collapseTreeNode(deckWithCards.deck.id)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val showFocusRing = isKeyboardFocused || isFocused
    val borderColor = if (showFocusRing) MaterialTheme.colorScheme.primary else Color.Transparent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawVerticalTreeConnectors(
                depth = depth,
                ancestorHasMore = row.ancestorHasMore,
                isLastInParent = row.isLastInParent,
                hasExpandedChildren = expanded,
                outlineColor = outlineColor
            )
            .padding(
                start = (16 + depth * 24).dp,
                end = 16.dp,
                top = 4.dp,
                bottom = 4.dp
            )
    ) {
        CoachTooltipAnchor(
            stepId = "home_first_deck_multiselect",
            controller = coachTipController,
            positioning = TooltipAnchorPosition.Below,
            highlightShape = cardShape
        ) {
            SelectableTileOverlay(
                selected = isSelected,
                shape = cardShape,
                showBadge = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .highlightFlash(isHighlighted, dimensions.cornerRadiusMedium)
            ) {
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSquish(interactionSource, pressedScale = 0.98f)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
                                when (event.key) {
                                    Key.DirectionRight -> {
                                        if (!expanded) {
                                            setExpanded(true)
                                            return@onPreviewKeyEvent true
                                        }
                                    }
                                    Key.DirectionLeft -> {
                                        if (expanded) {
                                            setExpanded(false)
                                            return@onPreviewKeyEvent true
                                        }
                                    }
                                }
                            }
                            false
                        }
                        .let {
                            val keyMap = listOf(
                                Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
                                Key.Six, Key.Seven, Key.Eight, Key.Nine
                            )
                            if (row.shortcutIndex in 0..8) {
                                it.withShortcut(keyMap[row.shortcutIndex], "${row.shortcutIndex + 1}") { onNumberShortcut() }
                            } else it
                        }
                        .let { m ->
                            if (isKeyboardFocused) {
                                // When expanded, Edit (E), Study (↵), and New Session (C) render
                                // their own badges directly on those action buttons below. Menu-only
                                // shortcuts (P, D, S) stay active on Alt+<key> without stacking
                                // overlapping pills onto the card.
                                m.withShortcut(Key.Enter, "↵", showBadge = !expanded && deckWithCards.cards.isNotEmpty()) {
                                    if (deckWithCards.cards.isNotEmpty()) {
                                        viewModel.pushPaneAfter("deckList", PaneDestination.StudyModeSelection(deckWithCards.deck.id, null))
                                    } else {
                                        setExpanded(!expanded)
                                    }
                                }
                                    .withShortcut(Key.E, "E", showBadge = false) {
                                        if (isDeck) navController.navigate(viewModel.deckEditRoute(deckWithCards.deck.id))
                                        else onEditSet()
                                    }
                                    .withShortcut(Key.P, "P", showBadge = false) { viewModel.toggleDeckPinned(deckWithCards.deck) }
                                    .withShortcut(Key.D, "D", showBadge = false) { onDeleteRequest() }
                                    .withShortcut(Key.S, "S", showBadge = false) { onCreateSetRequest() }
                                    .withShortcut(Key.C, "C", showBadge = false) {
                                        if (deckWithCards.cards.isNotEmpty()) {
                                            viewModel.requestCreateSession(deckWithCards, viewModel.lastStudyCategory.value)
                                        }
                                    }
                            } else m
                        }
                        .border(if (isKeyboardFocused) 3.dp else if (isFocused) 6.dp else 0.dp, borderColor, cardShape)
                        .clip(cardShape)
                        .onRightClick { onOverflowExpandedChange(true) }
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            onLongClick = { selection.enterWith(deckWithCards.deck.id) }
                        ) {
                            if (selection.inSelectionMode) selection.toggle(deckWithCards.deck.id)
                            else setExpanded(!expanded)
                        },
                    shape = cardShape,
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedVisibility(
                            visible = isSelected,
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
                                style = if (depth == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                                fontWeight = if (depth == 0) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 2
                            )
                            TreeNodeMetaSubtitle(
                                cardCount = deckWithCards.cards.size,
                                setCount = row.childSetCount,
                                isPinned = deckWithCards.deck.isPinned
                            )
                        }

                        // Overflow menu: create set, pin/unpin, delete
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
                                        .let { m -> if (isKeyboardFocused) m.withShortcut(Key.M, "M") { onOverflowExpandedChange(true) } else m }
                                ) {
                                    Icon(Icons.Default.MoreVert, contentDescription = getText(R.string.options_more))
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
                                onDelete = { onOverflowExpandedChange(false); onDeleteRequest() }
                            )
                        }

                        // Right: Expand Chevron
                        val targetRotation = if (expanded) 180f else 0f
                        val animatedRotation by animateFloatAsState(
                            targetValue = targetRotation,
                            label = "expandRot"
                        )
                        val rotation = if (reducedMotion) targetRotation else animatedRotation
                        val expandLabel = getText(if (expanded) R.string.collapse else R.string.expand)
                        TooltipIconButton(
                            description = expandLabel,
                            onClick = { setExpanded(!expanded) },
                            modifier = Modifier
                                .width(64.dp)
                                .height(48.dp)
                                .let { m -> if (isKeyboardFocused) m.withShortcut(Key.Spacebar, "Space") { setExpanded(!expanded) } else m }
                        ) {
                            Icon(
                                Icons.Default.ExpandMore,
                                contentDescription = expandLabel,
                                modifier = Modifier.graphicsLayer { rotationZ = rotation }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VerticalTreeActionsRow(
    row: VerticalTreeRow.Actions,
    navController: NavController,
    viewModel: FlashcardViewModel,
    outlineColor: Color,
    isParentKeyboardFocused: Boolean = false,
    onEditSet: () -> Unit,
    onResumeSession: (ActiveSession) -> Unit,
    onRestartSessionRequest: (ActiveSession) -> Unit,
    onNewSessionRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val deckWithCards = row.deckWithCards
    val isDeck = deckWithCards.deck.parentDeckId == null
    val latestSession = remember(row.sessions) { row.sessions.maxByOrNull { it.lastAccessed } }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawVerticalTreeConnectors(
                depth = row.depth,
                ancestorHasMore = row.ancestorHasMore,
                isLastInParent = row.isLastInParent,
                hasExpandedChildren = false,
                outlineColor = outlineColor
            )
            .padding(
                start = (16 + row.depth * 24).dp,
                end = 16.dp,
                top = 4.dp,
                bottom = 4.dp
            )
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            val editAction = {
                if (isDeck) navController.navigate(viewModel.deckEditRoute(deckWithCards.deck.id))
                else onEditSet()
            }
            ReversedActionButton(
                icon = Icons.Default.Edit,
                text = getText(R.string.edit),
                modifier = Modifier.let { m ->
                    if (isParentKeyboardFocused) m.withShortcut(Key.E, "E") { editAction() } else m
                },
                onClick = editAction
            )
            val studyAction = {
                viewModel.pushPaneAfter(
                    "deckList",
                    PaneDestination.StudyModeSelection(deckWithCards.deck.id, null)
                )
            }
            StudySplitButton(
                onStudyMain = studyAction,
                onResumeSession = latestSession?.let { session ->
                    { onResumeSession(session) }
                },
                onRestartSession = latestSession?.let { session ->
                    { onRestartSessionRequest(session) }
                },
                onCreateSession = null,
                enabled = deckWithCards.cards.isNotEmpty(),
                modifier = Modifier.let { m ->
                    if (isParentKeyboardFocused && deckWithCards.cards.isNotEmpty()) {
                        m.withShortcut(Key.Enter, "↵") { studyAction() }
                    } else m
                }
            )
            ReversedActionButton(
                icon = Icons.Default.Add,
                text = getText(R.string.new_study_session),
                enabled = deckWithCards.cards.isNotEmpty(),
                modifier = Modifier.let { m ->
                    if (isParentKeyboardFocused && deckWithCards.cards.isNotEmpty()) {
                        m.withShortcut(Key.C, "C") { onNewSessionRequest() }
                    } else m
                },
                onClick = onNewSessionRequest
            )
        }
    }
}

@Composable
private fun VerticalTreeSessionsRow(
    row: VerticalTreeRow.Sessions,
    viewModel: FlashcardViewModel,
    selection: SelectionController,
    outlineColor: Color,
    focusedSessionId: String?,
    sessionRowStates: MutableMap<String, LazyListState>,
    openSessionMenuId: String?,
    onSessionMenuExpandedChange: (String, Boolean) -> Unit,
    onResumeSession: (ActiveSession) -> Unit,
    onShowDetails: (ActiveSession) -> Unit,
    onRestartRequest: (ActiveSession) -> Unit,
    onDeleteRequest: (ActiveSession) -> Unit,
    onRenameRequest: (ActiveSession) -> Unit,
    onPinRequest: (ActiveSession) -> Unit,
    sessionCoachTipController: CoachTipController?,
    anchorSessionId: String?,
    modifier: Modifier = Modifier
) {
    val deckSessions = rememberSortedTreeSessions(
        sessions = row.sessions,
        viewModel = viewModel
    )
    val rowListState = rememberLazyListState()
    DisposableEffect(row.deckWithCards.deck.id, rowListState) {
        sessionRowStates[row.deckWithCards.deck.id] = rowListState
        onDispose {
            if (sessionRowStates[row.deckWithCards.deck.id] === rowListState) {
                sessionRowStates.remove(row.deckWithCards.deck.id)
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawVerticalTreeConnectors(
                depth = row.depth,
                ancestorHasMore = row.ancestorHasMore,
                isLastInParent = row.isLastInParent,
                hasExpandedChildren = false,
                outlineColor = outlineColor
            )
            .padding(
                start = (16 + row.depth * 24).dp,
                top = 4.dp,
                bottom = 4.dp
            )
    ) {
        LazyRow(
            state = rowListState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(deckSessions, key = { it.id }) { session ->
                TreeSessionTile(
                    session = session,
                    deckName = row.deckWithCards.deck.name,
                    viewModel = viewModel,
                    selection = selection,
                    menuExpanded = openSessionMenuId == session.id,
                    onMenuExpandedChange = { open -> onSessionMenuExpandedChange(session.id, open) },
                    onResume = { onResumeSession(session) },
                    onShowDetails = { onShowDetails(session) },
                    onRestartRequest = { onRestartRequest(session) },
                    onDeleteRequest = { onDeleteRequest(session) },
                    onRenameRequest = { onRenameRequest(session) },
                    onPinRequest = { onPinRequest(session) },
                    isKeyboardFocused = focusedSessionId == session.id,
                    coachTipController = if (anchorSessionId != null && session.id == anchorSessionId) sessionCoachTipController else null
                )
            }
        }
    }
}
