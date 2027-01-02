package net.ericclark.studiare.studymodes

import net.ericclark.studiare.withShortcut

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import net.ericclark.studiare.screens.UI_Components.FreeformSwipeNavigation
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import kotlinx.coroutines.launch
import net.ericclark.studiare.FlashcardViewModel
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.material3.RichText
import net.ericclark.studiare.*
import net.ericclark.studiare.data.CardSide
import net.ericclark.studiare.data.resolvePromptSide
import net.ericclark.studiare.data.SessionMode
import net.ericclark.studiare.data.asString
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import kotlin.math.absoluteValue
import net.ericclark.studiare.R
import net.ericclark.studiare.screens.Screens.EditCardDialog
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.screens.Screens.StudyCompletionScreen
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FreeformScreen(
    navController: NavController,
    viewModel: FlashcardViewModel
) {
    val dimensions = LocalStudiareDimensions.current
    val state = viewModel.studyState ?: return
    val mainContentReady = rememberMainContentReady()
    val cards = state.shuffledCards

    if (cards.isEmpty()) return

    val pagerState = rememberPagerState(
        initialPage = state.currentCardIndex,
        pageCount = { cards.size }
    )

    // Cards whose second side has been revealed (one-side-at-a-time view), keyed by page
    val revealed = remember { mutableStateMapOf<Int, Boolean>() }
    val revealKey = resolveShortcutKey(LocalShortcutRemaps.current, "freeform.reveal", Key.Spacebar)
    var showEditDialog by remember { mutableStateOf(false) }
    // Open by default (to Progress) on extended/desktop-sized displays, where the sheet docks
    // as a standard, always-visible panel rather than a dismissible modal.
    val isDesktopWidth = net.ericclark.studiare.LocalIsDesktopWidth.current
    var sheetTab by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(if (isDesktopWidth && viewModel.sessionSideSheetOpen.value) net.ericclark.studiare.screens.UI_Components.SessionSheetTab.PROGRESS else null)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    if (showEditDialog) {
        cards.getOrNull(pagerState.currentPage)?.let { card ->
            EditCardDialog(cardToEdit = card, viewModel = viewModel, onDismiss = { showEditDialog = false }, snackbarHostState = snackbarHostState)
        }
    }

    // Save progress transparently as the user swipes
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != state.currentCardIndex) {
            // Adjust to your actual progress update method if it's named differently
            viewModel.updateFreeformIndex(pagerState.currentPage)
        }
    }

    // Completing the session swaps the screen in place, like the other study modes (no route to navigate to)
    if (state.isComplete) {
        StudyCompletionScreen(navController = navController, viewModel = viewModel)
        return
    }

    Scaffold(
        modifier = Modifier.sessionCardContainerTransform(state.sessionId),
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.FREEFORM,
                title = { AdaptiveSessionTitle(state, suppressTimerPill = sheetTab != null && net.ericclark.studiare.LocalIsDesktopWidth.current) },
                onOpenSessionSheet = { sheetTab = if (sheetTab != null) null else it },
                navigationIcon = {
                    TooltipIconButton(description = getText(R.string.back), onClick = { viewModel.attemptLeaveStudySession { navController.popBackStack() } }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                    }
                },
                actions = {
                    // Learn-exclusive mode — always enabled, unlike the gated pencil in non-Learn modes.
                    TooltipIconButton(
                        description = getText(R.string.edit_card),
                        onClick = { showEditDialog = true },
                        modifier = Modifier.withShortcut(Key.E, "E") { showEditDialog = true }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = getText(R.string.edit_card))
                    }
                    TooltipIconButton(
                        description = getText(R.string.complete_session),
                        onClick = { viewModel.completeFreeformSession() },
                        modifier = Modifier.withShortcut(Key.C, "C") { viewModel.completeFreeformSession() }
                    ) {
                        Icon(Icons.Default.Check, contentDescription = getText(R.string.complete_session))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        net.ericclark.studiare.screens.UI_Components.SessionSheetHost(
            state = state,
            viewModel = viewModel,
            screenId = ShortcutScreen.FREEFORM,
            sheetTab = sheetTab,
            onTabChange = { sheetTab = it },
            onDismiss = { sheetTab = null },
            padding = padding
        ) { padding ->
        val focusRequester = remember { FocusRequester() }
        val coroutineScope = rememberCoroutineScope()

        AnimatedVisibility(
            visible = mainContentReady,
            enter = fadeIn(),
            exit = ExitTransition.None,
            modifier = Modifier.fillMaxSize()
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .autoFocusable(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.isAltPressed || event.isCtrlPressed || event.isMetaPressed) return@onPreviewKeyEvent false
                    val isRevealKey = event.key == revealKey
                    val isHandledKey = isRevealKey || event.key in listOf(
                        Key.DirectionLeft, Key.DirectionRight,
                        Key.DirectionUp, Key.DirectionDown
                    )

                    if (!isHandledKey) return@onPreviewKeyEvent false

                    if (event.type == KeyEventType.KeyUp) {
                        val isVerticalLayout = state.freeformLayoutVertical
                        val flipOnAxis = !state.freeformShowBothSides && (
                            (!isVerticalLayout && (event.key == Key.DirectionUp || event.key == Key.DirectionDown)) ||
                                (isVerticalLayout && (event.key == Key.DirectionLeft || event.key == Key.DirectionRight))
                            )
                        if (isRevealKey || flipOnAxis) {
                            // One-side view: Space or perpendicular arrows flip the current card, same as tapping it
                            val page = pagerState.currentPage
                            if (!state.freeformShowBothSides) revealed[page] = revealed[page] != true
                        } else when (event.key) {
                            Key.DirectionLeft, Key.DirectionUp -> {
                                if (pagerState.currentPage > 0) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                    }
                                }
                            }
                            Key.DirectionRight, Key.DirectionDown -> {
                                if (pagerState.currentPage < cards.size - 1) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                }
                            }
                        }
                    }
                    true // Consume handled keys to prevent unwanted scroll propagation
                }
        ) {
            // Optional Session Progress Indicator
            LinearProgressIndicator(
                progress = { if (cards.isNotEmpty()) (pagerState.currentPage + 1).toFloat() / cards.size else 0f },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary
            )

            // Reimplementation of M3 Uncontained Carousel supporting rapid swiping
            val isVertical = state.freeformLayoutVertical

            // With one side shown, a tap flips the card between its two sides. Moving between cards is left to
            // swiping or, with swipe navigation off, the previous/next buttons below.
            val onCardTap: (Int) -> Unit = { page ->
                if (!state.freeformShowBothSides) {
                    revealed[page] = revealed[page] != true
                }
            }

            val pageContent: @Composable (page: Int) -> Unit = { page ->
                // M3 Carousel effect calculation (scales adjacent items down slightly)
                val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                val absOffset = pageOffset.absoluteValue
                val scale = 1f - (0.15f * absOffset).coerceAtMost(0.15f)
                val alpha = 1f - (0.5f * absOffset).coerceAtMost(0.5f)

                val isFrontFirst = state.shuffledCards.getOrNull(page)?.let {
                    resolvePromptSide(state.quizPromptSide, it, state.resolvedAutoByDeckSide)
                } == CardSide.FRONT
                val firstSide = if (isFrontFirst) CardSide.FRONT else CardSide.BACK
                val secondSide = if (isFrontFirst) CardSide.BACK else CardSide.FRONT

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                        },
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (state.freeformShowBothSides) {
                        QuizCardContent(
                            state = state,
                            viewModel = viewModel,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            showNavigation = false,
                            showIndex = false,
                            overrideSide = firstSide,
                            overrideCardIndex = page,
                            completelyHideNav = true
                        )
                        QuizCardContent(
                            state = state,
                            viewModel = viewModel,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            showNavigation = false,
                            showIndex = false,
                            overrideSide = secondSide,
                            overrideCardIndex = page,
                            completelyHideNav = true
                        )
                    } else {
                        QuizCardContent(
                            state = state,
                            viewModel = viewModel,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            showNavigation = false,
                            showIndex = false,
                            overrideSide = if (revealed[page] == true) secondSide else firstSide,
                            overrideCardIndex = page,
                            completelyHideNav = true,
                            onTap = { onCardTap(page) },
                            swipeFlips = !isVertical
                        )
                    }
                }
            }

            if (isVertical) {
                VerticalPager(
                    state = pagerState,
                    userScrollEnabled = state.freeformSwipeNavigation != FreeformSwipeNavigation.BUTTON,
                    contentPadding = PaddingValues(vertical = 48.dp),
                    pageSpacing = 16.dp,
                    flingBehavior = PagerDefaults.flingBehavior(
                        state = pagerState,
                        pagerSnapDistance = PagerSnapDistance.atMost(10)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = dimensions.paddingLarge)
                ) { page ->
                    pageContent(page)
                }
            } else {
                // Reimplementation of M3 Uncontained Carousel supporting rapid swiping
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = state.freeformSwipeNavigation != FreeformSwipeNavigation.BUTTON,
                    contentPadding = PaddingValues(horizontal = 48.dp),
                    pageSpacing = 16.dp,
                    flingBehavior = PagerDefaults.flingBehavior(
                        state = pagerState,
                        pagerSnapDistance = PagerSnapDistance.atMost(10) // Enables fast multi-card swiping
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = dimensions.paddingSmall)
                ) { page ->
                    pageContent(page)
                }
            }
            if (!state.hideDifficultySelection) {
                cards.getOrNull(pagerState.currentPage)?.let { pageCard ->
                    var difficulty by remember(pageCard) { mutableStateOf(pageCard.difficulty) }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = dimensions.paddingMedium),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DifficultySlider(
                            label = getText(R.string.rate_difficulty),
                            difficulty = difficulty,
                            onDifficultyChange = {
                                difficulty = it
                                viewModel.updateCardDifficulty(pageCard, it)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(dimensions.spacingMedium))
                        Box(modifier = Modifier.padding(bottom = dimensions.paddingSmall)) {
                            MarkKnownButton(isKnown = pageCard.isKnown, onClick = { viewModel.toggleCardKnownStatus(pageCard) })
                        }
                    }
                }
            }
            if (state.freeformSwipeNavigation != FreeformSwipeNavigation.SWIPE) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(dimensions.spacingLarge, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = dimensions.paddingSmall)
                ) {
                    // Vertical layouts move up and down, so the arrows point that way too
                    val previousIcon = if (isVertical) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowLeft
                    val nextIcon = if (isVertical) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight
                    TooltipIconButton(
                        description = getText(R.string.previous_card),
                        colors = IconButtonDefaults.filledIconButtonColors(),
                        onClick = {
                            if (pagerState.currentPage > 0) coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                    ) { Icon(previousIcon, getText(R.string.previous_card)) }
                    TooltipIconButton(
                        description = getText(R.string.next_card),
                        colors = IconButtonDefaults.filledIconButtonColors(),
                        onClick = {
                            if (pagerState.currentPage < cards.size - 1) coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    ) { Icon(nextIcon, getText(R.string.next_card)) }
                }
            }
        }
        }
        }
    }
}

@Composable
fun FreeformSideDisplay(text: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        val state = rememberRichTextState()
        LaunchedEffect(text) {
            state.setHtml(text)
        }

        RichText(
            state = state,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}