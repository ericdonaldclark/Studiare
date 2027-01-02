package net.ericclark.studiare.studymodes

import net.ericclark.studiare.hintBadge
import net.ericclark.studiare.withShortcut

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import android.annotation.SuppressLint
import androidx.compose.foundation.clickable
import androidx.compose.material3.PlainTooltip
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import net.ericclark.studiare.*
import net.ericclark.studiare.R
import net.ericclark.studiare.screens.Screens.EditCardDialog
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.pressSquish
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.draw.alpha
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
import net.ericclark.studiare.data.NoteField
import net.ericclark.studiare.data.MediaType
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.material3.RichText

@Composable
fun AudioStudyScreen(
    navController: NavController,
    viewModel:FlashcardViewModel
) {
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val dimensions = LocalStudiareDimensions.current
    val state = viewModel.studyState ?: return
    val mainContentReady = rememberMainContentReady()
    var showEditDialog by remember { mutableStateOf(false) }
    // Open by default (to Progress) on extended/desktop-sized displays, where the sheet docks
    // as a standard, always-visible panel rather than a dismissible modal.
    val isDesktopWidth = net.ericclark.studiare.LocalIsDesktopWidth.current
    var sheetTab by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(if (isDesktopWidth && viewModel.sessionSideSheetOpen.value) net.ericclark.studiare.screens.UI_Components.SessionSheetTab.PROGRESS else null)
    }

    DisposableEffect(Unit) {
        viewModel.bindAudioService()
        onDispose { viewModel.unbindAudioService() }
    }

    val currentIndex by viewModel.audioCardIndex.collectAsState()
    val isFlipped by viewModel.audioIsFlipped.collectAsState()
    val isPlaying by viewModel.audioIsPlaying.collectAsState()
    val feedbackMessage by viewModel.audioFeedback.collectAsState()

    // Audio options come from the session (chosen at start, changeable from the session settings button).
    LaunchedEffect(
        state.audioAnswerDelaySeconds, state.audioNextCardDelaySeconds, state.audioAutoAdvance,
        state.audioPlaybackSpeed, state.audioReplayCount, state.quizPromptSide, state.resolvedAutoByDeckSide
    ) {
        viewModel.updateAudioDelays(state.audioAnswerDelaySeconds, state.audioNextCardDelaySeconds)
        viewModel.setAudioContinuousPlay(state.audioAutoAdvance)
        viewModel.setAudioPlaybackSpeed(state.audioPlaybackSpeed)
        viewModel.setAudioReplayCount(state.audioReplayCount)
        viewModel.setAudioPromptSide(state.quizPromptSide, state.resolvedAutoByDeckSide)
    }

    val currentCard = state.shuffledCards.getOrNull(currentIndex)

    val snackbarHostState = remember { SnackbarHostState() }
    if (showEditDialog) {
        currentCard?.let { card ->
            EditCardDialog(cardToEdit = card, viewModel = viewModel, onDismiss = { showEditDialog = false }, snackbarHostState = snackbarHostState)
        }
    }
    // Paused-card keys (remappable from Settings → Keyboard)
    val playShownKey = resolveShortcutKey(LocalShortcutRemaps.current, "audio.play_shown", Key.P)
    val flipShownKey = resolveShortcutKey(LocalShortcutRemaps.current, "audio.flip_shown", Key.F)
    // Swipes mirror the buttons and double-tap: prev/next always work, flipping only while paused
    val cardGestures = Modifier.cardSwipeGestures(
        canPrevious = true,
        canNext = true,
        canFlip = !isPlaying,
        onPrevious = { viewModel.skipAudioPrevious() },
        onNext = { viewModel.skipAudioNext() },
        onFlip = { viewModel.flipAudioShownSide() }
    )

    Scaffold(
        modifier = Modifier.sessionCardContainerTransform(state.sessionId),
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.AUDIO,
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
                    // Learn-exclusive mode — always enabled, unlike the gated pencil in non-Learn modes.
                    TooltipIconButton(
                        description = getText(R.string.edit_card),
                        onClick = { showEditDialog = true },
                        modifier = Modifier.withShortcut(Key.E, "E") { showEditDialog = true }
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
            screenId = ShortcutScreen.AUDIO,
            sheetTab = sheetTab,
            onTabChange = { sheetTab = it },
            onDismiss = { sheetTab = null },
            padding = padding
        ) { padding ->
        val focusRequester = remember { FocusRequester() }

        // Re-request focus whenever the card changes
        LaunchedEffect(currentIndex) {
            focusRequester.requestFocus()
        }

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
                .autoFocusable(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.isAltPressed || event.isCtrlPressed || event.isMetaPressed) return@onPreviewKeyEvent false
                    val isHandledKey = event.key in listOf(
                        Key.Spacebar, Key.Enter, Key.NumPadEnter,
                        Key.DirectionLeft, Key.DirectionRight,
                        Key.DirectionUp, Key.DirectionDown,
                        playShownKey, flipShownKey
                    )

                    if (!isHandledKey) return@onPreviewKeyEvent false

                    if (event.type == KeyEventType.KeyUp) {
                        when (event.key) {
                            Key.Spacebar, Key.Enter, Key.NumPadEnter -> viewModel.toggleAudioPlayPause()
                            Key.DirectionLeft -> viewModel.skipAudioPrevious()
                            Key.DirectionRight -> viewModel.skipAudioNext()
                            Key.DirectionUp, Key.DirectionDown, flipShownKey -> viewModel.flipAudioShownSide()
                            playShownKey -> viewModel.playAudioShownSide()
                        }
                    }
                    true // Consume handled keys so Spacebar doesn't scroll the screen
                }
        ) {
            if (currentCard != null) {
                if (windowWidthSizeClass != WindowWidthSizeClass.Compact) {
                    LandscapeAudioLayout(
                        card = currentCard, isFlipped = isFlipped, currentIndex = currentIndex,
                        totalCards = state.shuffledCards.size, isPlaying = isPlaying,
                        onTogglePlay = { viewModel.toggleAudioPlayPause() },
                        onNext = { viewModel.skipAudioNext() },
                        onPrev = { viewModel.skipAudioPrevious() },
                        feedback = feedbackMessage,
                        onCardTap = { viewModel.playAudioShownSide() },
                        onCardDoubleTap = { viewModel.flipAudioShownSide() },
                        cardGestures = cardGestures,
                        viewModel = viewModel,
                        hideDifficultySelection = state.hideDifficultySelection,
                        showIndex = !state.continuousSession
                    )
                } else {
                    PortraitAudioLayout(
                        card = currentCard, isFlipped = isFlipped, currentIndex = currentIndex,
                        totalCards = state.shuffledCards.size, isPlaying = isPlaying,
                        onTogglePlay = { viewModel.toggleAudioPlayPause() },
                        onNext = { viewModel.skipAudioNext() },
                        onPrev = { viewModel.skipAudioPrevious() },
                        feedback = feedbackMessage,
                        onCardTap = { viewModel.playAudioShownSide() },
                        onCardDoubleTap = { viewModel.flipAudioShownSide() },
                        cardGestures = cardGestures,
                        viewModel = viewModel,
                        hideDifficultySelection = state.hideDifficultySelection,
                        showIndex = !state.continuousSession
                    )
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(getText(R.string.session_complete))
                        Spacer(Modifier.height(dimensions.spacingMedium))
                        Button(onClick = {
                            viewModel.endStudySession()
                            navController.popBackStack()
                        },
                            modifier = Modifier.defaultMinSize(minHeight = 56.dp),
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                            ) {
                            Text(getText(R.string.back_to_decks))
                        }
                    }
                }
            }
        }
        }
        }
    }
}

@Composable
fun PortraitAudioLayout(
    card: Card, isFlipped: Boolean, currentIndex: Int, totalCards: Int, isPlaying: Boolean,
    onTogglePlay: () -> Unit, onNext: () -> Unit, onPrev: () -> Unit,
    feedback: String?,
    onCardTap: () -> Unit = {}, onCardDoubleTap: () -> Unit = {}, cardGestures: Modifier = Modifier,
    viewModel: FlashcardViewModel, hideDifficultySelection: Boolean, showIndex: Boolean = true
) {
    val dimensions = LocalStudiareDimensions.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dimensions.paddingMedium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AudioFlashcardView(
            card = card,
            isFlipped = isFlipped,
            modifier = Modifier.fillMaxWidth().aspectRatio(1.6f),
            onTap = onCardTap,
            onDoubleTap = onCardDoubleTap,
            cardGestures = cardGestures
        )

        Spacer(Modifier.height(dimensions.spacingMedium))

        // Feedback area — only ever surfaces a TTS failure message now (see speakText in
        // AudioStudyService); STT/grading feedback moved to LISTEN_TYPE/SEE_SPEAK.
        Box(modifier = Modifier.height(50.dp), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedContent(
                targetState = feedback != null,
                transitionSpec = quizButtonTransitionSpec(),
                label = "audioFeedbackAnim",
                contentAlignment = Alignment.Center
            ) { hasFeedback ->
                if (hasFeedback) {
                    Text(feedback ?: "", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
                } else {
                    Spacer(modifier = Modifier.fillMaxSize())
                }
            }
        }

        Spacer(Modifier.weight(1f))
        if (showIndex) {
            Text(text = stringResource(R.string.card_index_of_total, currentIndex + 1, totalCards), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(dimensions.spacingLarge))
        AudioControls(isPlaying, onTogglePlay, onNext, onPrev)
        Spacer(Modifier.height(dimensions.spacingLarge))
        if (!hideDifficultySelection) {
            AudioDifficultyRow(card = card, viewModel = viewModel)
        }
    }
}

@Composable
private fun AudioDifficultyRow(card: Card, viewModel: FlashcardViewModel) {
    val dimensions = LocalStudiareDimensions.current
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
        Box(modifier = Modifier.padding(bottom = dimensions.paddingSmall)) {
            MarkKnownButton(isKnown = card.isKnown, onClick = { viewModel.toggleCardKnownStatus(card) })
        }
    }
}

@Composable
fun LandscapeAudioLayout(
    card: Card, isFlipped: Boolean, currentIndex: Int, totalCards: Int, isPlaying: Boolean,
    onTogglePlay: () -> Unit, onNext: () -> Unit, onPrev: () -> Unit,
    feedback: String?,
    onCardTap: () -> Unit = {}, onCardDoubleTap: () -> Unit = {}, cardGestures: Modifier = Modifier,
    viewModel: FlashcardViewModel, hideDifficultySelection: Boolean, showIndex: Boolean = true
) {
    val dimensions = LocalStudiareDimensions.current

    Row(modifier = Modifier.fillMaxSize().padding(dimensions.paddingMedium)) {
        // Left Column: Card
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AudioFlashcardView(
                card = card,
                isFlipped = isFlipped,
                modifier = Modifier
                    .fillMaxSize(),
                onTap = onCardTap,
                onDoubleTap = onCardDoubleTap,
                cardGestures = cardGestures
            )
        }

        Spacer(Modifier.width(dimensions.spacingLarge))

        // Right Column: Controls
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Feedback area — only ever surfaces a TTS failure message now (see speakText in
            // AudioStudyService); STT/grading feedback moved to LISTEN_TYPE/SEE_SPEAK.
            Box(modifier = Modifier.height(50.dp), contentAlignment = Alignment.Center) {
                androidx.compose.animation.AnimatedContent(
                    targetState = feedback != null,
                    transitionSpec = quizButtonTransitionSpec(),
                    label = "audioFeedbackAnim",
                    contentAlignment = Alignment.Center
                ) { hasFeedback ->
                    if (hasFeedback) {
                        Text(feedback ?: "", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
                    } else {
                        Spacer(modifier = Modifier.fillMaxSize())
                    }
                }
            }
            Spacer(Modifier.height(dimensions.spacingMedium))
            if (showIndex) {
                Text(text = stringResource(R.string.card_index_of_total, currentIndex + 1, totalCards), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(dimensions.spacingLarge))
            AudioControls(isPlaying, onTogglePlay, onNext, onPrev)
            if (!hideDifficultySelection) {
                Spacer(Modifier.height(dimensions.spacingLarge))
                AudioDifficultyRow(card = card, viewModel = viewModel)
            }
        }
    }
}

@Composable
fun AudioControls(isPlaying: Boolean, onTogglePlay: () -> Unit, onNext: () -> Unit, onPrev: () -> Unit) {
    val dimensions = LocalStudiareDimensions.current

    // Tactile Micro-interactions
    val prevInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val playInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val nextInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    Row(
        horizontalArrangement = Arrangement.spacedBy(dimensions.spacingLarge),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TooltipIconButton(
            description = getText(R.string.previous_card),
            onClick = onPrev,
            modifier = Modifier
                .size(48.dp)
                .pressSquish(prevInteraction, 0.85f)
                .hintBadge("←"),
            interactionSource = prevInteraction
        ) {
            Icon(Icons.Default.FastRewind, contentDescription = getText(R.string.previous_card), modifier = Modifier.size(32.dp))
        }

        androidx.compose.material3.TooltipBox(
            positionProvider = androidx.compose.material3.TooltipDefaults.rememberTooltipPositionProvider(
                positioning = androidx.compose.material3.TooltipAnchorPosition.Below
            ),
            tooltip = { PlainTooltip { Text(getText(if (isPlaying) R.string.pause else R.string.play)) } },
            state = androidx.compose.material3.rememberTooltipState()
        ) {
        androidx.compose.material3.FilledIconButton(
            onClick = onTogglePlay,
            modifier = Modifier
                .size(80.dp)
                .pressSquish(playInteraction, 0.85f)
                .withShortcut(Key.Spacebar, "Space") { onTogglePlay() },
            shape = if (!isPlaying) CircleShape else RoundedCornerShape(dimensions.cornerRadiusLarge),
            colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            interactionSource = playInteraction
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = getText(if (isPlaying) R.string.pause else R.string.play),
                modifier = Modifier.size(48.dp)
            )
        }
        }

        TooltipIconButton(
            description = getText(R.string.next_card),
            onClick = onNext,
            modifier = Modifier
                .size(48.dp)
                .pressSquish(nextInteraction, 0.85f)
                .hintBadge("→"),
            interactionSource = nextInteraction
        ) {
            Icon(Icons.Default.FastForward, contentDescription = getText(R.string.next_card), modifier = Modifier.size(32.dp))
        }
    }
}

@Composable
fun AudioFlashcardView(
    card: Card, isFlipped: Boolean, modifier: Modifier = Modifier,
    onTap: () -> Unit = {}, onDoubleTap: () -> Unit = {}, cardGestures: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    // Smooth Color Crossfade
    val cardColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isFlipped) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
        animationSpec = androidx.compose.animation.core.tween(150),
        label = "audioCardBgAnim"
    )
    val textColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isFlipped) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
        animationSpec = androidx.compose.animation.core.tween(150),
        label = "audioCardTextAnim"
    )

    val textToShow = if (isFlipped) card.backRichText?.takeIf { it.isNotBlank() } ?: card.back else card.frontRichText?.takeIf { it.isNotBlank() } ?: card.front
    val notesToShow = if (isFlipped) card.backNotes else card.frontNotes

    androidx.compose.material3.ElevatedCard(
        modifier = modifier.combinedClickable(onClick = onTap, onDoubleClick = onDoubleTap).then(cardGestures),
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        colors = CardDefaults.elevatedCardColors(
            containerColor = cardColor,
            contentColor = textColor
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = dimensions.cardElevation)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(dimensions.paddingLarge).verticalScroll(rememberScrollState())
            ) {
                // If it contains HTML from rich text, parse it
                if (textToShow.contains("<")) {
                    val state = rememberRichTextState()
                    LaunchedEffect(textToShow) { state.setHtml(textToShow) }
                    RichText(
                        state = state,
                        style = androidx.compose.ui.text.TextStyle(fontSize = 32.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                    )
                } else {
                    Text(
                        text = textToShow,
                        fontSize = 32.sp,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (notesToShow.isNotEmpty()) {
                    Spacer(Modifier.height(dimensions.spacingMedium))
                    val textNotes = notesToShow.filter { it.type == MediaType.PLAIN_TEXT || it.type == MediaType.RICH_TEXT || it.type == MediaType.HTML }
                    textNotes.forEach { note ->
                        val cleanContent = note.content.replace(Regex("<[^>]*>"), "")
                        Text(
                            text = "(${note.name}: $cleanContent)",
                            fontSize = 20.sp,
                            textAlign = TextAlign.Center,
                            fontStyle = FontStyle.Italic,
                            modifier = Modifier.alpha(0.8f).padding(bottom = 4.dp)
                        )
                    }
                }
            }
        }
    }
}