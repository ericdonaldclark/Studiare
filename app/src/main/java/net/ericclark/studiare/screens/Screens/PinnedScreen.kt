package net.ericclark.studiare.screens.Screens
import net.ericclark.studiare.*
import net.ericclark.studiare.R

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import net.ericclark.studiare.screens.Dialogs.CardEditDialog
import net.ericclark.studiare.screens.Dialogs.CardEditDialogMode
import net.ericclark.studiare.screens.Dialogs.ClearCardDataConfirmDialog
import net.ericclark.studiare.screens.Dialogs.studyRouteFor
import net.ericclark.studiare.screens.UI_Components.DeckListItem
import net.ericclark.studiare.screens.UI_Components.PinnedFocusTarget
import net.ericclark.studiare.screens.UI_Components.RenameDialog
import net.ericclark.studiare.screens.UI_Components.SessionInfoDialog
import net.ericclark.studiare.screens.UI_Components.SessionPresetCard
import net.ericclark.studiare.screens.UI_Components.SessionTile
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.rememberDeckSessionActions
import net.ericclark.studiare.screens.UI_Components.sortedPinnedDecks
import net.ericclark.studiare.screens.UI_Components.sortedTiles
import net.ericclark.studiare.screens.UI_Components.stepPinnedFocus
import net.ericclark.studiare.ui.theme.LocalReducedMotion
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

/**
 * The bottom dock's "Pinned" screen — a cross-cutting view of everything the user has pinned
 * across the app. Five fixed sections, in this order — Presets, Saved Sessions, Decks, Sets,
 * Cards — each its own horizontally-scrolling carousel with a position-indicator dot row, the
 * same look [SessionTileCarousel] (Study Hub) uses, via the shared [PinnedCarouselSection]. Decks
 * and sets sort together (one sort control, [net.ericclark.studiare.screens.UI_Components.PinnedSortContent])
 * but display as two separate
 * carousels since they're visually distinct tiles. Reuses the same tiles their native screens
 * use — [DeckListItem] for both decks and sets (sets render full-size here, the same way the Set
 * Manager screen shows them, not the smaller [net.ericclark.studiare.screens.UI_Components.SetListItem]
 * the Decks screen's grid uses) and [CardTile] (Simple Editor) — rather than bespoke rows, so
 * behavior (study, edit, delete, resume, etc.) stays identical everywhere a deck/set/card appears.
 * A set's tile shows its parent-deck path (e.g. "Nouns -> Set 1", or "Nouns...Set 1" with
 * generations skipped — and a tooltip with the full path — when nested more than one level deep
 * under another set) via [DeckListItem]'s `displayName`/`fullPathTooltip` params, computed by
 * [setAncestryChain]. Unpinning from this screen removes the item from view, so every unpin here
 * gets an undo snackbar.
 *
 * Presets (cross-deck, same as every other section here) shows [SessionPreset]s via
 * [SessionPresetCard] (`StudyHubTiles.kt`) with `showTitle = true` always — unlike the Study
 * Hub's own preset carousel, which hides the title unless the preset has a name — falling back to
 * the same deck/set-name pattern [SessionTile]'s `showDeckNameInTitle` uses. No independent sort
 * control: the DAO's own `ORDER BY createdAt DESC` is the only ordering. A preset only ever
 * exists pinned (no separate pinned/unpinned state), so unpinning it from the card's overflow
 * menu removes it outright (via [FlashcardViewModel.setPresetDeleted], the same undo-snackbar
 * pattern as every other section); [hasAnyPinnedContent]/"Unpin All" both include presets too.
 */
@Composable
fun PinnedScreen(navController: NavController, viewModel: FlashcardViewModel) {
    val dimensions = LocalStudiareDimensions.current
    val mainContentReady = rememberMainContentReady()
    val allDecks by viewModel.allDecks.observeAsState(emptyList())
    val presets by viewModel.presets.collectAsState()
    val pinnedCards by viewModel.pinnedCards.collectAsState()
    val activeSessions by viewModel.allActiveSessions.collectAsState()
    val allTagDefinitions by viewModel.tags.collectAsState()
    val tagNormalization by viewModel.tagNormalization.collectAsState()
    val savedTemplateSets by viewModel.templateSets.collectAsState()

    val deckSortMode by viewModel.pinnedScreenDeckSortMode.collectAsState()
    val cardSortMode by viewModel.pinnedScreenCardSortMode.collectAsState()
    val sessionSortMode by viewModel.pinnedScreenSessionSortMode.collectAsState()
    val sessionSortDirection by viewModel.pinnedScreenSessionSortDirection.collectAsState()
    val sectionOrder by viewModel.pinnedScreenSectionOrder.collectAsState()

    val pinnedDeckSummaries = remember(allDecks, deckSortMode) {
        val sorted = sortedPinnedDecks(allDecks.map { it.deck }.filter { it.isPinned }, deckSortMode)
        sorted.map { deck ->
            DeckSummary(
                deck = deck,
                totalCards = allDecks.find { it.deck.id == deck.id }?.cards?.size ?: 0
            )
        }
    }
    // Decks and sets sort together (one sort mode/control) but display as two separate carousels
    // — a set is just a Deck row with a non-null parentDeckId.
    val pinnedDecksOnly = remember(pinnedDeckSummaries) { pinnedDeckSummaries.filter { it.deck.parentDeckId == null } }
    val pinnedSetsOnly = remember(pinnedDeckSummaries) { pinnedDeckSummaries.filter { it.deck.parentDeckId != null } }
    val sortedPinnedCards = remember(pinnedCards, cardSortMode) {
        when (cardSortMode) {
            DeckSortMode.A_TO_Z -> pinnedCards.sortedBy { it.front.lowercase() }
            DeckSortMode.Z_TO_A -> pinnedCards.sortedByDescending { it.front.lowercase() }
            DeckSortMode.ONE_TO_FIVE -> pinnedCards.sortedBy { it.difficulty.value }
            DeckSortMode.FIVE_TO_ONE -> pinnedCards.sortedByDescending { it.difficulty.value }
            DeckSortMode.DATE_ADDED_NEW_TO_OLD -> pinnedCards.sortedByDescending { it.createdAt }
            DeckSortMode.DATE_ADDED_OLD_TO_NEW -> pinnedCards.sortedBy { it.createdAt }
            DeckSortMode.DATE_MODIFIED_NEW_TO_OLD -> pinnedCards.sortedByDescending { it.updatedAt }
            DeckSortMode.DATE_MODIFIED_OLD_TO_NEW -> pinnedCards.sortedBy { it.updatedAt }
        }
    }
    val pinnedSessions = remember(activeSessions, sessionSortMode, sessionSortDirection) {
        sortedTiles(activeSessions.filter { it.isPinned }, sessionSortMode, sessionSortDirection)
    }

    var sortShortcutsSheetTab by remember { mutableStateOf<net.ericclark.studiare.screens.UI_Components.SortShortcutsSheetTab?>(null) }
    var editingCard by remember { mutableStateOf<Card?>(null) }
    var viewingCard by remember { mutableStateOf<Card?>(null) }
    var showMoveDialogForCard by remember { mutableStateOf<Card?>(null) }
    var showUseTemplateDialogForCard by remember { mutableStateOf<Card?>(null) }
    var showClearDataConfirmForCard by remember { mutableStateOf<Card?>(null) }
    var showRestartDialog by remember { mutableStateOf<ActiveSession?>(null) }
    var showDeleteSessionDialog by remember { mutableStateOf<ActiveSession?>(null) }
    var showDeleteDeckDialog by remember { mutableStateOf<DeckSummary?>(null) }
    var sessionForInfo by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToRename by remember { mutableStateOf<ActiveSession?>(null) }
    var presetToRename by remember { mutableStateOf<SessionPreset?>(null) }
    var presetForChangeDeck by remember { mutableStateOf<SessionPreset?>(null) }
    var focusTarget by remember { mutableStateOf<PinnedFocusTarget?>(null) }
    var openMenuSessionId by remember { mutableStateOf<String?>(null) }
    var openMenuPresetId by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }
    val lazyListState = rememberLazyListState()
    val reducedMotion = LocalReducedMotion.current

    // Same helper DecksScreen/SetsScreen use for a deck tile's own embedded "resume/restart/
    // create session" actions — separate from the Saved Sessions section's own SessionTiles below.
    val sessionActions = rememberDeckSessionActions(viewModel, navController)

    // Resume a tapped SessionTile, then open its study screen once the ViewModel has loaded it —
    // same pattern as RecentsScreen.kt and StudyScreens.kt.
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

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    // Multi-select (see the roadmap plan file's "App-wide multi-select" section). Mixed-type
    // selection across every carousel is deliberately allowed — Pinned's whole point is a
    // cross-cutting view, and Unpin applies identically to every type here. This also resolves
    // the old "Unpin All" promise the overflow-menu removal left orphaned (see history): Select
    // All + Unpin is a strictly better replacement (selective, not all-or-nothing), so the
    // now-dead showUnpinAllDialog state/dialog that was kept "ready for whatever this turns out
    // to be" was removed rather than left orphaned now that it's clear what that is.
    val selection = net.ericclark.studiare.screens.UI_Components.rememberSelectionController()
    androidx.activity.compose.BackHandler(enabled = selection.inSelectionMode) { selection.exit() }

    fun showUndoSnackbar(onUndo: () -> Unit) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = getText(context, R.string.item_unpinned_toast),
                actionLabel = getText(context, R.string.undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) onUndo()
        }
    }
    fun unpinDeckWithUndo(deck: Deck) {
        viewModel.setDeckPinned(deck, false)
        showUndoSnackbar { viewModel.setDeckPinned(deck, true) }
    }
    fun unpinCardWithUndo(card: Card) {
        viewModel.setCardPinned(card, false)
        showUndoSnackbar { viewModel.setCardPinned(card, true) }
    }
    fun unpinSessionWithUndo(session: ActiveSession) {
        viewModel.unpinSession(session)
        showUndoSnackbar { viewModel.pinSession(session, session.name ?: "") }
    }
    fun unpinPresetWithUndo(preset: SessionPreset) {
        viewModel.setPresetDeleted(preset, true)
        showUndoSnackbar { viewModel.setPresetDeleted(preset, false) }
    }
    // Bulk version of the four functions above — one undo snackbar for the whole selection
    // instead of each selected item's own unpin triggering (and immediately dismissing) its own.
    fun unpinSelectedWithUndo() {
        val ids = selection.selected
        val undos = mutableListOf<() -> Unit>()
        pinnedDeckSummaries.filter { "deck-${it.deck.id}" in ids }.forEach { summary ->
            viewModel.setDeckPinned(summary.deck, false)
            undos.add { viewModel.setDeckPinned(summary.deck, true) }
        }
        sortedPinnedCards.filter { "card-${it.id}" in ids }.forEach { card ->
            viewModel.setCardPinned(card, false)
            undos.add { viewModel.setCardPinned(card, true) }
        }
        pinnedSessions.filter { "session-${it.id}" in ids }.forEach { session ->
            viewModel.unpinSession(session)
            undos.add { viewModel.pinSession(session, session.name ?: "") }
        }
        presets.filter { "preset-${it.id}" in ids }.forEach { preset ->
            viewModel.setPresetDeleted(preset, true)
            undos.add { viewModel.setPresetDeleted(preset, false) }
        }
        selection.exit()
        if (undos.isNotEmpty()) showUndoSnackbar { undos.forEach { it() } }
    }

    // Every selectable key currently on screen, across all five sections — Select All's scope.
    // Keyed the same way each section's own LazyColumn item key already is ("deck-$id" doubles
    // for both decks and sets, same as PinnedCarouselSection's own key lambdas below).
    val allVisiblePinnedKeys = remember(presets, pinnedSessions, pinnedDecksOnly, pinnedSetsOnly, sortedPinnedCards) {
        buildSet {
            presets.forEach { add("preset-${it.id}") }
            pinnedSessions.forEach { add("session-${it.id}") }
            pinnedDecksOnly.forEach { add("deck-${it.deck.id}") }
            pinnedSetsOnly.forEach { add("deck-${it.deck.id}") }
            sortedPinnedCards.forEach { add("card-${it.id}") }
        }
    }

    val hasAnyPinnedContent = pinnedDeckSummaries.isNotEmpty() || sortedPinnedCards.isNotEmpty() || pinnedSessions.isNotEmpty() || presets.isNotEmpty()

    // Visible carousel rows + LazyColumn item index per row so arrow navigation and scrolling
    // stay in lockstep with the user's custom sectionOrder.
    val pinnedRowsAndIndices = remember(sectionOrder, presets, pinnedSessions, pinnedDecksOnly, pinnedSetsOnly, sortedPinnedCards) {
        val rows = mutableListOf<List<PinnedFocusTarget>>()
        val lazyIdxByTarget = mutableMapOf<PinnedFocusTarget, Int>()
        sectionOrder.forEachIndexed { lazyIdx, sectionType ->
            val row = when (sectionType) {
                PinnedSectionType.PRESETS -> presets.map { PinnedFocusTarget.Preset(it.id) }
                PinnedSectionType.SAVED_SESSIONS -> pinnedSessions.map { PinnedFocusTarget.Session(it.id) }
                PinnedSectionType.DECKS -> pinnedDecksOnly.map { PinnedFocusTarget.Deck(it.deck.id) }
                PinnedSectionType.SETS -> pinnedSetsOnly.map { PinnedFocusTarget.Set(it.deck.id) }
            }
            if (row.isNotEmpty()) {
                rows.add(row)
                row.forEach { lazyIdxByTarget[it] = lazyIdx }
            }
        }
        val cardsIdx = sectionOrder.size
        if (sortedPinnedCards.isNotEmpty()) {
            val row = sortedPinnedCards.map { PinnedFocusTarget.Card(it.id) }
            rows.add(row)
            row.forEach { lazyIdxByTarget[it] = cardsIdx }
        }
        rows to lazyIdxByTarget
    }
    val pinnedRows = pinnedRowsAndIndices.first
    val pinnedLazyIdxByTarget = pinnedRowsAndIndices.second
    val flatPinnedTargets = remember(pinnedRows) { pinnedRows.flatten() }

    LaunchedEffect(flatPinnedTargets) {
        val cur = focusTarget ?: return@LaunchedEffect
        if (cur !in flatPinnedTargets) focusTarget = null
    }
    LaunchedEffect(focusTarget, pinnedLazyIdxByTarget) {
        val target = focusTarget ?: return@LaunchedEffect
        val idx = pinnedLazyIdxByTarget[target] ?: return@LaunchedEffect
        val isVisible = lazyListState.layoutInfo.visibleItemsInfo.any { it.index == idx }
        if (!isVisible) {
            if (reducedMotion) lazyListState.scrollToItem(idx)
            else lazyListState.animateScrollToItem(idx)
        }
    }

    fun activatePinnedTarget(target: PinnedFocusTarget) {
        when (target) {
            is PinnedFocusTarget.Preset -> {
                val preset = presets.find { it.id == target.presetId } ?: return
                val deck = allDecks.find { it.deck.id == preset.deckId } ?: return
                viewModel.startSessionFromPreset(preset, deck) {
                    navController.navigate(studyRouteFor(preset.sessionMode))
                }
            }
            is PinnedFocusTarget.Session -> {
                val session = pinnedSessions.find { it.id == target.sessionId } ?: return
                pendingSessionId = session.id
                pendingRoute = studyRouteFor(session.mode)
                viewModel.resumeStudySession(session)
            }
            is PinnedFocusTarget.Deck -> {
                val summary = pinnedDecksOnly.find { it.deck.id == target.deckId } ?: return
                if (summary.totalCards > 0) navController.navigate("studyModeSelection/${summary.deck.id}")
            }
            is PinnedFocusTarget.Set -> {
                val summary = pinnedSetsOnly.find { it.deck.id == target.setId } ?: return
                if (summary.totalCards > 0) navController.navigate("studyModeSelection/${summary.deck.id}")
            }
            is PinnedFocusTarget.Card -> {
                val card = sortedPinnedCards.find { it.id == target.cardId } ?: return
                viewingCard = card
            }
        }
    }

    // The Sort tab's content for the Sort + Shortcuts side sheet below.
    val pinnedSortContent: @Composable () -> Unit = {
        net.ericclark.studiare.screens.UI_Components.PinnedSortContent(
            initialDeckSortMode = deckSortMode,
            initialCardSortMode = cardSortMode,
            initialSessionSortMode = sessionSortMode,
            initialSessionSortDirection = sessionSortDirection,
            sectionOrder = sectionOrder,
            onSectionOrderChange = { viewModel.setPinnedScreenSectionOrder(it) },
            onSave = { newDeckSort, newCardSort, newSessionSort, newSessionDirection ->
                viewModel.setPinnedScreenDeckSortMode(newDeckSort)
                viewModel.setPinnedScreenCardSortMode(newCardSort)
                viewModel.setPinnedScreenSessionSortMode(newSessionSort)
                viewModel.setPinnedScreenSessionSortDirection(newSessionDirection)
            },
            onDismiss = { sortShortcutsSheetTab = null }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.PINNED,
                title = { Text(getText(R.string.pinned), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) },
                sheetButton = {
                    net.ericclark.studiare.screens.UI_Components.SortShortcutsSheetButton(
                        onClick = { sortShortcutsSheetTab = if (sortShortcutsSheetTab != null) null else net.ericclark.studiare.screens.UI_Components.SortShortcutsSheetTab.SORT }
                    )
                },
                suppressShortcutsButton = true
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (selection.inSelectionMode) {
                val selectAll = net.ericclark.studiare.screens.UI_Components.SelectionAction(
                    id = "selectAll",
                    icon = androidx.compose.material.icons.Icons.Default.SelectAll,
                    label = getText(context, R.string.select_all),
                    onClick = { selection.toggleAllWithin(allVisiblePinnedKeys) }
                )
                val cardActions = remember(selection.selected, allVisiblePinnedKeys) {
                    if (selection.selected.isEmpty()) {
                        listOf(selectAll)
                    } else {
                        listOf(
                            net.ericclark.studiare.screens.UI_Components.SelectionAction(
                                id = "unpin",
                                icon = androidx.compose.material.icons.Icons.Outlined.PushPin,
                                label = getText(context, R.string.unpin),
                                onClick = { unpinSelectedWithUndo() }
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
                    net.ericclark.studiare.screens.UI_Components.SelectionActionBar(
                        actions = cardActions,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        androidx.compose.material3.FloatingActionButton(
                            onClick = { selection.exit() },
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ) {
                            Icon(Icons.Default.Close, contentDescription = getText(R.string.cancel))
                        }
                        net.ericclark.studiare.screens.UI_Components.SelectionCountTile(
                            selectedCount = selection.selected.size,
                            totalCount = allVisiblePinnedKeys.size,
                            modifier = Modifier.align(Alignment.TopCenter).offset(y = (-32).dp)
                        )
                    }
                }
            }
        }
    ) { padding ->
        net.ericclark.studiare.screens.UI_Components.SortShortcutsSheetHost(
            viewModel = viewModel,
            screenId = ShortcutScreen.PINNED,
            sheetTab = sortShortcutsSheetTab,
            onTabChange = { sortShortcutsSheetTab = it },
            onDismiss = { sortShortcutsSheetTab = null },
            padding = padding,
            sortContent = pinnedSortContent,
            title = getText(R.string.pinned)
        ) { padding ->
        val dockedSheetHasFocus = net.ericclark.studiare.LocalDockedSheetHasFocus.current
        val visibleFocusTarget = if (dockedSheetHasFocus) null else focusTarget
        // Gated on mainContentReady (DEBUG-only; see rememberMainContentReady's doc comment) so
        // the five carousels' first composition happens after, not during, the NavHost transition.
        AnimatedVisibility(
            visible = mainContentReady,
            enter = fadeIn(),
            exit = ExitTransition.None,
            modifier = Modifier
                .fillMaxSize()
                .clearKeyboardFocusOnPointerDown {
                    focusTarget = null
                    openMenuSessionId = null
                    openMenuPresetId = null
                }
                .autoFocusable(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (dockedSheetHasFocus || DialogTracker.openCount.intValue > 0) return@onPreviewKeyEvent false
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false

                    if (event.key == Key.Escape) {
                        val handled = when {
                            openMenuSessionId != null -> { openMenuSessionId = null; true }
                            openMenuPresetId != null -> { openMenuPresetId = null; true }
                            focusTarget != null -> { focusTarget = null; true }
                            else -> false
                        }
                        if (handled) {
                            EscapeKeyGuard.suppressNextKeyUp = true
                            return@onPreviewKeyEvent true
                        }
                        return@onPreviewKeyEvent false
                    }
                    if (openMenuSessionId != null || openMenuPresetId != null) return@onPreviewKeyEvent false

                    val navDir = when (event.key) {
                        Key.DirectionLeft -> TileNavDirection.LEFT
                        Key.DirectionRight -> TileNavDirection.RIGHT
                        Key.DirectionUp -> TileNavDirection.UP
                        Key.DirectionDown -> TileNavDirection.DOWN
                        else -> null
                    }
                    if (navDir != null) {
                        stepPinnedFocus(focusTarget, navDir, pinnedRows)?.let { focusTarget = it }
                        return@onPreviewKeyEvent true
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
                    if (digitIndex in flatPinnedTargets.indices) {
                        val picked = flatPinnedTargets[digitIndex]
                        if (focusTarget == picked) activatePinnedTarget(picked) else focusTarget = picked
                        return@onPreviewKeyEvent true
                    }

                    val active = focusTarget ?: return@onPreviewKeyEvent false
                    when (active) {
                        is PinnedFocusTarget.Preset -> {
                            val preset = presets.find { it.id == active.presetId } ?: return@onPreviewKeyEvent false
                            val deck = allDecks.find { it.deck.id == preset.deckId }
                            val key = "preset-${preset.id}"
                            when (event.key) {
                                Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                                    if (selection.inSelectionMode) selection.toggle(key) else activatePinnedTarget(active)
                                    true
                                }
                                Key.E -> { presetToRename = preset; true }
                                Key.R -> { if (deck != null) viewModel.requestCreateSession(deck, preset.displayCategory(), preset.id); true }
                                Key.C -> { presetForChangeDeck = preset; true }
                                Key.P, Key.D, Key.Delete -> { unpinPresetWithUndo(preset); true }
                                Key.M -> { openMenuPresetId = preset.id; true }
                                Key.X -> { if (selection.inSelectionMode) selection.toggle(key) else selection.enterWith(key); true }
                                else -> false
                            }
                        }
                        is PinnedFocusTarget.Session -> {
                            val session = pinnedSessions.find { it.id == active.sessionId } ?: return@onPreviewKeyEvent false
                            val key = "session-${session.id}"
                            when (event.key) {
                                Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                                    if (selection.inSelectionMode) selection.toggle(key) else activatePinnedTarget(active)
                                    true
                                }
                                Key.I -> { sessionForInfo = session; true }
                                Key.C -> { viewModel.copySession(session); true }
                                Key.R -> { showRestartDialog = session; true }
                                Key.E -> { sessionToRename = session; true }
                                Key.P -> { unpinSessionWithUndo(session); true }
                                Key.D, Key.Delete -> { showDeleteSessionDialog = session; true }
                                Key.M -> { openMenuSessionId = session.id; true }
                                Key.X -> { if (selection.inSelectionMode) selection.toggle(key) else selection.enterWith(key); true }
                                else -> false
                            }
                        }
                        is PinnedFocusTarget.Deck, is PinnedFocusTarget.Set -> {
                            val targetId = if (active is PinnedFocusTarget.Deck) active.deckId else (active as PinnedFocusTarget.Set).setId
                            val summary = pinnedDeckSummaries.find { it.deck.id == targetId } ?: return@onPreviewKeyEvent false
                            val key = "deck-${summary.deck.id}"
                            when (event.key) {
                                Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                                    if (selection.inSelectionMode) selection.toggle(key) else activatePinnedTarget(active)
                                    true
                                }
                                Key.S -> { navController.navigate("setManager/${summary.deck.id}"); true }
                                Key.E -> { navController.navigate(viewModel.deckEditRoute(summary.deck.id)); true }
                                Key.P -> { unpinDeckWithUndo(summary.deck); true }
                                Key.D, Key.Delete -> { showDeleteDeckDialog = summary; true }
                                Key.X -> { if (selection.inSelectionMode) selection.toggle(key) else selection.enterWith(key); true }
                                else -> false
                            }
                        }
                        is PinnedFocusTarget.Card -> {
                            val card = sortedPinnedCards.find { it.id == active.cardId } ?: return@onPreviewKeyEvent false
                            val key = "card-${card.id}"
                            when (event.key) {
                                Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                                    if (selection.inSelectionMode) selection.toggle(key) else viewingCard = card
                                    true
                                }
                                Key.E -> { editingCard = card; true }
                                Key.P -> { unpinCardWithUndo(card); true }
                                Key.X -> { if (selection.inSelectionMode) selection.toggle(key) else selection.enterWith(key); true }
                                else -> false
                            }
                        }
                    }
                }
        ) {
        if (!hasAnyPinnedContent) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(getText(R.string.nothing_pinned_yet), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(dimensions.spacingSmall))
                    Text(
                        getText(R.string.nothing_pinned_yet_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(
                    start = dimensions.paddingLarge, end = dimensions.paddingLarge,
                    top = dimensions.paddingLarge, bottom = dimensions.paddingLarge
                ),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
            ) {
                // Four of this screen's five sections (everything except Cards) are reorderable
                // from the sort dialog's new drag/arrow editor at the top — rendered here in
                // whatever order `sectionOrder` currently says, via the `when` below, instead of
                // a fixed sequence of `item { }` calls.
                sectionOrder.forEach { sectionType ->
                    when (sectionType) {
                        // Cross-deck, same as the other sections — every preset regardless of
                        // which deck/set it belongs to. No independent sort control (unlike its
                        // sibling sections): the DAO's own `ORDER BY createdAt DESC` is the only
                        // ordering for now, matching PresetCarousel's own lack of one on the Study
                        // Hub.
                        PinnedSectionType.PRESETS -> item {
                            val focusedPresetKey = (focusTarget as? PinnedFocusTarget.Preset)?.let { "preset-${it.presetId}" }
                            PinnedCarouselSection(
                                title = getText(R.string.pinned_presets),
                                items = presets,
                                key = { "preset-${it.id}" },
                                itemWidth = 360.dp,
                                focusedKey = focusedPresetKey
                            ) { preset ->
                                val deck = allDecks.find { it.deck.id == preset.deckId }
                                // `deck` is a set (child deck) when it has a parentDeckId — its
                                // own `name` is then the set's name, and the real deck name comes
                                // from its parent.
                                val setName = if (deck?.deck?.parentDeckId != null) deck.deck.name else null
                                val deckName = if (deck?.deck?.parentDeckId != null) {
                                    allDecks.find { it.deck.id == deck.deck.parentDeckId }?.deck?.name ?: ""
                                } else {
                                    deck?.deck?.name ?: ""
                                }
                                SessionPresetCard(
                                    preset = preset,
                                    deckName = deckName,
                                    setName = setName,
                                    showTitle = true,
                                    decks = allDecks,
                                    onCreateSession = {
                                        if (deck != null) {
                                            viewModel.startSessionFromPreset(preset, deck) {
                                                navController.navigate(studyRouteFor(preset.sessionMode))
                                            }
                                        }
                                    },
                                    onEditSettings = {
                                        if (deck != null) viewModel.requestCreateSession(deck, preset.displayCategory(), preset.id)
                                    },
                                    onUnpin = { unpinPresetWithUndo(preset) },
                                    onRename = { newName -> viewModel.renamePreset(preset, newName) },
                                    onChangeDeckStartSession = { newDeckId ->
                                        allDecks.find { it.deck.id == newDeckId }?.let { newDeck ->
                                            viewModel.startSessionFromPreset(preset, newDeck) {
                                                navController.navigate(studyRouteFor(preset.sessionMode))
                                            }
                                        }
                                    },
                                    onChangeDeckSave = { newDeckId -> viewModel.updatePresetDeck(preset, newDeckId) },
                                    onChangeDeckPinAsNew = { newDeckId, name -> viewModel.pinPresetWithNewDeck(preset, newDeckId, name) },
                                    selected = selection.isSelected("preset-${preset.id}"),
                                    selectionMode = selection.inSelectionMode,
                                    onToggleSelect = { selection.toggle("preset-${preset.id}") },
                                    onLongClick = { selection.enterWith("preset-${preset.id}") },
                                    isKeyboardFocused = visibleFocusTarget == PinnedFocusTarget.Preset(preset.id),
                                    menuExpanded = openMenuPresetId == preset.id,
                                    onMenuExpandedChange = { open -> openMenuPresetId = if (open) preset.id else null },
                                    onRenameRequest = { presetToRename = preset },
                                    onChangeDeckRequest = { presetForChangeDeck = preset }
                                )
                            }
                        }
                        PinnedSectionType.SAVED_SESSIONS -> item {
                            val focusedSessionKey = (focusTarget as? PinnedFocusTarget.Session)?.let { "session-${it.sessionId}" }
                            PinnedCarouselSection(
                                title = getText(R.string.pinned_saved_sessions),
                                items = pinnedSessions,
                                key = { "session-${it.id}" },
                                itemWidth = 360.dp,
                                focusedKey = focusedSessionKey
                            ) { session ->
                                val deck = allDecks.find { it.deck.id == session.deckId }
                                val card = deck?.cards?.find {
                                    it.id == (if (session.mode == SessionMode.MATCHING && session.matchedPairs.isNotEmpty()) session.matchedPairs.last() else session.shuffledCardIds.getOrNull(session.currentCardIndex))
                                }
                                // `deck` is a set (child deck) when it has a parentDeckId — its
                                // own `name` is then the set's name, and the real deck name comes
                                // from its parent.
                                val setName = if (deck?.deck?.parentDeckId != null) deck.deck.name else null
                                val deckName = if (deck?.deck?.parentDeckId != null) {
                                    allDecks.find { it.deck.id == deck.deck.parentDeckId }?.deck?.name ?: ""
                                } else {
                                    deck?.deck?.name ?: ""
                                }
                                SessionTile(
                                    session = session,
                                    card = card,
                                    deckName = deckName,
                                    setName = setName,
                                    onResume = {
                                        pendingSessionId = session.id
                                        pendingRoute = studyRouteFor(session.mode)
                                        viewModel.resumeStudySession(session)
                                    },
                                    onCopy = { viewModel.copySession(session) },
                                    onRestart = { showRestartDialog = session },
                                    onDelete = { showDeleteSessionDialog = session },
                                    onPin = { name -> viewModel.pinSession(session, name) },
                                    onUnpin = { unpinSessionWithUndo(session) },
                                    onRename = { name -> viewModel.renameSession(session, name) },
                                    showModeName = true,
                                    showCategoryNameIcon = true,
                                    showDeckNameInTitle = true,
                                    selected = selection.isSelected("session-${session.id}"),
                                    selectionMode = selection.inSelectionMode,
                                    onToggleSelect = { selection.toggle("session-${session.id}") },
                                    onLongClick = { selection.enterWith("session-${session.id}") },
                                    isKeyboardFocused = visibleFocusTarget == PinnedFocusTarget.Session(session.id),
                                    menuExpanded = openMenuSessionId == session.id,
                                    onMenuExpandedChange = { open -> openMenuSessionId = if (open) session.id else null },
                                    onShowInfoRequest = { sessionForInfo = session },
                                    onRenameRequest = { sessionToRename = session }
                                )
                            }
                        }
                        PinnedSectionType.DECKS -> item {
                            val focusedDeckKey = (focusTarget as? PinnedFocusTarget.Deck)?.let { "deck-${it.deckId}" }
                            PinnedCarouselSection(
                                title = getText(R.string.pinned_decks),
                                items = pinnedDecksOnly,
                                key = { "deck-${it.deck.id}" },
                                itemWidth = 360.dp,
                                focusedKey = focusedDeckKey
                            ) { summary ->
                                DeckListItem(
                                    deck = summary,
                                    dimensions = dimensions,
                                    setsCount = allDecks.count { it.deck.parentDeckId == summary.deck.id },
                                    onStudy = { autoOpen ->
                                        val route = if (autoOpen != null) "studyModeSelection/${summary.deck.id}?autoOpen=$autoOpen" else "studyModeSelection/${summary.deck.id}"
                                        if (summary.totalCards > 0) navController.navigate(route)
                                    },
                                    onEdit = { navController.navigate(viewModel.deckEditRoute(summary.deck.id)) },
                                    onDelete = { showDeleteDeckDialog = summary },
                                    onTogglePin = { unpinDeckWithUndo(summary.deck) },
                                    onManageSets = { navController.navigate("setManager/${summary.deck.id}") },
                                    activeSession = sessionActions.latestFor(summary.deck.id),
                                    onResumeSession = { sessionActions.resume(it) },
                                    onRestartSession = { sessionActions.restart(it) },
                                    onCreateSession = { sessionActions.startNewSession(summary.deck.id) },
                                    selected = selection.isSelected("deck-${summary.deck.id}"),
                                    selectionMode = selection.inSelectionMode,
                                    onToggleSelect = { selection.toggle("deck-${summary.deck.id}") },
                                    onLongClick = { selection.enterWith("deck-${summary.deck.id}") },
                                    isKeyboardFocused = visibleFocusTarget == PinnedFocusTarget.Deck(summary.deck.id)
                                )
                            }
                        }
                        PinnedSectionType.SETS -> item {
                            // Full-size, same as the Set Manager screen (SetsScreen.kt) — it
                            // renders sets via DeckListItem (tapOpensStudy = false,
                            // showManageSetsButton = true), not the smaller SetListItem the Decks
                            // screen's grid uses.
                            val focusedSetKey = (focusTarget as? PinnedFocusTarget.Set)?.let { "deck-${it.setId}" }
                            PinnedCarouselSection(
                                title = getText(R.string.pinned_sets),
                                items = pinnedSetsOnly,
                                key = { "deck-${it.deck.id}" },
                                itemWidth = 360.dp,
                                focusedKey = focusedSetKey
                            ) { summary ->
                                // Root deck first, this set last — a set's parentDeckId can point
                                // at another set (nested sets), not just a root deck, confirmed by
                                // SetsScreen.kt's own child-set lookup.
                                val ancestryChain = setAncestryChain(summary.deck, allDecks)
                                val setDisplayName = if (ancestryChain.size > 2) {
                                    "${ancestryChain.first()}...${ancestryChain.last()}"
                                } else {
                                    ancestryChain.joinToString(" -> ")
                                }
                                val setFullPathTooltip = if (ancestryChain.size > 2) ancestryChain.joinToString(" -> ") else null
                                DeckListItem(
                                    deck = summary,
                                    dimensions = dimensions,
                                    setsCount = allDecks.count { it.deck.parentDeckId == summary.deck.id },
                                    onStudy = { autoOpen ->
                                        val route = if (autoOpen != null) "studyModeSelection/${summary.deck.id}?autoOpen=$autoOpen" else "studyModeSelection/${summary.deck.id}"
                                        if (summary.totalCards > 0) navController.navigate(route)
                                    },
                                    onEdit = { navController.navigate(viewModel.deckEditRoute(summary.deck.id)) },
                                    onDelete = { showDeleteDeckDialog = summary },
                                    onTogglePin = { unpinDeckWithUndo(summary.deck) },
                                    onManageSets = { navController.navigate("setManager/${summary.deck.id}") },
                                    showManageSetsButton = true,
                                    tapOpensStudy = false,
                                    activeSession = sessionActions.latestFor(summary.deck.id),
                                    onResumeSession = { sessionActions.resume(it) },
                                    onRestartSession = { sessionActions.restart(it) },
                                    onCreateSession = { sessionActions.startNewSession(summary.deck.id) },
                                    displayName = setDisplayName,
                                    fullPathTooltip = setFullPathTooltip,
                                    selected = selection.isSelected("deck-${summary.deck.id}"),
                                    selectionMode = selection.inSelectionMode,
                                    onToggleSelect = { selection.toggle("deck-${summary.deck.id}") },
                                    onLongClick = { selection.enterWith("deck-${summary.deck.id}") },
                                    isKeyboardFocused = visibleFocusTarget == PinnedFocusTarget.Set(summary.deck.id)
                                )
                            }
                        }
                    }
                }
                item {
                    val focusedCardKey = (focusTarget as? PinnedFocusTarget.Card)?.let { "card-${it.cardId}" }
                    PinnedCarouselSection(
                        title = getText(R.string.pinned_cards),
                        items = sortedPinnedCards,
                        key = { "card-${it.id}" },
                        itemWidth = 320.dp,
                        focusedKey = focusedCardKey
                    ) { card ->
                        val cardDeckName = allDecks.find { it.cards.any { c -> c.id == card.id } }?.deck?.name ?: ""
                        Column {
                            if (cardDeckName.isNotBlank()) {
                                Text(
                                    cardDeckName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = dimensions.paddingSmall, bottom = 2.dp)
                                )
                            }
                            CardTile(
                                card = card,
                                cardNumber = 1,
                                totalCards = 1,
                                allTags = allTagDefinitions,
                                toEditorState = { it.toEditorState() },
                                onClick = { if (selection.inSelectionMode) selection.toggle("card-${card.id}") else viewingCard = card },
                                onEdit = { editingCard = card },
                                selected = selection.isSelected("card-${card.id}"),
                                onLongClick = { selection.enterWith("card-${card.id}") },
                                isKeyboardFocused = visibleFocusTarget == PinnedFocusTarget.Card(card.id)
                            )
                        }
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

    sessionForInfo?.let { session ->
        SessionInfoDialog(session = session, onDismiss = { sessionForInfo = null })
    }

    sessionToRename?.let { session ->
        RenameDialog(
            title = getText(R.string.rename_session_title),
            currentName = session.name,
            onDismiss = { sessionToRename = null },
            onConfirm = { newName -> sessionToRename = null; viewModel.renameSession(session, newName) }
        )
    }

    presetToRename?.let { preset ->
        RenameDialog(
            title = getText(R.string.rename_preset_title),
            currentName = preset.name,
            onDismiss = { presetToRename = null },
            onConfirm = { newName -> presetToRename = null; viewModel.renamePreset(preset, newName) }
        )
    }

    presetForChangeDeck?.let { preset ->
        val deck = allDecks.find { it.deck.id == preset.deckId }
        val setName = if (deck?.deck?.parentDeckId != null) deck.deck.name else null
        val deckName = if (deck?.deck?.parentDeckId != null) {
            allDecks.find { it.deck.id == deck.deck.parentDeckId }?.deck?.name ?: ""
        } else {
            deck?.deck?.name ?: ""
        }
        val titleText = preset.name?.takeIf { it.isNotBlank() } ?: run {
            if (!setName.isNullOrBlank()) {
                if (deckName.isNotBlank()) "$deckName · $setName" else setName
            } else {
                deckName
            }
        }
        net.ericclark.studiare.screens.Dialogs.ChangePresetDeckDialog(
            decks = allDecks,
            initialSelectedDeckId = preset.deckId,
            defaultPinName = titleText,
            onDismiss = { presetForChangeDeck = null },
            onStartSession = { newDeckId ->
                presetForChangeDeck = null
                allDecks.find { it.deck.id == newDeckId }?.let { newDeck ->
                    viewModel.startSessionFromPreset(preset, newDeck) {
                        navController.navigate(studyRouteFor(preset.sessionMode))
                    }
                }
            },
            onSave = { newDeckId -> presetForChangeDeck = null; viewModel.updatePresetDeck(preset, newDeckId) },
            onPinAsNew = { newDeckId, name -> presetForChangeDeck = null; viewModel.pinPresetWithNewDeck(preset, newDeckId, name) },
            onUnpin = { presetForChangeDeck = null; unpinPresetWithUndo(preset) }
        )
    }

    var showBackupExport by remember { mutableStateOf(false) }
    net.ericclark.studiare.screens.Dialogs.ExportDecksLauncher(show = showBackupExport, onDismiss = { showBackupExport = false }, viewModel = viewModel)

    showDeleteSessionDialog?.let { session ->
        ConfirmationDialog(
            title = getText(R.string.delete_session_title),
            text = getText(R.string.delete_session_desc),
            onConfirm = { viewModel.deleteSession(session); showDeleteSessionDialog = null },
            onDismiss = { showDeleteSessionDialog = null },
            onBackupData = { showBackupExport = true }
        )
    }

    showDeleteDeckDialog?.let { deckToDelete ->
        ConfirmationDialog(
            title = getText(R.string.delete_deck_question),
            text = androidx.compose.ui.res.stringResource(R.string.delete_deck_confirm, deckToDelete.deck.name),
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null) },
            confirmButtonText = getText(R.string.delete),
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
                showDeleteDeckDialog = null
            },
            onDismiss = { showDeleteDeckDialog = null },
            onBackupData = { showBackupExport = true }
        )
    }

    viewingCard?.let { card ->
        val tagLookup = remember(allTagDefinitions) { allTagDefinitions.associateBy { it.name } }
        net.ericclark.studiare.FullScreenCardViewerDialog(
            text = card.frontRichText ?: card.front,
            isRichText = card.frontRichText != null,
            notes = card.frontNotes,
            tags = card.tags.mapNotNull { tagLookup[it] },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onDismiss = { viewingCard = null },
            backText = card.backRichText ?: card.back,
            isBackRichText = card.backRichText != null,
            backNotes = card.backNotes
        )
    }

    editingCard?.let { card ->
        val deck = remember(card.id, allDecks) { allDecks.find { it.cards.any { c -> c.id == card.id } } }
        val editState = remember(card.id) { card.toEditorState() }
        val currentDeckTags = remember(deck?.cards) { deck?.cards?.flatMap { it.tags }?.toSet() ?: emptySet() }
        CompositionLocalProvider(net.ericclark.studiare.LocalCurrentDeckName provides deck?.deck?.name) {
        CardEditDialog(
            cardState = editState,
            cardNumber = 1,
            totalCards = 1,
            allTags = allTagDefinitions,
            currentDeckTags = currentDeckTags,
            tagNormalization = tagNormalization,
            onUpdateTags = { newTags -> editState.tags.value = newTags.toList() },
            onCreateTag = { name, color -> viewModel.saveTagDefinition(TagDefinition(name = name, color = color)) },
            onRenameTag = { tag, oldName ->
                viewModel.renameTag(tag, oldName)
                if (tag.name != oldName && oldName in editState.tags.value) {
                    editState.tags.value = editState.tags.value.map { if (it == oldName) tag.name else it }
                }
            },
            onDeleteTag = { tag -> viewModel.deleteTagDefinition(tag) },
            onSetTagNormalization = { viewModel.setTagNormalization(it) },
            mode = CardEditDialogMode.Edit(
                onSave = {
                    deck?.let { viewModel.saveSingleCard(it, cardDataFromState(editState)) }
                    editingCard = null
                },
                onDelete = {
                    deck?.let { d ->
                        val removed = viewModel.deleteCardsFromDeck(d, setOf(card.id))
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = getText(context, R.string.card_deleted),
                                actionLabel = getText(context, R.string.undo),
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restoreCardsToDeck(d, removed)
                            }
                        }
                    }
                    editingCard = null
                },
                onClone = {
                    deck?.let { viewModel.cloneCardsForSelection(it, setOf(card.id)) }
                    editingCard = null
                },
                onMove = {
                    showMoveDialogForCard = card
                    editingCard = null
                },
                onUseTemplate = {
                    showUseTemplateDialogForCard = card
                    editingCard = null
                },
                onClearData = {
                    showClearDataConfirmForCard = card
                }
            ),
            onCancel = { editingCard = null },
            normalizationType = deck?.deck?.normalizationType ?: NormalizationType.NONE,
            textCorrections = deck?.deck?.textCorrections ?: TextCorrectionSettings()
        )
        }
    }

    showClearDataConfirmForCard?.let { card ->
        ClearCardDataConfirmDialog(
            cardCount = 1,
            onDismiss = { showClearDataConfirmForCard = null },
            onConfirm = {
                viewModel.clearCardReviewData(setOf(card.id))
                showClearDataConfirmForCard = null
            }
        )
    }

    showMoveDialogForCard?.let { card ->
        val deck = remember(card.id, allDecks) { allDecks.find { it.cards.any { c -> c.id == card.id } } }
        net.ericclark.studiare.screens.Dialogs.MoveCardsDialog(
            decks = allDecks,
            onDismiss = { showMoveDialogForCard = null },
            onMoveToExisting = { toDeckId ->
                deck?.let { viewModel.moveCardsToDeck(listOf(card.toCardDataForSave()), fromDeckId = it.deck.id, toDeckId = toDeckId) }
                showMoveDialogForCard = null
            },
            onMoveToNewDeck = { name ->
                deck?.let { viewModel.moveCardsToNewDeck(listOf(card.toCardDataForSave()), fromDeckId = it.deck.id, newDeckName = name) {} }
                showMoveDialogForCard = null
            }
        )
    }

    showUseTemplateDialogForCard?.let { card ->
        val deck = remember(card.id, allDecks) { allDecks.find { it.cards.any { c -> c.id == card.id } } }
        net.ericclark.studiare.screens.Dialogs.UseTemplateDialog(
            templateSets = savedTemplateSets,
            onDismiss = { showUseTemplateDialogForCard = null },
            // Use Template's own Apply action stays on the dialog so the user can keep trying
            // different templates — only Close/dismiss and Open Template Editor leave it.
            onApply = { templateSet ->
                deck?.let { viewModel.applyTemplateToCards(it, setOf(card.id), templateSet) }
            },
            onOpenTemplateEditor = {
                showUseTemplateDialogForCard = null
                deck?.let { navController.navigate(viewModel.deckEditRoute(it.deck.id)) }
            },
            matchStatusFor = { templateSet -> templateSet.matchStatus(card.frontNotes, card.backNotes) }
        )
    }
}

/** Mirrors SimpleEditorScreen.kt's own local cardDataFrom() — duplicated rather than shared since
 * that one is a private function scoped to that screen's own blank-card-template defaults. */
private fun cardDataFromState(state: CardEditorState): CardDataForSave = CardDataForSave(
    id = state.id,
    front = state.front.value.trim(),
    frontRichText = state.frontRichTextInfo.value?.trim(),
    back = state.back.value.trim(),
    backRichText = state.backRichTextInfo.value?.trim(),
    frontNotes = state.frontNotes.value,
    backNotes = state.backNotes.value,
    difficulty = state.difficulty.value,
    isKnown = state.isKnown.value,
    reviewedCount = state.reviewedCount.value,
    gradedAttempts = state.gradedAttempts.value,
    incorrectAttempts = state.incorrectAttempts.value,
    reviewLogs = state.reviewLogs.value,
    absoluteDueDate = state.absoluteDueDate.value,
    tags = state.tags.value,
    isSuspended = state.isSuspended.value,
    flag = state.flag.value,
    isPinned = state.isPinned.value,
    createdAt = state.createdAt.value,
    updatedAt = System.currentTimeMillis()
)

/**
 * Walks a set's parent chain up to its ultimate root deck, returning the full chain of names —
 * root deck first, the set itself last. A set's `parentDeckId` can point at another set (nested
 * sets), not just a root deck, so this can't just read one level up. `visited` guards against a
 * corrupted/cyclic `parentDeckId` chain looping forever. Falls back to a single-element chain
 * (just the set's own name) if the parent chain is broken (a `parentDeckId` pointing at a deck
 * that no longer exists).
 */
private fun setAncestryChain(set: Deck, allDecks: List<DeckWithCards>): List<String> {
    val chain = mutableListOf(set.name)
    val visited = mutableSetOf(set.id)
    var currentParentId = set.parentDeckId
    while (currentParentId != null && currentParentId !in visited) {
        val parent = allDecks.find { it.deck.id == currentParentId }?.deck ?: break
        visited.add(parent.id)
        chain.add(0, parent.name)
        currentParentId = parent.parentDeckId
    }
    return chain
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

/**
 * One section of the Pinned screen: a [SectionHeader], a horizontally-scrolling [LazyRow] of
 * [itemContent] tiles, and (when there's more than one) a position-indicator dot row below it —
 * the same carousel-with-dots look [net.ericclark.studiare.screens.UI_Components.SessionTileCarousel]
 * uses for Study Hub's session tiles, generalized here over any item type so Decks/Sets/Cards/
 * Sessions/Presets can all share it instead of each reimplementing the indicator math. No-ops
 * (renders nothing, not even the header) when [items] is empty, so callers can call every section
 * unconditionally and let empty ones simply not appear.
 *
 * @param itemWidth Fixed width given to each item's wrapping [Box]. Pass `null` when the item
 * composable already sizes itself (e.g. [net.ericclark.studiare.screens.UI_Components.SetListItem],
 * which sets its own fixed width internally) — forcing a width on top of that would be redundant.
 */
@Composable
private fun <T> PinnedCarouselSection(
    title: String,
    items: List<T>,
    key: (T) -> Any,
    itemWidth: Dp? = null,
    focusedKey: Any? = null,
    itemContent: @Composable (T) -> Unit
) {
    if (items.isEmpty()) return
    val dimensions = LocalStudiareDimensions.current
    val reducedMotion = LocalReducedMotion.current

    SectionHeader(title)
    val listState = rememberLazyListState()
    LaunchedEffect(focusedKey, items) {
        val target = focusedKey ?: return@LaunchedEffect
        val idx = items.indexOfFirst { key(it) == target }
        if (idx >= 0) {
            val isVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == idx }
            if (!isVisible) {
                if (reducedMotion) listState.scrollToItem(idx)
                else listState.animateScrollToItem(idx)
            }
        }
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium),
        contentPadding = PaddingValues(horizontal = dimensions.paddingSmall)
    ) {
        itemsIndexed(items, key = { _, item -> key(item) }) { _, item ->
            if (itemWidth != null) {
                Box(modifier = Modifier.width(itemWidth)) { itemContent(item) }
            } else {
                itemContent(item)
            }
        }
    }

    if (items.size > 1) {
        val currentIndex by rememberCarouselIndicatorIndex(listState)

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = dimensions.paddingSmall),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.indices.forEach { index ->
                val isSelected = index == currentIndex
                val width by animateDpAsState(
                    targetValue = if (isSelected) 24.dp else 8.dp,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "dotWidth"
                )
                val color by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                    label = "dotColor"
                )

                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(width = width, height = 8.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}
