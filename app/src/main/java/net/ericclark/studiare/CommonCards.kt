package net.ericclark.studiare

import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.res.stringResource
import net.ericclark.studiare.ui.theme.LocalReducedMotion
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.data.*
import androidx.navigation.NavController
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.TagDefinition
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import coil.compose.AsyncImage
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.material3.RichText
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange

// Helper to parse hex color safely
fun parseHexColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        Color.Gray // Fallback color
    }
}

/**
 * A highly reusable, expressive Flashcard component that supports 3D flipping,
 * navigation, and tag display.
 *
 * @param frontText The text to display on the front.
 * @param backText The text to display on the back.
 * @param isFlipped Whether the card is currently showing the back.
 * @param onFlip Callback triggered when the card is tapped.
 * @param modifier Modifier for the card container.
 * @param frontNotes Optional notes for the front side.
 * @param backNotes Optional notes for the back side.
 * @param showNavigation Whether to show the Next/Previous arrow buttons.
 * @param onNext Callback for the Next button.
 * @param onPrevious Callback for the Previous button.
 * @param tags Optional list of tags to display at the bottom of the card.
 * @param containerColorFront Background color for the front.
 * @param contentColorFront Text color for the front.
 * @param containerColorBack Background color for the back.
 * @param contentColorBack Text color for the back.
 */
/**
 * Swipe gestures for a study card: a horizontal swipe goes back or forward and a vertical swipe flips the card.
 * A direction is only taken when the matching button is enabled ([canPrevious], [canNext]) or flipping is allowed
 * ([canFlip]). A drag on any other axis is left alone, so a pager or scrollable underneath still gets it.
 */
fun Modifier.cardSwipeGestures(
    canPrevious: Boolean,
    canNext: Boolean,
    canFlip: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFlip: () -> Unit
): Modifier = if (!canPrevious && !canNext && !canFlip) this else pointerInput(canPrevious, canNext, canFlip, onPrevious, onNext, onFlip) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val slop = viewConfiguration.touchSlop
        val threshold = 48.dp.toPx()
        var total = Offset.Zero
        var horizontal: Boolean? = null // Locked once the drag clearly leans one way
        do {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            total += change.positionChange()
            if (horizontal == null && total.getDistance() > slop) {
                horizontal = abs(total.x) > abs(total.y)
            }
            val handled = when (horizontal) {
                true -> canPrevious || canNext
                false -> canFlip
                null -> false
            }
            if (handled) change.consume()
        } while (event.changes.any { it.pressed })

        when (horizontal) {
            true -> when {
                total.x <= -threshold && canNext -> onNext()
                total.x >= threshold && canPrevious -> onPrevious()
            }
            false -> if (abs(total.y) >= threshold && canFlip) onFlip()
            null -> Unit
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CommonFlashcard(
    frontText: String,
    isFrontRichText: Boolean = false,
    backText: String,
    isBackRichText: Boolean = false,
    isFlipped: Boolean,
    onFlip: () -> Unit,
    modifier: Modifier = Modifier,
    doubleTapToFlip: Boolean = false,
    frontNotes: List<NoteField> = emptyList(),
    backNotes: List<NoteField> = emptyList(),
    showBackNavigation: Boolean = false,
    showFrontNavigation: Boolean = false,
    showIndex: Boolean = true,
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
    tags: List<TagDefinition> = emptyList(),
    containerColorFront: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColorFront: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    containerColorBack: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColorBack: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    cardIndex: Int,
    totalCards: Int,
    sessionId: String = "", // NEW: Pass the sessionId down to link the animation!
    completelyHideNavigation: Boolean = false,
    swipeFlips: Boolean = true // Vertical swipe flips the card; quiz prompts turn this off when a tap doesn't flip
) {
    val dimensions = LocalStudiareDimensions.current
    val context = LocalContext.current

    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalNavAnimatedVisibilityScope.current

    // Generate the shared bounds modifier based on the session ID
    val sharedModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null && sessionId.isNotEmpty()) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "session_card_$sessionId"),
                animatedVisibilityScope = animatedVisibilityScope,
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds()
            )
        }
    } else Modifier

    // Independent axes of rotation
    val rotationX = remember { androidx.compose.animation.core.Animatable(if (isFlipped) 180f else 0f) }
    val rotationY = remember { androidx.compose.animation.core.Animatable(0f) }
    // Flip animations run on the card's own scope, not the LaunchedEffect below: that effect restarts whenever
    // the card's content changes, and used to cancel a flip partway through, leaving the card stuck mid-turn.
    val flipScope = rememberCoroutineScope()
    val animateFlip = net.ericclark.studiare.ui.theme.LocalCardFlipAnimated.current

    // State holding what is CURRENTLY being rendered so we can swap it mid-flip
    var renderFrontText by remember { mutableStateOf(frontText) }
    var renderIsFrontRichText by remember { mutableStateOf(isFrontRichText) }
    var renderBackText by remember { mutableStateOf(backText) }
    var renderIsBackRichText by remember { mutableStateOf(isBackRichText) }
    var renderFrontNotes by remember { mutableStateOf(frontNotes) }
    var renderBackNotes by remember { mutableStateOf(backNotes) }
    var renderTags by remember { mutableStateOf(tags) }

    var renderIsFlipped by remember { mutableStateOf(isFlipped) }
    var showFullScreenViewer by remember { mutableStateOf(false) }

    var prevIndex by remember { mutableIntStateOf(cardIndex) }
    var prevIsFlipped by remember { mutableStateOf(isFlipped) }

    LaunchedEffect(cardIndex, isFlipped, frontText, backText, frontNotes, backNotes, tags) {
        if (cardIndex == prevIndex && isFlipped == prevIsFlipped) {
            renderFrontText = frontText
            renderBackText = backText
            renderFrontNotes = frontNotes
            renderBackNotes = backNotes
            renderTags = tags
            return@LaunchedEffect
        }

        if (cardIndex != prevIndex) {
            // Horizontal flip for Next/Prev card
            val dir = if (cardIndex > prevIndex) 180f else -180f

            if (animateFlip) flipScope.launch {
                rotationY.animateTo(
                    targetValue = rotationY.targetValue + dir,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                    )
                )
            } else rotationY.snapTo(rotationY.targetValue + dir)

            // Wait for halfway point of the flip to swap the text
            if (animateFlip) kotlinx.coroutines.delay(150)

            renderFrontText = frontText
            renderIsFrontRichText = isFrontRichText
            renderBackText = backText
            renderIsBackRichText = isBackRichText
            renderFrontNotes = frontNotes
            renderBackNotes = backNotes
            renderTags = tags
            renderIsFlipped = isFlipped

        } else if (isFlipped != prevIsFlipped) {
            // Vertical flip for turning card
            val dir = if (isFlipped) 180f else -180f

            // Update text immediately (the natural flip hides it)
            renderFrontText = frontText
            renderIsFrontRichText = isFrontRichText
            renderBackText = backText
            renderIsBackRichText = isBackRichText
            renderFrontNotes = frontNotes
            renderBackNotes = backNotes
            renderIsFlipped = isFlipped

            if (animateFlip) flipScope.launch {
                rotationX.animateTo(
                    targetValue = rotationX.targetValue + dir,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                    )
                )
            } else rotationX.snapTo(rotationX.targetValue + dir)
        }

        prevIndex = cardIndex
        prevIsFlipped = isFlipped
    }

    // Determine current visual state based on absolute accumulated rotations
    val currentRotY = Math.abs(rotationY.value)
    val currentRotX = Math.abs(rotationX.value)

    val yFlips = ((currentRotY + 90f) / 180f).toInt()
    val xFlips = ((currentRotX + 90f) / 180f).toInt()

    val isYFlipped = yFlips % 2 != 0
    val isXFlipped = xFlips % 2 != 0

    // The back is logical if it has been flipped an ODD number of times total
    val isBackVisible = renderIsFlipped

    val containerColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isBackVisible) containerColorBack else containerColorFront,
        animationSpec = androidx.compose.animation.core.tween(150),
        label = "cardBgColor"
    )

    val contentColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isBackVisible) contentColorBack else contentColorFront,
        animationSpec = androidx.compose.animation.core.tween(150),
        label = "cardTextColor"
    )

    val navButtonContainerColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isBackVisible) containerColorFront else containerColorBack,
        label = "navBgColor"
    )

    Box(
        modifier = modifier
            .then(sharedModifier)
            .clip(RoundedCornerShape(dimensions.cornerRadiusLarge))
            .graphicsLayer {
                this.rotationY = rotationY.value
                this.rotationX = rotationX.value
                cameraDistance = 12f * density
            }
            .background(containerColor)
            .combinedClickable(
                onClick = { if (!doubleTapToFlip) onFlip() },
                onDoubleClick = if (doubleTapToFlip) onFlip else null,
                onLongClick = { showFullScreenViewer = true }
            )
            .cardSwipeGestures(
                canPrevious = showBackNavigation && !completelyHideNavigation,
                canNext = showFrontNavigation && !completelyHideNavigation,
                canFlip = swipeFlips,
                onPrevious = onPrevious,
                onNext = onNext,
                onFlip = onFlip
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimensions.paddingLarge)
                .graphicsLayer {
                    // Counteract rotations to keep text right-side up and un-mirrored
                    if (isYFlipped) this.rotationY = 180f
                    if (isXFlipped) this.rotationX = 180f
                }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(bottom = if (renderTags.isNotEmpty()) 32.dp else 0.dp)
            ) {
                val currentText = if (isBackVisible) renderBackText else renderFrontText
                val isCurrentRichText = if (isBackVisible) renderIsBackRichText else renderIsFrontRichText

                if (isCurrentRichText) {
                    val state = rememberRichTextState()
                    LaunchedEffect(currentText) { state.setHtml(currentText) }

                    RichText(
                        state = state,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        color = contentColor
                    )
                } else {
                    Text(
                        text = currentText,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        color = contentColor
                    )
                }

                val currentNotes = if (isBackVisible) renderBackNotes else renderFrontNotes
                if (currentNotes.isNotEmpty()) {
                    Spacer(Modifier.height(dimensions.spacingSmall))

                    val textNotes = currentNotes.filter { it.type == MediaType.PLAIN_TEXT || it.type == MediaType.RICH_TEXT || it.type == MediaType.HTML || it.type == MediaType.WEB_LINK }
                    val mediaNotes = currentNotes.filter {
                        (it.type == MediaType.IMAGE || it.type == MediaType.VIDEO || it.type == MediaType.AUDIO) &&
                                it.content.isNotBlank() &&
                                net.ericclark.studiare.components.MediaStorageUtils.isManagedMediaContent(it.content)
                    }

                    textNotes.forEach { note ->
                        when (note.type) {
                            MediaType.PLAIN_TEXT -> {
                                Text(
                                    text = "${note.name}\n${note.content}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontStyle = FontStyle.Italic,
                                    textAlign = TextAlign.Center,
                                    color = contentColor.copy(alpha = 0.8f)
                                )
                            }
                            MediaType.RICH_TEXT, MediaType.HTML -> {
                                val state = rememberRichTextState()
                                LaunchedEffect(note.content) { state.setHtml(note.content) }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${note.name}\n", style = MaterialTheme.typography.labelSmall, color = contentColor.copy(alpha = 0.6f))
                                    RichText(state = state, style = MaterialTheme.typography.bodyLarge, color = contentColor.copy(alpha = 0.8f))
                                }
                            }
                            MediaType.WEB_LINK -> {
                                Text(
                                    text = "${note.name}\n${note.content}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                                )
                            }
                            else -> {}
                        }
                        Spacer(Modifier.height(4.dp))
                    }

                    if (mediaNotes.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.Center,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                        ) {
                            mediaNotes.forEach { note ->
                                MediaThumbnail(note = note, contentColor = contentColor)
                            }
                        }
                    }
                }
            }

            if (renderTags.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(
                            start = if (showBackNavigation) 64.dp else 0.dp,
                            end = if (showFrontNavigation) 64.dp else 0.dp
                        )
                        .horizontalScroll(rememberScrollState())
                ) {
                    renderTags.forEach { tag ->
                        val chipColor = parseHexColor(tag.color)
                        Surface(
                            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                            color = chipColor,
                            contentColor = Color.White
                        ) {
                            Text(
                                text = tag.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (isYFlipped) this.rotationY = 180f
                    if (isXFlipped) this.rotationX = 180f
                }
        ) {
            if (totalCards > 0 && showIndex) {
                SuggestionChip(
                    onClick = { },
                    label = { Text(stringResource(R.string.card_index_of_total, cardIndex + 1, totalCards)) },
                    // Separate the padding directions to override the invisible touch target boundary
                    modifier = Modifier.align(Alignment.TopStart).padding(start = dimensions.paddingSmall, top = 0.dp),
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    border = null
                )
            }

            if (!completelyHideNavigation)
            {
                Box(modifier = Modifier.align(Alignment.BottomStart).padding(dimensions.paddingSmall)) {
                    StudyCardNavButton(
                        onClick = onPrevious,
                        icon = { Icon(Icons.Default.KeyboardArrowLeft, getText(R.string.previous)) },
                        containerColor = navButtonContainerColor,
                        enabled = showBackNavigation
                    )
                }

                Box(modifier = Modifier.align(Alignment.BottomEnd).padding(dimensions.paddingSmall)) {
                    StudyCardNavButton(
                        onClick = onNext,
                        icon = { Icon(Icons.Default.KeyboardArrowRight, getText(R.string.next)) },
                        containerColor = navButtonContainerColor,
                        enabled = showFrontNavigation
                    )
                }
            }
        }
        if (showFullScreenViewer) {
            val currentText = if (isBackVisible) renderBackText else renderFrontText
            val isCurrentRichText = if (isBackVisible) renderIsBackRichText else renderIsFrontRichText
            val currentNotes = if (isBackVisible) renderBackNotes else renderFrontNotes
            FullScreenCardViewerDialog(
                text = currentText,
                isRichText = isCurrentRichText,
                notes = currentNotes,
                tags = renderTags,
                containerColor = containerColor,
                contentColor = contentColor,
                onDismiss = { showFullScreenViewer = false }
            )
        }
    }
}

/**
 * The content of the card prompt area in Quiz mode.
 * @param state The current study state.
 * @param viewModel The ViewModel providing business logic.
 */
// [Update QuizCardContent for Compact Mode support]
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun QuizCardContent(
    state: StudyState,
    viewModel: FlashcardViewModel,
    // null = default sizing: a roomy card normally, a compact one while the keyboard is open so the
    // answer area stays visible above it.
    modifier: Modifier? = null,
    showNavigation: Boolean = true, // Parameter kept for compatibility, but ignored for nav logic
    showIndex: Boolean = true,
    tags: List<TagDefinition> = emptyList(),
    overrideSide: CardSide? = null,
    overrideCardIndex: Int? = null,
    completelyHideNav: Boolean = false,
    onTap: (() -> Unit)? = null, // Tap callers (Freeform's reveal); the card's own click otherwise swallows taps
    swipeFlips: Boolean = onTap != null
) {
    val dimensions = LocalStudiareDimensions.current
    val imeVisible = WindowInsets.isImeVisible
    // When a caller supplies its own layout modifier (landscape/split-pane callers that must fill
    // a weighted Row/Column), still shrink the card height while the keyboard is open — passing a
    // modifier used to silently disable the keyboard-aware sizing below entirely, leaving the
    // card obscured behind the IME in those layouts.
    val cardModifier = if (modifier != null) {
        modifier.animateContentSize().let { if (imeVisible) it.height(150.dp) else it }
    } else {
        Modifier
            .animateContentSize()
            .fillMaxWidth()
            .let { if (imeVisible) it.height(150.dp) else it.aspectRatio(1.6f) }
    }
    val currentIndex = overrideCardIndex ?: state.currentCardIndex
    val card = state.shuffledCards[currentIndex]
    val effectiveSide = overrideSide ?: resolvePromptSide(state.quizPromptSide, card, state.resolvedAutoByDeckSide)
    val promptText = if (effectiveSide == CardSide.FRONT) card.front else card.back
    val promptRichText = if (effectiveSide == CardSide.FRONT) card.frontRichText else card.backRichText
    val promptNotes = if (effectiveSide == CardSide.FRONT) card.frontNotes else card.backNotes

    CommonFlashcard(
        frontText = promptText,
        isFrontRichText = promptRichText?.isNotBlank() == true,
        backText = "", // Not used in Quiz mode usually
        frontNotes = promptNotes,
        isFlipped = false, // Always show front
        onFlip = { onTap?.invoke() },

        // Respect showNavigation flag while dynamically enabling/disabling them using Quiz-specific rules
        showBackNavigation = showNavigation && currentIndex > 0,
        showFrontNavigation = showNavigation && (currentIndex < state.furthestCardIndex || (state.correctAnswerFound && currentIndex < state.shuffledCards.size - 1)),

        showIndex = showIndex,
        onPrevious = { viewModel.previousCard() },
        onNext = { viewModel.nextCard() },
        modifier = cardModifier,
        tags = tags,
        // Override colors to match Quiz styling (e.g., secondary container for Back prompts)
        containerColorFront = if (effectiveSide == CardSide.BACK) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
        contentColorFront = if (effectiveSide == CardSide.BACK) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
        cardIndex = currentIndex,
        totalCards = state.shuffledCards.size,
        sessionId = state.sessionId,
        completelyHideNavigation = completelyHideNav,
        swipeFlips = swipeFlips
    )
}

@Composable
fun MediaThumbnail(note: NoteField, contentColor: Color) {
    val dimensions = LocalStudiareDimensions.current
    Surface(
        modifier = Modifier.size(64.dp),
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        color = contentColor.copy(alpha = 0.1f),
        border = androidx.compose.foundation.BorderStroke(1.dp, contentColor.copy(alpha = 0.2f))
    ) {
        when (note.type) {
            MediaType.IMAGE -> {
                AsyncImage(
                    model = note.content,
                    contentDescription = note.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            MediaType.VIDEO, MediaType.AUDIO -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.PlayArrow, contentDescription = note.name, tint = contentColor)
                        Text(if (note.type == MediaType.VIDEO) "Video" else "Audio", style = MaterialTheme.typography.labelSmall, color = contentColor)
                    }
                }
            }
            else -> {}
        }
    }
}

@Composable
fun BreadcrumbsBar(
    currentDeck: Deck,
    // The real ancestor decks actually on the navigation history right now (root first) - see
    // [realSetManagerAncestors]/`paneStackSetManagerAncestors`, never the full `parentDeckId`
    // hierarchy, so this bar (and what clicking a crumb does) always agrees with what the
    // hardware back button does.
    ancestorDecks: List<Deck>,
    onNavigateHome: () -> Unit,
    onNavigateToDeck: (String) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surface
) {
    val dimensions = LocalStudiareDimensions.current
    val reducedMotion = LocalReducedMotion.current
    val path = remember(currentDeck, ancestorDecks) { ancestorDecks + currentDeck }
    val scrollState = rememberScrollState()

    // Keep the active rightmost crumb visible when drilling into deep paths.
    LaunchedEffect(path.map { it.id }, scrollState.maxValue) {
        if (scrollState.maxValue > 0 && scrollState.value != scrollState.maxValue) {
            if (reducedMotion) scrollState.scrollTo(scrollState.maxValue)
            else scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    Surface(
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .horizontalScroll(scrollState)
                .padding(horizontal = dimensions.paddingMedium, vertical = 4.dp)
        ) {
            // Home Icon
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(dimensions.cornerRadiusSmall))
                    .clickable { onNavigateHome() }
                    .padding(horizontal = dimensions.paddingSmall, vertical = 4.dp)
            ) {
                Icon(
                    Icons.Default.Home,
                    contentDescription = getText(R.string.home),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            path.forEachIndexed { index, deck ->
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val isLast = index == path.lastIndex
                val textColor = if (isLast) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                val fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(dimensions.cornerRadiusSmall))
                        .clickable(enabled = !isLast) { onNavigateToDeck(deck.id) }
                        .padding(horizontal = dimensions.paddingSmall, vertical = 4.dp)
                ) {
                    Text(
                        text = deck.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = textColor,
                        fontWeight = fontWeight,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * [BreadcrumbsBar]'s own `onNavigateToDeck` wiring for NavHost-route-based screens. Every ancestor
 * [BreadcrumbsBar] shows now comes from [realSetManagerAncestors] - i.e. is guaranteed to already
 * be a real `setManager/{id}` entry sitting on this NavController's own back stack right now - so
 * clicking one is just popping back up to it; nothing needs to be rebuilt or guessed at.
 *
 * This used to rebuild the whole root-to-target ancestor chain from scratch (one `navigate()` per
 * level) because [BreadcrumbsBar] used to compute its displayed trail from each deck's own
 * `parentDeckId`, independent of what was actually on the back stack - so an ancestor could be
 * shown (and clicked) even when reached via a flat jump that never pushed a real entry for it.
 * That's no longer true: the displayed trail and the real back stack now always agree.
 */
fun NavController.navigateBreadcrumbTo(targetDeckId: String) {
    popBackStack("setManager/$targetDeckId", inclusive = false)
}

/**
 * The deck ids with a genuine `setManager/{id}` entry on this NavController's back stack right
 * now, in stack order (root first) - resolved to their [Deck] via [allDecks], and with
 * [currentDeckId] itself dropped from the end if the current screen's own entry happens to be one
 * of the matches (viewing a Set Manager for [currentDeckId] shouldn't show itself as its own
 * ancestor). Drives [BreadcrumbsBar]'s displayed trail from the real navigation history instead of
 * the full `parentDeckId` hierarchy, so an ancestor only ever appears - and is only ever clickable
 * - when there's really somewhere to go back to (a flat jump that skipped pushing a deck's own
 * `setManager/` entry, e.g. Home's nested-set carousel jumping straight to Study Hub, must NOT
 * show that deck as an ancestor).
 */
@Composable
fun NavController.realSetManagerAncestors(allDecks: List<Deck>, currentDeckId: String): List<Deck> {
    val entries by currentBackStack.collectAsState()
    return remember(entries, allDecks, currentDeckId) {
        val matches = entries.mapNotNull { entry ->
            if (entry.destination.route?.startsWith("setManager/") == true) {
                entry.arguments?.getString("deckId")?.let { id -> allDecks.find { it.id == id } }
            } else null
        }
        if (matches.lastOrNull()?.id == currentDeckId) matches.dropLast(1) else matches
    }
}

/**
 * A brief background-tint flash, used to draw the eye to an item universal search just jumped to
 * (a deck/set tile, a card row, a tag/template row, a tutorial topic) once its destination screen
 * has scrolled it into view. [highlighted] should flip to `true` exactly once per jump (e.g. via
 * `rememberSaveable(itemId) { mutableStateOf(itemId == justJumpedToId) }`) - this modifier owns
 * fading it back out on its own, so the caller never has to flip it back to `false` itself.
 */
@Composable
fun Modifier.highlightFlash(highlighted: Boolean, cornerRadius: androidx.compose.ui.unit.Dp = 0.dp): Modifier {
    var active by remember(highlighted) { mutableStateOf(highlighted) }
    val alpha by animateFloatAsState(
        targetValue = if (active) 0.35f else 0f,
        animationSpec = androidx.compose.animation.core.tween(if (active) 200 else 900),
        label = "highlightFlash"
    )
    LaunchedEffect(highlighted) {
        if (highlighted) {
            active = true
            delay(300)
            active = false
        }
    }
    val tint = MaterialTheme.colorScheme.primary
    // drawWithContent, not .background() — a plain background() paints *behind* the content, so
    // it was being completely hidden by the tile's own opaque background (a Card's internal
    // Surface, or an explicit .background() call later in the same modifier chain). Drawing the
    // tint as an overlay after drawContent() puts it on top of all of that instead.
    // drawRoundRect (not drawRect) so the overlay matches the tile's own rounded corners instead
    // of bleeding past them as a plain square.
    return this.drawWithContent {
        drawContent()
        if (alpha > 0f) drawRoundRect(
            color = tint.copy(alpha = alpha),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadius.toPx())
        )
    }
}

/**
 * A plain `bringIntoView()` scrolls just far enough that the item's own edge touches the
 * viewport's edge flush, with nothing of the app bar/nav bar/surrounding content left visible
 * beyond it. Expanding the requested rect by [marginPx] on every side leaves that breathing room
 * instead. Shared by every universal-search "jump to X" highlight (Settings rows, Tag/Template
 * rows) that uses [BringIntoViewRequester] rather than a lazy list's own `animateScrollToItem`.
 */
suspend fun BringIntoViewRequester.bringIntoViewWithMargin(itemSize: androidx.compose.ui.unit.IntSize, marginPx: Float) {
    if (itemSize == androidx.compose.ui.unit.IntSize.Zero) return
    bringIntoView(
        androidx.compose.ui.geometry.Rect(-marginPx, -marginPx, itemSize.width + marginPx, itemSize.height + marginPx)
    )
}

/**
 * Universal search's "jump to setting" hand-off for one individual Settings row. Unlike every
 * other result type, many of these rows share the same enclosing content composable and the same
 * [FlashcardViewModel.pendingHighlightVersion] signal, so each row has to independently check
 * whether *it* is the match — [FlashcardViewModel.consumePendingHighlightIfMatches] exists for
 * exactly that, keyed by the same `"<categoryId>:<subCategoryId>:<labelResId>"` id format
 * [net.ericclark.studiare.search.SettingsSearchRegistry] entries resolve to as their
 * `SearchResult.id`. Call this with the row's own [labelResId] (the same one its registry entry
 * uses) and merge the returned [Modifier] into the row's own modifier.
 */
@Composable
fun rememberSettingsRowHighlight(
    viewModel: FlashcardViewModel,
    categoryId: String,
    subCategoryId: String?,
    labelResId: Int,
    cornerRadius: androidx.compose.ui.unit.Dp = 0.dp
): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var isHighlighted by remember { mutableStateOf(false) }
    var itemSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val version by viewModel.pendingHighlightVersion.collectAsState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(version) {
        if (viewModel.consumePendingHighlightIfMatches("settings-row", "$categoryId:${subCategoryId ?: "null"}:$labelResId")) {
            isHighlighted = true
        }
    }
    LaunchedEffect(isHighlighted, itemSize) {
        if (isHighlighted) requester.bringIntoViewWithMargin(itemSize, with(density) { 32.dp.toPx() })
    }
    return Modifier
        .onSizeChanged { itemSize = it }
        .bringIntoViewRequester(requester)
        .highlightFlash(isHighlighted, cornerRadius)
}

/**
 * The vertical slide+fade+resize used across every study mode for its "quiz button" state swap
 * (Flip↔Next Card, Get Answer↔Next Card, ...) — built from [MaterialTheme.motionScheme] instead
 * of the ad hoc `spring()` literals each screen used to carry its own copy of, so this one
 * motion stays in sync with the rest of the app's M3 Expressive spec (and with reduced motion).
 */
@Composable
fun <T> quizButtonTransitionSpec(): androidx.compose.animation.AnimatedContentTransitionScope<T>.() -> androidx.compose.animation.ContentTransform {
    val motionScheme = MaterialTheme.motionScheme
    val spatialOffset = motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val spatialSize = motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntSize>()
    val effects = motionScheme.defaultEffectsSpec<Float>()
    return {
        (androidx.compose.animation.slideInVertically(animationSpec = spatialOffset, initialOffsetY = { it }) +
            androidx.compose.animation.fadeIn(animationSpec = effects) +
            androidx.compose.animation.expandVertically(animationSpec = spatialSize)) togetherWith
            (androidx.compose.animation.slideOutVertically(animationSpec = spatialOffset, targetOffsetY = { it }) +
                androidx.compose.animation.fadeOut(animationSpec = effects) +
                androidx.compose.animation.shrinkVertically(animationSpec = spatialSize))
    }
}
