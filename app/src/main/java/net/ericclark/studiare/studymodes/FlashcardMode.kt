package net.ericclark.studiare.studymodes

import net.ericclark.studiare.withShortcut

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.ericclark.studiare.*
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.draw.scale
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import net.ericclark.studiare.screens.Screens.EditCardDialog
import net.ericclark.studiare.screens.Screens.StudyCompletionScreen
import androidx.compose.runtime.saveable.rememberSaveable
import net.ericclark.studiare.screens.UI_Components.SessionSheetHost
import net.ericclark.studiare.screens.UI_Components.SessionSheetTab

/**
 * The main screen for the Flashcard study mode.
 * @param navController The NavController for navigating back.
 * @param viewModel The ViewModel providing the study state.
 */
@Composable
fun FlashcardScreen(
    navController: NavController,
    viewModel: FlashcardViewModel
) {
    val state = viewModel.studyState ?: return
    // Defensive: a session should never be created with zero cards (startStudySession's own
    // guard toasts and refuses to create one), but if one somehow reaches this screen anyway,
    // bail out instead of indexing into an empty shuffledCards below and crashing.
    if (state.shuffledCards.isEmpty()) {
        LaunchedEffect(state.sessionId) {
            viewModel.endStudySession()
            navController.popBackStack()
        }
        return
    }
    val mainContentReady = rememberMainContentReady()
    var showEditDialog by remember { mutableStateOf(false) }
    // Open by default (to Progress) on extended/desktop-sized displays, where the sheet docks as
    // a standard, always-visible panel rather than a dismissible modal.
    val isDesktopWidth = net.ericclark.studiare.LocalIsDesktopWidth.current
    var sheetTab by rememberSaveable { mutableStateOf(if (isDesktopWidth && viewModel.sessionSideSheetOpen.value) SessionSheetTab.PROGRESS else null) }

    ApplyAutoAdvance(state, viewModel)

    // Auto-flip: after the chosen number of seconds on the first side, the card flips by itself.
    LaunchedEffect(state.currentCardIndex, state.showFront, state.flashcardAutoFlip, state.flashcardAutoFlipSeconds) {
        if (state.flashcardAutoFlip && state.showFront) {
            kotlinx.coroutines.delay(state.flashcardAutoFlipSeconds * 1000L)
            viewModel.flipCard()
        }
    }
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val snackbarHostState = remember { SnackbarHostState() }

    if (showEditDialog) {
        val currentCard = state.shuffledCards.getOrNull(state.currentCardIndex)
        if (currentCard != null) {
            EditCardDialog(
                cardToEdit = currentCard,
                viewModel = viewModel,
                onDismiss = { showEditDialog = false },
                snackbarHostState = snackbarHostState
            )
        }
    }

    // Navigate to completion screen when the session is over
    if (state.isComplete) {
        StudyCompletionScreen(
            navController = navController,
            viewModel = viewModel
        )
        return
    }

    Scaffold(
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.FLASHCARD,
                title = { AdaptiveSessionTitle(state, suppressTimerPill = sheetTab != null && net.ericclark.studiare.LocalIsDesktopWidth.current) },
                onOpenSessionSheet = { sheetTab = if (sheetTab != null) null else it },
                navigationIcon = {
                    TooltipIconButton(description = getText(R.string.back), onClick = {
                        viewModel.attemptLeaveStudySession {
                            viewModel.endStudySession()
                            navController.popBackStack()
                        }
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back)) }
                },
                actions = {
                    // Button to flip the front and back
                    // Flashcard is the one mode shared between Learn and Practice/Quiz/Guided — always
                    // enabled in Learn, gated on the card having been flipped/revealed everywhere else.
                    val canEditCard = state.currentCategory() == StudyCategory.LEARN ||
                        state.isCardRevealed || state.currentCardIndex < state.furthestCardIndex
                    TooltipIconButton(
                        description = getText(R.string.edit_card),
                        onClick = { showEditDialog = true },
                        enabled = canEditCard,
                        modifier = if (canEditCard) {
                            Modifier.withShortcut(Key.E, "E") { showEditDialog = true }
                        } else Modifier
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = getText(R.string.edit_card))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        SessionSheetHost(
            state = state,
            viewModel = viewModel,
            screenId = ShortcutScreen.FLASHCARD,
            sheetTab = sheetTab,
            onTabChange = { sheetTab = it },
            onDismiss = { sheetTab = null },
            padding = padding
        ) { padding ->
        val focusRequester = remember { FocusRequester() }

        val currentCard = state.shuffledCards.getOrNull(state.currentCardIndex)

        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .autoFocusable(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.isAltPressed || event.isCtrlPressed || event.isMetaPressed) return@onPreviewKeyEvent false
                    val isHandledKey = event.key == Key.Spacebar || event.key == Key.Enter || event.key == Key.NumPadEnter ||
                            event.key == Key.DirectionLeft || event.key == Key.DirectionRight ||
                            event.key == Key.DirectionUp || event.key == Key.DirectionDown ||
                            event.key == Key.K || event.key == Key.U ||
                            event.key == Key.One || event.key == Key.Two || event.key == Key.Three || event.key == Key.Four || event.key == Key.Five ||
                            event.key == Key.NumPad1 || event.key == Key.NumPad2 || event.key == Key.NumPad3 || event.key == Key.NumPad4 || event.key == Key.NumPad5

                    if (!isHandledKey) return@onPreviewKeyEvent false

                    if (event.type == KeyEventType.KeyUp) {
                        when (event.key) {
                            Key.Spacebar, Key.Enter, Key.NumPadEnter -> {
                                val isAnswered = currentCard != null && state.attemptedCardIds.contains(currentCard.id)
                                val showNext = state.isCardRevealed || isAnswered
                                if (showNext) viewModel.nextCard() else viewModel.flipCard()
                            }
                            Key.DirectionUp, Key.DirectionDown -> viewModel.flipCard()
                            Key.DirectionLeft -> viewModel.previousCard()
                            Key.DirectionRight -> viewModel.nextCard()
                            Key.K, Key.U -> currentCard?.let { viewModel.toggleCardKnownStatus(it) }
                            Key.One, Key.NumPad1 -> {
                                if (state.schedulingMode == SchedulingMode.FSRS && state.isCardRevealed) {
                                    viewModel.submitFsrsGrade(1)
                                } else if (currentCard != null) {
                                    viewModel.updateCardDifficulty(currentCard, DifficultySetting.ONE)
                                }
                            }
                            Key.Two, Key.NumPad2 -> {
                                if (state.schedulingMode == SchedulingMode.FSRS && state.isCardRevealed) {
                                    viewModel.submitFsrsGrade(2)
                                } else if (currentCard != null) {
                                    viewModel.updateCardDifficulty(currentCard, DifficultySetting.TWO)
                                }
                            }
                            Key.Three, Key.NumPad3 -> {
                                if (state.schedulingMode == SchedulingMode.FSRS && state.isCardRevealed) {
                                    viewModel.submitFsrsGrade(3)
                                } else if (currentCard != null) {
                                    viewModel.updateCardDifficulty(currentCard, DifficultySetting.THREE)
                                }
                            }
                            Key.Four, Key.NumPad4 -> {
                                if (state.schedulingMode == SchedulingMode.FSRS && state.isCardRevealed) {
                                    viewModel.submitFsrsGrade(4)
                                } else if (currentCard != null) {
                                    viewModel.updateCardDifficulty(currentCard, DifficultySetting.FOUR)
                                }
                            }
                            Key.Five, Key.NumPad5 -> {
                                if (state.schedulingMode != SchedulingMode.FSRS && currentCard != null) {
                                    viewModel.updateCardDifficulty(currentCard, DifficultySetting.FIVE)
                                }
                            }
                        }
                    }
                    true // Consume both KeyDown and KeyUp events so Spacebar doesn't scroll the screen
                }
        ) {
            // Gated on mainContentReady so this screen's first composition happens after, not
            // during, the NavHost transition into it — a plain fade covers its otherwise-abrupt
            // appearance. DEBUG-only; see rememberMainContentReady's own doc comment for why.
            AnimatedVisibility(
                visible = mainContentReady,
                enter = fadeIn(),
                exit = ExitTransition.None,
                modifier = Modifier.fillMaxSize()
            ) {
                // Use different layouts for portrait and landscape orientations
                if (windowWidthSizeClass != WindowWidthSizeClass.Compact) {
                    LandscapeFlashcardLayout(state = state, viewModel = viewModel)
                } else {
                    PortraitFlashcardLayout(state = state, viewModel = viewModel)
                }
            }
        }
        }
    }
}

/**
 * The portrait layout for the Flashcard study screen.
 * @param state The current study state.
 * @param viewModel The ViewModel providing business logic.
 */
@Composable
fun PortraitFlashcardLayout(state: StudyState, viewModel: FlashcardViewModel) {
    val dimensions = LocalStudiareDimensions.current
    val card = state.shuffledCards[state.currentCardIndex]
    var difficulty by remember(card) { mutableStateOf(card.difficulty) }

    val allTags by viewModel.tags.collectAsState()
    val cardTags = remember(card.tags, allTags) {
        allTags.filter { it.name in card.tags }
    }

    val shownFlipped = flashcardShownFlipped(state, card)
    val frontText = if (shownFlipped) card.backRichText?.takeIf { it.isNotBlank() } ?: card.back else card.frontRichText?.takeIf { it.isNotBlank() } ?: card.front
    val frontNotes = if (shownFlipped) card.backNotes else card.frontNotes
    val backText = if (shownFlipped) card.frontRichText?.takeIf { it.isNotBlank() } ?: card.front else card.backRichText?.takeIf { it.isNotBlank() } ?: card.back
    val backNotes = if (shownFlipped) card.frontNotes else card.backNotes

    val cardColor = if (state.showFront) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val textColor = if (state.showFront) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dimensions.paddingMedium)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {

            CommonFlashcard(
                frontText = frontText,
                isFrontRichText = card.frontRichText?.isNotBlank() == true,
                frontNotes = frontNotes,
                backText = backText,
                isBackRichText = card.backRichText?.isNotBlank() == true,
                backNotes = backNotes,
                isFlipped = !state.showFront,
                onFlip = { viewModel.flipCard() },
                doubleTapToFlip = state.flashcardDoubleTapToFlip,
                showBackNavigation = state.currentCardIndex != 0,
                showFrontNavigation = (state.currentCardIndex < state.furthestCardIndex) || (state.currentCardIndex != state.shuffledCards.size -1 && state.isCardRevealed),
                onPrevious = { viewModel.previousCard() },
                // Only show Next arrow if it's NOT a graded session (graded requires button press)
                onNext = { viewModel.nextCard() },
                tags = cardTags, // Optional: Pass tags if you want them displayed
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.6f),
                cardIndex = state.currentCardIndex,
                totalCards = state.shuffledCards.size,
                sessionId = state.sessionId,
                showIndex = !state.continuousSession
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            // Difficulty slider — never shown in Guided (FSRS grading replaces it), hidden entirely
            // when the user's turned the option off, and otherwise only once the card's been flipped.
            if (state.schedulingMode != SchedulingMode.FSRS && !state.hideDifficultySelection && state.isCardRevealed) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DifficultySlider(
                    label = getText(R.string.rate_difficulty),
                    difficulty = difficulty,
                    onDifficultyChange = {
                        difficulty = it
                        viewModel.updateCardDifficulty(card, it)
                    },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(dimensions.spacingMedium))

                Box(
                    modifier = Modifier
                        .padding(bottom = dimensions.paddingSmall)
                        .withShortcut(Key.K, "K") { viewModel.toggleCardKnownStatus(card) }
                ) {
                    MarkKnownButton(
                        isKnown = card.isKnown,
                        onClick = { viewModel.toggleCardKnownStatus(card) }
                    )
                }
            }
            }
            Spacer(Modifier.height(dimensions.spacingMedium))
            // Unified Button Logic Component
            FlashcardActionButtons(state = state, viewModel = viewModel)
        }
    }
}

/**
 * The landscape layout for the Flashcard study screen.
 * @param state The current study state.
 * @param viewModel The ViewModel providing business logic.
 */
@Composable
fun LandscapeFlashcardLayout(state: StudyState, viewModel: FlashcardViewModel) {
    val dimensions = LocalStudiareDimensions.current
    val card = state.shuffledCards[state.currentCardIndex]
    var difficulty by remember(card) { mutableStateOf(card.difficulty) }

    val allTags by viewModel.tags.collectAsState()
    val cardTags = remember(card.tags, allTags) {
        allTags.filter { it.name in card.tags }
    }

    val shownFlipped = flashcardShownFlipped(state, card)
    val frontText = if (shownFlipped) card.backRichText?.takeIf { it.isNotBlank() } ?: card.back else card.frontRichText?.takeIf { it.isNotBlank() } ?: card.front
    val frontNotes = if (shownFlipped) card.backNotes else card.frontNotes
    val backText = if (shownFlipped) card.frontRichText?.takeIf { it.isNotBlank() } ?: card.front else card.backRichText?.takeIf { it.isNotBlank() } ?: card.back
    val backNotes = if (shownFlipped) card.frontNotes else card.backNotes

    // Set card color based on which side is showing
    val cardColor = if (state.showFront) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val textColor = if (state.showFront) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer

    Row(modifier = Modifier.fillMaxSize().padding(dimensions.paddingMedium)) {
        // Left column for the flashcard
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CommonFlashcard(
                frontText = frontText,
                isFrontRichText = card.frontRichText?.isNotBlank() == true,
                frontNotes = frontNotes,
                backText = backText,
                isBackRichText = card.backRichText?.isNotBlank() == true,
                backNotes = backNotes,
                isFlipped = !state.showFront,
                onFlip = { viewModel.flipCard() },
                doubleTapToFlip = state.flashcardDoubleTapToFlip,
                showBackNavigation = state.currentCardIndex != 0,
                showFrontNavigation = (state.currentCardIndex < state.furthestCardIndex) || (state.currentCardIndex != state.shuffledCards.size -1 && state.isCardRevealed),
                onPrevious = { viewModel.previousCard() },
                // Only show Next arrow if it's NOT a graded session (graded requires button press)
                onNext = { viewModel.nextCard() },
                tags = cardTags, // Optional: Pass tags if you want them displayed
                modifier = Modifier.fillMaxWidth(),
                cardIndex = state.currentCardIndex,
                totalCards = state.shuffledCards.size,
                sessionId = state.sessionId,
                showIndex = !state.continuousSession
            )
        }



        Spacer(Modifier.width(dimensions.spacingLarge))

        // Right column for controls — anchored to the bottom so the flip/next button sits at the
        // panel's bottom edge, with the difficulty slider and mark-known button loading directly
        // above it rather than the whole group floating centered in the panel.
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom
        ) {
            if (state.schedulingMode != SchedulingMode.FSRS && !state.hideDifficultySelection && state.isCardRevealed) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DifficultySlider(
                    label = getText(R.string.rate_difficulty),
                    difficulty = difficulty,
                    onDifficultyChange = {
                        difficulty = it
                        viewModel.updateCardDifficulty(card, it)
                    },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(dimensions.spacingMedium))
                Box(
                    modifier = Modifier
                        .padding(bottom = dimensions.paddingSmall)
                        .withShortcut(Key.K, "K") { viewModel.toggleCardKnownStatus(card) }
                ) {
                    MarkKnownButton(
                        isKnown = card.isKnown,
                        onClick = { viewModel.toggleCardKnownStatus(card) }
                    )
                }
            }
            }
            Spacer(Modifier.height(dimensions.spacingMedium))

            // Unified Button Logic Component
            FlashcardActionButtons(state = state, viewModel = viewModel)
        }
    }
}

@Composable
fun FlashcardActionButtons(
    state: StudyState,
    viewModel: FlashcardViewModel,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    val scope = rememberCoroutineScope()
    var processingClick by remember { mutableStateOf(false) }

    // Reset processing state when card changes
    LaunchedEffect(state.currentCardIndex) {
        processingClick = false
    }

    val card = state.shuffledCards.getOrNull(state.currentCardIndex)
    val isAnswered = card != null && state.attemptedCardIds.contains(card.id)

    val targetMode = when {
        isAnswered -> "STANDARD"
        state.schedulingMode == SchedulingMode.FSRS && state.isCardRevealed -> "FSRS"
        state.isGraded && !state.showFront -> "GRADED"
        else -> "STANDARD"
    }

    androidx.compose.animation.AnimatedContent(
        targetState = targetMode,
        transitionSpec = quizButtonTransitionSpec(),
        label = "buttonStateAnim",
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxWidth()
    ) { targetMode ->
        when (targetMode) {
            "FSRS" -> {
                Column(
                    verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ElevatedButton(
                            onClick = {
                                if (!processingClick) {
                                    processingClick = true
                                    scope.launch { delay(150); viewModel.submitFsrsGrade(1) }
                                }
                            }, // Again
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xffb82741),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 56.dp)
                                .withShortcut(Key.One, "1") {
                                    if (!processingClick) {
                                        processingClick = true
                                        scope.launch { delay(150); viewModel.submitFsrsGrade(1) }
                                    }
                                },
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                            enabled = !processingClick,
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = state.nextIntervals[1] ?: "",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(getText(R.string.rating_again))
                            }
                        }

                        ElevatedButton(
                            onClick = {
                                if (!processingClick) {
                                    processingClick = true
                                    scope.launch { delay(150); viewModel.submitFsrsGrade(2) }
                                }
                            }, // Hard
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xfffcba03),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 56.dp)
                                .withShortcut(Key.Two, "2") {
                                    if (!processingClick) {
                                        processingClick = true
                                        scope.launch { delay(150); viewModel.submitFsrsGrade(2) }
                                    }
                                },
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                            enabled = !processingClick,
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = state.nextIntervals[2] ?: "",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(getText(R.string.rating_hard))
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ElevatedButton(
                            onClick = {
                                if (!processingClick) {
                                    processingClick = true
                                    scope.launch { delay(150); viewModel.submitFsrsGrade(3) }
                                }
                            }, // Good
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xff488c4b),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 56.dp)
                                .withShortcut(Key.Three, "3") {
                                    if (!processingClick) {
                                        processingClick = true
                                        scope.launch { delay(150); viewModel.submitFsrsGrade(3) }
                                    }
                                },
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                            enabled = !processingClick,
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = state.nextIntervals[3] ?: "",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(getText(R.string.rating_good))
                            }
                        }

                        ElevatedButton(
                            onClick = {
                                if (!processingClick) {
                                    processingClick = true
                                    scope.launch { delay(150); viewModel.submitFsrsGrade(4) }
                                }
                            }, // Easy
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xff4287f5),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 56.dp)
                                .withShortcut(Key.Four, "4") {
                                    if (!processingClick) {
                                        processingClick = true
                                        scope.launch { delay(150); viewModel.submitFsrsGrade(4) }
                                    }
                                },
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                            enabled = !processingClick,
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = state.nextIntervals[4] ?: "",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(getText(R.string.rating_easy))
                            }
                        }
                    }
                }
            }
            "GRADED" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.submitSelfGradedResult(false) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.incorrect)) }

                    Button(
                        onClick = { viewModel.submitSelfGradedResult(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)), // Green
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.correct)) }
                }
            }
            "STANDARD" -> {
                val showNext = state.isCardRevealed || isAnswered
                val primaryAction = {
                    if (showNext) viewModel.nextCard() else viewModel.flipCard()
                }
                Button(
                    onClick = primaryAction,
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .defaultMinSize(minHeight = 56.dp)
                        .withShortcut(Key.Spacebar, "Space") { primaryAction() },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) {
                    androidx.compose.animation.AnimatedContent(
                        targetState = showNext,
                        transitionSpec = quizButtonTransitionSpec(),
                        label = "buttonTextAnim"
                    ) { showNextMode ->
                        Text(getText(if (showNextMode) R.string.next_card else R.string.flip_card))
                    }
                }
            }
        }
    }
}

/**
 * Whether this card starts on its back side when random first side is on. Derived from the session and
 * the card, so each card gets its own side and the same card keeps it when the session is left and resumed.
 */
fun flashcardStartsOnBack(sessionId: String, cardId: String): Boolean =
    kotlin.random.Random((sessionId + cardId).hashCode().toLong()).nextBoolean()

/**
 * Whether [card]'s back face is the one currently shown as the "front"/first-seen side - i.e.
 * whether `frontText`/`backText` need to be swapped from their literal `card.front`/`card.back`.
 * Combines three independent toggles, each able to flip the pair on its own: the session's Prompt
 * Side setting ([StudyState.quizPromptSide] via [resolvePromptSide] - previously never consulted
 * here at all, which was the actual bug: Session Options could say "Back" and Flashcard mode would
 * still always open on the front), [StudyState.flashcardRandomizeFirstSide]'s per-card random
 * flip, and the user's own manual flip ([StudyState.isFlipped]). `!=` on [Boolean] is XOR, and XOR
 * chains associatively, so this reads left-to-right as "flip, then flip again, then flip again."
 */
fun flashcardShownFlipped(state: StudyState, card: Card): Boolean {
    val promptIsBack = resolvePromptSide(state.quizPromptSide, card, state.resolvedAutoByDeckSide) == CardSide.BACK
    val randomFlip = state.flashcardRandomizeFirstSide && flashcardStartsOnBack(state.sessionId, card.id)
    return promptIsBack != randomFlip != state.isFlipped
}
