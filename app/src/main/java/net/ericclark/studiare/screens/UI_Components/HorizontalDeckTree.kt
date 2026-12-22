package net.ericclark.studiare.screens.UI_Components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.LocalIndication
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import kotlinx.coroutines.launch
import net.ericclark.studiare.ConfirmationDialog
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.R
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
    onBackupData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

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
                    snackbarHostState = snackbarHostState,
                    onBackupData = onBackupData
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
    snackbarHostState: SnackbarHostState,
    onBackupData: () -> Unit
) {
    val motionScheme = MaterialTheme.motionScheme
    val reducedMotion = LocalReducedMotion.current
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    // Shared with DrawerDeckHierarchyNode so switching between Vertical and Horizontal preserves
    // which branches the user had open.
    val expanded = viewModel.treeExpandedNodeIds.contains(deckWithCards.deck.id)
    fun setExpanded(value: Boolean) {
        if (value) viewModel.treeExpandedNodeIds.add(deckWithCards.deck.id)
        else viewModel.treeExpandedNodeIds.remove(deckWithCards.deck.id)
    }

    var showNewSessionDialog by remember { mutableStateOf(false) }
    var showSetEditor by remember { mutableStateOf(false) }
    var pendingResume by remember { mutableStateOf<ActiveSession?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCreateSetOptions by remember { mutableStateOf(false) }
    var setCreationAction by remember { mutableStateOf<SetCreationAction?>(null) }
    var showOverflow by remember { mutableStateOf(false) }
    var sessionMenuId by remember { mutableStateOf<String?>(null) }
    var sessionToRestart by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionForDetails by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToDelete by remember { mutableStateOf<ActiveSession?>(null) }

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

    val activeStudyState = viewModel.studyState
    LaunchedEffect(activeStudyState?.sessionId, pendingResume) {
        val pending = pendingResume
        if (pending != null && activeStudyState?.sessionId == pending.id) {
            navController.navigate(studyRouteFor(pending.mode))
            pendingResume = null
        }
    }

    LaunchedEffect(showNewSessionDialog) {
        if (!showNewSessionDialog) return@LaunchedEffect
        viewModel.requestCreateSession(deckWithCards, viewModel.lastStudyCategory.value)
        showNewSessionDialog = false
    }

    val childSets = allDecks.filter { it.deck.parentDeckId == deckWithCards.deck.id }.let { children ->
        val order = orderedSetIds[deckWithCards.deck.id]
        if (order == null) children else {
            val rank = order.withIndex().associate { it.value to it.index }
            children.sortedBy { rank[it.deck.id] ?: Int.MAX_VALUE }
        }
    }
    val deckSessions = allSessions
        .filter { it.deckId == deckWithCards.deck.id }
        .sortedByDescending { it.lastAccessed }

    val isDeck = deckWithCards.deck.parentDeckId == null
    val hasActions = deckWithCards.cards.isNotEmpty() || isDeck
    val canExpand = childSets.isNotEmpty() || deckSessions.isNotEmpty() || hasActions

    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val isHighlighted = highlightedDeckId == deckWithCards.deck.id
    LaunchedEffect(isHighlighted) {
        if (isHighlighted) {
            bringIntoViewRequester.bringIntoView()
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent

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

    if (showSetEditor) {
        val parentDeck = allDecks.find { it.deck.id == deckWithCards.deck.parentDeckId }
        if (parentDeck != null) {
            ManualSetEditorDialog(
                navController = navController,
                parentDeck = parentDeck,
                setForEditing = deckWithCards,
                viewModel = viewModel,
                onDismiss = { showSetEditor = false }
            )
        }
    }

    val parentAnchorHolder = remember { HorizontalAnchorYHolder() }
    var measuredCardHeightPx by remember { mutableIntStateOf(0) }

    HorizontalTreeNodeRow(
        parentAnchorHolder = parentAnchorHolder,
        card = {
            SelectableTileOverlay(
                selected = selection.isSelected(deckWithCards.deck.id),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .bringIntoViewRequester(bringIntoViewRequester)
                    .highlightFlash(isHighlighted, 12.dp)
                    .onSizeChanged { measuredCardHeightPx = it.height }
            ) {
                ElevatedCard(
                    modifier = Modifier
                        .width(260.dp)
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
                                    setExpanded(true)
                                }
                            } else it
                        }
                        .border(if (isFocused) 6.dp else 0.dp, borderColor, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .onRightClick { showOverflow = true }
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            onLongClick = { selection.enterWith(deckWithCards.deck.id) }
                        ) {
                            if (selection.inSelectionMode) selection.toggle(deckWithCards.deck.id)
                            else if (canExpand) setExpanded(!expanded)
                        },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = deckWithCards.deck.name,
                                style = if (depth == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                                fontWeight = if (depth == 0) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.cards_count,
                                        deckWithCards.cards.size,
                                        deckWithCards.cards.size
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                if (deckWithCards.deck.isPinned) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        // Overflow menu (same two-surface structure as DrawerDeckHierarchyNode)
                        Box {
                            TooltipIconButton(
                                description = getText(R.string.options_more),
                                onClick = { showOverflow = true },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = getText(R.string.options_more),
                                    modifier = Modifier.size(20.dp)
                                )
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
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = { showOverflow = false; showDeleteConfirm = true }
                                        )
                                        if (childSets.isNotEmpty()) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        getText(R.string.delete_all_sets),
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                onClick = { showOverflow = false; setCreationAction = SetCreationAction.DELETE_ALL }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (canExpand) {
                            val rotation by animateFloatAsState(
                                targetValue = if (expanded) 180f else 0f,
                                label = "horizontalTreeChevron"
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { setExpanded(!expanded) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = getText(if (expanded) R.string.collapse else R.string.expand),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.graphicsLayer { rotationZ = rotation }
                                )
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
                    // 1. Interactive Actions row
                    if (hasActions) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ReversedActionButton(Icons.Default.Edit, getText(R.string.edit)) {
                                if (isDeck) navController.navigate(viewModel.deckEditRoute(deckWithCards.deck.id))
                                else showSetEditor = true
                            }
                            val latestSession = deckSessions.firstOrNull()
                            ReversedActionButton(
                                Icons.Default.PlayArrow,
                                getText(R.string.resume_last_session),
                                enabled = latestSession != null
                            ) {
                                latestSession?.let { session ->
                                    pendingResume = session
                                    viewModel.resumeStudySession(session)
                                }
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
                    }

                    // 2. Saved Sessions row (bounded width so many sessions scroll inside the row
                    //    instead of stretching the outer horizontal canvas indefinitely)
                    if (deckSessions.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier.widthIn(max = 520.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(deckSessions, key = { it.id }) { session ->
                                val sessionInteractionSource = remember { MutableInteractionSource() }
                                val isSessionFocused by sessionInteractionSource.collectIsFocusedAsState()
                                val sessionBorderColor = if (isSessionFocused) MaterialTheme.colorScheme.primary else Color.Transparent
                                val sessionKey = "session-${session.id}"
                                var showSessionRenameDialog by remember { mutableStateOf(false) }
                                var showSessionPinDialog by remember { mutableStateOf(false) }

                                if (showSessionRenameDialog) {
                                    RenameDialog(
                                        title = getText(R.string.rename_session_title),
                                        currentName = session.name,
                                        onDismiss = { showSessionRenameDialog = false },
                                        onConfirm = { newName ->
                                            showSessionRenameDialog = false
                                            viewModel.renameSession(session, newName)
                                        }
                                    )
                                }
                                if (showSessionPinDialog) {
                                    PinNamingDialog(
                                        defaultName = defaultSessionPinName(context, session.mode, deckWithCards.deck.name),
                                        onDismiss = { showSessionPinDialog = false },
                                        onConfirm = { name ->
                                            showSessionPinDialog = false
                                            viewModel.pinSession(session, name)
                                        }
                                    )
                                }

                                Box {
                                    SelectableTileOverlay(
                                        selected = selection.isSelected(sessionKey),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        ElevatedCard(
                                            modifier = Modifier
                                                .border(
                                                    if (isSessionFocused) 2.dp else 0.dp,
                                                    sessionBorderColor,
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .clip(RoundedCornerShape(12.dp))
                                                .onRightClick { sessionMenuId = session.id }
                                                .combinedClickable(
                                                    interactionSource = sessionInteractionSource,
                                                    indication = LocalIndication.current,
                                                    onClick = {
                                                        if (selection.inSelectionMode) selection.toggle(sessionKey)
                                                        else {
                                                            pendingResume = session
                                                            viewModel.resumeStudySession(session)
                                                        }
                                                    },
                                                    onLongClick = { selection.enterWith(sessionKey) }
                                                ),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.elevatedCardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                            )
                                        ) {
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
                                                    Text(
                                                        session.mode.asString(),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        formatTimeAgo(session.lastAccessed),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                                val sessionProgress = if (session.totalCards > 0) {
                                                    session.currentCardIndex.toFloat() / session.totalCards
                                                } else 0f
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
                                    DropdownMenu(
                                        expanded = sessionMenuId == session.id,
                                        onDismissRequest = { sessionMenuId = null }
                                    ) {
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
                                            onClick = { sessionMenuId = null; showSessionRenameDialog = true }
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
                                                if (session.isPinned) viewModel.unpinSession(session) else showSessionPinDialog = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(getText(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = { sessionMenuId = null; sessionToDelete = session }
                                        )
                                    }
                                }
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
                            snackbarHostState = snackbarHostState,
                            onBackupData = onBackupData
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
