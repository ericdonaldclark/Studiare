package net.ericclark.studiare.studymodes
import net.ericclark.studiare.components.typingAnswerMatches

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import net.ericclark.studiare.EscapeKeyGuard
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.R
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.autoFocusable
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.components.speech.AnswerMatcher
import net.ericclark.studiare.data.CardSide
import net.ericclark.studiare.data.DifficultySetting
import net.ericclark.studiare.data.SchedulingMode
import net.ericclark.studiare.data.resolvePromptSide
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.stepVerticalListIndex
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

/**
 * Typed-answer listening mode — Speech-to-Text (practice) and Listen & Type (quiz) collapsed into
 * one screen, since the only real difference between them is `state.isGraded`:
 * - **Practice** (`!isGraded`, "Speech-to-Text"): dictation. The back audio auto-plays right after
 *   the front — that *is* the exercise, hearing it and writing down what you heard — and stays
 *   ungraded (ordinary review bookkeeping only, same as `TypingMode.kt`'s practice screen).
 * - **Quiz** (`isGraded`, "Listen & Type"): translation/recall. Only the front plays; the back is
 *   never given as an audio hint and must be recalled from memory, graded via
 *   [FlashcardViewModel.submitListenAnswer] (Unicode-aware exact match via [AnswerMatcher], not
 *   Typing's ASCII space-stripped compare).
 *
 * Both share the same submit/reveal path (`submitListenAnswer` already branches on `isGraded`
 * internally via `processCardReview`), so there's no separate ungraded code path to maintain.
 */
@Composable
fun TypedListenScreen(navController: NavController, viewModel: FlashcardViewModel) {
    val audioController = rememberListenAudioController()

    ListenModeShell(
        navController, viewModel, ShortcutScreen.LISTEN_TYPE
    ) { state, padding ->
        ApplyAutoAdvance(state, viewModel)
        val dimensions = LocalStudiareDimensions.current
        val card = state.shuffledCards[state.currentCardIndex]
        // Per-session listening settings: playback speed and how many times a clip plays.
        audioController.speechRate = state.audioPlaybackSpeed
        audioController.replayCount = state.audioReplayCount
        val deck = state.deckWithCards.deck
        val promptSide = resolvePromptSide(state.quizPromptSide, card, state.resolvedAutoByDeckSide)
        val answerSide = promptSide.opposite()
        val answerText = card.textForSide(answerSide)
        val isGraded = state.isGraded
        val useMultipleChoice = state.typedListenUseMultipleChoice

        LaunchedEffect(state.currentCardIndex, state.sessionId, useMultipleChoice) {
            if (useMultipleChoice) viewModel.generateOptionsForCurrentCardIfNeeded()
        }
        val mcOptions = remember(state.currentCardIndex, state.mcOptions, useMultipleChoice) {
            if (!useMultipleChoice) emptyList() else {
                val optionIds = state.mcOptions[card.id] ?: emptyList()
                optionIds.mapNotNull { id -> state.deckWithCards.cards.find { it.id == id } }
                    .map { if (promptSide == CardSide.FRONT) it.back else it.front }
            }
        }

        var answerInput by remember(state.currentCardIndex) { mutableStateOf("") }
        var focusedOptionIndex by remember(state.currentCardIndex) { mutableStateOf<Int?>(null) }
        val screenFocusRequester = remember { FocusRequester() }
        val inputController = net.ericclark.studiare.components.rememberLetterInputController()
        // The answer is typed into the same input as Typing, which opens the keyboard when the card loads
        LaunchedEffect(state.currentCardIndex, state.correctAnswerFound, useMultipleChoice) {
            if (!state.correctAnswerFound && !useMultipleChoice) inputController.show()
        }

        // Practice: the back audio IS the prompt (dictation) — auto-play it right after the
        // front, same as the original Speech-to-Text always did. Quiz: only the front plays; the
        // back must be recalled from memory (Listen & Type never gives it as an audio hint).
        // playAndAwait (not play() + a guessed delay) waits for the front clip to actually finish
        // before starting the back one — a fixed delay either cut the front off early or left
        // dead air, and either way the second speak() call would preempt the first mid-sentence
        // since they share one underlying engine.
        LaunchedEffect(state.currentCardIndex, card.id, isGraded) {
            audioController.playAndAwait(card.textForSide(promptSide), card.notesForSide(promptSide), deck.languageForSide(promptSide))
            if (!isGraded && !state.correctAnswerFound) {
                audioController.playAndAwait(answerText, card.notesForSide(answerSide), deck.languageForSide(answerSide))
            }
        }

        fun playAnswerAudio() {
            audioController.play(answerText, card.notesForSide(answerSide), deck.languageForSide(answerSide))
        }

        fun replay() {
            // Replays whatever audio *is* the exercise: the dictation target in practice, the
            // prompt cue in quiz.
            if (isGraded) {
                audioController.play(card.textForSide(promptSide), card.notesForSide(promptSide), deck.languageForSide(promptSide))
            } else {
                playAnswerAudio()
            }
        }

        fun submit(answer: String = answerInput) {
            val correct = typingAnswerMatches(answer, answerText, state.typingIgnoreFormatting)
            viewModel.submitListenAnswer(answer, correct)
            if (correct) playAnswerAudio()
        }

        // Typing the last letter of a correct answer submits it straight away, same as Scored Typing.
        // A wrong answer waits for Submit or Enter. The auto-advance option decides whether it then moves on.
        fun onAnswerTyped(typed: String) {
            val letterCount = answerText.count { !it.isWhitespace() }
            val next = typed.filter { !it.isWhitespace() }.take(letterCount)
            answerInput = next
            if (next.length == letterCount && typingAnswerMatches(next, answerText, state.typingIgnoreFormatting)) {
                submit(next)
            }
        }

        val numberKeyMap = remember {
            mapOf(
                Key.One to 0, Key.NumPad1 to 0, Key.Two to 1, Key.NumPad2 to 1,
                Key.Three to 2, Key.NumPad3 to 2, Key.Four to 3, Key.NumPad4 to 3,
                Key.Five to 4, Key.NumPad5 to 4, Key.Six to 5, Key.NumPad6 to 5,
                Key.Seven to 6, Key.NumPad7 to 6, Key.Eight to 7, Key.NumPad8 to 7,
                Key.Nine to 8, Key.NumPad9 to 8
            )
        }
        val optionKeys = remember {
            listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clearKeyboardFocusOnPointerDown { focusedOptionIndex = null }
                .autoFocusable(screenFocusRequester, enabled = state.correctAnswerFound || useMultipleChoice)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    if (state.correctAnswerFound) {
                        val isFsrsDue = state.schedulingMode == SchedulingMode.FSRS && !state.incorrectCardIds.contains(card.id)
                        when (event.key) {
                            Key.Spacebar, Key.Enter, Key.NumPadEnter, Key.DirectionRight -> {
                                if (!isFsrsDue) { viewModel.nextCard(); true } else false
                            }
                            Key.DirectionLeft -> { viewModel.previousCard(); true }
                            Key.R -> { playAnswerAudio(); true }
                            Key.K, Key.U -> { viewModel.toggleCardKnownStatus(card); true }
                            Key.One, Key.NumPad1 -> if (!isFsrsDue) { viewModel.updateCardDifficulty(card, DifficultySetting.ONE); true } else false
                            Key.Two, Key.NumPad2 -> {
                                if (isFsrsDue) viewModel.submitFsrsGrade(2) else viewModel.updateCardDifficulty(card, DifficultySetting.TWO)
                                true
                            }
                            Key.Three, Key.NumPad3 -> {
                                if (isFsrsDue) viewModel.submitFsrsGrade(3) else viewModel.updateCardDifficulty(card, DifficultySetting.THREE)
                                true
                            }
                            Key.Four, Key.NumPad4 -> {
                                if (isFsrsDue) viewModel.submitFsrsGrade(4) else viewModel.updateCardDifficulty(card, DifficultySetting.FOUR)
                                true
                            }
                            Key.Five, Key.NumPad5 -> if (!isFsrsDue) { viewModel.updateCardDifficulty(card, DifficultySetting.FIVE); true } else false
                            else -> false
                        }
                    } else if (useMultipleChoice) {
                        val optIdx = numberKeyMap[event.key]
                        when {
                            optIdx != null && optIdx in mcOptions.indices -> {
                                viewModel.submitFlashcardQuizAnswer(mcOptions[optIdx])
                                true
                            }
                            event.key == Key.DirectionDown -> {
                                focusedOptionIndex = stepVerticalListIndex(focusedOptionIndex, TileNavDirection.DOWN, mcOptions.size)
                                focusedOptionIndex != null
                            }
                            event.key == Key.DirectionUp -> {
                                focusedOptionIndex = stepVerticalListIndex(focusedOptionIndex, TileNavDirection.UP, mcOptions.size)
                                focusedOptionIndex != null
                            }
                            event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Spacebar -> {
                                val idx = focusedOptionIndex
                                if (idx != null && idx in mcOptions.indices) {
                                    viewModel.submitFlashcardQuizAnswer(mcOptions[idx])
                                    true
                                } else false
                            }
                            event.key == Key.R -> { replay(); true }
                            event.key == Key.Escape -> {
                                if (focusedOptionIndex != null) {
                                    EscapeKeyGuard.suppressNextKeyUp = true
                                    focusedOptionIndex = null
                                    true
                                } else false
                            }
                            event.key == Key.DirectionLeft -> { viewModel.previousCard(); true }
                            else -> false
                        }
                    } else {
                        false
                    }
                }
        ) {
        ListenModeLayout(
            state = state,
            viewModel = viewModel,
            padding = padding,
            overrideSide = if (state.correctAnswerFound) answerSide else promptSide
        ) {
            TooltipIconButton(
                description = getText(R.string.replay),
                onClick = { replay() },
                modifier = Modifier.withShortcut(Key.R, "R") { replay() }
            ) { Icon(Icons.Default.Replay, contentDescription = getText(R.string.replay)) }

            Spacer(Modifier.height(dimensions.spacingMedium))

            if (!state.correctAnswerFound && useMultipleChoice) {
                val dockedSheetHasFocus = net.ericclark.studiare.LocalDockedSheetHasFocus.current
                mcOptions.forEachIndexed { index, option ->
                    MCChoiceButton(
                        text = option,
                        index = index,
                        state = state,
                        isKeyboardFocused = !dockedSheetHasFocus && focusedOptionIndex == index,
                        shortcutKey = optionKeys.getOrNull(index),
                        onClick = { viewModel.submitFlashcardQuizAnswer(option) }
                    )
                    Spacer(Modifier.height(dimensions.spacingSmall))
                }
            } else if (!state.correctAnswerFound) {
                // Same input as Typing: letter boxes with the length hint, the centred outlined box without it
                TypingScoredInput(
                    value = answerInput,
                    onValueChange = { typed -> onAnswerTyped(typed) },
                    answerText = answerText,
                    isError = state.lastIncorrectAnswer != null,
                    inputController = inputController,
                    onSubmit = { submit() },
                    showCorrectLetters = state.showCorrectLetters,
                    correctAnswer = answerText,
                    enabled = true,
                    showLengthHint = state.typingShowLengthHint,
                    disableAutocorrect = state.typingDisableAutocorrect
                )
                if (state.lastIncorrectAnswer != null) {
                    Spacer(Modifier.height(dimensions.spacingSmall))
                    val message = if (state.lastIncorrectAnswer.isNotEmpty()) {
                        stringResource(R.string.incorrect_guess_feedback_format, state.lastIncorrectAnswer)
                    } else {
                        getText(R.string.try_again_reveal_feedback)
                    }
                    Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(dimensions.spacingSmall))
                Button(
                    onClick = { submit() },
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .withShortcut(Key.Enter, "↵", centerOnTarget = true) { submit() }
                ) { Text(getText(R.string.submit)) }
            } else if (state.lastIncorrectAnswer == null) {
                Text(getText(R.string.correct_exclamation), color = Color(0xFF22C55E), style = MaterialTheme.typography.titleLarge)
            }

            Spacer(Modifier.height(dimensions.spacingMedium))

            ListenModeFooter(
                state = state,
                viewModel = viewModel,
                primaryLabel = getText(R.string.get_answer),
                onPrimaryAction = {
                    viewModel.revealAnswer()
                    playAnswerAudio()
                }
            )
        }
        }
    }
}
