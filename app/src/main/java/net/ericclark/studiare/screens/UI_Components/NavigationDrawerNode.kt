package net.ericclark.studiare.screens.UI_Components

import androidx.compose.animation.core.animateFloat
import net.ericclark.studiare.screens.UI_Components.SessionInfoDialog
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.highlightFlash
import net.ericclark.studiare.onRightClick
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import net.ericclark.studiare.ConfirmationDialog
import net.ericclark.studiare.data.ActiveSession
import net.ericclark.studiare.data.DeckWithCards
import net.ericclark.studiare.data.asString
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import net.ericclark.studiare.screens.Dialogs.CreateSetOptionsDialog
import net.ericclark.studiare.screens.Dialogs.ManualSetEditorDialog
import net.ericclark.studiare.screens.Dialogs.SetCreationAction
import net.ericclark.studiare.screens.Dialogs.SetCreationDialogHost
import net.ericclark.studiare.screens.Dialogs.studyRouteFor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawerDeckHierarchyNode(
    deckWithCards: DeckWithCards,
    allDecks: List<DeckWithCards>,
    allSessions: List<ActiveSession>,
    navController: NavController,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    windowWidthSizeClass: WindowWidthSizeClass,
    onNavigateAction: () -> Unit,
    depth: Int,
    orderedSetIds: Map<String, List<String>> = emptyMap(),
    // 1-9 shortcut to open this node; only meaningful (and only ever passed) for root-level items.
    shortcutIndex: Int = -1,
    selection: SelectionController,
    // Universal search's "jump to deck" hand-off — see DeckHierarchyTree's consumer. Flashes
    // this exact row once it scrolls into view, regardless of depth.
    highlightedDeckId: String? = null,
    snackbarHostState: SnackbarHostState,
    onBackupData: () -> Unit,
    coachTipController: CoachTipController? = null,
    sessionCoachTipController: CoachTipController? = null,
    anchorSessionId: String? = null,
    modifier: Modifier = Modifier
) {
    // Backed by the ViewModel (not remember) so expand state survives navigating away and back.
    val expanded = viewModel.treeExpandedNodeIds.contains(deckWithCards.deck.id)
    fun setExpanded(value: Boolean) {
        if (value) viewModel.treeExpandedNodeIds.add(deckWithCards.deck.id)
        else viewModel.treeExpandedNodeIds.remove(deckWithCards.deck.id)
    }
    // Study dialogs open right here over the tree instead of navigating to another page.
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
    val activeStudyState = viewModel.studyState
    LaunchedEffect(activeStudyState?.sessionId, pendingResume) {
        val pending = pendingResume
        if (pending != null && activeStudyState?.sessionId == pending.id) {
            navController.navigate(studyRouteFor(pending.mode))
            pendingResume = null
        }
    }

    val childSets = allDecks.filter { it.deck.parentDeckId == deckWithCards.deck.id }.let { children ->
        val order = orderedSetIds[deckWithCards.deck.id]
        if (order == null) children else {
            val rank = order.withIndex().associate { it.value to it.index }
            children.sortedBy { rank[it.deck.id] ?: Int.MAX_VALUE }
        }
    }
    val deckSessions = rememberSortedTreeSessions(
        sessions = remember(allSessions, deckWithCards.deck.id) { allSessions.filter { it.deckId == deckWithCards.deck.id } },
        viewModel = viewModel
    )

    val isDeck = deckWithCards.deck.parentDeckId == null
    val canExpand = childSets.isNotEmpty() || deckSessions.isNotEmpty() || deckWithCards.cards.isNotEmpty() || isDeck

    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val isHighlighted = highlightedDeckId == deckWithCards.deck.id
    LaunchedEffect(isHighlighted) {
        if (isHighlighted) {
            kotlinx.coroutines.delay(150)
            bringIntoViewRequester.bringIntoView()
        }
    }

    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent

    if (showDeleteConfirm) {
        val isTopLevel = deckWithCards.deck.parentDeckId == null
        if (isTopLevel) {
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
        // Sets use the pick-cards editor, same as the grid view.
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

    LaunchedEffect(showNewSessionDialog) {
        if (!showNewSessionDialog) return@LaunchedEffect
        // Falls back to the same last-used category the Study Hub's own FAB defaults to.
        viewModel.requestCreateSession(deckWithCards, viewModel.lastStudyCategory.value)
        showNewSessionDialog = false
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = (16 + (depth * 24)).dp, // Indent inward based on depth
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 4.dp
                )
        ) {
        CoachTooltipAnchor(
            stepId = "home_first_deck_multiselect",
            controller = coachTipController,
            positioning = TooltipAnchorPosition.Below,
            highlightShape = RoundedCornerShape(12.dp)
        ) {
        SelectableTileOverlay(
            selected = selection.isSelected(deckWithCards.deck.id),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(bringIntoViewRequester)
                .highlightFlash(isHighlighted, 12.dp)
        ) {
        ElevatedCard(
            modifier = Modifier
                .fillMaxWidth()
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
                        it.withShortcut(keyMap[shortcutIndex], "${shortcutIndex + 1}") { setExpanded(true) }
                    } else it
                }
                .border(if (isFocused) 6.dp else 0.dp, borderColor, RoundedCornerShape(12.dp))
                .drawBehind {
                    // Draw the horizontal IDE branch line connecting to the trunk
                    if (depth > 0) {
                        val stroke = 2.dp.toPx()
                        val cy = size.height / 2
                        drawLine(
                            color = outlineColor,
                            start = Offset((-12).dp.toPx(), cy),
                            end = Offset(0f, cy),
                            strokeWidth = stroke
                        )
                    }
                }
                .clip(RoundedCornerShape(12.dp))
                .onRightClick { showOverflow = true }
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onLongClick = { selection.enterWith(deckWithCards.deck.id) }
                ) {
                    if (selection.inSelectionMode) selection.toggle(deckWithCards.deck.id)
                    else if (canExpand) setExpanded(!expanded)
                },
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = deckWithCards.deck.name,
                        style = if (depth == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                        fontWeight = if (depth == 0) FontWeight.Bold else FontWeight.Normal
                    )
                    TreeNodeMetaSubtitle(
                        cardCount = deckWithCards.cards.size,
                        setCount = childSets.size,
                        isPinned = deckWithCards.deck.isPinned
                    )
                }

                // Overflow menu: delete, create set
                Box {
                    CoachTooltipAnchor(
                        stepId = "home_first_deck_sets",
                        controller = coachTipController,
                        positioning = TooltipAnchorPosition.Below,
                        highlightShape = CircleShape,
                        highlightContainerAlpha = 0.4f
                    ) {
                        TooltipIconButton(description = getText(R.string.options_more), onClick = { showOverflow = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.MoreVert, contentDescription = getText(R.string.options_more))
                        }
                    }
                    // Rendered as two separate floating menu surfaces with a real gap between
                    // them (not a divider line) so the destructive actions read as visually
                    // distinct from "Create Set"/"Pin" — the outer DropdownMenu itself is made
                    // transparent/flat so only the two inner Surfaces (each styled like a normal
                    // menu) are visible.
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
                                        net.ericclark.studiare.components.MaterialSymbol(
                                            codepoint = net.ericclark.studiare.components.MaterialSymbols.NOTE_STACK_ADD,
                                            contentDescription = null,
                                            size = 24.dp
                                        )
                                    },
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
                                if (childSets.isNotEmpty()) {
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

                // Right: Expand Chevron
                if (canExpand) {
                    val rotation by animateFloatAsState(
                        targetValue = if (expanded) 180f else 0f,
                        label = "expandRot"
                    )
                    // A wide target (about three icons across) so expanding/collapsing is easy to hit
                    // and stays clear of the overflow button.
                    Box(
                        modifier = Modifier
                            .width(72.dp)
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { setExpanded(!expanded) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.ExpandMore,
                            contentDescription = getText(if (expanded) R.string.collapse else R.string.expand),
                            modifier = Modifier.graphicsLayer { rotationZ = rotation }
                        )
                    }
                }
            }
        }
        }
        }
        }

        // The Expandable Content
        androidx.compose.animation.AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        // Draw the vertical IDE trunk line for children to connect to
                        val stroke = 2.dp.toPx()
                        val trunkX = (16 + depth * 24 + 12).dp.toPx()
                        drawLine(
                            color = outlineColor,
                            start = Offset(trunkX, 0f),
                            end = Offset(trunkX, size.height - 16.dp.toPx()),
                            strokeWidth = stroke
                        )
                    }
            ) {
                // 1. Interactive Action Row
                if (deckWithCards.cards.isNotEmpty() || isDeck) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = (16 + (depth + 1) * 24).dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 4.dp
                            )
                            .drawBehind {
                                val stroke = 2.dp.toPx()
                                val cy = size.height / 2
                                drawLine(
                                    color = outlineColor,
                                    start = Offset((-12).dp.toPx(), cy),
                                    end = Offset(0f, cy),
                                    strokeWidth = stroke
                                )
                            }
                    ) {
                        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            ReversedActionButton(Icons.Default.Edit, getText(R.string.edit)) {
                                if (isDeck) navController.navigate(viewModel.deckEditRoute(deckWithCards.deck.id)) else showSetEditor = true
                            }

                            val latestSession = deckSessions.maxByOrNull { it.lastAccessed }
                            StudySplitButton(
                                onStudyMain = {
                                    viewModel.pushPaneAfter(
                                        "deckList",
                                        net.ericclark.studiare.PaneDestination.StudyModeSelection(deckWithCards.deck.id, null)
                                    )
                                },
                                onResumeSession = latestSession?.let { session ->
                                    { pendingResume = session; viewModel.resumeStudySession(session) }
                                },
                                onRestartSession = latestSession?.let { session ->
                                    { sessionToRestart = session }
                                },
                                onCreateSession = null,
                                enabled = deckWithCards.cards.isNotEmpty()
                            )
                            ReversedActionButton(Icons.Default.Add, getText(R.string.new_study_session)) {
                                showNewSessionDialog = true
                            }
                        }
                    }
                }

                // 2. Saved Sessions
                if (deckSessions.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = (16 + (depth + 1) * 24).dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 4.dp
                            )
                            .drawBehind {
                                val stroke = 2.dp.toPx()
                                val cy = size.height / 2
                                drawLine(
                                    color = outlineColor,
                                    start = Offset((-12).dp.toPx(), cy),
                                    end = Offset(0f, cy),
                                    strokeWidth = stroke
                                )
                            }
                    ) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(deckSessions, key = { it.id }) { session ->
                                TreeSessionTile(
                                    session = session,
                                    deckName = deckWithCards.deck.name,
                                    viewModel = viewModel,
                                    selection = selection,
                                    menuExpanded = sessionMenuId == session.id,
                                    onMenuExpandedChange = { open -> sessionMenuId = if (open) session.id else null },
                                    onResume = { pendingResume = session; viewModel.resumeStudySession(session) },
                                    onShowDetails = { sessionForDetails = session },
                                    onRestartRequest = { sessionToRestart = session },
                                    onDeleteRequest = { sessionToDelete = session },
                                    coachTipController = if (anchorSessionId != null && session.id == anchorSessionId) sessionCoachTipController else null
                                )
                            }
                        }
                    }
                }

                // 3. Child Sets
                childSets.forEach { childSet ->
                    DrawerDeckHierarchyNode(
                        deckWithCards = childSet,
                        allDecks = allDecks,
                        allSessions = allSessions,
                        navController = navController,
                        viewModel = viewModel,
                        windowWidthSizeClass = windowWidthSizeClass,
                        onNavigateAction = onNavigateAction,
                        depth = depth + 1,
                        orderedSetIds = orderedSetIds,
                        selection = selection,
                        highlightedDeckId = highlightedDeckId,
                        snackbarHostState = snackbarHostState,
                        onBackupData = onBackupData,
                        sessionCoachTipController = sessionCoachTipController,
                        anchorSessionId = anchorSessionId
                    )
                }
            }
        }
    }
}
