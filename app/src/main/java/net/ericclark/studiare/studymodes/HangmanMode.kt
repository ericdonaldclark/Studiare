package net.ericclark.studiare.studymodes

import net.ericclark.studiare.hintBadge
import net.ericclark.studiare.withShortcut

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import net.ericclark.studiare.*
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import net.ericclark.studiare.screens.UI_Components.FlowRow
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.pressSquish
import kotlin.text.isLetter
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import net.ericclark.studiare.screens.Screens.EditCardDialog
import net.ericclark.studiare.screens.Screens.StudyCompletionScreen

@Composable
fun HangmanNavigationRow(
    currentIndex: Int,
    totalCards: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    showNext: Boolean
) {
    val dimensions = LocalStudiareDimensions.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth().padding(top = dimensions.spacingSmall)
    ) {
        // M3 Expressive: Upgraded to FilledTonalIconButton
        TooltipFilledTonalIconButton(description = getText(R.string.previous), 
            onClick = onPrev,
            enabled = currentIndex > 0
        ) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = getText(R.string.previous),
                // Let the component handle disabled tint automatically instead of forcing transparent
            )
        }

        // Count Text
        Text(
            text = stringResource(R.string.card_index_of_total, currentIndex + 1, totalCards),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = dimensions.paddingMedium)
        )

        // M3 Expressive: Upgraded to FilledTonalIconButton
        TooltipFilledTonalIconButton(description = getText(R.string.next), 
            onClick = onNext,
            enabled = showNext
        ) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = getText(R.string.next),
            )
        }
    }
}

@Composable
fun HangmanScreen(
    navController: NavController,
    viewModel: FlashcardViewModel
) {
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val windowHeightSizeClass = LocalWindowHeightSizeClass.current
    val state = viewModel.studyState ?: return
    val mainContentReady = rememberMainContentReady()
    ApplyAutoAdvance(state, viewModel)
    val inputController = net.ericclark.studiare.components.rememberLetterInputController()
    var showEditDialog by remember { mutableStateOf(false) }
    // Open by default (to Progress) on extended/desktop-sized displays, where the sheet docks
    // as a standard, always-visible panel rather than a dismissible modal.
    val isDesktopWidth = net.ericclark.studiare.LocalIsDesktopWidth.current
    var sheetTab by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(if (isDesktopWidth && viewModel.sessionSideSheetOpen.value) net.ericclark.studiare.screens.UI_Components.SessionSheetTab.PROGRESS else null)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    if (showEditDialog) {
        val currentCard = state.shuffledCards.getOrNull(state.currentCardIndex)
        if (currentCard != null) {
            EditCardDialog(
                cardToEdit = currentCard,
                viewModel = viewModel,
                onDismiss = { showEditDialog = false },
                snackbarHostState = snackbarHostState)
        }
    }

    if (state.isComplete) {
        StudyCompletionScreen(navController = navController, viewModel = viewModel)
        return
    }

    // Auto-open keyboard
    LaunchedEffect(state.currentCardIndex) {
        if (!state.correctAnswerFound) {
            delay(300)
            inputController.show()
        }
    }

    val isCompactHeight = windowHeightSizeClass == WindowHeightSizeClass.Compact

    Scaffold(
        // Tapping empty space dismisses the keyboard (taps on buttons are handled first).
        modifier = Modifier
            .imePadding()
            .pointerInput(Unit) { detectTapGestures { inputController.hide() } }
            .sessionCardContainerTransform(state.sessionId),
        topBar = {
            if (!isCompactHeight) {
                CustomTopAppBar(
                    viewModel = viewModel,
                    screenId = ShortcutScreen.HANGMAN,
                    title = { AdaptiveSessionTitle(state, suppressTimerPill = sheetTab != null && net.ericclark.studiare.LocalIsDesktopWidth.current) },
                    onOpenSessionSheet = { sheetTab = if (sheetTab != null) null else it },
                    navigationIcon = {
                        TooltipIconButton(description = getText(R.string.back), onClick = { viewModel.attemptLeaveStudySession { viewModel.endStudySession(); navController.popBackStack() } }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                        }
                    },
                    actions = {
                        TooltipFilledTonalIconButton(
                            description = getText(R.string.edit_card),
                            onClick = { showEditDialog = true },
                            enabled = state.correctAnswerFound,
                            modifier = if (state.correctAnswerFound) {
                                Modifier.withShortcut(Key.E, "E") { showEditDialog = true }
                            } else Modifier
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = getText(R.string.edit_card))
                        }
                    }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        net.ericclark.studiare.screens.UI_Components.SessionSheetHost(
            state = state,
            viewModel = viewModel,
            screenId = ShortcutScreen.HANGMAN,
            sheetTab = sheetTab,
            onTabChange = { sheetTab = it },
            onDismiss = { sheetTab = null },
            padding = padding
        ) { padding ->
        val rootFocusRequester = remember { FocusRequester() }

        val hangmanLetterMap = remember {
            mapOf(
                Key.A to 'A', Key.B to 'B', Key.C to 'C', Key.D to 'D', Key.E to 'E',
                Key.F to 'F', Key.G to 'G', Key.H to 'H', Key.I to 'I', Key.J to 'J',
                Key.K to 'K', Key.L to 'L', Key.M to 'M', Key.N to 'N', Key.O to 'O',
                Key.P to 'P', Key.Q to 'Q', Key.R to 'R', Key.S to 'S', Key.T to 'T',
                Key.U to 'U', Key.V to 'V', Key.W to 'W', Key.X to 'X', Key.Y to 'Y', Key.Z to 'Z'
            )
        }

        AnimatedVisibility(
            visible = mainContentReady,
            enter = fadeIn(),
            exit = ExitTransition.None,
            modifier = Modifier.fillMaxSize()
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .onPreviewKeyEvent { event ->
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    val currentCard = state.shuffledCards.getOrNull(state.currentCardIndex) ?: return@onPreviewKeyEvent false

                    if (state.correctAnswerFound) {
                        val isSolvedKey = event.key in listOf(
                            Key.Spacebar, Key.Enter, Key.NumPadEnter,
                            Key.DirectionRight, Key.DirectionLeft, Key.DirectionUp, Key.DirectionDown,
                            Key.K, Key.U,
                            Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
                            Key.NumPad1, Key.NumPad2, Key.NumPad3, Key.NumPad4, Key.NumPad5
                        )
                        if (!isSolvedKey) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.Spacebar, Key.Enter, Key.NumPadEnter, Key.DirectionRight -> viewModel.nextCard()
                                Key.DirectionLeft -> viewModel.previousCard()
                                Key.K, Key.U -> viewModel.toggleCardKnownStatus(currentCard)
                                Key.One, Key.NumPad1 -> viewModel.updateCardDifficulty(currentCard, DifficultySetting.ONE)
                                Key.Two, Key.NumPad2 -> viewModel.updateCardDifficulty(currentCard, DifficultySetting.TWO)
                                Key.Three, Key.NumPad3 -> viewModel.updateCardDifficulty(currentCard, DifficultySetting.THREE)
                                Key.Four, Key.NumPad4 -> viewModel.updateCardDifficulty(currentCard, DifficultySetting.FOUR)
                                Key.Five, Key.NumPad5 -> viewModel.updateCardDifficulty(currentCard, DifficultySetting.FIVE)
                            }
                        }
                        return@onPreviewKeyEvent true
                    } else {
                        val letter = hangmanLetterMap[event.key]
                        if (letter != null) {
                            if (event.type == KeyEventType.KeyDown) {
                                viewModel.submitHangmanGuess(letter)
                            }
                            return@onPreviewKeyEvent true
                        }
                        val isGuessingKey = event.key in listOf(
                            Key.Enter, Key.NumPadEnter,
                            Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight
                        )
                        if (!isGuessingKey) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                            viewModel.revealAnswer()
                        }
                        return@onPreviewKeyEvent true
                    }
                }
                .autoFocusable(rootFocusRequester)
        ) {
            net.ericclark.studiare.components.LetterInput(
                controller = inputController,
                onText = { typed ->
                    if (!state.correctAnswerFound) {
                        typed.filter { it.isLetter() }.forEach { viewModel.submitHangmanGuess(it) }
                    }
                },
                onBackspace = {},
                modifier = Modifier.align(Alignment.TopStart).size(1.dp).alpha(0f)
            )

            // Any size class larger than Compact is wider than 600dp
            if (windowWidthSizeClass != WindowWidthSizeClass.Compact) {
                LandscapeHangmanLayout(state, viewModel, inputController, isCompactHeight)
            } else {
                PortraitHangmanLayout(state, viewModel, inputController)
            }
        }
        }
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PortraitHangmanLayout(state: net.ericclark.studiare.data.StudyState, viewModel: net.ericclark.studiare.FlashcardViewModel, inputController: net.ericclark.studiare.components.LetterInputController) {
    val dimensions = LocalStudiareDimensions.current
    val card = state.shuffledCards[state.currentCardIndex]

    val allTags by viewModel.tags.collectAsState()

    val cardTags = remember(card.tags, allTags) {
        allTags.filter { it.name in card.tags }
    }

    Column(modifier = Modifier.fillMaxSize().padding(dimensions.paddingMedium)) {

        // 1. Top Section: Card & Navigation (Weighted to shrink)
        Column(
            modifier = Modifier.weight(1.2f).fillMaxWidth(),
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                QuizCardContent(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize(),
                    showNavigation = false,
                    showIndex = !state.continuousSession,
                    tags = cardTags
                )
            }

            /*
            HangmanNavigationRow(
                currentIndex = state.currentCardIndex,
                totalCards = state.shuffledCards.size,
                onPrev = { viewModel.previousCard() },
                onNext = { viewModel.nextCard() },
                showNext = state.correctAnswerFound
            )
            */
        }

        Spacer(Modifier.height(dimensions.spacingMedium))

        // 2. Middle Section: Drawing & Misses (Weighted to shrink)
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
        ) {
            androidx.compose.material3.OutlinedCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(dimensions.paddingSmall), contentAlignment = Alignment.Center) {
                    if (state.hangmanHideVisual) {
                        Text(stringResource(R.string.hangman_guesses_left, state.hangmanMaxMistakes - state.hangmanMistakes))
                    } else {
                        HangmanDrawing(mistakes = state.hangmanMistakes)
                    }
                }
            }

            Card(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
            ) {
                Column(
                    modifier = Modifier.padding(dimensions.paddingMedium).fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(getText(R.string.misses), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingSmall))

                    val answerText = if (resolvePromptSide(state.quizPromptSide, card, state.resolvedAutoByDeckSide) == CardSide.FRONT) card.back else card.front
                    val incorrectGuesses = state.guessedLetters.filter { !answerText.contains(it, ignoreCase = true) }.sorted()

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                        if (incorrectGuesses.isEmpty()) {
                            Text("-", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            incorrectGuesses.forEach { char ->
                                Text(char.toString(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(dimensions.spacingLarge))

        // 3. Bottom Section: Input & Controls (Rigid block, pushes the top sections to shrink)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            HangmanInput(state = state, inputController = inputController, viewModel = viewModel)

            if (!state.hideDifficultySelection && state.correctAnswerFound) {
                var difficulty by remember(card) { mutableStateOf(card.difficulty) }
                Spacer(Modifier.height(dimensions.spacingMedium))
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
                    Box(modifier = Modifier.padding(bottom = dimensions.paddingSmall).hintBadge("K")) {
                        MarkKnownButton(isKnown = card.isKnown, onClick = { viewModel.toggleCardKnownStatus(card) })
                    }
                }
            }

            Spacer(Modifier.height(dimensions.spacingLarge))

            val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

            Button(
                onClick = {
                    if (state.correctAnswerFound) viewModel.nextCard() else viewModel.revealAnswer()
                },
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .defaultMinSize(minHeight = 56.dp)
                    .let { m ->
                        if (state.correctAnswerFound) m.hintBadge("↵")
                        else m.withShortcut(Key.G, "G") { viewModel.revealAnswer() }
                    }
                    .pressSquish(interactionSource, 0.95f),
                shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                interactionSource = interactionSource
            ) {
                androidx.compose.animation.AnimatedContent(
                    targetState = state.correctAnswerFound,
                    transitionSpec = quizButtonTransitionSpec(),
                    label = "hangmanButtonAnim"
                ) { isRevealed ->
                    Text(getText(if (isRevealed) R.string.next_card else R.string.get_answer))
                }
            }
        }
    }
}


@Composable
fun LandscapeHangmanLayout(
    state: net.ericclark.studiare.data.StudyState,
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    inputController: net.ericclark.studiare.components.LetterInputController,
    isCompactHeight: Boolean
) {
    val dimensions = LocalStudiareDimensions.current
    Row(modifier = Modifier.fillMaxSize().padding(dimensions.paddingMedium)) {
        // Left Column: Card + Nav + Misses
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)) {
            Column(modifier = Modifier.weight(1f)) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    QuizCardContent(
                        state = state,
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        showNavigation = false,
                        showIndex = !state.continuousSession
                    )
                }
                /*
                HangmanNavigationRow(
                    currentIndex = state.currentCardIndex,
                    totalCards = state.shuffledCards.size,
                    onPrev = { viewModel.previousCard() },
                    onNext = { viewModel.nextCard() },
                    showNext = state.correctAnswerFound
                )
                 */
            }

            if (!isCompactHeight) {
                Card(
                    modifier = Modifier.weight(0.6f).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                ) {
                    Column(modifier = Modifier.padding(dimensions.paddingMedium)) { // Increased padding slightly
                        // M3 Expressive: Bumped typography to titleSmall
                        Text(getText(R.string.misses), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))

                        val card = state.shuffledCards[state.currentCardIndex]
                        val answerText = if (resolvePromptSide(state.quizPromptSide, card, state.resolvedAutoByDeckSide) == CardSide.FRONT) card.back else card.front
                        val incorrectGuesses = state.guessedLetters.filter { !answerText.contains(it, ignoreCase = true) }.sorted()
                        Text(incorrectGuesses.joinToString("  "), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.headlineMedium) // Larger text with wider spacing
                    }
                }
            }
        }

        Spacer(Modifier.width(dimensions.spacingMedium))

        // Center: Word & Controls
        Column(modifier = Modifier.weight(1.5f), horizontalAlignment = Alignment.CenterHorizontally) {
            HangmanInput(state = state, inputController = inputController, viewModel = viewModel)

            if (!state.hideDifficultySelection && state.correctAnswerFound) {
                val card = state.shuffledCards[state.currentCardIndex]
                var difficulty by remember(card) { mutableStateOf(card.difficulty) }
                Spacer(Modifier.height(dimensions.spacingMedium))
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
                    Box(modifier = Modifier.padding(bottom = dimensions.paddingSmall).hintBadge("K")) {
                        MarkKnownButton(isKnown = card.isKnown, onClick = { viewModel.toggleCardKnownStatus(card) })
                    }
                }
            }

            Spacer(Modifier.height(dimensions.spacingLarge))

            // PHASE 3: Smooth text crossfade instead of instant button snap
            // M3 Expressive: Tactile interaction for primary button
            val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

            // Smooth text crossfade instead of instant button snap
            Button(
                onClick = {
                    if (state.correctAnswerFound) {
                        viewModel.nextCard()
                    } else {
                        viewModel.revealAnswer()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .defaultMinSize(minHeight = 56.dp) // M3 Accessible touch target
                    .let { m ->
                        if (state.correctAnswerFound) m.hintBadge("↵")
                        else m.withShortcut(Key.G, "G") { viewModel.revealAnswer() }
                    }
                    .pressSquish(interactionSource, 0.95f),
                shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                interactionSource = interactionSource
            ) {
                androidx.compose.animation.AnimatedContent(
                    targetState = state.correctAnswerFound,
                    transitionSpec = quizButtonTransitionSpec(),
                    label = "hangmanButtonAnim"
                ) { isRevealed ->
                    Text(getText(if (isRevealed) R.string.next_card else R.string.get_answer))
                }
            }
        }

        Spacer(Modifier.width(dimensions.spacingMedium))

        // Right: Drawing or Misses
        if (isCompactHeight) {
            Card(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
            ) {
                Column(modifier = Modifier.padding(dimensions.paddingMedium).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(getText(R.string.misses), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))

                    val card = state.shuffledCards[state.currentCardIndex]
                    val answerText = if (resolvePromptSide(state.quizPromptSide, card, state.resolvedAutoByDeckSide) == CardSide.FRONT) card.back else card.front
                    val incorrectGuesses = state.guessedLetters.filter { !answerText.contains(it, ignoreCase = true) }.sorted()
                    Text(incorrectGuesses.joinToString("  "), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.displaySmall)
                }
            }
        } else {
            OutlinedCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(dimensions.paddingSmall),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.hangmanHideVisual) {
                        Text(stringResource(R.string.hangman_guesses_left, state.hangmanMaxMistakes - state.hangmanMistakes))
                    } else {
                        HangmanDrawing(mistakes = state.hangmanMistakes)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HangmanInput(state: net.ericclark.studiare.data.StudyState, inputController: net.ericclark.studiare.components.LetterInputController, viewModel: net.ericclark.studiare.FlashcardViewModel) {
    val dimensions = LocalStudiareDimensions.current
    val card = state.shuffledCards[state.currentCardIndex]
    val answerText = if (resolvePromptSide(state.quizPromptSide, card, state.resolvedAutoByDeckSide) == CardSide.FRONT) card.back else card.front

    val maxMistakes = state.hangmanMaxMistakes
    val isWin = state.correctAnswerFound && state.hangmanMistakes < maxMistakes

    // PHASE 5: Tactile Squish for keyboard trigger area
    val interactionSource =
        remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    // Visual Display Box - Clickable to open keyboard
    Box(
        modifier = Modifier
            .pressSquish(interactionSource, 0.95f)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                if (!state.correctAnswerFound) {
                    inputController.show()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Visible UI (No hidden TextField here anymore!)
        FlowRow(
            horizontalArrangement = Arrangement.Center,
            verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
            modifier = Modifier.fillMaxWidth()
        ) {
            val words = answerText.split(' ')
            words.forEachIndexed { index, word ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    word.forEach { char ->
                        val isGuessed = state.guessedLetters.contains(char.uppercaseChar()) || !char.isLetter() || state.correctAnswerFound
                        val displayChar = if (isGuessed) char.toString().uppercase() else "_"

                        val targetColor = when {
                            isWin -> Color(0xFF22C55E)
                            state.correctAnswerFound && !state.guessedLetters.contains(char.uppercaseChar()) && char.isLetter() -> MaterialTheme.colorScheme.error
                            else -> LocalContentColor.current
                        }

                        val animatedColor by androidx.compose.animation.animateColorAsState(
                            targetValue = targetColor,
                            // Used to be a configurable option (HangmanRevealSpeed); removed, fixed at its old default.
                            animationSpec = androidx.compose.animation.core.tween(300),
                            label = "letterColorAnim"
                        )

                        Text(
                            text = displayChar,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = animatedColor
                        )
                    }
                }
                if (index < words.size - 1) {
                    Spacer(modifier = Modifier.width(dimensions.spacingLarge))
                }
            }
        }
    }
}
@Composable
fun HangmanDrawing(mistakes: Int) {
    val color = MaterialTheme.colorScheme.onSurface

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stroke = 4.dp.toPx()

        // Geometry Calculations
        val poleX = w * 0.2f
        val ropeX = w * 0.6f
        val topY = h * 0.1f
        val bottomY = h * 0.9f
        val ropeLength = h * 0.1f
        val ropeEndY = topY + ropeLength

        // Head Radius (Dynamic but limited)
        val headRadius = (w * 0.08f).coerceAtMost(h * 0.08f)
        val headCenterY = ropeEndY + headRadius

        // Connection points
        val neckY = headCenterY + headRadius // Bottom of head
        val torsoEndY = neckY + (h * 0.25f) // Length of torso

        // Always draw scaffolding if mistakes > 0
        if (mistakes >= 1) {
            // Base
            drawLine(color, Offset(w * 0.1f, bottomY), Offset(w * 0.9f, bottomY), stroke, cap = StrokeCap.Round)
            // Pole
            drawLine(color, Offset(poleX, bottomY), Offset(poleX, topY), stroke, cap = StrokeCap.Round)
            // Top Bar
            drawLine(color, Offset(poleX, topY), Offset(ropeX, topY), stroke, cap = StrokeCap.Round)
            // Rope
            drawLine(color, Offset(ropeX, topY), Offset(ropeX, ropeEndY), stroke, cap = StrokeCap.Round)
        }

        // Stick Figure
        if (mistakes >= 2) { // Head
            drawCircle(color, radius = headRadius, center = Offset(ropeX, headCenterY), style = Stroke(stroke))
        }
        if (mistakes >= 3) { // Torso (Starts exactly at bottom of head circle)
            drawLine(color, Offset(ropeX, neckY), Offset(ropeX, torsoEndY), stroke, cap = StrokeCap.Round)
        }

        // Limbs (Connected to Torso)
        val shoulderY = neckY + (torsoEndY - neckY) * 0.2f // Arms start slightly down from neck
        val hipY = torsoEndY // Legs start at bottom of torso

        if (mistakes >= 4) { // Left Arm
            drawLine(color, Offset(ropeX, shoulderY), Offset(ropeX - w * 0.15f, shoulderY + h * 0.1f), stroke, cap = StrokeCap.Round)
        }
        if (mistakes >= 5) { // Right Arm
            drawLine(color, Offset(ropeX, shoulderY), Offset(ropeX + w * 0.15f, shoulderY + h * 0.1f), stroke, cap = StrokeCap.Round)
        }
        if (mistakes >= 6) { // Left Leg
            drawLine(color, Offset(ropeX, hipY), Offset(ropeX - w * 0.1f, hipY + h * 0.2f), stroke, cap = StrokeCap.Round)
        }
        if (mistakes >= 7) { // Right Leg
            drawLine(color, Offset(ropeX, hipY), Offset(ropeX + w * 0.1f, hipY + h * 0.2f), stroke, cap = StrokeCap.Round)
        }

        // Beyond the classic 7-part figure, HangmanMaxMistakes can go up to 27: keep going with
        // fingers (5 per hand) and toes (5 per foot).
        // Hand Ends
        val lHand = Offset(ropeX - w * 0.15f, shoulderY + h * 0.1f)
        val rHand = Offset(ropeX + w * 0.15f, shoulderY + h * 0.1f)

        // Foot Ends
        val lFoot = Offset(ropeX - w * 0.1f, hipY + h * 0.2f)
        val rFoot = Offset(ropeX + w * 0.1f, hipY + h * 0.2f)

        // Left Fingers
        for (i in 1..5) {
            if (mistakes >= 7 + i) {
                drawLine(color, lHand, Offset(lHand.x - 10f, lHand.y + (i*6f) - 18f), 2.dp.toPx())
            }
        }

        // Right Fingers
        for (i in 1..5) {
            if (mistakes >= 12 + i) {
                drawLine(color, rHand, Offset(rHand.x + 10f, rHand.y + (i*6f) - 18f), 2.dp.toPx())
            }
        }

        // Left Toes
        for (i in 1..5) {
            if (mistakes >= 17 + i) {
                drawLine(color, lFoot, Offset(lFoot.x - 12f + (i*5f), lFoot.y + 10f), 2.dp.toPx())
            }
        }

        // Right Toes
        for (i in 1..5) {
            if (mistakes >= 22 + i) {
                drawLine(color, rFoot, Offset(rFoot.x - 12f + (i*5f), rFoot.y + 10f), 2.dp.toPx())
            }
        }
    }
}