package net.ericclark.studiare.screens.Screens

import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.flow.first
import net.ericclark.studiare.BuildConfig
import net.ericclark.studiare.ConfirmationDialog
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.LocalNavAnimatedVisibilityScope
import net.ericclark.studiare.R
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.ActiveSession
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.screens.Dialogs.studyRouteFor
import net.ericclark.studiare.screens.UI_Components.SelectionAction
import net.ericclark.studiare.screens.UI_Components.SelectionActionBar
import net.ericclark.studiare.screens.UI_Components.SelectionCountTile
import net.ericclark.studiare.screens.UI_Components.SessionTile
import net.ericclark.studiare.screens.UI_Components.rememberSelectionController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentsScreen(
    navController: NavController,
    viewModel: FlashcardViewModel
) {
    // Confirmed via timing logs: this screen's first composition this session costs ~187ms
    // (body-start to its LaunchedEffect(Unit) committing), which swallowed the NavHost's 200-300ms
    // top-level fade whole — the transition was being correctly requested (verified separately),
    // but by the time the first real frame painted, the fade's own clock already reported past its
    // end. Same root cause already diagnosed and fixed for SimpleEditorScreen and Settings'
    // "Customization" category — one-time class-load/JIT cost, not algorithmic (this screen has no
    // heavy work: a handful of active-session cards). Same fix: let the transition play over empty
    // chrome first, defer this screen's content until it's visually settled.
    //
    // DEBUG-only — see SimpleEditorScreen.kt's matching mainContentReady comment for why: a
    // release build's AOT-compiled hot paths (baseline profile) were confirmed on-device not to
    // need this safety net, while debug is always JIT-interpreted regardless.
    val navAnimatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    var mainContentReady by remember { mutableStateOf(!BuildConfig.DEBUG || navAnimatedVisibilityScope == null) }
    LaunchedEffect(navAnimatedVisibilityScope) {
        if (!BuildConfig.DEBUG) return@LaunchedEffect
        val transition = navAnimatedVisibilityScope?.transition ?: return@LaunchedEffect
        snapshotFlow { transition.currentState }.first { it == EnterExitState.Visible }
        mainContentReady = true
    }
    val activeSessions by viewModel.allActiveSessions.collectAsState()
    val allDecks by viewModel.allDecks.observeAsState(emptyList())
    // Resume the tapped session, then open its study screen once the ViewModel has loaded it.
    var pendingSessionId by remember { mutableStateOf<String?>(null) }
    var pendingRoute by remember { mutableStateOf<String?>(null) }
    val currentStudyState = viewModel.studyState
    LaunchedEffect(currentStudyState?.sessionId, pendingRoute, pendingSessionId) {
        if (pendingRoute != null && currentStudyState?.sessionId == pendingSessionId) {
            navController.navigate(pendingRoute!!)
            pendingRoute = null
            pendingSessionId = null
        }
    }
    val dimensions = LocalStudiareDimensions.current
    val context = androidx.compose.ui.platform.LocalContext.current

    var shortcutsSheetOpen by remember { mutableStateOf(false) }
    val hasHardwareKeyboard = androidx.compose.ui.platform.LocalConfiguration.current.keyboard == android.content.res.Configuration.KEYBOARD_QWERTY

    var showRestartDialog by remember { mutableStateOf<ActiveSession?>(null) }
    var showDeleteDialog by remember { mutableStateOf<ActiveSession?>(null) }
    var showBulkRestartDialog by remember { mutableStateOf<List<ActiveSession>?>(null) }
    var showBulkDeleteDialog by remember { mutableStateOf<List<ActiveSession>?>(null) }

    // Multi-select (see the roadmap plan file's "App-wide multi-select" section).
    val selection = rememberSelectionController()
    androidx.activity.compose.BackHandler(enabled = selection.inSelectionMode) { selection.exit() }

    // "Hide from Recents" — a session stays active/pinned, just excluded from this one list by
    // default. The toggle to reveal them only ever appears once something's actually hidden.
    var showHidden by remember { mutableStateOf(false) }
    val hasHiddenSessions = remember(activeSessions) { activeSessions.any { it.hiddenFromRecents } }
    LaunchedEffect(hasHiddenSessions) { if (!hasHiddenSessions) showHidden = false }

    // Sort active sessions by the most recently accessed
    val sortedSessions = remember(activeSessions, showHidden) {
        activeSessions.filter { showHidden || !it.hiddenFromRecents }.sortedByDescending { it.lastAccessed }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            net.ericclark.studiare.CustomTopAppBar(
                viewModel = viewModel,
                screenId = net.ericclark.studiare.ShortcutScreen.RECENTS,
                actions = {
                    if (hasHiddenSessions) {
                        TooltipIconButton(
                            description = if (showHidden) getText(R.string.hide_hidden_sessions) else getText(R.string.show_hidden_sessions),
                            onClick = { showHidden = !showHidden }
                        ) {
                            Icon(
                                if (showHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showHidden) getText(R.string.hide_hidden_sessions) else getText(R.string.show_hidden_sessions)
                            )
                        }
                    }
                },
                title = {
                    Text(getText(R.string.recent_sessions), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                },
                // Replaces CustomTopAppBar's own standalone keyboard-shortcuts button
                // (suppressed below) - opens the shortcuts-only side sheet instead of the old
                // centered dialog, same gating (hardware keyboard attached, setting enabled).
                sheetButton = {
                    if (hasHardwareKeyboard) {
                        TooltipIconButton(
                            description = getText(R.string.keyboard_shortcuts),
                            onClick = { shortcutsSheetOpen = true }
                        ) {
                            Icon(Icons.Default.Keyboard, contentDescription = getText(R.string.keyboard_shortcuts))
                        }
                    }
                },
                suppressShortcutsButton = true
            )
        },
        floatingActionButton = {
            if (selection.inSelectionMode) {
                val selectedSessions = remember(selection.selected, sortedSessions) {
                    sortedSessions.filter { it.id in selection.selected }
                }
                val selectAll = SelectionAction(
                    id = "selectAll",
                    icon = Icons.Default.SelectAll,
                    label = getText(context, R.string.select_all),
                    onClick = { selection.toggleAllWithin(sortedSessions.map { it.id }.toSet()) }
                )
                val cardActions = remember(selection.selected, sortedSessions) {
                    if (selection.selected.isEmpty()) {
                        listOf(selectAll)
                    } else {
                        listOf(
                            SelectionAction(
                                id = "copy",
                                icon = Icons.Default.ContentCopy,
                                label = getText(context, R.string.copy),
                                onClick = { selectedSessions.forEach { viewModel.copySession(it) }; selection.exit() }
                            ),
                            SelectionAction(
                                id = "restart",
                                icon = Icons.Default.RestartAlt,
                                label = getText(context, R.string.restart),
                                onClick = { showBulkRestartDialog = selectedSessions }
                            ),
                            if (net.ericclark.studiare.screens.UI_Components.allSelectedHaveAttribute(selectedSessions) { it.hiddenFromRecents }) {
                                SelectionAction(
                                    id = "unhide",
                                    icon = Icons.Default.Visibility,
                                    label = getText(context, R.string.show_in_recents),
                                    onClick = { selectedSessions.forEach { viewModel.setSessionHiddenFromRecents(it, false) } }
                                )
                            } else {
                                SelectionAction(
                                    id = "hide",
                                    icon = Icons.Default.VisibilityOff,
                                    label = getText(context, R.string.hide_from_recents),
                                    onClick = { selectedSessions.forEach { viewModel.setSessionHiddenFromRecents(it, true) } }
                                )
                            },
                            if (net.ericclark.studiare.screens.UI_Components.allSelectedHaveAttribute(selectedSessions) { it.isPinned }) {
                                SelectionAction(
                                    id = "unpin",
                                    icon = Icons.Outlined.PushPin,
                                    label = getText(context, R.string.unpin),
                                    onClick = { selectedSessions.forEach { viewModel.unpinSession(it) } }
                                )
                            } else {
                                SelectionAction(
                                    id = "pin",
                                    icon = Icons.Default.PushPin,
                                    label = getText(context, R.string.pin),
                                    onClick = {
                                        selectedSessions.forEach { session ->
                                            viewModel.pinSession(session, session.name ?: "")
                                        }
                                    }
                                )
                            },
                            SelectionAction(
                                id = "delete",
                                icon = Icons.Default.Delete,
                                label = getText(context, R.string.delete),
                                isDestructive = true,
                                onClick = { showBulkDeleteDialog = selectedSessions }
                            ),
                            selectAll
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                ) {
                    SelectionActionBar(actions = cardActions, modifier = Modifier.weight(1f))
                    Box {
                        FloatingActionButton(
                            onClick = { selection.exit() },
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ) {
                            Icon(Icons.Default.Close, contentDescription = getText(R.string.cancel))
                        }
                        SelectionCountTile(
                            selectedCount = selection.selected.size,
                            totalCount = sortedSessions.size,
                            modifier = Modifier.align(Alignment.TopCenter).offset(y = (-32).dp)
                        )
                    }
                }
            }
        }
    ) { padding ->
        net.ericclark.studiare.screens.UI_Components.ShortcutsSheetHost(
            viewModel = viewModel,
            screenId = net.ericclark.studiare.ShortcutScreen.RECENTS,
            isOpen = shortcutsSheetOpen,
            onDismiss = { shortcutsSheetOpen = false },
            padding = padding
        ) { padding ->
        // Gated on mainContentReady (see the comment above) so this screen's first composition
        // happens after, not during, the NavHost transition into it — a plain fade covers its
        // otherwise-abrupt appearance.
        AnimatedVisibility(
            visible = mainContentReady,
            enter = fadeIn(),
            exit = ExitTransition.None,
            modifier = Modifier.fillMaxSize()
        ) {
        if (sortedSessions.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = getText(R.string.no_recent_sessions_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            // Capped and centered — unbounded tiles stretched edge-to-edge and looked thin/sparse
            // on wide screens, same reasoning as other single-column lists elsewhere in the app.
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxHeight().widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = dimensions.paddingLarge,
                    end = dimensions.paddingLarge,
                    top = dimensions.paddingLarge,
                    bottom = dimensions.paddingLarge
                ),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
            ) {
                val keyMap = listOf(
                    Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
                    Key.Six, Key.Seven, Key.Eight, Key.Nine
                )
                itemsIndexed(sortedSessions, key = { _, s -> s.id }) { index, session ->
                    val deck = allDecks.find { it.deck.id == session.deckId }
                    // `deck` is a set (child deck) when it has a parentDeckId — its own `name` is
                    // then the set's name, and the real deck name comes from its parent instead.
                    val setName = if (deck?.deck?.parentDeckId != null) deck.deck.name else null
                    val deckName = if (deck?.deck?.parentDeckId != null) {
                        allDecks.find { it.deck.id == deck.deck.parentDeckId }?.deck?.name ?: "Unknown Deck"
                    } else {
                        deck?.deck?.name ?: "Unknown Deck"
                    }
                    val cardIdToShow = if (session.mode == net.ericclark.studiare.data.SessionMode.MATCHING && session.matchedPairs.isNotEmpty()) session.matchedPairs.last() else session.shuffledCardIds.getOrNull(session.currentCardIndex)
                    val card = deck?.cards?.find { it.id == cardIdToShow }
                    val onOpen = {
                        pendingSessionId = session.id
                        pendingRoute = studyRouteFor(session.mode)
                        viewModel.resumeStudySession(session)
                    }

                    val motionScheme = MaterialTheme.motionScheme
                    SessionTile(
                        session = session,
                        card = card,
                        deckName = deckName,
                        setName = setName,
                        // Container transform now lives inside SessionTile itself (on its preview
                        // thumbnail, keyed the same way Study Hub/Pinned already do) rather than
                        // on the whole card as this screen's old bespoke card did — keeping both
                        // active at once would register the same shared-element key twice.
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = motionScheme.defaultEffectsSpec(),
                                fadeOutSpec = motionScheme.defaultEffectsSpec(),
                                placementSpec = motionScheme.defaultSpatialSpec()
                            )
                            .let {
                                if (index in 0..8) it.withShortcut(keyMap[index], "${index + 1}") { onOpen() } else it
                            }
                            // Only ever non-1 when showHidden has revealed it — a quiet visual cue
                            // for which tiles are hidden, distinct from the selection highlight.
                            .alpha(if (session.hiddenFromRecents) 0.6f else 1f),
                        onResume = onOpen,
                        onCopy = { viewModel.copySession(session) },
                        onRestart = { showRestartDialog = session },
                        onDelete = { showDeleteDialog = session },
                        onPin = { name -> viewModel.pinSession(session, name) },
                        onUnpin = { viewModel.unpinSession(session) },
                        onRename = { name -> viewModel.renameSession(session, name) },
                        // Recents shows every session regardless of deck/mode/category, with no
                        // grouping of its own to lean on — so unlike Study Hub, there's no section
                        // header that could already be identifying this tile's category or mode.
                        showCategoryNameIcon = true,
                        showModeName = true,
                        showDeckNameInTitle = true,
                        selected = selection.isSelected(session.id),
                        selectionMode = selection.inSelectionMode,
                        onToggleSelect = { selection.toggle(session.id) },
                        onLongClick = { selection.enterWith(session.id) }
                    )
                }
            }
            }
        }
        }
    }
    }

    showRestartDialog?.let { session ->
        ConfirmationDialog(
            title = getText(R.string.restart_session_title),
            text = getText(R.string.restart_session_desc),
            onConfirm = {
                val reset = viewModel.restartSession(session)
                showRestartDialog = null
                pendingSessionId = reset.id
                pendingRoute = studyRouteFor(reset.mode)
                viewModel.resumeStudySession(reset)
            },
            onDismiss = { showRestartDialog = null }
        )
    }

    var showBackupExport by remember { mutableStateOf(false) }
    net.ericclark.studiare.screens.Dialogs.ExportDecksLauncher(show = showBackupExport, onDismiss = { showBackupExport = false }, viewModel = viewModel)

    showDeleteDialog?.let { session ->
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
                showDeleteDialog = null
            },
            onDismiss = { showDeleteDialog = null },
            onBackupData = { showBackupExport = true }
        )
    }

    showBulkRestartDialog?.let { sessions ->
        ConfirmationDialog(
            title = getText(R.string.restart_session_title),
            text = getText(R.string.restart_session_desc),
            onConfirm = {
                sessions.forEach { viewModel.restartSession(it) }
                showBulkRestartDialog = null
                selection.exit()
            },
            onDismiss = { showBulkRestartDialog = null }
        )
    }

    showBulkDeleteDialog?.let { sessions ->
        ConfirmationDialog(
            title = getText(R.string.delete_session_title),
            text = androidx.compose.ui.res.stringResource(R.string.delete_sessions_confirm_format, sessions.size),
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
                showBulkDeleteDialog = null
                selection.exit()
            },
            onDismiss = { showBulkDeleteDialog = null },
            onBackupData = { showBackupExport = true }
        )
    }
}