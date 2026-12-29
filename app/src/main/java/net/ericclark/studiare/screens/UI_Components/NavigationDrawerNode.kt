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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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

    // Hoisted dialog & resume state so dialogs stay alive even if their triggering row recycles.
    var pendingResume by remember { mutableStateOf<ActiveSession?>(null) }
    var deckToDelete by remember { mutableStateOf<DeckWithCards?>(null) }
    var deckForCreateSetOptions by remember { mutableStateOf<DeckWithCards?>(null) }
    var setCreationRequest by remember { mutableStateOf<Pair<DeckWithCards, SetCreationAction>?>(null) }
    var setToEdit by remember { mutableStateOf<DeckWithCards?>(null) }
    var openSessionMenuId by remember { mutableStateOf<String?>(null) }
    var sessionToRestart by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionForDetails by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToDelete by remember { mutableStateOf<ActiveSession?>(null) }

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

                when (row) {
                    is VerticalTreeRow.NodeHeader -> {
                        VerticalTreeNodeHeaderRow(
                            row = row,
                            viewModel = viewModel,
                            selection = selection,
                            isHighlighted = highlightedDeckId == row.deckWithCards.deck.id,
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
                        VerticalTreeSessionsRow(
                            row = row,
                            viewModel = viewModel,
                            selection = selection,
                            outlineColor = outlineColor,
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
    viewModel: FlashcardViewModel,
    selection: SelectionController,
    isHighlighted: Boolean,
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
    var showOverflow by remember(deckWithCards.deck.id) { mutableStateOf(false) }

    fun setExpanded(value: Boolean) {
        if (value) viewModel.expandTreeNode(deckWithCards.deck.id)
        else viewModel.collapseTreeNode(deckWithCards.deck.id)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent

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
                                it.withShortcut(keyMap[row.shortcutIndex], "${row.shortcutIndex + 1}") { setExpanded(true) }
                            } else it
                        }
                        .border(if (isFocused) 6.dp else 0.dp, borderColor, cardShape)
                        .clip(cardShape)
                        .onRightClick { showOverflow = true }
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
                                    onClick = { showOverflow = true },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.MoreVert, contentDescription = getText(R.string.options_more))
                                }
                            }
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
                                            leadingIcon = {
                                                MaterialSymbol(
                                                    codepoint = MaterialSymbols.NOTE_STACK_ADD,
                                                    contentDescription = null,
                                                    size = 24.dp
                                                )
                                            },
                                            onClick = { showOverflow = false; onCreateSetRequest() }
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
                                            onClick = { showOverflow = false; onDeleteRequest() }
                                        )
                                    }
                                }
                            }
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
                            modifier = Modifier.width(64.dp).height(48.dp)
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
            ReversedActionButton(Icons.Default.Edit, getText(R.string.edit)) {
                if (isDeck) navController.navigate(viewModel.deckEditRoute(deckWithCards.deck.id))
                else onEditSet()
            }
            StudySplitButton(
                onStudyMain = {
                    viewModel.pushPaneAfter(
                        "deckList",
                        PaneDestination.StudyModeSelection(deckWithCards.deck.id, null)
                    )
                },
                onResumeSession = latestSession?.let { session ->
                    { onResumeSession(session) }
                },
                onRestartSession = latestSession?.let { session ->
                    { onRestartSessionRequest(session) }
                },
                onCreateSession = null,
                enabled = deckWithCards.cards.isNotEmpty()
            )
            ReversedActionButton(
                icon = Icons.Default.Add,
                text = getText(R.string.new_study_session),
                enabled = deckWithCards.cards.isNotEmpty()
            ) {
                onNewSessionRequest()
            }
        }
    }
}

@Composable
private fun VerticalTreeSessionsRow(
    row: VerticalTreeRow.Sessions,
    viewModel: FlashcardViewModel,
    selection: SelectionController,
    outlineColor: Color,
    openSessionMenuId: String?,
    onSessionMenuExpandedChange: (String, Boolean) -> Unit,
    onResumeSession: (ActiveSession) -> Unit,
    onShowDetails: (ActiveSession) -> Unit,
    onRestartRequest: (ActiveSession) -> Unit,
    onDeleteRequest: (ActiveSession) -> Unit,
    sessionCoachTipController: CoachTipController?,
    anchorSessionId: String?,
    modifier: Modifier = Modifier
) {
    val deckSessions = rememberSortedTreeSessions(
        sessions = row.sessions,
        viewModel = viewModel
    )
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
                    coachTipController = if (anchorSessionId != null && session.id == anchorSessionId) sessionCoachTipController else null
                )
            }
        }
    }
}
