package net.ericclark.studiare.studymodes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import net.ericclark.studiare.AdaptiveSessionTitle
import net.ericclark.studiare.EscapeKeyGuard
import net.ericclark.studiare.autoFocusable
import net.ericclark.studiare.rememberMainContentReady
import net.ericclark.studiare.sessionCardContainerTransform
import net.ericclark.studiare.DifficultySlider
import net.ericclark.studiare.MarkKnownButton
import net.ericclark.studiare.CustomTopAppBar
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.LocalWindowWidthSizeClass
import net.ericclark.studiare.QuizCardContent
import net.ericclark.studiare.R
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.CardSide
import net.ericclark.studiare.data.DifficultySetting
import net.ericclark.studiare.data.resolvePromptSide
import net.ericclark.studiare.data.SchedulingMode
import net.ericclark.studiare.data.StudyState
import net.ericclark.studiare.data.asString
import net.ericclark.studiare.screens.Screens.EditCardDialog
import net.ericclark.studiare.screens.Screens.StudyCompletionScreen
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.stepVerticalListIndex
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

/**
 * Audio-answer multiple choice: the prompt shows as text (like Multiple Choice), but the N
 * candidate answers are unlabeled audio clips — tap one to hear it and arm it, then tap the
 * dedicated Submit button to commit it. The button never shows the answer text, even on reveal,
 * since identifying it by ear is the entire point of the exercise (showing the text would make it
 * indistinguishable from Multiple Choice).
 */
@Composable
fun HearMatchScreen(navController: NavController, viewModel: FlashcardViewModel) {
    val state = viewModel.studyState ?: return
    val mainContentReady = rememberMainContentReady()
    ApplyAutoAdvance(state, viewModel)
    val audioController = rememberListenAudioController()
    audioController.speechRate = state.audioPlaybackSpeed
    audioController.replayCount = state.audioReplayCount

    LaunchedEffect(state.currentCardIndex, state.sessionId) {
        viewModel.generateOptionsForCurrentCardIfNeeded()
    }

    val card = state.shuffledCards.getOrNull(state.currentCardIndex)
    val promptSide = card?.let { resolvePromptSide(state.quizPromptSide, it, state.resolvedAutoByDeckSide) } ?: CardSide.FRONT
    val answerSide = promptSide.opposite()
    val deck = state.deckWithCards.deck
    val optionCards = remember(state.currentCardIndex, state.mcOptions) {
        val optionIds = state.mcOptions[card?.id] ?: emptyList()
        optionIds.mapNotNull { id -> state.deckWithCards.cards.find { it.id == id } }
    }
    // Resolved purely as the TTS source text / the value submitted — never rendered.
    val optionAnswerText = remember(optionCards, promptSide) { optionCards.map { it.textForSide(answerSide) } }
    val correctAnswer = card?.textForSide(answerSide)

    fun playOption(index: Int) {
        val optionCard = optionCards.getOrNull(index) ?: return
        audioController.play(optionCard.textForSide(answerSide), optionCard.notesForSide(answerSide), deck.languageForSide(answerSide))
    }

    suspend fun playOptionAndAwait(index: Int) {
        val optionCard = optionCards.getOrNull(index) ?: return
        audioController.playAndAwait(optionCard.textForSide(answerSide), optionCard.notesForSide(answerSide), deck.languageForSide(answerSide))
    }

    var armedIndex by remember(state.currentCardIndex) { mutableStateOf<Int?>(null) }
    var focusedOptionIndex by remember(state.currentCardIndex) { mutableStateOf<Int?>(null) }
    val focusRequester = remember { FocusRequester() }
    var showEditDialog by remember { mutableStateOf(false) }
    // Open by default (to Progress) on extended/desktop-sized displays, where the sheet docks
    // as a standard, always-visible panel rather than a dismissible modal.
    val isDesktopWidth = net.ericclark.studiare.LocalIsDesktopWidth.current
    var sheetTab by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(if (isDesktopWidth && viewModel.sessionSideSheetOpen.value) net.ericclark.studiare.screens.UI_Components.SessionSheetTab.PROGRESS else null)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    if (showEditDialog) {
        card?.let { c -> EditCardDialog(cardToEdit = c, viewModel = viewModel, onDismiss = { showEditDialog = false }, snackbarHostState = snackbarHostState) }
    }

    // Auto-play every option once, front to back, when the setting is on — sequenced with
    // playAndAwait so clips never overlap/cut each other off on the single shared SpeechEngine.
    LaunchedEffect(state.currentCardIndex, card?.id, state.hearMatchAutoPlayAllOptions) {
        if (state.hearMatchAutoPlayAllOptions && !state.correctAnswerFound) {
            optionCards.indices.forEach { index -> playOptionAndAwait(index) }
        }
    }

    fun tap(index: Int) {
        if (state.correctAnswerFound) return
        armedIndex = index
        playOption(index)
    }

    fun submitArmed() {
        val index = armedIndex ?: return
        val answer = optionAnswerText.getOrNull(index) ?: return
        viewModel.submitFlashcardQuizAnswer(answer)
        armedIndex = null
    }

    if (state.isComplete) {
        StudyCompletionScreen(navController = navController, viewModel = viewModel)
        return
    }

    Scaffold(
        modifier = Modifier.sessionCardContainerTransform(state.sessionId),
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.HEAR_MATCH,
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
            screenId = ShortcutScreen.HEAR_MATCH,
            sheetTab = sheetTab,
            onTabChange = { sheetTab = it },
            onDismiss = { sheetTab = null },
            padding = padding
        ) { padding ->
        val windowWidthSizeClass = LocalWindowWidthSizeClass.current
        val dimensions = LocalStudiareDimensions.current
        val numberKeyMap = remember {
            mapOf(
                Key.One to 0, Key.NumPad1 to 0, Key.Two to 1, Key.NumPad2 to 1,
                Key.Three to 2, Key.NumPad3 to 2, Key.Four to 3, Key.NumPad4 to 3,
                Key.Five to 4, Key.NumPad5 to 4, Key.Six to 5, Key.NumPad6 to 5,
                Key.Seven to 6, Key.NumPad7 to 6, Key.Eight to 7, Key.NumPad8 to 7,
                Key.Nine to 8, Key.NumPad9 to 8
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
                .clearKeyboardFocusOnPointerDown { focusedOptionIndex = null }
                .autoFocusable(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    val currentCard = card ?: return@onPreviewKeyEvent false
                    if (state.correctAnswerFound) {
                        when (event.key) {
                            Key.Spacebar, Key.Enter, Key.NumPadEnter, Key.DirectionRight -> { viewModel.nextCard(); true }
                            Key.DirectionLeft -> { viewModel.previousCard(); true }
                            Key.K, Key.U -> { viewModel.toggleCardKnownStatus(currentCard); true }
                            Key.E -> { showEditDialog = true; true }
                            Key.One, Key.NumPad1 -> {
                                if (state.schedulingMode == SchedulingMode.FSRS) viewModel.submitFsrsGrade(1)
                                else viewModel.updateCardDifficulty(currentCard, DifficultySetting.ONE)
                                true
                            }
                            Key.Two, Key.NumPad2 -> {
                                if (state.schedulingMode == SchedulingMode.FSRS) viewModel.submitFsrsGrade(2)
                                else viewModel.updateCardDifficulty(currentCard, DifficultySetting.TWO)
                                true
                            }
                            Key.Three, Key.NumPad3 -> {
                                if (state.schedulingMode == SchedulingMode.FSRS) viewModel.submitFsrsGrade(3)
                                else viewModel.updateCardDifficulty(currentCard, DifficultySetting.THREE)
                                true
                            }
                            Key.Four, Key.NumPad4 -> {
                                if (state.schedulingMode == SchedulingMode.FSRS) viewModel.submitFsrsGrade(4)
                                else viewModel.updateCardDifficulty(currentCard, DifficultySetting.FOUR)
                                true
                            }
                            Key.Five, Key.NumPad5 -> {
                                if (state.schedulingMode != SchedulingMode.FSRS) {
                                    viewModel.updateCardDifficulty(currentCard, DifficultySetting.FIVE)
                                    true
                                } else false
                            }
                            else -> false
                        }
                    } else {
                        val optIdx = numberKeyMap[event.key]
                        when {
                            optIdx != null && optIdx in optionAnswerText.indices -> {
                                focusedOptionIndex = optIdx
                                tap(optIdx)
                                true
                            }
                            event.key == Key.DirectionDown -> {
                                focusedOptionIndex = stepVerticalListIndex(focusedOptionIndex, TileNavDirection.DOWN, optionAnswerText.size)
                                focusedOptionIndex != null
                            }
                            event.key == Key.DirectionUp -> {
                                focusedOptionIndex = stepVerticalListIndex(focusedOptionIndex, TileNavDirection.UP, optionAnswerText.size)
                                focusedOptionIndex != null
                            }
                            event.key == Key.R -> {
                                val target = armedIndex ?: focusedOptionIndex
                                if (target != null && target in optionAnswerText.indices) {
                                    playOption(target)
                                    true
                                } else false
                            }
                            event.key == Key.Spacebar -> {
                                val target = focusedOptionIndex ?: armedIndex
                                when {
                                    target != null && armedIndex == target -> { submitArmed(); true }
                                    target != null && target in optionAnswerText.indices -> { tap(target); true }
                                    else -> false
                                }
                            }
                            event.key == Key.Enter || event.key == Key.NumPadEnter -> {
                                when {
                                    armedIndex != null && (focusedOptionIndex == null || focusedOptionIndex == armedIndex) -> {
                                        submitArmed()
                                        true
                                    }
                                    focusedOptionIndex != null && focusedOptionIndex!! in optionAnswerText.indices -> {
                                        tap(focusedOptionIndex!!)
                                        true
                                    }
                                    else -> false
                                }
                            }
                            event.key == Key.Escape -> {
                                if (focusedOptionIndex != null || armedIndex != null) {
                                    EscapeKeyGuard.suppressNextKeyUp = true
                                    focusedOptionIndex = null
                                    armedIndex = null
                                    true
                                } else false
                            }
                            event.key == Key.DirectionLeft -> { viewModel.previousCard(); true }
                            event.key == Key.K || event.key == Key.U -> { viewModel.toggleCardKnownStatus(currentCard); true }
                            else -> false
                        }
                    }
                }
        ) {
        val visibleFocusedOptionIndex = if (net.ericclark.studiare.LocalDockedSheetHasFocus.current) null else focusedOptionIndex
        if (windowWidthSizeClass != WindowWidthSizeClass.Compact) {
            Row(modifier = Modifier.padding(padding).fillMaxSize().padding(dimensions.paddingMedium)) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                    QuizCardContent(state = state, viewModel = viewModel, modifier = Modifier.fillMaxSize(), showNavigation = true, showIndex = !state.continuousSession)
                }
                Spacer(Modifier.width(dimensions.spacingLarge))
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    HearMatchOptionList(state, optionAnswerText, correctAnswer, armedIndex, visibleFocusedOptionIndex, audioController.isPlaying, ::tap)
                    HearMatchSubmitButton(state = state, armedIndex = armedIndex, onSubmit = ::submitArmed)
                    if (state.schedulingMode != SchedulingMode.FSRS && !state.hideDifficultySelection && state.correctAnswerFound && card != null) {
                        var difficulty by remember(card) { mutableStateOf(card.difficulty) }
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
                                MarkKnownButton(isKnown = card.isKnown, onClick = { viewModel.toggleCardKnownStatus(card) })
                            }
                        }
                    }
                    MCFeedbackArea(state = state, viewModel = viewModel)
                }
            }
        } else {
            Column(modifier = Modifier.padding(padding).fillMaxSize().padding(dimensions.paddingMedium)) {
                Box(modifier = Modifier.weight(0.4f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    QuizCardContent(state = state, viewModel = viewModel, modifier = Modifier.fillMaxSize(), showNavigation = true, showIndex = !state.continuousSession)
                }
                Spacer(Modifier.height(dimensions.spacingMedium))
                Column(modifier = Modifier.weight(0.6f).fillMaxWidth()) {
                    HearMatchOptionList(state, optionAnswerText, correctAnswer, armedIndex, visibleFocusedOptionIndex, audioController.isPlaying, ::tap)
                    HearMatchSubmitButton(state = state, armedIndex = armedIndex, onSubmit = ::submitArmed)
                    if (state.schedulingMode != SchedulingMode.FSRS && !state.hideDifficultySelection && state.correctAnswerFound && card != null) {
                        var difficulty by remember(card) { mutableStateOf(card.difficulty) }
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
                                MarkKnownButton(isKnown = card.isKnown, onClick = { viewModel.toggleCardKnownStatus(card) })
                            }
                        }
                    }
                    MCFeedbackArea(state = state, viewModel = viewModel)
                }
            }
        }
        }
        }
        }
    }
}

@Composable
private fun HearMatchOptionList(
    state: StudyState,
    optionAnswerText: List<String>,
    correctAnswer: String?,
    armedIndex: Int?,
    focusedIndex: Int?,
    isPlaying: Boolean,
    onTap: (Int) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val optionKeys = remember {
        listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
    }
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = dimensions.paddingSmall),
        verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
    ) {
        itemsIndexed(optionAnswerText) { index, answer ->
            if (!state.correctAnswerFound || answer == correctAnswer) {
                HearMatchOptionButton(
                    index = index,
                    isArmed = armedIndex == index,
                    isKeyboardFocused = !state.correctAnswerFound && focusedIndex == index,
                    isPlaying = isPlaying && armedIndex == index,
                    isCorrectOption = state.correctAnswerFound && answer == correctAnswer,
                    shortcutKey = if (!state.correctAnswerFound && index in optionKeys.indices) optionKeys[index] else null,
                    onTap = { onTap(index) }
                )
            }
        }
    }
}

/** Commits the armed option — the only way to answer, mirroring `MCConfirmButton`'s shape. */
@Composable
private fun HearMatchSubmitButton(state: StudyState, armedIndex: Int?, onSubmit: () -> Unit) {
    val dimensions = LocalStudiareDimensions.current
    if (armedIndex != null && !state.correctAnswerFound) {
        Spacer(Modifier.height(dimensions.spacingSmall))
        Button(
            onClick = onSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .withShortcut(Key.Enter, "↵") { onSubmit() },
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) { Text(getText(R.string.submit)) }
    }
}

/**
 * One audio-answer option. Never shows the answer text — only its index — plus a speaker icon;
 * on reveal, only the correct option's border/background highlights, same color logic as
 * `MCChoiceButton` in `MultipleChoiceMode.kt`.
 */
@Composable
fun HearMatchOptionButton(
    index: Int,
    isArmed: Boolean,
    isPlaying: Boolean,
    isCorrectOption: Boolean,
    onTap: () -> Unit,
    isKeyboardFocused: Boolean = false,
    shortcutKey: Key? = null
) {
    val dimensions = LocalStudiareDimensions.current
    val correctColor = Color(0xFF22C55E)
    val defaultContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val defaultContentColor = MaterialTheme.colorScheme.onSurface

    val targetContainerColor = if (isCorrectOption) correctColor.copy(alpha = 0.2f) else defaultContainerColor
    val targetBorderColor = when {
        isCorrectOption -> correctColor
        isKeyboardFocused || isArmed -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val containerColor by animateColorAsState(targetContainerColor, tween(300), label = "hearMatchContainerColor")
    val borderColor by animateColorAsState(targetBorderColor, tween(300), label = "hearMatchBorderColor")

    Button(
        onClick = onTap,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .border(
                width = if (isKeyboardFocused) 3.dp else 2.dp,
                color = borderColor,
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            )
            .let { m ->
                if (shortcutKey != null) m.withShortcut(shortcutKey, "${index + 1}") { onTap() } else m
            },
        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = defaultContentColor,
            disabledContainerColor = if (isCorrectOption) correctColor else MaterialTheme.colorScheme.surfaceContainer,
            disabledContentColor = if (isCorrectOption) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        ),
        contentPadding = PaddingValues(dimensions.paddingMedium)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = if (isPlaying) MaterialTheme.colorScheme.primary else defaultContentColor)
            Spacer(Modifier.width(dimensions.spacingSmall))
            Text(
                text = stringResource(R.string.hear_match_option_label_format, index + 1),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
