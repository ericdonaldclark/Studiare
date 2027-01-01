package net.ericclark.studiare.screens.UI_Components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import net.ericclark.studiare.components.formatTimeAgo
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
import kotlin.math.roundToInt

/**
 * Alignment line exported by each [HorizontalDeckTreeNode] at the vertical midpoint of its own
 * header card so parent connectors remain centered on the child's card even when that child is
 * expanded into a tall subtree.
 */
private val TreeBranchAnchorLine = HorizontalAlignmentLine(merger = { old, _ -> old })

private class HorizontalAnchorYHolder {
    var parentAnchorYPx: Float = 0f
}

private class HorizontalBranchAnchorsHolder {
    var anchorYs: List<Float> = emptyList()
}

/**
 * Left-to-right branching tree canvas (shown on `WindowWidthSizeClass.Expanded`), built out from
 * the Horizontal Tree UI experiment. Shares expansion state ([FlashcardViewModel.treeExpandedNodeIds])
 * and full deck/set/session action parity with [DrawerDeckHierarchyNode].
 */
@Composable
internal fun HorizontalDeckTree(
    rootDecks: List<DeckWithCards>,
    allDecks: List<DeckWithCards>,
    allSessions: List<ActiveSession>,
    navController: NavController,
    viewModel: FlashcardViewModel,
    orderedSetIds: Map<String, List<String>>,
    selection: SelectionController,
    highlightedDeckId: String?,
    snackbarHostState: SnackbarHostState,
    snackbarScope: CoroutineScope = rememberCoroutineScope(),
    horizontalScrollState: ScrollState = rememberScrollState(),
    verticalScrollState: ScrollState = rememberScrollState(),
    keyDispatcher: TileGridKeyDispatcher? = null,
    onBackupData: () -> Unit,
    coachTipController: CoachTipController? = null,
    sessionCoachTipController: CoachTipController? = null,
    anchorSessionId: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dimensions = LocalStudiareDimensions.current
    val treeSessionSortMode by viewModel.treeSessionSortMode.collectAsState()
    val treeSessionSortDirection by viewModel.treeSessionSortDirection.collectAsState()
    val treeShowPinnedSessionsFirst by viewModel.treeShowPinnedSessionsFirst.collectAsState()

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

    val deckById = remember(allDecks) { allDecks.associateBy { it.deck.id } }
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

    val latestRoots = rememberUpdatedState(rootDecks)
    val latestAllDecks = rememberUpdatedState(allDecks)
    val latestOrderedSets = rememberUpdatedState(orderedSetIds)
    val latestDeckById = rememberUpdatedState(deckById)
    val latestSortedSessions = rememberUpdatedState(sortedSessionsByDeck)

    DisposableEffect(keyDispatcher) {
        val owner = Any()
        if (keyDispatcher != null) {
            keyDispatcher.register(
                owner = owner,
                onActivateFocus = {
                    val first = latestRoots.value.firstOrNull()
                    if (first != null) focusTarget = TreeFocusTarget.Node(first.deck.id)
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

                val curRoots = latestRoots.value
                if (curRoots.isEmpty()) return@handler false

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
                    when (
                        val step = stepHorizontalTreeFocus(
                            current = focusTarget,
                            direction = navDir,
                            rootDecks = curRoots,
                            allDecks = latestAllDecks.value,
                            orderedSetIds = latestOrderedSets.value,
                            sortedSessionsByDeck = latestSortedSessions.value,
                            expandedIds = viewModel.treeExpandedNodeIds.toSet()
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .horizontalScroll(horizontalScrollState)
            .verticalScroll(verticalScrollState)
            .padding(
                start = dimensions.paddingLarge,
                end = dimensions.paddingLarge,
                top = dimensions.paddingLarge,
                bottom = fabBottomClearance(dimensions)
            )
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rootDecks.forEachIndexed { index, rootDeck ->
                HorizontalDeckTreeNode(
                    deckWithCards = rootDeck,
                    allDecks = allDecks,
                    allSessions = allSessions,
                    navController = navController,
                    viewModel = viewModel,
                    depth = 0,
                    orderedSetIds = orderedSetIds,
                    shortcutIndex = index,
                    selection = selection,
                    highlightedDeckId = highlightedDeckId,
                    focusTarget = if (net.ericclark.studiare.LocalDockedSheetHasFocus.current) null else focusTarget,
                    openOverflowDeckId = openOverflowDeckId,
                    onOverflowExpandedChange = { deckId, open ->
                        openOverflowDeckId = if (open) deckId else if (openOverflowDeckId == deckId) null else openOverflowDeckId
                    },
                    openSessionMenuId = openSessionMenuId,
                    onSessionMenuExpandedChange = { sId, open ->
                        openSessionMenuId = if (open) sId else null
                    },
                    onRootNumberShortcut = ::handleRootNumberShortcut,
                    onCreateSetRequest = { deckForCreateSetOptions = it },
                    onDeleteDeckRequest = { deckToDelete = it },
                    onEditSetRequest = { setToEdit = it },
                    onResumeSession = { session -> pendingResume = session; viewModel.resumeStudySession(session) },
                    onShowSessionDetails = { sessionForDetails = it },
                    onRestartSessionRequest = { sessionToRestart = it },
                    onDeleteSessionRequest = { sessionToDelete = it },
                    onRenameSessionRequest = { sessionToRename = it },
                    onPinSessionRequest = { session, name -> triggerPinSession(session, name) },
                    coachTipController = if (index == 0) coachTipController else null,
                    sessionCoachTipController = sessionCoachTipController,
                    anchorSessionId = anchorSessionId
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HorizontalDeckTreeNode(
    deckWithCards: DeckWithCards,
    allDecks: List<DeckWithCards>,
    allSessions: List<ActiveSession>,
    navController: NavController,
    viewModel: FlashcardViewModel,
    depth: Int,
    orderedSetIds: Map<String, List<String>>,
    shortcutIndex: Int = -1,
    selection: SelectionController,
    highlightedDeckId: String?,
    focusTarget: TreeFocusTarget?,
    openOverflowDeckId: String?,
    onOverflowExpandedChange: (String, Boolean) -> Unit,
    openSessionMenuId: String?,
    onSessionMenuExpandedChange: (String, Boolean) -> Unit,
    onRootNumberShortcut: (Int) -> Unit,
    onCreateSetRequest: (DeckWithCards) -> Unit,
    onDeleteDeckRequest: (DeckWithCards) -> Unit,
    onEditSetRequest: (DeckWithCards) -> Unit,
    onResumeSession: (ActiveSession) -> Unit,
    onShowSessionDetails: (ActiveSession) -> Unit,
    onRestartSessionRequest: (ActiveSession) -> Unit,
    onDeleteSessionRequest: (ActiveSession) -> Unit,
    onRenameSessionRequest: (ActiveSession) -> Unit,
    onPinSessionRequest: (ActiveSession, String) -> Unit,
    coachTipController: CoachTipController? = null,
    sessionCoachTipController: CoachTipController? = null,
    anchorSessionId: String? = null
) {
    val motionScheme = MaterialTheme.motionScheme
    val reducedMotion = LocalReducedMotion.current
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val isDeck = deckWithCards.deck.parentDeckId == null
    val nodeId = deckWithCards.deck.id
    val isKeyboardFocused = focusTarget == TreeFocusTarget.Node(nodeId)
    val showOverflow = openOverflowDeckId == nodeId

    // Shared with VerticalDeckTree so switching between Vertical and Horizontal preserves
    // which branches the user had open.
    val expanded = viewModel.treeExpandedNodeIds.contains(nodeId)
    fun setExpanded(value: Boolean) {
        if (value) viewModel.expandTreeNode(nodeId)
        else viewModel.collapseTreeNode(nodeId)
    }

    val childSets = allDecks.filter { it.deck.parentDeckId == nodeId }.let { children ->
        val order = orderedSetIds[nodeId]
        if (order == null) children else {
            val rank = order.withIndex().associate { it.value to it.index }
            children.sortedBy { rank[it.deck.id] ?: Int.MAX_VALUE }
        }
    }
    val deckSessions = rememberSortedTreeSessions(
        sessions = remember(allSessions, nodeId) { allSessions.filter { it.deckId == nodeId } },
        viewModel = viewModel
    )

    // Every deck and set always exposes its action row (Edit is available even when empty).
    val canExpand = true

    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val isHighlighted = highlightedDeckId == nodeId
    LaunchedEffect(isHighlighted, isKeyboardFocused) {
        if (isHighlighted) {
            kotlinx.coroutines.delay(150)
            bringIntoViewRequester.bringIntoView()
        } else if (isKeyboardFocused) {
            bringIntoViewRequester.bringIntoView()
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val showFocusRing = isKeyboardFocused || isFocused
    val borderColor = if (showFocusRing) MaterialTheme.colorScheme.primary else Color.Transparent

    val parentAnchorHolder = remember { HorizontalAnchorYHolder() }
    var measuredCardHeightPx by remember { mutableIntStateOf(0) }
    val dimensions = LocalStudiareDimensions.current
    val cardShape = RoundedCornerShape(dimensions.cornerRadiusMedium)
    val isSelected = selection.isSelected(deckWithCards.deck.id)
    val pinTint by animateColorAsState(
        targetValue = if (deckWithCards.deck.isPinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "horizontalPinTint"
    )

    HorizontalTreeNodeRow(
        parentAnchorHolder = parentAnchorHolder,
        card = {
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
                    .bringIntoViewRequester(bringIntoViewRequester)
                    .highlightFlash(isHighlighted, dimensions.cornerRadiusMedium)
                    .onSizeChanged { measuredCardHeightPx = it.height }
            ) {
                ElevatedCard(
                    modifier = Modifier
                        .width(390.dp)
                        .pressSquish(interactionSource, pressedScale = 0.98f)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
                                when (event.key) {
                                    Key.DirectionRight -> {
                                        if (canExpand && !expanded) {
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
                            if (shortcutIndex in 0..8 && canExpand) {
                                it.withShortcut(keyMap[shortcutIndex], "${shortcutIndex + 1}") {
                                    onRootNumberShortcut(shortcutIndex)
                                }
                            } else it
                        }
                        .let { m ->
                            if (isKeyboardFocused) {
                                // When expanded, Edit (E), Study (↵), and New Session (C) render
                                // their own badges directly on the branch action buttons.
                                m.withShortcut(Key.Enter, "↵", showBadge = !expanded && deckWithCards.cards.isNotEmpty()) {
                                    if (deckWithCards.cards.isNotEmpty()) {
                                        viewModel.pushPaneAfter("deckList", PaneDestination.StudyModeSelection(nodeId, null))
                                    } else {
                                        setExpanded(!expanded)
                                    }
                                }
                                    .withShortcut(Key.E, "E", showBadge = false) {
                                        if (isDeck) navController.navigate(viewModel.deckEditRoute(nodeId))
                                        else onEditSetRequest(deckWithCards)
                                    }
                                    .withShortcut(Key.P, "P", showBadge = false) { viewModel.toggleDeckPinned(deckWithCards.deck) }
                                    .withShortcut(Key.D, "D", showBadge = false) { onDeleteDeckRequest(deckWithCards) }
                                    .withShortcut(Key.S, "S", showBadge = false) { onCreateSetRequest(deckWithCards) }
                                    .withShortcut(Key.C, "C", showBadge = false) {
                                        if (deckWithCards.cards.isNotEmpty()) {
                                            viewModel.requestCreateSession(deckWithCards, viewModel.lastStudyCategory.value)
                                        }
                                    }
                            } else m
                        }
                        .border(if (isKeyboardFocused) 3.dp else if (isFocused) 6.dp else 0.dp, borderColor, cardShape)
                        .clip(cardShape)
                        .onRightClick { onOverflowExpandedChange(nodeId, true) }
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            onLongClick = { selection.enterWith(deckWithCards.deck.id) }
                        ) {
                            if (selection.inSelectionMode) selection.toggle(deckWithCards.deck.id)
                            else if (canExpand) setExpanded(!expanded)
                        },
                    shape = cardShape,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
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
                                setCount = childSets.size,
                                isPinned = deckWithCards.deck.isPinned
                            )
                        }

                        // Overflow menu (same two-surface structure as VerticalDeckTree)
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
                                    onClick = { onOverflowExpandedChange(nodeId, true) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .let { m -> if (isKeyboardFocused) m.withShortcut(Key.M, "M") { onOverflowExpandedChange(nodeId, true) } else m }
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = getText(R.string.options_more)
                                    )
                                }
                            }
                            TreeDeckOverflowDropdown(
                                deckWithCards = deckWithCards,
                                navController = navController,
                                viewModel = viewModel,
                                expanded = showOverflow,
                                onDismissRequest = { onOverflowExpandedChange(nodeId, false) },
                                onEditSet = { onEditSetRequest(deckWithCards) },
                                onCreateSet = { onOverflowExpandedChange(nodeId, false); onCreateSetRequest(deckWithCards) },
                                onDelete = { onOverflowExpandedChange(nodeId, false); onDeleteDeckRequest(deckWithCards) }
                            )
                        }

                        if (canExpand) {
                            val targetRotation = if (expanded) 180f else 0f
                            val animatedRotation by animateFloatAsState(
                                targetValue = targetRotation,
                                label = "horizontalTreeChevron"
                            )
                            val rotation = if (reducedMotion) targetRotation else animatedRotation
                            val expandLabel = getText(if (expanded) R.string.collapse else R.string.expand)
                            TooltipIconButton(
                                description = expandLabel,
                                onClick = { setExpanded(!expanded) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .let { m -> if (isKeyboardFocused) m.withShortcut(Key.Spacebar, "Space") { setExpanded(!expanded) } else m }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = expandLabel,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.graphicsLayer { rotationZ = rotation }
                                )
                            }
                        }
                    }
                }
            }
            }
        },
        branch = {
            AnimatedVisibility(
                visible = expanded && canExpand,
                enter = if (reducedMotion) {
                    EnterTransition.None
                } else {
                    expandHorizontally(
                        animationSpec = motionScheme.defaultSpatialSpec(),
                        expandFrom = Alignment.Start
                    ) + fadeIn(animationSpec = motionScheme.defaultEffectsSpec())
                },
                exit = if (reducedMotion) {
                    ExitTransition.None
                } else {
                    shrinkHorizontally(
                        animationSpec = motionScheme.defaultSpatialSpec(),
                        shrinkTowards = Alignment.Start
                    ) + fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                }
            ) {
                HorizontalTreeBranchLayout(
                    parentAnchorHolder = parentAnchorHolder,
                    measuredCardHeightPx = measuredCardHeightPx,
                    stemWidth = 18.dp,
                    branchWidth = 18.dp,
                    verticalSpacing = 8.dp,
                    lineColor = outlineColor
                ) {
                    // 1. Interactive Actions row (always shown so empty sets can still be edited)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.widthIn(max = 520.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        val editAction = {
                            if (isDeck) navController.navigate(viewModel.deckEditRoute(nodeId))
                            else onEditSetRequest(deckWithCards)
                        }
                        ReversedActionButton(
                            icon = Icons.Default.Edit,
                            text = getText(R.string.edit),
                            modifier = Modifier.let { m ->
                                if (isKeyboardFocused) m.withShortcut(Key.E, "E") { editAction() } else m
                            },
                            onClick = editAction
                        )
                        val latestSession = deckSessions.maxByOrNull { it.lastAccessed }
                        val studyAction = {
                            viewModel.pushPaneAfter(
                                "deckList",
                                PaneDestination.StudyModeSelection(nodeId, null)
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
                                if (isKeyboardFocused && deckWithCards.cards.isNotEmpty()) {
                                    m.withShortcut(Key.Enter, "↵") { studyAction() }
                                } else m
                            }
                        )
                        val newSessionAction = {
                            viewModel.requestCreateSession(deckWithCards, viewModel.lastStudyCategory.value)
                        }
                        ReversedActionButton(
                            icon = Icons.Default.Add,
                            text = getText(R.string.new_study_session),
                            enabled = deckWithCards.cards.isNotEmpty(),
                            modifier = Modifier.let { m ->
                                if (isKeyboardFocused && deckWithCards.cards.isNotEmpty()) {
                                    m.withShortcut(Key.C, "C") { newSessionAction() }
                                } else m
                            },
                            onClick = newSessionAction
                        )
                    }

                    // 2. Saved Sessions row — wrapped via FlowRow instead of a nested LazyRow so
                    //    dragging horizontally over a session tile never fights the outer tree
                    //    canvas's horizontalScroll or clips tiles mid-card.
                    if (deckSessions.isNotEmpty()) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.widthIn(max = 580.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            deckSessions.forEach { session ->
                                val isSessionFocused = focusTarget == TreeFocusTarget.Session(nodeId, session.id)
                                val sessionBringIntoView = remember(session.id) { BringIntoViewRequester() }
                                LaunchedEffect(isSessionFocused) {
                                    if (isSessionFocused) sessionBringIntoView.bringIntoView()
                                }
                                TreeSessionTile(
                                    session = session,
                                    deckName = deckWithCards.deck.name,
                                    viewModel = viewModel,
                                    selection = selection,
                                    menuExpanded = openSessionMenuId == session.id,
                                    onMenuExpandedChange = { open -> onSessionMenuExpandedChange(session.id, open) },
                                    onResume = { onResumeSession(session) },
                                    onShowDetails = { onShowSessionDetails(session) },
                                    onRestartRequest = { onRestartSessionRequest(session) },
                                    onDeleteRequest = { onDeleteSessionRequest(session) },
                                    onRenameRequest = { onRenameSessionRequest(session) },
                                    onPinRequest = { onPinSessionRequest(session, deckWithCards.deck.name) },
                                    isKeyboardFocused = isSessionFocused,
                                    coachTipController = if (anchorSessionId != null && session.id == anchorSessionId) sessionCoachTipController else null,
                                    modifier = Modifier.bringIntoViewRequester(sessionBringIntoView)
                                )
                            }
                        }
                    }

                    // 3. Recursive Child Sets
                    childSets.forEach { childSet ->
                        HorizontalDeckTreeNode(
                            deckWithCards = childSet,
                            allDecks = allDecks,
                            allSessions = allSessions,
                            navController = navController,
                            viewModel = viewModel,
                            depth = depth + 1,
                            orderedSetIds = orderedSetIds,
                            selection = selection,
                            highlightedDeckId = highlightedDeckId,
                            focusTarget = focusTarget,
                            openOverflowDeckId = openOverflowDeckId,
                            onOverflowExpandedChange = onOverflowExpandedChange,
                            openSessionMenuId = openSessionMenuId,
                            onSessionMenuExpandedChange = onSessionMenuExpandedChange,
                            onRootNumberShortcut = onRootNumberShortcut,
                            onCreateSetRequest = onCreateSetRequest,
                            onDeleteDeckRequest = onDeleteDeckRequest,
                            onEditSetRequest = onEditSetRequest,
                            onResumeSession = onResumeSession,
                            onShowSessionDetails = onShowSessionDetails,
                            onRestartSessionRequest = onRestartSessionRequest,
                            onDeleteSessionRequest = onDeleteSessionRequest,
                            onRenameSessionRequest = onRenameSessionRequest,
                            onPinSessionRequest = onPinSessionRequest,
                            sessionCoachTipController = sessionCoachTipController,
                            anchorSessionId = anchorSessionId
                        )
                    }
                }
            }
        }
    )
}

/**
 * Arranges a tree node's [card] beside its expandable [branch] (top-aligned), records the card's
 * exact measured vertical midpoint in [parentAnchorHolder] before measuring [branch], and exports
 * [TreeBranchAnchorLine] at that midpoint so parent branch connectors stay centered on the card
 * regardless of card line count or expanded subtree height.
 */
@Composable
private fun HorizontalTreeNodeRow(
    parentAnchorHolder: HorizontalAnchorYHolder,
    card: @Composable () -> Unit,
    branch: @Composable () -> Unit
) {
    Layout(
        content = {
            card()
            branch()
        }
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val cardPlaceable = measurables[0].measure(loose)
        val cardMidY = cardPlaceable.height / 2
        parentAnchorHolder.parentAnchorYPx = cardPlaceable.height / 2f

        val branchPlaceable = measurables.getOrNull(1)?.measure(loose)
        val totalWidth = cardPlaceable.width + (branchPlaceable?.width ?: 0)
        val totalHeight = maxOf(cardPlaceable.height, branchPlaceable?.height ?: 0)

        layout(
            width = totalWidth,
            height = totalHeight,
            alignmentLines = mapOf(TreeBranchAnchorLine to cardMidY)
        ) {
            cardPlaceable.placeRelative(0, 0)
            branchPlaceable?.placeRelative(cardPlaceable.width, 0)
        }
    }
}

/**
 * Places child branches stacked vertically to the right of a parent node and draws a pixel-exact
 * horizontal stem, vertical spine, and horizontal branch ticks connecting the parent card's
 * measured center to each child's [TreeBranchAnchorLine] (or vertical midpoint when unspecified).
 */
@Composable
private fun HorizontalTreeBranchLayout(
    parentAnchorHolder: HorizontalAnchorYHolder,
    measuredCardHeightPx: Int,
    stemWidth: Dp,
    branchWidth: Dp,
    verticalSpacing: Dp,
    lineColor: Color,
    content: @Composable () -> Unit
) {
    val anchorHolder = remember { HorizontalBranchAnchorsHolder() }

    Layout(
        content = content,
        modifier = Modifier.drawBehind {
            val anchors = anchorHolder.anchorYs
            if (anchors.isEmpty()) return@drawBehind
            val strokePx = 2.dp.toPx()
            val stemX = stemWidth.toPx()
            val branchEndX = (stemWidth + branchWidth).toPx()
            val parentY = when {
                parentAnchorHolder.parentAnchorYPx > 0f -> parentAnchorHolder.parentAnchorYPx
                measuredCardHeightPx > 0 -> measuredCardHeightPx / 2f
                else -> anchors.first()
            }

            // Horizontal stem leaving parent card center
            drawLine(
                color = lineColor,
                start = Offset(0f, parentY),
                end = Offset(stemX, parentY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            // Vertical spine spanning from parent stem to all child anchors
            val spineTop = minOf(parentY, anchors.first())
            val spineBottom = maxOf(parentY, anchors.last())
            if (spineBottom > spineTop) {
                drawLine(
                    color = lineColor,
                    start = Offset(stemX, spineTop),
                    end = Offset(stemX, spineBottom),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
            // Horizontal branch ticks into each child's vertical anchor
            anchors.forEach { ay ->
                drawLine(
                    color = lineColor,
                    start = Offset(stemX, ay),
                    end = Offset(branchEndX, ay),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
        }
    ) { measurables, constraints ->
        val stemPx = stemWidth.roundToPx()
        val branchPx = branchWidth.roundToPx()
        val spacingPx = verticalSpacing.roundToPx()
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(childConstraints) }

        val childYs = IntArray(placeables.size)
        val anchors = ArrayList<Float>(placeables.size)
        var currentY = 0
        placeables.forEachIndexed { index, placeable ->
            childYs[index] = currentY
            val exportedLine = placeable[TreeBranchAnchorLine]
            val offsetPx = if (exportedLine != AlignmentLine.Unspecified) {
                exportedLine.toFloat()
            } else {
                placeable.height / 2f
            }
            anchors.add(currentY + offsetPx)
            currentY += placeable.height
            if (index < placeables.lastIndex) currentY += spacingPx
        }
        anchorHolder.anchorYs = anchors

        val parentHeightPx = when {
            parentAnchorHolder.parentAnchorYPx > 0f -> (parentAnchorHolder.parentAnchorYPx * 2f).roundToInt()
            measuredCardHeightPx > 0 -> measuredCardHeightPx
            else -> 0
        }
        val maxChildWidth = placeables.maxOfOrNull { it.width } ?: 0
        val totalWidth = stemPx + branchPx + maxChildWidth
        val totalHeight = maxOf(currentY, parentHeightPx)

        layout(totalWidth, totalHeight) {
            val childX = stemPx + branchPx
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(x = childX, y = childYs[index])
            }
        }
    }
}
