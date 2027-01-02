package net.ericclark.studiare.studymodes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.ericclark.studiare.AdaptiveSessionTitle
import net.ericclark.studiare.rememberMainContentReady
import net.ericclark.studiare.sessionCardContainerTransform
import net.ericclark.studiare.CustomTopAppBar
import net.ericclark.studiare.DifficultySlider
import net.ericclark.studiare.MarkKnownButton
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.LocalWindowWidthSizeClass
import net.ericclark.studiare.QuizCardContent
import net.ericclark.studiare.R
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.TooltipFilledTonalIconButton
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.hintBadge
import net.ericclark.studiare.withCtrlShortcut
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.components.speech.AnswerMatcher
import net.ericclark.studiare.components.speech.RecognitionFailureReason
import net.ericclark.studiare.components.speech.RecognitionResult
import net.ericclark.studiare.components.speech.SpeechEngine
import net.ericclark.studiare.components.speech.SpeechRecognitionEngine
import net.ericclark.studiare.components.speech.WhisperModelSize
import net.ericclark.studiare.data.Card
import net.ericclark.studiare.data.CardSide
import net.ericclark.studiare.data.asString
import net.ericclark.studiare.data.Deck
import net.ericclark.studiare.data.MediaType
import net.ericclark.studiare.data.SchedulingMode
import net.ericclark.studiare.data.StudyState
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.screens.Screens.EditCardDialog
import net.ericclark.studiare.screens.Screens.StudyCompletionScreen

/**
 * Shared plumbing for the two speech-based study modes (Typed Listen — "Listening" — and Spoken
 * Listen — "Speaking" — see the Studiare roadmap plan; each pair collapsed into one mode since
 * practice vs quiz is purely a function of `isGraded`). Handles the completion-screen hand-off and
 * top app bar exactly like every other mode screen; the mode-specific body (card, input, buttons)
 * is supplied by [content]. [titleFormatRes] names the deck-title format (the mode name itself no
 * longer varies by practice/quiz, just like every other mode).
 */
@Composable
fun ListenModeShell(
    navController: NavController,
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    content: @Composable (state: StudyState, padding: PaddingValues) -> Unit
) {
    val state = viewModel.studyState ?: return
    val mainContentReady = rememberMainContentReady()
    var showEditDialog by remember { mutableStateOf(false) }
    // Open by default (to Progress) on extended/desktop-sized displays, where the sheet docks
    // as a standard, always-visible panel rather than a dismissible modal.
    val isDesktopWidth = net.ericclark.studiare.LocalIsDesktopWidth.current
    var sheetTab by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(if (isDesktopWidth && viewModel.sessionSideSheetOpen.value) net.ericclark.studiare.screens.UI_Components.SessionSheetTab.PROGRESS else null)
    }

    if (state.isComplete) {
        StudyCompletionScreen(navController = navController, viewModel = viewModel)
        return
    }

    val snackbarHostState = remember { SnackbarHostState() }
    if (showEditDialog) {
        state.shuffledCards.getOrNull(state.currentCardIndex)?.let { card ->
            EditCardDialog(cardToEdit = card, viewModel = viewModel, onDismiss = { showEditDialog = false }, snackbarHostState = snackbarHostState)
        }
    }

    Scaffold(
        modifier = Modifier.sessionCardContainerTransform(state.sessionId),
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = screenId,
                title = {
                    AdaptiveSessionTitle(state, suppressTimerPill = sheetTab != null && net.ericclark.studiare.LocalIsDesktopWidth.current)
                },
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
                    // Never a Learn mode — gated on having found the correct answer.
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
            screenId = screenId,
            sheetTab = sheetTab,
            onTabChange = { sheetTab = it },
            onDismiss = { sheetTab = null },
            padding = padding
        ) { innerPadding ->
        AnimatedVisibility(
            visible = mainContentReady,
            enter = fadeIn(),
            exit = ExitTransition.None,
            modifier = Modifier.fillMaxSize()
        ) {
            content(state, innerPadding)
        }
        }
    }
}

/**
 * The card + mode-specific body for all four modes, branching on window width the same way
 * every other quiz-style mode does (`TypingMode.kt`'s `PortraitQuizLayout`/`LandscapeQuizLayout`)
 * — the 4 new modes originally used one plain vertical `Column` regardless of width. On a wide
 * window (Chromebook, tablet landscape) `QuizCardContent`'s default sizing is `fillMaxWidth()` +
 * `aspectRatio(1.6f)`, so its *height* scales with the window's full width — on a 1600dp-wide
 * Chromebook window that's an ~1000dp-tall card, leaving no room for anything below it. Confining
 * the card to one side of a `Row` (as every other mode already does) bounds it by that half's
 * width instead of the whole window's.
 *
 * [belowCard] is the mode-specific area (replay/mic button, input field, footer) — scrollable on
 * the wide layout since it sits in a fixed-height column alongside the card.
 */
@Composable
fun ListenModeLayout(
    state: StudyState,
    viewModel: FlashcardViewModel,
    padding: PaddingValues,
    overrideSide: CardSide?,
    belowCard: @Composable () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current

    if (windowWidthSizeClass != WindowWidthSizeClass.Compact) {
        Row(
            modifier = Modifier.padding(padding).fillMaxSize().padding(dimensions.paddingMedium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                QuizCardContent(state = state, viewModel = viewModel, modifier = Modifier.fillMaxSize(), overrideSide = overrideSide, showIndex = !state.continuousSession)
            }
            Spacer(Modifier.width(dimensions.spacingLarge))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                belowCard()
            }
        }
    } else {
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .padding(dimensions.paddingMedium),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            QuizCardContent(state = state, viewModel = viewModel, overrideSide = overrideSide, showIndex = !state.continuousSession)
            Spacer(Modifier.height(dimensions.spacingMedium))
            belowCard()
        }
    }
}

/** The text on [side] of [this] card — front or back, whichever is asked for. */
fun Card.textForSide(side: CardSide): String = if (side == CardSide.FRONT) front else back

/**
 * The plain-text/rich-text notes on [side], HTML-stripped and joined — the same construction
 * `AudioStudyService` uses for what it speaks alongside the card text.
 */
fun Card.notesForSide(side: CardSide): String {
    val notes = if (side == CardSide.FRONT) frontNotes else backNotes
    return notes.filter { it.type == MediaType.PLAIN_TEXT || it.type == MediaType.RICH_TEXT }
        .joinToString(". ") { it.content.replace(Regex("<[^>]*>"), "") }
}

/** The deck's language code for [side]. */
fun Deck.languageForSide(side: CardSide): String = if (side == CardSide.FRONT) frontLanguage else backLanguage

fun CardSide.opposite(): CardSide = if (this == CardSide.FRONT) CardSide.BACK else CardSide.FRONT

/** Owns one [SpeechEngine] for a screen's lifetime and exposes simple play control. */
class ListenAudioController(private val engine: SpeechEngine) {
    var isPlaying by mutableStateOf(false)
        private set

    /** Per-session settings, set by the screen before it plays: speech rate (1.0 = normal) and how many times a clip plays. */
    var speechRate: Float = 1f
    var replayCount: Int = 1

    private val job = kotlinx.coroutines.SupervisorJob()
    private val scope = kotlinx.coroutines.CoroutineScope(job + kotlinx.coroutines.Dispatchers.Main)

    fun play(text: String, notes: String?, languageCode: String) {
        scope.launch {
            isPlaying = true
            try {
                repeat(replayCount.coerceAtLeast(1)) { engine.speak(text, notes, languageCode, speechRate = speechRate) }
            } finally {
                isPlaying = false
            }
        }
    }

    /**
     * Like [play], but suspends until the audio actually finishes instead of firing-and-forgetting
     * — for sequencing two clips back to back (e.g. Speech-to-Text's front-then-back autoplay),
     * where [play] plus a fixed `delay()` guess would either cut the first clip off (too short a
     * guess) or leave dead air (too long), and either way lets the second `speak()` call preempt
     * the first mid-sentence since they share one underlying engine.
     */
    suspend fun playAndAwait(text: String, notes: String?, languageCode: String) {
        isPlaying = true
        try {
            repeat(replayCount.coerceAtLeast(1)) { engine.speak(text, notes, languageCode, speechRate = speechRate) }
        } finally {
            isPlaying = false
        }
    }

    fun release() {
        job.cancel()
        engine.release()
    }
}

@Composable
fun rememberListenAudioController(): ListenAudioController {
    val context = LocalContext.current
    val controller = remember { ListenAudioController(SpeechEngine(context)) }
    DisposableEffect(Unit) { onDispose { controller.release() } }
    return controller
}

@Composable
fun rememberSpeechRecognitionEngine(): SpeechRecognitionEngine {
    val context = LocalContext.current
    val engine = remember { SpeechRecognitionEngine(context) }
    DisposableEffect(Unit) { onDispose { engine.release() } }
    return engine
}

/**
 * The bottom control for all four modes: while not yet answered, one primary action button
 * ([primaryLabel]/[onPrimaryAction] — "Reveal" for the verified modes, "I Said It" for
 * Text-to-Speech); once answered, either FSRS's Hard/Good/Easy (when the session is
 * FSRS-scheduled — practice modes can be FSRS-scheduled too, same as Typing) or a plain "Next
 * Card" button. Mirrors `QuizBottomButton`/the FSRS block in `TypingMode.kt`, generalized with a
 * custom primary action since Text-to-Speech has nothing to "reveal".
 */
@Composable
fun ListenModeFooter(
    state: StudyState,
    viewModel: FlashcardViewModel,
    primaryLabel: String,
    onPrimaryAction: () -> Unit,
    primaryShortcutKey: Key = Key.G,
    primaryShortcutLabel: String = "G"
) {
    val dimensions = LocalStudiareDimensions.current
    val card = state.shuffledCards[state.currentCardIndex]
    val isFsrsGradingDue = state.schedulingMode == SchedulingMode.FSRS &&
        state.correctAnswerFound &&
        !state.incorrectCardIds.contains(card.id)

    if (!isFsrsGradingDue && state.correctAnswerFound && !state.hideDifficultySelection) {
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
                    .hintBadge("K")
            ) {
                MarkKnownButton(isKnown = card.isKnown, onClick = { viewModel.toggleCardKnownStatus(card) })
            }
        }
        Spacer(Modifier.height(dimensions.spacingMedium))
    }

    when {
        isFsrsGradingDue -> FsrsGradingButtons(state = state, viewModel = viewModel)
        state.correctAnswerFound -> {
            Button(
                onClick = { viewModel.nextCard() },
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .defaultMinSize(minHeight = 56.dp)
                    .withShortcut(Key.Enter, "↵") { viewModel.nextCard() },
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) { Text(getText(R.string.next_card)) }
        }
        else -> {
            // Outlined, not filled — this is the secondary/give-up action (Get Answer, or I Said
            // It's self-mark) next to a mode's own primary Submit button, not the main call to
            // action.
            OutlinedButton(
                onClick = onPrimaryAction,
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .defaultMinSize(minHeight = 56.dp)
                    .withShortcut(primaryShortcutKey, primaryShortcutLabel) { onPrimaryAction() },
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) { Text(primaryLabel) }
        }
    }
}

@Composable
private fun FsrsGradingButtons(state: StudyState, viewModel: FlashcardViewModel) {
    val dimensions = LocalStudiareDimensions.current
    var processingClick by remember(state.currentCardIndex) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Row(horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall), modifier = Modifier.fillMaxWidth()) {
        listOf(
            Triple(2, Color(0xFFFCBA03) to Color.Black, R.string.rating_hard),
            Triple(3, Color(0xFF488C4B) to Color.White, R.string.rating_good),
            Triple(4, Color(0xFF4287F5) to Color.White, R.string.rating_easy)
        ).forEach { (rating, colors, labelRes) ->
            val ratingKey = when (rating) {
                2 -> Key.Two
                3 -> Key.Three
                else -> Key.Four
            }
            val triggerGrade = {
                if (!processingClick) {
                    processingClick = true
                    scope.launch { delay(150); viewModel.submitFsrsGrade(rating) }
                }
            }
            Button(
                onClick = triggerGrade,
                colors = ButtonDefaults.buttonColors(containerColor = colors.first, contentColor = colors.second),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 56.dp)
                    .withShortcut(ratingKey, "$rating") { triggerGrade() },
                enabled = !processingClick,
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = state.nextIntervals[rating] ?: "", style = MaterialTheme.typography.labelSmall)
                    Text(getText(labelRes))
                }
            }
        }
    }
}

/**
 * Outcome of one mic attempt against [expectedAnswer], shared by Listen & Speak (answer hidden)
 * and Text-to-Speech (answer shown) so their mic-handling logic — and which failure maps to which
 * message — can't quietly drift apart between the two screens.
 */
sealed class SpokenAnswerOutcome {
    data class Correct(val heard: String) : SpokenAnswerOutcome()
    /** Recognized speech, but it didn't match — counts against the attempt limit. */
    data object NoMatch : SpokenAnswerOutcome()
    /** Nothing was heard — counts against the attempt limit, distinct wording from [NoMatch]. */
    data object NoSpeech : SpokenAnswerOutcome()
    /** Recognition itself isn't usable (no permission, no model + no system recognizer) — the
     *  caller should offer its escape hatch immediately rather than burn an attempt on a mic that
     *  can't work. */
    data class Unusable(val reason: RecognitionFailureReason) : SpokenAnswerOutcome()
}

suspend fun SpeechRecognitionEngine.classifySpokenAttempt(
    languageCode: String,
    whisperSize: WhisperModelSize?,
    expectedAnswer: String
): SpokenAnswerOutcome = when (val result = listen(languageCode = languageCode, whisperSize = whisperSize)) {
    is RecognitionResult.Recognized ->
        if (AnswerMatcher.matchesSpoken(result.text, expectedAnswer)) SpokenAnswerOutcome.Correct(result.text)
        else SpokenAnswerOutcome.NoMatch
    is RecognitionResult.Failed -> when (result.reason) {
        RecognitionFailureReason.NO_SPEECH_DETECTED -> SpokenAnswerOutcome.NoSpeech
        else -> SpokenAnswerOutcome.Unusable(result.reason)
    }
}

/**
 * Shown once, the first time a mic-based mode (Listen & Speak, Text-to-Speech) is opened with no
 * Whisper size picked yet. Same three sizes/descriptions as the Settings → Speech Recognition
 * section ([WhisperModelSize]); tapping a size's own download button starts the same download the
 * Settings screen would. While one size is downloading, the other two are hidden entirely (not
 * just disabled) and every other control (Back, Dismiss, the skip button) is disabled too -
 * Cancel, in that one card, is the only live control. Finishing a download does NOT auto-advance -
 * the now-downloaded size shows a checkmark instead of a download button, and the bottom button
 * becomes a plain "Next" (the question is already resolved, so it's no longer a skip).
 *
 * Content only - no [net.ericclark.studiare.AnimatedDialog]/[Surface] chrome of its own, so it can
 * be embedded inside the shared dialog shell alongside the other `SessionSetupFlow.kt` steps (its
 * only caller today). [canGoBack]/[onBack] add a bottom-left "Back" for every step after the
 * first. Before a model's downloaded: [onSkip] ("Skip for now"/"Next (Skip for now)") leaves
 * [FlashcardViewModel.hasPromptedWhisperModel] untouched, asking again next time; [onDismissPermanently]
 * ("Dismiss") marks it seen so this never asks again. [isLastStep] decides whether the skip button
 * reads "Skip for now" alone (nothing follows) or "Next (Skip for now)" (more steps do).
 */
@Composable
fun WhisperFirstUsePromptContent(
    viewModel: FlashcardViewModel,
    canGoBack: Boolean,
    onBack: () -> Unit,
    isLastStep: Boolean,
    onSkip: () -> Unit,
    onDismissPermanently: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    var downloadingSize by remember { mutableStateOf<WhisperModelSize?>(null) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val isDownloading = downloadingSize != null
    val currentWhisperModelId by viewModel.whisperModelSize.collectAsState()
    val hasChosenModel = currentWhisperModelId != null

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        downloadingSize = null
        downloadProgress = 0f
    }

    Column {
                Text(getText(R.string.whisper_first_use_title), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(dimensions.spacingMedium))
                Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(getText(R.string.whisper_first_use_body), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(dimensions.spacingSmall))
                    Text(
                        getText(R.string.whisper_built_in_fallback_note),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(dimensions.spacingMedium))
                    // Only the downloading size renders at all while one is in progress - no other
                    // size to pick (or accidentally tap) until it finishes or is cancelled.
                    WhisperModelSize.entries.filter { downloadingSize == null || it == downloadingSize }.forEach { size ->
                        val isDownloadingThis = downloadingSize == size
                        val isDownloadedThis = currentWhisperModelId == size.id
                        Card(
                            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(dimensions.paddingMedium)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            stringResource(R.string.whisper_model_name_and_size_format, size.asString(), stringResource(size.downloadSizeLabelResId)),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(stringResource(size.descriptionResId), style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Spacer(Modifier.width(dimensions.spacingSmall))
                                    when {
                                        isDownloadedThis -> Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color(0xFF22C55E),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        !isDownloadingThis -> TooltipFilledTonalIconButton(
                                            description = getText(R.string.download),
                                            enabled = !isDownloading,
                                            onClick = {
                                                downloadingSize = size
                                                downloadProgress = 0f
                                                downloadJob = viewModel.startWhisperModelDownload(
                                                    size = size,
                                                    onProgress = { downloadProgress = it },
                                                    // Stays on this step either way - the card just
                                                    // flips to "downloaded" instead of closing.
                                                    onComplete = {
                                                        downloadingSize = null
                                                        downloadJob = null
                                                        downloadProgress = 0f
                                                    }
                                                )
                                            }
                                        ) { Icon(Icons.Default.Download, getText(R.string.download)) }
                                    }
                                }
                                if (isDownloadingThis) {
                                    Spacer(Modifier.height(dimensions.spacingSmall))
                                    LinearProgressIndicator(
                                        progress = { downloadProgress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(dimensions.spacingSmall))
                                    TextButton(onClick = { cancelDownload() }) { Text(getText(R.string.cancel)) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(dimensions.spacingMedium))
                    Text(
                        getText(R.string.speech_settings_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(dimensions.spacingLarge))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    if (canGoBack) {
                        TextButton(
                            onClick = onBack,
                            enabled = !isDownloading,
                            modifier = if (!isDownloading) Modifier.withShortcut(Key.B, "B") { onBack() } else Modifier
                        ) { Text(getText(R.string.back)) }
                    }
                    Spacer(Modifier.weight(1f))
                    if (hasChosenModel) {
                        // Already resolved - a model's downloaded, so this is a genuine "Next,"
                        // not a skip.
                        Button(
                            onClick = onDismissPermanently,
                            enabled = !isDownloading,
                            modifier = if (!isDownloading) Modifier.withCtrlShortcut(
                                Key.Enter,
                                "Ctrl+↵",
                                aliasKeys = listOf(Key.NumPadEnter)
                            ) { onDismissPermanently() } else Modifier,
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                        ) { Text(getText(R.string.next)) }
                    } else {
                        Column(
                            modifier = Modifier.width(IntrinsicSize.Max),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            OutlinedButton(
                                onClick = onDismissPermanently,
                                enabled = !isDownloading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .let {
                                        if (!isDownloading) it.withShortcut(Key.D, "D", centerOnTarget = true) { onDismissPermanently() }
                                        else it
                                    },
                                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                            ) { Text(getText(R.string.dismiss)) }
                            Spacer(Modifier.height(dimensions.spacingSmall))
                            FilledTonalButton(
                                onClick = onSkip,
                                enabled = !isDownloading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .let {
                                        if (!isDownloading) it.withCtrlShortcut(
                                            Key.Enter,
                                            "Ctrl+↵",
                                            aliasKeys = listOf(Key.NumPadEnter),
                                            centerOnTarget = true
                                        ) { onSkip() } else it
                                    },
                                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                            ) {
                                Text(if (isLastStep) getText(R.string.skip_for_now) else "${getText(R.string.next)} (${getText(R.string.skip_for_now)})")
                            }
                        }
                    }
                }
    }
}
