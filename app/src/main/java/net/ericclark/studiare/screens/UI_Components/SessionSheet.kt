package net.ericclark.studiare.screens.UI_Components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.input.key.Key
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.hintBadge
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.CarouselDotsIndicator
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.KeyboardShortcutsContent
import net.ericclark.studiare.LocalIsDesktopWidth
import net.ericclark.studiare.DetailedTimedSessionCard
import net.ericclark.studiare.R
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.rememberMainContentReady
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import kotlin.math.roundToInt

/** Which tab of the study-session side sheet is showing, and the order they appear in. */
enum class SessionSheetTab { PROGRESS, MODE_OPTIONS, SHORTCUTS }

/** Every card in [SessionStatCarousel] shares this exact size, regardless of how little or much
 *  content it holds, so the carousel reads as one uniform row rather than cards jumping around in
 *  width/height as you swipe. */
private val StatCardWidth = 140.dp
private val StatCardHeight = 112.dp

/**
 * The single integration point a study-mode screen wraps its existing `Scaffold { padding -> ... }`
 * body in to get the side sheet: a *standard* (persistent, docked, no scrim) panel on desktop-
 * sized width, or a *modal* (overlay + scrim, dismissible) panel otherwise. Deliberately uses the
 * app's `LocalIsDesktopWidth` breakpoint (`DESKTOP_MIN_WIDTH_DP`), not the looser
 * `WindowWidthSizeClass.Expanded` check most other adaptive surfaces use — an unfolded foldable's
 * inner display can already qualify as Expanded while still being far too cramped to dock a
 * persistent panel in legibly, so a docked panel there looked awful; this panel needs the
 * stricter "is this actually desktop-sized" signal instead. [sheetTab] is `null` when the sheet is
 * closed, in which case [content] renders exactly as it did before this wrapper existed.
 */
@Composable
fun SessionSheetHost(
    state: StudyState,
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: SessionSheetTab?,
    onTabChange: (SessionSheetTab) -> Unit,
    onDismiss: () -> Unit,
    padding: PaddingValues,
    content: @Composable (PaddingValues) -> Unit
) {
    val isWideLayout = LocalIsDesktopWidth.current
    val sheetOnLeft = net.ericclark.studiare.LocalSideSheetOnLeft.current
    val outerFocusSuppressed = net.ericclark.studiare.LocalDockedSheetHasFocus.current
    val focusState = rememberDockedSideSheetFocusState(
        isWideLayout = isWideLayout,
        isOpen = sheetTab != null,
        sheetOnLeft = sheetOnLeft
    )

    net.ericclark.studiare.RegisterGlobalShortcutsKey {
        if (sheetTab == SessionSheetTab.SHORTCUTS) {
            onDismiss()
        } else {
            onTabChange(SessionSheetTab.SHORTCUTS)
            if (isWideLayout) focusState.requestFocus()
        }
    }

    // Persist docked (desktop-width) open/closed toggles across study sessions; modal overlays on
    // narrower widths stay ephemeral and never overwrite the docked preference.
    var previousSheetOpen by remember { mutableStateOf(sheetTab != null) }
    var previousIsWide by remember { mutableStateOf(isWideLayout) }
    LaunchedEffect(sheetTab, isWideLayout) {
        val isOpen = sheetTab != null
        if (isWideLayout && previousIsWide && isOpen != previousSheetOpen) {
            viewModel.setSessionSideSheetOpen(isOpen)
        }
        previousSheetOpen = isOpen
        previousIsWide = isWideLayout
    }

    if (isWideLayout) {
        // AnimatedVisibility's exit transition keeps composing its content for the duration of the
        // animation, even after `sheetTab` itself has already gone back to null - so without this,
        // the panel would vanish instantly (before the shrink/fade finishes) instead of animating
        // out. Remembering the last non-null tab keeps something valid to render throughout.
        var lastSheetTab by remember { mutableStateOf(sheetTab ?: SessionSheetTab.entries.first()) }
        LaunchedEffect(sheetTab) { sheetTab?.let { lastSheetTab = it } }
        val motionScheme = MaterialTheme.motionScheme
        // Seed from sheetTab != null so a docked sheet that opens by default on desktop enters
        // with the screen instead of animating sideways and resizing the main content mid-NavHost
        // transition; manual open/close toggles afterward still animate normally.
        val panelVisibleState = remember { MutableTransitionState(sheetTab != null) }
        panelVisibleState.targetState = sheetTab != null
        val mainContentReady = rememberMainContentReady()

        val panel: @Composable () -> Unit = {
            AnimatedVisibility(
                visibleState = panelVisibleState,
                enter = expandHorizontally(
                    animationSpec = motionScheme.defaultSpatialSpec(),
                    expandFrom = if (sheetOnLeft) Alignment.Start else Alignment.End
                ) + fadeIn(animationSpec = motionScheme.defaultEffectsSpec()),
                exit = shrinkHorizontally(
                    animationSpec = motionScheme.defaultSpatialSpec(),
                    shrinkTowards = if (sheetOnLeft) Alignment.Start else Alignment.End
                ) + fadeOut(animationSpec = motionScheme.fastEffectsSpec())
            ) {
                Row {
                    if (!sheetOnLeft) VerticalDivider()
                    SessionSheetPanel(
                        state = state,
                        viewModel = viewModel,
                        screenId = screenId,
                        sheetTab = lastSheetTab,
                        onTabChange = onTabChange,
                        onDismiss = onDismiss,
                        mainContentReady = mainContentReady,
                        autoFocusOnMount = focusState.autoFocusOnMount,
                        focusRequestTrigger = focusState.focusRequestTrigger,
                        onHasFocusChange = focusState.onPanelHasFocusChange,
                        focusHintLabel = focusState.focusSheetHintLabel,
                        showFocusHint = focusState.showFocusSheetHint
                    )
                    if (sheetOnLeft) VerticalDivider()
                }
            }
        }
        Row(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (sheetOnLeft) panel()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .hintBadge(
                        label = focusState.focusMainHintLabel,
                        showBadge = focusState.showFocusMainHint,
                        centerOnTarget = true
                    )
            ) {
                CompositionLocalProvider(net.ericclark.studiare.LocalDockedSheetHasFocus provides (outerFocusSuppressed || focusState.panelHasFocus)) {
                    content(PaddingValues(0.dp))
                }
            }
            if (!sheetOnLeft) panel()
        }
    } else {
        // Used to pause the plain elapsed-time clock too while this modal sheet was open - removed
        // for that clock specifically because the Progress tab's own live stopwatch lives inside
        // this very sheet: its tick loop has no way to know the clock was "paused" out from under
        // it, so it kept recomputing accumulated + (now - anchor) against a frozen anchor while the
        // sheet was open, visibly climbing on fake time, then snapping back down to the real (much
        // lower) value once the sheet closed and the anchor got rebased by resumeSessionClock. The
        // plain clock now just keeps running regardless of this sheet's open/closed state.
        //
        // The Timed Session countdown is different: pausing it while this modal covers the screen
        // is still wanted, but only when "pause outside session" is on - timedSessionRemainingSeconds
        // itself respects StudyState.timedSessionCountdownPaused while this is active, so unlike the
        // plain clock above, its own live display inside this same sheet correctly holds steady
        // instead of fake-ticking down during the pause.
        val shouldPauseTimedCountdown = state.timedSessionEnabled && state.timedSessionPauseOutsideSession
        val modalOpen = sheetTab != null
        DisposableEffect(modalOpen) {
            if (modalOpen && shouldPauseTimedCountdown) viewModel.pauseTimedSessionCountdown()
            onDispose { if (modalOpen && shouldPauseTimedCountdown) viewModel.resumeTimedSessionCountdown() }
        }
        CompositionLocalProvider(net.ericclark.studiare.LocalDockedSheetHasFocus provides (outerFocusSuppressed || modalOpen)) {
            content(padding)
        }
        if (sheetTab != null) {
            SessionSheetModal(state, viewModel, screenId, sheetTab, onTabChange, onDismiss, sheetOnLeft)
        }
    }
}

/** Compact/medium width: an edge-anchored overlay with a scrim, dismissible by tapping outside it. */
@Composable
private fun SessionSheetModal(
    state: StudyState,
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: SessionSheetTab,
    onTabChange: (SessionSheetTab) -> Unit,
    onDismiss: () -> Unit,
    sheetOnLeft: Boolean
) {
    val dimensions = LocalStudiareDimensions.current
    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        contentAlignment = if (sheetOnLeft) Alignment.CenterStart else Alignment.CenterEnd,
        enter = slideInHorizontally(initialOffsetX = { if (sheetOnLeft) -it else it }) + fadeIn(),
        exit = slideOutHorizontally(targetOffsetX = { if (sheetOnLeft) -it else it }) + fadeOut()
    ) {
        Surface(
            modifier = Modifier.fillMaxHeight().widthIn(max = 400.dp),
            shape = if (sheetOnLeft) {
                RoundedCornerShape(topEnd = dimensions.cornerRadiusLarge, bottomEnd = dimensions.cornerRadiusLarge)
            } else {
                RoundedCornerShape(topStart = dimensions.cornerRadiusLarge, bottomStart = dimensions.cornerRadiusLarge)
            },
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            SessionSheetBody(
                state = state,
                viewModel = viewModel,
                screenId = screenId,
                sheetTab = sheetTab,
                onTabChange = onTabChange,
                onClose = onDismiss,
                autoFocusOnMount = true,
                showSheetHints = true,
                // Same fix as ModalOptionsSheet/UniversalSearch: AnimatedDialog's own
                // decorFitsSystemWindows(false) fix makes the real inset available, but some
                // desktop/emulator environments still report captionBar as 0dp even then, so this
                // also guarantees a minimum top offset rather than trusting the inset alone.
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = net.ericclark.studiare.rememberDesktopSafeDialogTopPadding())
                    .padding(dimensions.paddingLarge)
            )
        }
    }
}

/** Expanded width: a persistent, docked panel (no scrim) meant to sit as the trailing item of a [Row]. */
@Composable
private fun SessionSheetPanel(
    state: StudyState,
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: SessionSheetTab,
    onTabChange: (SessionSheetTab) -> Unit,
    onDismiss: () -> Unit,
    mainContentReady: Boolean,
    autoFocusOnMount: Boolean,
    focusRequestTrigger: Int,
    onHasFocusChange: (Boolean) -> Unit,
    focusHintLabel: String,
    showFocusHint: Boolean
) {
    val dimensions = LocalStudiareDimensions.current
    var bodyHasFocus by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(380.dp)
            .hintBadge(label = focusHintLabel, showBadge = showFocusHint, centerOnTarget = true),
        color = MaterialTheme.colorScheme.surface
    ) {
        // Keeps the 380.dp docked Surface bounds stable from frame 1 while deferring the heavy
        // body composition until the NavHost transition settles in debug builds.
        AnimatedVisibility(
            visible = mainContentReady,
            enter = fadeIn(),
            exit = ExitTransition.None,
            modifier = Modifier.fillMaxSize()
        ) {
            SessionSheetBody(
                state = state,
                viewModel = viewModel,
                screenId = screenId,
                sheetTab = sheetTab,
                onTabChange = onTabChange,
                onClose = onDismiss,
                autoFocusOnMount = autoFocusOnMount,
                showSheetHints = bodyHasFocus,
                focusRequestTrigger = focusRequestTrigger,
                onHasFocusChange = { focused ->
                    bodyHasFocus = focused
                    onHasFocusChange(focused)
                },
                modifier = Modifier.fillMaxSize().padding(dimensions.paddingLarge)
            )
        }
    }
}

/** The header/tab row/tab body shared by both [SessionSheetModal] and [SessionSheetPanel]. */
@Composable
private fun SessionSheetBody(
    state: StudyState,
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: SessionSheetTab,
    onTabChange: (SessionSheetTab) -> Unit,
    onClose: () -> Unit,
    autoFocusOnMount: Boolean,
    showSheetHints: Boolean,
    focusRequestTrigger: Int = 0,
    onHasFocusChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    // Same check CustomTopAppBar used to gate its own standalone keyboard-shortcuts button on -
    // there's nothing useful to show in the Keyboard tab without a physical keyboard, so it's left
    // out of the tab row entirely rather than shown empty/irrelevant.
    val hasHardwareKeyboard = androidx.compose.ui.platform.LocalConfiguration.current.keyboard == android.content.res.Configuration.KEYBOARD_QWERTY
    val visibleTabs = remember(hasHardwareKeyboard) {
        if (hasHardwareKeyboard) SessionSheetTab.entries.toList() else SessionSheetTab.entries.filter { it != SessionSheetTab.SHORTCUTS }
    }
    // Covers a keyboard detaching while this sheet happens to be open on the now-hidden tab
    // (Chromebook/tablet with a detachable keyboard) - falls back to Progress instead of leaving
    // the tab row's selection pointed at a tab that's no longer there.
    LaunchedEffect(hasHardwareKeyboard, sheetTab) {
        if (!hasHardwareKeyboard && sheetTab == SessionSheetTab.SHORTCUTS) onTabChange(SessionSheetTab.PROGRESS)
    }

    val selectedTabIndex = visibleTabs.indexOf(sheetTab).coerceAtLeast(0)
    KeyboardFocusRingScope {
    Column(
        modifier = modifier.sideSheetKeyboardNav(
            tabCount = visibleTabs.size,
            selectedTabIndex = selectedTabIndex,
            onSelectTabIndex = { idx -> visibleTabs.getOrNull(idx)?.let(onTabChange) },
            onClose = onClose,
            autoFocusOnMount = autoFocusOnMount,
            focusRequestTrigger = focusRequestTrigger,
            onHasFocusChange = onHasFocusChange
        )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            // The mode's own name (e.g. "Flashcards", "Multiple Choice") rather than one generic
            // title shared across every study mode's sheet.
            Text(state.studyMode.asString(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TooltipIconButton(
                description = getText(R.string.close_capitalized),
                onClick = onClose,
                modifier = if (showSheetHints) Modifier.withShortcut(Key.Escape, "Esc") { onClose() } else Modifier
            ) {
                Icon(Icons.Default.Close, contentDescription = getText(R.string.close_capitalized))
            }
        }
        Spacer(Modifier.height(dimensions.spacingMedium))

        // ScrollableTabRow so a tab's content never wraps to a second line, but each tab is given
        // an explicit minimum width of (container width / tab count) so with few/short tabs they
        // still stretch to fill the row evenly instead of bunching up at the start; it only
        // actually scrolls once a tab's content needs more room than that even split provides.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tabMinWidth = with(LocalDensity.current) { (constraints.maxWidth / visibleTabs.size).toDp() }
            val tabKeyMap = listOf(Key.One, Key.Two, Key.Three)
            ScrollableTabRow(
                selectedTabIndex = visibleTabs.indexOf(sheetTab).coerceAtLeast(0),
                edgePadding = 0.dp
            ) {
                visibleTabs.forEachIndexed { tabIdx, tab ->
                    val (icon, label) = when (tab) {
                        SessionSheetTab.PROGRESS -> Icons.Default.Insights to getText(R.string.session_sheet_tab_progress)
                        SessionSheetTab.MODE_OPTIONS -> Icons.Default.Settings to getText(R.string.session_sheet_tab_options)
                        SessionSheetTab.SHORTCUTS -> Icons.Default.Keyboard to getText(R.string.session_sheet_tab_keyboard)
                    }
                    Tab(
                        selected = sheetTab == tab,
                        onClick = { onTabChange(tab) },
                        modifier = Modifier
                            .widthIn(min = tabMinWidth)
                            .let { m ->
                                // Only register 1-3 badges when the sheet is modal or holds focus so
                                // unfocused docked panels never collide with card difficulty ratings.
                                if (showSheetHints && tabIdx in tabKeyMap.indices) {
                                    m.withShortcut(tabKeyMap[tabIdx], "${tabIdx + 1}") { onTabChange(tab) }
                                } else m
                            }
                    ) {
                        SideSheetTabLabel(icon, label)
                    }
                }
            }
        }
        Spacer(Modifier.height(dimensions.spacingMedium))

        // M3 Expressive lateral tab transition: content slides in the direction of travel (toward
        // a later tab slides in from the right/exits to the left, toward an earlier one reverses
        // that), combined with a fade. Captured outside transitionSpec since that lambda isn't a
        // @Composable context; this app's own MotionScheme override (ui/theme/Motion.kt) collapses
        // both specs to a snap under reduced motion, so that's already respected here too.
        val motionScheme = MaterialTheme.motionScheme
        AnimatedContent(
            targetState = sheetTab,
            modifier = Modifier.weight(1f, fill = false),
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                (slideInHorizontally(animationSpec = motionScheme.defaultSpatialSpec()) { width -> if (forward) width else -width } +
                    fadeIn(animationSpec = motionScheme.defaultEffectsSpec()))
                    .togetherWith(
                        slideOutHorizontally(animationSpec = motionScheme.defaultSpatialSpec()) { width -> if (forward) -width else width } +
                            fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                    )
            },
            label = "sessionSheetTab"
        ) { tab ->
            if (tab == SessionSheetTab.PROGRESS) {
                // A LazyColumn, not a plain Column + verticalScroll: the expanded "show more" card
                // list used to be a second, fixed-height verticalScroll nested inside this tab's
                // own verticalScroll, which fought it for drag gestures. Folding the full card list
                // into this same LazyColumn's items removes the nested scrollable entirely (one
                // scroll container for the whole tab) and, as a bonus, only composes the rows
                // actually on screen instead of every card in the deck up front.
                var cardsExpanded by rememberSaveable(state.sessionId) { mutableStateOf(false) }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
                ) {
                    sessionProgressItems(state, viewModel, cardsExpanded) { cardsExpanded = it }
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    when (tab) {
                        SessionSheetTab.MODE_OPTIONS -> {
                            val snackbarHostState = remember { SnackbarHostState() }
                            Box {
                                SessionOptionsContent(
                                    category = state.currentCategory(),
                                    mode = state.studyMode,
                                    values = state.sessionOptions(),
                                    deckDefaultPromptSide = state.deckWithCards.deck.defaultPromptSide,
                                    viewModel = viewModel,
                                    snackbarHostState = snackbarHostState,
                                    onChange = { viewModel.updateSessionOptions(it) }
                                )
                                SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
                            }
                        }
                        // listMaxHeight set large: this tab's own scroll is this Column's
                        // verticalScroll above, not KeyboardShortcutsContent's internal cap (which
                        // exists for the standalone KeyboardShortcutsDialog, where there's no outer
                        // scroll to defer to).
                        SessionSheetTab.SHORTCUTS -> KeyboardShortcutsContent(
                            viewModel = viewModel,
                            currentScreen = screenId,
                            listMaxHeight = 2000.dp
                        )
                        SessionSheetTab.PROGRESS -> {} // handled above
                    }
                }
            }
        }
    }
    }
}

/** A tab's icon-then-label content — [Tab]'s own `text`+`icon` params stack them vertically
 *  (icon above text), which isn't what's wanted here, so this builds the leading-icon layout
 *  directly as the tab's plain content lambda instead. Shared with [StudyHubSheetHost]'s tab row. */
@Composable
internal fun SideSheetTabLabel(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        // Horizontal padding too, not just vertical - with no spacing between Tabs themselves in
        // the ScrollableTabRow, adjacent tabs' content otherwise touch edge-to-edge (confirmed on
        // a real sheet: one tab's label ran straight into the next tab's icon).
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(label, maxLines = 1)
    }
}

/** Modes with a single linear current/next card sequence — the only ones the previous/next/full
 *  card list section in [sessionProgressItems] makes sense for. Crossword/Memory/Matching/Word
 *  Search are grid/puzzle modes with no single "current card" to center that section on. */
private val linearCardSequenceModes = setOf(
    SessionMode.FLASHCARD, SessionMode.LIST, SessionMode.MULTIPLE_CHOICE, SessionMode.TYPING,
    SessionMode.ANAGRAM, SessionMode.HANGMAN, SessionMode.AUDIO, SessionMode.TYPING_SCORED, SessionMode.FREEFORM
)

/**
 * The Progress tab: a live timer, a card holding a centered ring chart (correct/incorrect/
 * completed/remaining, correct/incorrect left out entirely for an ungraded mode - see
 * [StudyState.isGraded]) with its legend below it, a swipeable carousel of small stat cards
 * ([SessionStatCarousel]: avg. time/card, deck size, known cards, first-try-vs-retried, FSRS next
 * review, mode-specific progress, a difficulty-breakdown bar chart), and — for modes with a linear
 * card sequence — the previous and next cards, expandable to the full session list. Every number
 * here comes from [StudyState]/[DeckWithCards] fields the app already tracks; nothing here is
 * invented (no streak/fastest-card stats — this app doesn't track those today).
 */
internal data class SessionRingProgress(
    val totalCount: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val completedCount: Int,
    val remainingCount: Int,
    val accuracyPercent: Int
)

/**
 * Computes the ring-chart counts for any [StudyState], accounting for non-linear puzzle/grid modes
 * (Crossword, Word Search, Memory, Matching) whose live progress is tracked in solved-word /
 * matched-pair collections rather than [StudyState.furthestCardIndex].
 */
internal fun computeSessionRingProgress(state: StudyState): SessionRingProgress {
    val isGraded = state.isGraded
    val (totalCount, reachedCount) = when (state.studyMode) {
        SessionMode.CROSSWORD -> {
            val total = if (state.crosswordWords.isNotEmpty()) state.crosswordWords.size else state.shuffledCards.size
            total to state.completedWordIds.size.coerceIn(0, total)
        }
        SessionMode.WORD_SEARCH -> {
            val total = if (state.wordSearchWords.isNotEmpty()) state.wordSearchWords.size else state.shuffledCards.size
            total to state.wordSearchFoundWordIds.size.coerceIn(0, total)
        }
        SessionMode.MEMORY -> {
            val total = state.shuffledCards.size
            total to state.successfullyMatchedPairs.distinct().size.coerceIn(0, total)
        }
        SessionMode.MATCHING -> {
            val total = state.shuffledCards.size
            val matched = (state.currentCardIndex + state.successfullyMatchedPairs.distinct().size).coerceIn(0, total)
            total to matched
        }
        else -> {
            val total = state.shuffledCards.size
            total to (state.furthestCardIndex + 1).coerceIn(0, total)
        }
    }

    val correctCount = if (isGraded) state.firstTryCorrectCount.coerceIn(0, totalCount) else 0
    val incorrectCount = if (isGraded) state.incorrectCardIds.size.coerceIn(0, (totalCount - correctCount).coerceAtLeast(0)) else 0
    val gradedCount = correctCount + incorrectCount
    val completedCount = (reachedCount - gradedCount).coerceAtLeast(0)
    val remainingCount = (totalCount - maxOf(reachedCount, gradedCount)).coerceAtLeast(0)
    val accuracyPercent = if (totalCount == 0) 0 else (correctCount.toFloat() / totalCount * 100).roundToInt()

    return SessionRingProgress(
        totalCount = totalCount,
        correctCount = correctCount,
        incorrectCount = incorrectCount,
        completedCount = completedCount,
        remainingCount = remainingCount,
        accuracyPercent = accuracyPercent
    )
}

fun LazyListScope.sessionProgressItems(state: StudyState, viewModel: FlashcardViewModel, cardsExpanded: Boolean, onCardsExpandedChange: (Boolean) -> Unit) {
    val attemptedCount = state.attemptedCardIds.size
    val isGraded = state.isGraded
    val ring = computeSessionRingProgress(state)
    val correctCount = ring.correctCount
    val incorrectCount = ring.incorrectCount
    val completedCount = ring.completedCount
    val remainingCount = ring.remainingCount
    val accuracyPercent = ring.accuracyPercent
    val avgSecondsPerCard = if (attemptedCount == 0) null else state.elapsedSeconds() / attemptedCount

    item { DetailedTimedSessionCard(state, viewModel) }

    item {
        val dimensions = LocalStudiareDimensions.current
        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            // surfaceContainerHighest, not ...High - the sheet itself is already surfaceContainerHigh
            // (plus its own tonal elevation), so matching that token here left this card visually
            // indistinguishable from its background; one step up the tonal ladder plus its own
            // elevation is what actually reads as a raised card sitting on top of the sheet.
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(dimensions.paddingLarge),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
            ) {
                SessionProgressRing(correctCount, incorrectCount, completedCount, remainingCount, accuracyPercent, isGraded)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                    if (isGraded) {
                        SessionLegendRow(MaterialTheme.colorScheme.primary, getText(R.string.session_sheet_correct), correctCount)
                        SessionLegendRow(MaterialTheme.colorScheme.error, getText(R.string.session_sheet_incorrect), incorrectCount)
                    }
                    SessionLegendRow(MaterialTheme.colorScheme.tertiary, getText(R.string.session_sheet_completed), completedCount)
                    SessionLegendRow(MaterialTheme.colorScheme.outlineVariant, getText(R.string.session_sheet_remaining), remainingCount)
                }
            }
        }
    }

    item { SessionStatCarousel(state, avgSecondsPerCard) }

    if (state.studyMode in linearCardSequenceModes) {
        sessionCardListItems(state, cardsExpanded, onCardsExpandedChange)
    }
}

/**
 * A swipeable row of small stat cards below the ring chart — same carousel-with-dots pattern
 * used for session tiles/presets ([CarouselDotsIndicator]). Every card here is derived purely
 * from [StudyState]/[DeckWithCards] fields the app already tracks; a card is left out entirely
 * when it wouldn't have anything meaningful to show (e.g. no FSRS card on a non-FSRS session).
 */
@Composable
private fun SessionStatCarousel(state: StudyState, avgSecondsPerCard: Long?) {
    val dimensions = LocalStudiareDimensions.current
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val deckCards = state.deckWithCards.cards
    val deckSize = deckCards.size

    val cards = buildList<@Composable () -> Unit> {
        if (avgSecondsPerCard != null) {
            add { SessionSimpleStatCard(getText(R.string.session_sheet_avg_time_per_card), formatCountdown(avgSecondsPerCard)) }
        }
        if (deckSize > 0) {
            add { SessionSimpleStatCard(getText(R.string.session_sheet_deck_size), "${state.shuffledCards.size} / $deckSize") }
            val knownCount = deckCards.count { it.isKnown }
            add { SessionSimpleStatCard(getText(R.string.session_sheet_known_in_deck), "$knownCount / $deckSize") }
        }
        if (state.allowMultipleGuesses && state.attemptedCardIds.isNotEmpty()) {
            add { SessionSimpleStatCard(getText(R.string.session_sheet_first_try), "${state.firstTryCorrectCount} / ${state.attemptedCardIds.size}") }
        }
        if (state.schedulingMode == SchedulingMode.FSRS) {
            add { SessionFsrsNextReviewCard(state) }
        }
        when (state.studyMode) {
            SessionMode.CROSSWORD -> if (state.crosswordWords.isNotEmpty()) {
                add { SessionSimpleStatCard(getText(R.string.session_sheet_words_solved), "${state.completedWordIds.size} / ${state.crosswordWords.size}") }
            }
            SessionMode.WORD_SEARCH -> if (state.wordSearchWords.isNotEmpty()) {
                add { SessionSimpleStatCard(getText(R.string.session_sheet_words_found), "${state.wordSearchFoundWordIds.size} / ${state.wordSearchWords.size}") }
            }
            SessionMode.MEMORY -> {
                val totalPairs = state.memoryActiveCardIds.size / 2
                if (totalPairs > 0) {
                    add { SessionSimpleStatCard(getText(R.string.session_sheet_pairs_matched), "${state.successfullyMatchedPairs.size} / $totalPairs") }
                }
            }
            SessionMode.HANGMAN -> add {
                SessionSimpleStatCard(getText(R.string.session_sheet_guesses_left), "${(state.hangmanMaxMistakes - state.hangmanMistakes).coerceAtLeast(0)}")
            }
            else -> {}
        }
        if (state.shuffledCards.isNotEmpty()) {
            add { SessionDifficultyBreakdownCard(state.shuffledCards) }
        }
    }

    if (cards.isEmpty()) return

    androidx.compose.foundation.lazy.LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        items(cards.size) { index -> cards[index]() }
    }
    if (cards.size > 1) {
        CarouselDotsIndicator(cards.size, listState, Modifier.padding(top = dimensions.spacingSmall))
    }
}

@Composable
private fun SessionSimpleStatCard(label: String, value: String) {
    val dimensions = LocalStudiareDimensions.current
    Surface(
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.width(StatCardWidth).height(StatCardHeight)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(dimensions.paddingMedium),
            verticalArrangement = Arrangement.Center
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 1)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 2)
        }
    }
}

/** The per-rating "if you tap this, here's your next review" preview already shown under the
 *  grading buttons ([state.nextIntervals], keyed 1-4 Again/Hard/Good/Easy) — surfaced here too so
 *  it doesn't require flipping the card to see. */
@Composable
private fun SessionFsrsNextReviewCard(state: StudyState) {
    val dimensions = LocalStudiareDimensions.current
    val onColor = MaterialTheme.colorScheme.onSecondaryContainer
    Surface(
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.width(StatCardWidth).height(StatCardHeight)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(dimensions.paddingMedium),
            verticalArrangement = Arrangement.Center
        ) {
            Text(getText(R.string.session_sheet_next_review), style = MaterialTheme.typography.bodySmall, color = onColor)
            Spacer(Modifier.height(4.dp))
            listOf(
                1 to R.string.rating_again, 2 to R.string.rating_hard,
                3 to R.string.rating_good, 4 to R.string.rating_easy
            ).forEach { (rating, labelRes) ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(getText(labelRes), style = MaterialTheme.typography.labelSmall, color = onColor)
                    Text(state.nextIntervals[rating] ?: "–", style = MaterialTheme.typography.labelSmall, color = onColor)
                }
            }
        }
    }
}

/** Bar graph of this session's cards by [DifficultySetting] (1-5). */
@Composable
private fun SessionDifficultyBreakdownCard(cards: List<Card>) {
    val dimensions = LocalStudiareDimensions.current
    val onColor = MaterialTheme.colorScheme.onSecondaryContainer
    val barColor = MaterialTheme.colorScheme.primary
    val counts = DifficultySetting.entries.map { d -> cards.count { it.difficulty == d } }
    val maxCount = (counts.maxOrNull() ?: 0).coerceAtLeast(1)

    Surface(
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.width(StatCardWidth).height(StatCardHeight)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(dimensions.paddingMedium),
            verticalArrangement = Arrangement.Center
        ) {
            Text(getText(R.string.session_sheet_difficulty_breakdown), style = MaterialTheme.typography.bodySmall, color = onColor)
            Spacer(Modifier.height(dimensions.spacingSmall))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().height(36.dp)
            ) {
                counts.forEach { count ->
                    Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                        val barHeight = if (count == 0) 0.dp else 6.dp + (30.dp * (count.toFloat() / maxCount))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(barHeight)
                                .background(barColor, RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                DifficultySetting.entries.forEach { d ->
                    Text(
                        "${d.value}",
                        style = MaterialTheme.typography.labelSmall,
                        color = onColor,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionProgressRing(
    correctCount: Int,
    incorrectCount: Int,
    completedCount: Int,
    remainingCount: Int,
    accuracyPercent: Int,
    isGraded: Boolean
) {
    val total = correctCount + incorrectCount + completedCount + remainingCount
    val correctColor = MaterialTheme.colorScheme.primary
    val incorrectColor = MaterialTheme.colorScheme.error
    val completedColor = MaterialTheme.colorScheme.tertiary
    // Not surfaceVariant - the ring now sits inside a surfaceContainerHighest card (see
    // sessionProgressItems), and that tone is too close to surfaceVariant to read as a ring
    // segment at all; outlineVariant is designed to stay visible against container surfaces.
    val remainingColor = MaterialTheme.colorScheme.outlineVariant
    val textColor = MaterialTheme.colorScheme.onSurface
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val primaryStyle = MaterialTheme.typography.headlineSmall
    val labelStyle = MaterialTheme.typography.labelMedium
    // Computed here (composable context) rather than inside the Canvas draw lambda below, which
    // is a plain DrawScope.() -> Unit and cannot call @Composable functions like getText(). An
    // accuracy percentage is meaningless without grading, so an ungraded session shows how much
    // of the deck has been completed instead.
    val primaryText = if (isGraded) "$accuracyPercent%" else "$completedCount/${total.coerceAtLeast(1)}"
    val primaryLabel = if (isGraded) getText(R.string.session_sheet_accuracy) else getText(R.string.session_sheet_completed)

    Box(modifier = Modifier.size(160.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 20.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            if (total <= 0) {
                drawArc(remainingColor, 0f, 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokeWidth))
            } else {
                var startAngle = -90f
                listOf(
                    correctCount to correctColor, incorrectCount to incorrectColor,
                    completedCount to completedColor, remainingCount to remainingColor
                ).forEach { (count, color) ->
                    val sweep = 360f * count / total
                    if (sweep > 0f) {
                        drawArc(color, startAngle, sweep, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokeWidth))
                        startAngle += sweep
                    }
                }
            }
            val primaryLayout = textMeasurer.measure(primaryText, primaryStyle)
            drawText(
                textLayoutResult = primaryLayout,
                color = textColor,
                topLeft = Offset(center.x - primaryLayout.size.width / 2f, center.y - primaryLayout.size.height)
            )
            val labelLayout = textMeasurer.measure(primaryLabel, labelStyle)
            drawText(
                textLayoutResult = labelLayout,
                color = labelColor,
                topLeft = Offset(center.x - labelLayout.size.width / 2f, center.y + 4.dp.toPx())
            )
        }
    }
}

@Composable
private fun SessionLegendRow(color: Color, label: String, count: Int) {
    val dimensions = LocalStudiareDimensions.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
        Box(modifier = Modifier.size(10.dp).background(color, RoundedCornerShape(5.dp)))
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text("$count", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The collapsed previous/next preview, or (once expanded) the full session list - items in the
 * same [LazyListScope] the rest of [sessionProgressItems] feeds, rather than a second scrollable
 * nested inside the Progress tab's own list (which used to fight it for drag gestures). Expanding
 * no longer grows a capped inner box - the whole tab just gets longer, with one scroll container
 * for the entire thing.
 */
fun LazyListScope.sessionCardListItems(state: StudyState, expanded: Boolean, onExpandedChange: (Boolean) -> Unit) {
    val cards = state.shuffledCards
    val currentIndex = state.currentCardIndex

    fun answerFor(card: Card): String {
        val promptSide = resolvePromptSide(state.quizPromptSide, card, state.resolvedAutoByDeckSide)
        return if (promptSide == CardSide.FRONT) card.back else card.front
    }
    fun promptFor(card: Card): String {
        val promptSide = resolvePromptSide(state.quizPromptSide, card, state.resolvedAutoByDeckSide)
        return if (promptSide == CardSide.FRONT) card.front else card.back
    }

    if (!expanded) {
        val previousCard = cards.getOrNull(currentIndex - 1)
        val nextCard = cards.getOrNull(currentIndex + 1)
        if (previousCard != null) {
            item {
                SessionCardRow(
                    label = getText(R.string.session_sheet_previous_card),
                    cardNumber = currentIndex, // currentIndex is itself 1-based for the previous card (0-based index - 1 + 1)
                    totalCount = cards.size,
                    prompt = promptFor(previousCard),
                    answer = answerFor(previousCard),
                    isCorrect = if (state.isGraded) previousCard.id !in state.incorrectCardIds else null
                )
            }
        }
        if (nextCard != null) {
            item {
                SessionCardRow(
                    label = getText(R.string.session_sheet_next_card),
                    cardNumber = currentIndex + 2, // 0-based index + 1 + 1
                    totalCount = cards.size,
                    prompt = promptFor(nextCard),
                    answer = null,
                    isCorrect = null
                )
            }
        }
        if (previousCard != null || nextCard != null) {
            item {
                TextButton(onClick = { onExpandedChange(true) }) { Text(getText(R.string.session_sheet_show_more)) }
            }
        }
    } else {
        item {
            TextButton(onClick = { onExpandedChange(false) }) { Text(getText(R.string.session_sheet_show_less)) }
        }
        // furthestCardIndex is the farthest point ever reached, independent of grading - an
        // ungraded mode (plain Flashcard Learn/Practice, etc.) never populates attemptedCardIds at
        // all, so gating "show the answer" on attempted alone hid it for every completed card
        // there. A card counts as completed once you've passed it, whichever got you there -
        // grading or just navigating forward.
        val reachedIndex = maxOf(currentIndex, state.furthestCardIndex)
        items(cards.size, key = { index -> cards[index].id }) { index ->
            val card = cards[index]
            val attempted = card.id in state.attemptedCardIds
            val isCurrent = index == currentIndex
            val completed = !isCurrent && (attempted || index <= reachedIndex)
            SessionCardRow(
                label = null,
                cardNumber = index + 1,
                totalCount = cards.size,
                prompt = promptFor(card),
                answer = if (completed) answerFor(card) else null,
                isCorrect = if (attempted && state.isGraded) card.id !in state.incorrectCardIds else null,
                highlighted = isCurrent
            )
        }
    }
}

@Composable
private fun SessionCardRow(
    label: String?,
    cardNumber: Int,
    totalCount: Int,
    prompt: String,
    answer: String?,
    isCorrect: Boolean?,
    highlighted: Boolean = false
) {
    val dimensions = LocalStudiareDimensions.current
    Card(
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = dimensions.paddingMedium, vertical = dimensions.spacingSmall)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (label != null) {
                        Text(
                            label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isCorrect != null) {
                        Text(
                            if (isCorrect) "✓" else "✕",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
                Text(
                    stringResource(R.string.card_index_of_total, cardNumber, totalCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(prompt, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            if (answer != null) {
                Text(answer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}
