package net.ericclark.studiare.studymodes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.animateColorAsState
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.rememberMainContentReady
import net.ericclark.studiare.sessionCardContainerTransform
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.ericclark.studiare.AdaptiveSessionTitle
import net.ericclark.studiare.CustomTopAppBar
import net.ericclark.studiare.DifficultySlider
import net.ericclark.studiare.MarkKnownButton
import net.ericclark.studiare.QuizCardContent
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import androidx.compose.runtime.rememberCoroutineScope
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.pressSquish
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.foundation.border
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
import net.ericclark.studiare.EscapeKeyGuard
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.autoFocusable
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.LocalWindowHeightSizeClass
import net.ericclark.studiare.LocalWindowWidthSizeClass
import net.ericclark.studiare.screens.Screens.EditCardDialog
import net.ericclark.studiare.screens.Screens.StudyCompletionScreen
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.stepVerticalListIndex

@Composable
fun MultipleChoiceScreen(
    navController: NavController,
    viewModel: FlashcardViewModel
) {
    val state = viewModel.studyState ?: return
    val mainContentReady = rememberMainContentReady()
    ApplyAutoAdvance(state, viewModel)
    var showEditDialog by remember { mutableStateOf(false) }
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    // Open by default (to Progress) on extended/desktop-sized displays, where the sheet docks
    // as a standard, always-visible panel rather than a dismissible modal.
    val isDesktopWidth = net.ericclark.studiare.LocalIsDesktopWidth.current
    var sheetTab by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(if (isDesktopWidth && viewModel.sessionSideSheetOpen.value) net.ericclark.studiare.screens.UI_Components.SessionSheetTab.PROGRESS else null)
    }

    // Ensure options are generated
    LaunchedEffect(state.currentCardIndex, state.sessionId) {
        viewModel.generateOptionsForCurrentCardIfNeeded()
    }

    // Determine which options to display (Picker vs MC)
    val displayOptions = remember(state.currentCardIndex, state.mcOptions, state.pickerOptions, state.isFlipped) {
        state.pickerOptions.ifEmpty {
            val currentCard = state.shuffledCards.getOrNull(state.currentCardIndex)
            val promptSide = currentCard?.let { resolvePromptSide(state.quizPromptSide, it, state.resolvedAutoByDeckSide) } ?: CardSide.FRONT
            val optionIds = state.mcOptions[currentCard?.id] ?: emptyList()
            optionIds.mapNotNull { id ->
                val card = state.deckWithCards.cards.find { it.id == id }
                if (card != null) {
                    if (promptSide == CardSide.FRONT) card.back else card.front
                } else null
            }
        }
    }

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

    if (state.isComplete) {
        StudyCompletionScreen(
            navController = navController,
            viewModel = viewModel
        )
        return
    }

    Scaffold(
        modifier = Modifier.sessionCardContainerTransform(state.sessionId),
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.MULTIPLE_CHOICE,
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
                    TooltipIconButton(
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
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        net.ericclark.studiare.screens.UI_Components.SessionSheetHost(
            state = state,
            viewModel = viewModel,
            screenId = ShortcutScreen.MULTIPLE_CHOICE,
            sheetTab = sheetTab,
            onTabChange = { sheetTab = it },
            onDismiss = { sheetTab = null },
            padding = padding
        ) { padding ->
        val focusRequester = remember { FocusRequester() }
        var focusedOptionIndex by remember(state.currentCardIndex) { mutableStateOf<Int?>(null) }

        // Gated on mainContentReady so this screen's first composition happens after, not during,
        // the NavHost transition into it. DEBUG-only; see rememberMainContentReady's doc comment.
        AnimatedVisibility(
            visible = mainContentReady,
            enter = fadeIn(),
            exit = ExitTransition.None,
            modifier = Modifier.fillMaxSize()
        ) {
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .clearKeyboardFocusOnPointerDown { focusedOptionIndex = null }
                .autoFocusable(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    val currentCard = state.shuffledCards.getOrNull(state.currentCardIndex) ?: return@onPreviewKeyEvent false
                    val isRevealed = state.correctAnswerFound

                    if (event.type == KeyEventType.KeyDown && !isRevealed) {
                        when (event.key) {
                            Key.DirectionDown -> {
                                focusedOptionIndex = stepVerticalListIndex(focusedOptionIndex, TileNavDirection.DOWN, displayOptions.size)
                                return@onPreviewKeyEvent focusedOptionIndex != null
                            }
                            Key.DirectionUp -> {
                                focusedOptionIndex = stepVerticalListIndex(focusedOptionIndex, TileNavDirection.UP, displayOptions.size)
                                return@onPreviewKeyEvent focusedOptionIndex != null
                            }
                            Key.Escape -> {
                                if (focusedOptionIndex != null) {
                                    EscapeKeyGuard.suppressNextKeyUp = true
                                    focusedOptionIndex = null
                                    return@onPreviewKeyEvent true
                                }
                            }
                        }
                    }

                    val numberKeyMap = mapOf(
                        Key.One to 0, Key.NumPad1 to 0, Key.Two to 1, Key.NumPad2 to 1,
                        Key.Three to 2, Key.NumPad3 to 2, Key.Four to 3, Key.NumPad4 to 3,
                        Key.Five to 4, Key.NumPad5 to 4, Key.Six to 5, Key.NumPad6 to 5,
                        Key.Seven to 6, Key.NumPad7 to 6, Key.Eight to 7, Key.NumPad8 to 7,
                        Key.Nine to 8, Key.NumPad9 to 8
                    )

                    val isHandledKey = event.key in listOf(
                        Key.Spacebar, Key.Enter, Key.NumPadEnter,
                        Key.DirectionLeft, Key.DirectionRight, Key.K, Key.U, Key.E
                    ) || numberKeyMap.containsKey(event.key)

                    if (!isHandledKey) return@onPreviewKeyEvent false

                    if (event.type == KeyEventType.KeyUp) {
                        if (isRevealed) {
                            when (event.key) {
                                Key.Spacebar, Key.Enter, Key.NumPadEnter, Key.DirectionRight -> viewModel.nextCard()
                                Key.DirectionLeft -> viewModel.previousCard()
                                Key.K, Key.U -> viewModel.toggleCardKnownStatus(currentCard)
                                Key.E -> showEditDialog = true
                                Key.One, Key.NumPad1 -> if (state.schedulingMode == SchedulingMode.FSRS) viewModel.submitFsrsGrade(1) else viewModel.updateCardDifficulty(currentCard, DifficultySetting.ONE)
                                Key.Two, Key.NumPad2 -> if (state.schedulingMode == SchedulingMode.FSRS) viewModel.submitFsrsGrade(2) else viewModel.updateCardDifficulty(currentCard, DifficultySetting.TWO)
                                Key.Three, Key.NumPad3 -> if (state.schedulingMode == SchedulingMode.FSRS) viewModel.submitFsrsGrade(3) else viewModel.updateCardDifficulty(currentCard, DifficultySetting.THREE)
                                Key.Four, Key.NumPad4 -> if (state.schedulingMode == SchedulingMode.FSRS) viewModel.submitFsrsGrade(4) else viewModel.updateCardDifficulty(currentCard, DifficultySetting.FOUR)
                                Key.Five, Key.NumPad5 -> if (state.schedulingMode != SchedulingMode.FSRS) viewModel.updateCardDifficulty(currentCard, DifficultySetting.FIVE)
                            }
                        } else {
                            val optionIndex = numberKeyMap[event.key]
                            if (optionIndex != null && optionIndex < displayOptions.size) {
                                viewModel.submitFlashcardQuizAnswer(displayOptions[optionIndex])
                            } else {
                                when (event.key) {
                                    Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                                        val idx = focusedOptionIndex
                                        if (idx != null && idx in displayOptions.indices) {
                                            viewModel.submitFlashcardQuizAnswer(displayOptions[idx])
                                        }
                                    }
                                    Key.DirectionLeft -> viewModel.previousCard()
                                    Key.K, Key.U -> viewModel.toggleCardKnownStatus(currentCard)
                                }
                            }
                        }
                    }
                    true // Consume handled keys
                }
        ) {
            val visibleFocusedOptionIndex = if (net.ericclark.studiare.LocalDockedSheetHasFocus.current) null else focusedOptionIndex
            if (windowWidthSizeClass != WindowWidthSizeClass.Compact) {
                LandscapeMCLayout(state, viewModel, displayOptions, visibleFocusedOptionIndex)
            } else {
                PortraitMCLayout(state, viewModel, displayOptions, visibleFocusedOptionIndex)
            }
        }
        }
        }
    }
}

@Composable
fun PortraitMCLayout(
    state: StudyState,
    viewModel:FlashcardViewModel,
    options: List<String>,
    focusedOptionIndex: Int? = null
) {
    var pendingOption by remember(state.currentCardIndex) { mutableStateOf<String?>(null) }
    val optionKeys = remember {
        listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
    }
    val dimensions = LocalStudiareDimensions.current
    val card = state.shuffledCards[state.currentCardIndex]
    val allTags by viewModel.tags.collectAsState()

    val cardTags = remember(card.tags, allTags) {
        allTags.filter { it.name in card.tags }
    }

    val currentCard = state.shuffledCards.getOrNull(state.currentCardIndex)
    val correctAnswer = currentCard?.let { if (resolvePromptSide(state.quizPromptSide, it, state.resolvedAutoByDeckSide) == CardSide.FRONT) it.back else it.front }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dimensions.paddingMedium)
    ) {
        // 1. Card Area
        Box(
            modifier = Modifier
                .weight(0.4f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            QuizCardContent(
                state = state,
                viewModel = viewModel,
                modifier = Modifier.fillMaxSize(),
                showNavigation = true, // We handle nav via selection
                showIndex = !state.continuousSession,
                tags = cardTags

            )
        }

        Spacer(Modifier.height(dimensions.spacingMedium))

        // 2. Choices Area
        Column(
            modifier = Modifier
                .weight(0.6f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = dimensions.paddingSmall),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
            ) {
                itemsIndexed(options) { index, option ->
                    // SHOW logic: Always show if not answered yet.
                    // If answered (correctAnswerFound), ONLY show the correct answer.
                    if (!state.correctAnswerFound || option == correctAnswer) {
                        MCChoiceButton(
                            text = option,
                            index = index,
                            state = state,
                            isPending = pendingOption == option,
                            isKeyboardFocused = !state.correctAnswerFound && focusedOptionIndex == index,
                            shortcutKey = if (!state.correctAnswerFound) optionKeys.getOrNull(index) else null,
                            onClick = { if (state.requireConfirmTap) pendingOption = option else viewModel.submitFlashcardQuizAnswer(option) }
                        )
                    }
                }
            }
            MCConfirmButton(state, pendingOption) { option -> viewModel.submitFlashcardQuizAnswer(option) }

            // 3. Difficulty & Mark Known (Visible only when correct answer found)
            if (state.schedulingMode != SchedulingMode.FSRS && !state.hideDifficultySelection && state.correctAnswerFound && currentCard != null) {
                var difficulty by remember(currentCard) { mutableStateOf(currentCard.difficulty) }

                Spacer(Modifier.height(dimensions.spacingMedium))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DifficultySlider(
                        label = getText(R.string.difficulty),
                        difficulty = difficulty,
                        onDifficultyChange = {
                            difficulty = it
                            viewModel.updateCardDifficulty(currentCard, it)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(dimensions.spacingMedium))
                    Box(
                        modifier = Modifier
                            .padding(bottom = dimensions.paddingSmall)
                            .withShortcut(Key.K, "K") { viewModel.toggleCardKnownStatus(currentCard) }
                    ) {
                        MarkKnownButton(
                            isKnown = currentCard.isKnown,
                            onClick = { viewModel.toggleCardKnownStatus(currentCard) }
                        )
                    }
                }
                Spacer(Modifier.height(dimensions.spacingMedium))
            }

            // 4. Feedback / Grading Area
            MCFeedbackArea(state = state, viewModel = viewModel)
        }
    }
}

@Composable
fun LandscapeMCLayout(
    state: StudyState,
    viewModel:FlashcardViewModel,
    options: List<String>,
    focusedOptionIndex: Int? = null
) {
    var pendingOption by remember(state.currentCardIndex) { mutableStateOf<String?>(null) }
    val optionKeys = remember {
        listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
    }
    val dimensions = LocalStudiareDimensions.current
    val card = state.shuffledCards[state.currentCardIndex]

    val allTags by viewModel.tags.collectAsState()

    val cardTags = remember(card.tags, allTags) {
        allTags.filter { it.name in card.tags }
    }
    val currentCard = state.shuffledCards.getOrNull(state.currentCardIndex)
    val correctAnswer = currentCard?.let { if (resolvePromptSide(state.quizPromptSide, it, state.resolvedAutoByDeckSide) == CardSide.FRONT) it.back else it.front }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(dimensions.paddingMedium)
    ) {
        // Left: Card
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            QuizCardContent(
                state = state,
                viewModel = viewModel,
                modifier = Modifier.fillMaxSize(),
                showNavigation = true,
                showIndex = !state.continuousSession,
                tags = cardTags
            )
        }

        Spacer(Modifier.width(dimensions.spacingLarge))

        // Right: Choices + Settings + Feedback
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            val windowHeightSizeClass = LocalWindowHeightSizeClass.current
            // M3 Expressive: Dynamic columns and removed the OutlinedCard box
            val visibleOptions = if (state.correctAnswerFound) listOfNotNull(correctAnswer) else options

            val columns = if (windowHeightSizeClass == WindowHeightSizeClass.Compact &&
                visibleOptions.size > 3) 2 else 1

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = dimensions.paddingSmall),
                horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall, Alignment.Bottom)
            ) {
                itemsIndexed(visibleOptions) { _, option ->
                    // We need the original index from the full 'options' list so the number matches the hotkey
                    val originalIndex = options.indexOf(option)
                    val resolvedIdx = if (originalIndex != -1) originalIndex else 0
                    MCChoiceButton(
                        text = option,
                        index = resolvedIdx,
                        state = state,
                        isPending = pendingOption == option,
                        isKeyboardFocused = !state.correctAnswerFound && focusedOptionIndex == resolvedIdx,
                        shortcutKey = if (!state.correctAnswerFound) optionKeys.getOrNull(resolvedIdx) else null,
                        onClick = { if (state.requireConfirmTap) pendingOption = option else viewModel.submitFlashcardQuizAnswer(option) }
                    )
                }
            }
            MCConfirmButton(state, pendingOption) { option -> viewModel.submitFlashcardQuizAnswer(option) }

            // Difficulty & Mark Known (Visible only when correct answer found)
            if (state.schedulingMode != SchedulingMode.FSRS && !state.hideDifficultySelection && state.correctAnswerFound && currentCard != null) {
                var difficulty by remember(currentCard) { mutableStateOf(currentCard.difficulty) }

                Spacer(Modifier.height(dimensions.spacingMedium))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DifficultySlider(
                        label = getText(R.string.difficulty),
                        difficulty = difficulty,
                        onDifficultyChange = {
                            difficulty = it
                            viewModel.updateCardDifficulty(currentCard, it)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(dimensions.spacingMedium))
                    Box(
                        modifier = Modifier
                            .padding(bottom = dimensions.paddingSmall)
                            .withShortcut(Key.K, "K") { viewModel.toggleCardKnownStatus(currentCard) }
                    ) {
                        MarkKnownButton(
                            isKnown = currentCard.isKnown,
                            onClick = { viewModel.toggleCardKnownStatus(currentCard) }
                        )
                    }
                }
                Spacer(Modifier.height(dimensions.spacingMedium))
            }

            MCFeedbackArea(state = state, viewModel = viewModel)
        }
    }
}

@Composable
fun MCChoiceButton(
    text: String,
    index: Int,
    state: StudyState,
    onClick: () -> Unit,
    isPending: Boolean = false,
    isKeyboardFocused: Boolean = false,
    shortcutKey: Key? = null
) {
    val dimensions = LocalStudiareDimensions.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val hasHardwareKeyboard = configuration.keyboard == android.content.res.Configuration.KEYBOARD_QWERTY

    val card = state.shuffledCards.getOrNull(state.currentCardIndex)
    val correctAnswer = card?.let { if (resolvePromptSide(state.quizPromptSide, it, state.resolvedAutoByDeckSide) == CardSide.FRONT) it.back else it.front }

    // State Logic
    val isCorrectAnswer = text == correctAnswer
    val isSelectedWrong = !state.correctAnswerFound && state.lastIncorrectAnswer == text
    val isRevealed = state.correctAnswerFound

    // Colors
    val correctColor = Color(0xFF22C55E)
    val errorColor = MaterialTheme.colorScheme.error

    // M3 Expressive: Solid, tactile resting surfaces instead of outlines
    val defaultContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val defaultContentColor = MaterialTheme.colorScheme.onSurface

    val targetContainerColor = when {
        isRevealed && isCorrectAnswer -> correctColor.copy(alpha = 0.2f)
        isSelectedWrong -> errorColor
        else -> defaultContainerColor
    }

    val targetBorderColor = when {
        isRevealed && isCorrectAnswer -> correctColor
        isSelectedWrong -> errorColor
        isPending -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val targetContentColor = defaultContentColor

    // M3 Expressive: Upgraded from tween(300) to organic springs
    val colorSpring = androidx.compose.animation.core.spring<Color>(
        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
        stiffness = androidx.compose.animation.core.Spring.StiffnessLow
    )

    val containerColor by animateColorAsState(targetContainerColor, tween(300), label = "containerColor")
    val borderColor by animateColorAsState(targetBorderColor, tween(300), label = "borderColor")
    val contentColor by animateColorAsState(targetContentColor, animationSpec = colorSpring, label = "contentColor")

    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    val buttonShape = RoundedCornerShape(dimensions.cornerRadiusButton)
    // M3 Expressive: Filled Button with no borders for a cleaner, bolder look
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .pressSquish(interactionSource, 0.95f) // Chunkier touch target
            .then(
                if (isKeyboardFocused) {
                    Modifier.border(3.dp, MaterialTheme.colorScheme.primary, buttonShape)
                } else Modifier
            )
            .let { m ->
                if (shortcutKey != null) m.withShortcut(shortcutKey, "${index + 1}") { onClick() } else m
            },
        enabled = !state.correctAnswerFound,
        shape = buttonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = if (isCorrectAnswer) correctColor else MaterialTheme.colorScheme.surfaceContainer,
            disabledContentColor = if (isCorrectAnswer) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        ),
        contentPadding = PaddingValues(dimensions.paddingMedium),
        interactionSource = interactionSource
    ) {
        Text(
            text = if (hasHardwareKeyboard) "${index + 1}. $text" else text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun MCFeedbackArea(state: StudyState, viewModel: FlashcardViewModel) {
    val dimensions = LocalStudiareDimensions.current
    val scope = rememberCoroutineScope()
    var processingClick by remember { mutableStateOf(false) }

    // Reset processing state when card changes
    LaunchedEffect(state.currentCardIndex) {
        processingClick = false
    }

    // M3 Expressive: Reclaim screen real estate completely when not visible
    androidx.compose.animation.AnimatedVisibility(
        visible = state.correctAnswerFound,
        enter = androidx.compose.animation.slideInVertically(
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
            ),
            initialOffsetY = { it }
        ) + androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(),
        exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }) +
                androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 72.dp),
            contentAlignment = Alignment.Center
        ) {
            val card = state.shuffledCards[state.currentCardIndex]
            val isFsrs = state.schedulingMode == SchedulingMode.FSRS
            val isWrong = state.incorrectCardIds.contains(card.id)

            if (isFsrs && !isWrong) {
                // FSRS Grading Buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val hardInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

                    Button(
                        onClick = {
                            if (!processingClick) {
                                processingClick = true
                                scope.launch { delay(150); viewModel.submitFsrsGrade(2) }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xfffcba03), contentColor = Color.Black),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .pressSquish(hardInteractionSource, 0.95f)
                            .withShortcut(Key.Two, "2") {
                                if (!processingClick) {
                                    processingClick = true
                                    scope.launch { delay(150); viewModel.submitFsrsGrade(2) }
                                }
                            },
                        enabled = !processingClick,
                        interactionSource = hardInteractionSource,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = state.nextIntervals[2] ?: "", style = MaterialTheme.typography.labelSmall)
                            Text(getText(R.string.rating_hard))
                        }
                    }

                    val goodInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

                    Button(
                        onClick = {
                            if (!processingClick) {
                                processingClick = true
                                scope.launch { delay(150); viewModel.submitFsrsGrade(3) }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xff488c4b), contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .pressSquish(goodInteractionSource, 0.95f)
                            .withShortcut(Key.Three, "3") {
                                if (!processingClick) {
                                    processingClick = true
                                    scope.launch { delay(150); viewModel.submitFsrsGrade(3) }
                                }
                            },
                        enabled = !processingClick,
                        interactionSource = goodInteractionSource,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = state.nextIntervals[3] ?: "", style = MaterialTheme.typography.labelSmall)
                            Text(getText(R.string.rating_good))
                        }
                    }

                    val easyInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

                    Button(
                        onClick = {
                            if (!processingClick) {
                                processingClick = true
                                scope.launch { delay(150); viewModel.submitFsrsGrade(4) }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xff4287f5), contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .pressSquish(easyInteractionSource, 0.95f)
                            .withShortcut(Key.Four, "4") {
                                if (!processingClick) {
                                    processingClick = true
                                    scope.launch { delay(150); viewModel.submitFsrsGrade(4) }
                                }
                            },
                        enabled = !processingClick,
                        interactionSource = easyInteractionSource,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = state.nextIntervals[4] ?: "", style = MaterialTheme.typography.labelSmall)
                            Text(getText(R.string.rating_easy))
                        }
                    }
                }
            } else {
                // Standard Mode or FSRS Incorrect -> Show "Next"
                val nextInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

                Button(
                    onClick = { viewModel.nextCard() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .pressSquish(nextInteractionSource, 0.95f)
                        .withShortcut(Key.Enter, "↵") { viewModel.nextCard() },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                    interactionSource = nextInteractionSource
                ) {
                    Text(getText(R.string.next_card))
                }
            }
        }
    }
}

/** The choice picked but not yet submitted (when confirm is on), with a Check button to submit it. */
@Composable
fun MCConfirmButton(state: StudyState, pending: String?, onConfirm: (String) -> Unit) {
    val dimensions = LocalStudiareDimensions.current
    if (state.requireConfirmTap && pending != null && !state.correctAnswerFound) {
        Button(
            onClick = { onConfirm(pending) },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .withShortcut(Key.Enter, "↵") { onConfirm(pending) },
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) { Text(getText(R.string.check_answer)) }
    }
}
