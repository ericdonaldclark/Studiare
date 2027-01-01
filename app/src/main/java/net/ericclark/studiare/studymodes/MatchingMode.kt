package net.ericclark.studiare.studymodes

import net.ericclark.studiare.hintBadge
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.screens.UI_Components.dialogKeyboardNav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.text.font.FontWeight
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
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.launch
import net.ericclark.studiare.*
import net.ericclark.studiare.data.asString
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.Card
import net.ericclark.studiare.data.CardSide
import net.ericclark.studiare.data.SessionMode
import net.ericclark.studiare.data.StudyState
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.pressSquish
import kotlin.math.floor
import net.ericclark.studiare.screens.Screens.StudyCompletionScreen

@Composable
fun MatchingScreen(
    navController: NavController,
    viewModel: FlashcardViewModel
) {
    val dimensions = LocalStudiareDimensions.current
    val state = viewModel.studyState ?: return
    val mainContentReady = rememberMainContentReady()
    var size by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current

    var incorrectMatchTrigger by remember { mutableStateOf<Pair<Pair<String, String>, Pair<String, String>>?>(null) }

    // Confirm: the second tile is held here until it's checked; a fresh selection clears it.
    var pendingSecond by remember(state.currentCardIndex) { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(state.selectedMatchingItem, state.successfullyMatchedPairs) { pendingSecond = null }
    val tapTile: (String, String) -> Unit = { id, side ->
        val sel = state.selectedMatchingItem
        if (state.requireConfirmTap && sel != null && sel.second != side) {
            pendingSecond = if (pendingSecond == (id to side)) null else (id to side)
        } else viewModel.selectMatchingItem(id, side)
    }

    // Show correct: after a wrong match, the correct pair appears in a dialog.
    var correctPairDialog by remember { mutableStateOf<StudyCardPair?>(null) }
    LaunchedEffect(state.incorrectlyMatchedPair) {
        val wrong = state.incorrectlyMatchedPair
        if (state.matchingShowCorrectDialog && wrong != null) {
            val card = state.matchingCardsOnScreen.find { it.id == wrong.first.first }
            if (card != null) correctPairDialog = StudyCardPair(card.front, card.back)
        }
    }
    LaunchedEffect(state.incorrectlyMatchedPair) {
        if (state.incorrectlyMatchedPair != null) {
            incorrectMatchTrigger = state.incorrectlyMatchedPair
            delay(state.matchingWrongDelayMs.toLong())
            incorrectMatchTrigger = null
        }
    }

    // Correct matches stay highlighted for the session's "correct match stays highlighted" delay, then fade out
    val coroutineScope = rememberCoroutineScope()
    val seenMatches = remember(state.currentCardIndex, state.matchingCardsOnScreen) { mutableSetOf<String>() }
    val fadedMatches = remember(state.currentCardIndex, state.matchingCardsOnScreen) { mutableStateListOf<String>() }
    LaunchedEffect(state.successfullyMatchedPairs) {
        state.successfullyMatchedPairs.filter { seenMatches.add(it) }.forEach { id ->
            coroutineScope.launch {
                delay(state.matchingCorrectHighlightMs.toLong())
                fadedMatches.add(id)
            }
        }
    }

    if (state.isComplete) {
        StudyCompletionScreen(
            navController = navController,
            viewModel = viewModel
        )
        return
    }

    // Dynamic calculation for cards per column based on current density settings
    LaunchedEffect(state.currentCardIndex, size) {
        if (size.height > 0 && state.studyMode == SessionMode.MATCHING) {
            // We use a baseline height of 60dp, but the spacing is now dynamic based on density
            val buttonHeight = with(density) { 60.dp.toPx() }
            val spacing = with(density) { dimensions.spacingSmall.toPx() }
            val totalItemHeight = buttonHeight + spacing
            val cardsPerColumn = (floor(size.height / totalItemHeight).toInt() - 1).coerceAtLeast(1)

            // Only start a new round if the screen is empty.
            if (state.matchingCardsOnScreen.isEmpty()) {
                viewModel.startNewMatchingRound(cardsPerColumn)
            }
        }
    }

    val shuffledBacks = remember(state.matchingCardsOnScreen) {
        state.matchingCardsOnScreen.shuffled()
    }

    val focusRequester = remember { FocusRequester() }
    var focusedIndex by remember { mutableStateOf(0) }
    var focusedSide by remember { mutableStateOf("front") }
    // Open by default (to Progress) on extended/desktop-sized displays, where the sheet docks
    // as a standard, always-visible panel rather than a dismissible modal.
    val isDesktopWidth = net.ericclark.studiare.LocalIsDesktopWidth.current
    var sheetTab by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(if (isDesktopWidth && viewModel.sessionSideSheetOpen.value) net.ericclark.studiare.screens.UI_Components.SessionSheetTab.PROGRESS else null)
    }

    LaunchedEffect(state.matchingCardsOnScreen) {
        if (state.matchingCardsOnScreen.isNotEmpty()) {
            focusedIndex = 0
        }
    }

    LaunchedEffect(state.successfullyMatchedPairs.size, state.matchingCardsOnScreen.size) {
        if (state.matchingCardsOnScreen.isNotEmpty() && state.successfullyMatchedPairs.size == state.matchingCardsOnScreen.size) {
            delay(500)
            viewModel.advanceMatchingRound()
        }
    }

    Scaffold(
        modifier = Modifier.sessionCardContainerTransform(state.sessionId),
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.MATCHING,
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
                    // Board of cards, no single "current card" to edit — the pencil appears for
                    // consistency with every other mode, but stays disabled the whole session.
                    TooltipIconButton(description = getText(R.string.edit_card), onClick = {}, enabled = false) {
                        Icon(Icons.Default.Edit, contentDescription = getText(R.string.edit_card))
                    }
                }
            )
        }
    ) { padding ->
        net.ericclark.studiare.screens.UI_Components.SessionSheetHost(
            state = state,
            viewModel = viewModel,
            screenId = ShortcutScreen.MATCHING,
            sheetTab = sheetTab,
            onTabChange = { sheetTab = it },
            onDismiss = { sheetTab = null },
            padding = padding
        ) { padding ->
        AnimatedVisibility(
            visible = mainContentReady,
            enter = fadeIn(),
            exit = ExitTransition.None,
            modifier = Modifier.fillMaxSize()
        ) {
        val dockedSheetHasFocus = net.ericclark.studiare.LocalDockedSheetHasFocus.current
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) {
                        when (event.key) {
                            Key.Escape -> {
                                when {
                                    pendingSecond != null -> {
                                        EscapeKeyGuard.suppressNextKeyUp = true
                                        pendingSecond = null
                                        return@onPreviewKeyEvent true
                                    }
                                    state.selectedMatchingItem != null -> {
                                        EscapeKeyGuard.suppressNextKeyUp = true
                                        viewModel.clearMatchingSelection()
                                        return@onPreviewKeyEvent true
                                    }
                                    else -> return@onPreviewKeyEvent false
                                }
                            }
                            Key.DirectionUp -> {
                                focusedIndex = maxOf(0, focusedIndex - 1)
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionDown -> {
                                val maxIdx = maxOf(0, state.matchingCardsOnScreen.size - 1)
                                focusedIndex = minOf(maxIdx, focusedIndex + 1)
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionLeft -> {
                                focusedSide = "front"
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionRight -> {
                                focusedSide = "back"
                                return@onPreviewKeyEvent true
                            }
                            Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                                val pending = pendingSecond
                                if (pending != null && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                                    viewModel.selectMatchingItem(pending.first, pending.second)
                                    pendingSecond = null
                                } else {
                                    val targetList = if (focusedSide == "front") state.matchingCardsOnScreen else shuffledBacks
                                    val card = targetList.getOrNull(focusedIndex)
                                    if (card != null && card.id !in state.successfullyMatchedPairs) {
                                        tapTile(card.id, focusedSide)
                                    }
                                }
                                return@onPreviewKeyEvent true
                            }
                        }
                    }
                    false
                }
                .autoFocusable(focusRequester)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { size = it }
                    .padding(dimensions.paddingMedium),
                horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
            ) {
                if (state.matchingCardsOnScreen.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularWavyProgressIndicator()
                    }
                } else {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall, Alignment.CenterVertically)
                    ) {
                        state.matchingCardsOnScreen.forEachIndexed { index, card ->
                            MatchingButton(
                                card = card,
                                side = "front",
                                state = state,
                                incorrectMatchTrigger = incorrectMatchTrigger,
                                isFocusedItem = !dockedSheetHasFocus && focusedSide == "front" && focusedIndex == index,
                                highlightBorder = state.matchingHighlightStyle == "BORDER",
                                isPending = pendingSecond == (card.id to "front"),
                                isFaded = card.id in fadedMatches,
                                onClick = { tapTile(card.id, "front") }
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall, Alignment.CenterVertically)
                    ) {
                        shuffledBacks.forEachIndexed { index, card ->
                            MatchingButton(
                                card = card,
                                side = "back",
                                state = state,
                                incorrectMatchTrigger = incorrectMatchTrigger,
                                isFocusedItem = !dockedSheetHasFocus && focusedSide == "back" && focusedIndex == index,
                                highlightBorder = state.matchingHighlightStyle == "BORDER",
                                isPending = pendingSecond == (card.id to "back"),
                                isFaded = card.id in fadedMatches,
                                onClick = { tapTile(card.id, "back") }
                            )
                        }
                    }
                }
            }

            // With confirm on, a second tile waits here until Check submits the pair.
            pendingSecond?.let { (id, side) ->
                Button(
                    onClick = { viewModel.selectMatchingItem(id, side); pendingSecond = null },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimensions.paddingMedium)
                        .defaultMinSize(minHeight = 56.dp)
                        .hintBadge("↵"),
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) { Text(getText(R.string.check_answer)) }
            }

            correctPairDialog?.let { pair ->
                AnimatedDialog(onDismissRequest = { correctPairDialog = null }) {
                    androidx.compose.material3.Card(
                        modifier = Modifier.dialogKeyboardNav(onDismiss = { correctPairDialog = null }),
                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Column(modifier = Modifier.padding(dimensions.paddingLarge), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(getText(R.string.matching_correct_title), style = MaterialTheme.typography.headlineSmall)
                            androidx.compose.foundation.layout.Spacer(Modifier.height(dimensions.spacingMedium))
                            Text("${pair.front} = ${pair.back}", style = MaterialTheme.typography.titleMedium)
                            androidx.compose.foundation.layout.Spacer(Modifier.height(dimensions.spacingLarge))
                            Button(
                                onClick = { correctPairDialog = null },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .withShortcut(Key.Escape, "Esc") { correctPairDialog = null },
                                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                            ) { Text(getText(R.string.done)) }
                        }
                    }
                }
            }

            if (state.matchingCardsPerColumn > 0 && state.shuffledCards.isNotEmpty()) {
                val totalPages = (state.shuffledCards.size + state.matchingCardsPerColumn - 1) / state.matchingCardsPerColumn
                val currentPage = (state.currentCardIndex / state.matchingCardsPerColumn) + 1

                // M3 Expressive: Upgraded plain text to a chunky, rounded Surface pill
                androidx.compose.material3.Surface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = dimensions.paddingMedium)
                ) {
                    Text(
                        text = stringResource(R.string.page_of_total_format, currentPage, totalPages),
                        modifier = Modifier.padding(horizontal = dimensions.paddingLarge, vertical = dimensions.paddingSmall),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Practice only — Quiz already auto-reveals a pair after the first wrong guess, so a
            // manual reveal button there would be contradictory (see revealMatchingAnswer()).
            if (state.allowMultipleGuesses) {
                val canReveal = state.selectedMatchingItem != null
                Button(
                    onClick = { viewModel.revealMatchingAnswer() },
                    enabled = canReveal,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = dimensions.paddingMedium)
                        .let {
                            if (canReveal) it.withShortcut(Key.G, "G") { viewModel.revealMatchingAnswer() }
                            else it
                        },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) { Text(getText(R.string.get_answer)) }
            }
        }
        }
        }
    }
}

@Composable
fun MatchingButton(
    card: Card,
    side: String,
    state: StudyState,
    incorrectMatchTrigger: Pair<Pair<String, String>, Pair<String, String>>?,
    isFocusedItem: Boolean = false,
    highlightBorder: Boolean = false,
    isPending: Boolean = false,
    isFaded: Boolean = false,
    onClick: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val text = if (side == "front") card.front else card.back
    val notesText = remember(card, side) {
        card.notesForSide(if (side == "front") CardSide.FRONT else CardSide.BACK)
    }
    val isSelected = state.selectedMatchingItem?.first == card.id && state.selectedMatchingItem?.second == side
    val isMatched = card.id in state.successfullyMatchedPairs

    val isRevealed = card.id in state.matchingRevealPair

    val isIncorrectlyTriggered = incorrectMatchTrigger?.let {
        (it.first.first == card.id && it.first.second == side) || (it.second.first == card.id && it.second.second == side)
    } ?: false

    val correctColor = Color(0xFF22C55E)
    val incorrectColor = MaterialTheme.colorScheme.error
    val selectedColor = MaterialTheme.colorScheme.primary
    val defaultColor = MaterialTheme.colorScheme.surfaceContainerHigh

    val targetColor = when {
        isMatched || isRevealed -> correctColor
        isIncorrectlyTriggered -> incorrectColor
        isSelected -> if (highlightBorder) defaultColor else selectedColor
        else -> defaultColor
    }
    // Fluid Spring Colors instead of Tween
    val color by animateColorAsState(
        targetValue = targetColor,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        label = "button color"
    )

    // The outline style only adds a border to a selected tile, so its text keeps the normal colour
    val textColor = when {
        isMatched || isIncorrectlyTriggered || (isSelected && !highlightBorder) -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val buttonAlpha = if (isMatched && isFaded) 0f else 1f
    val alphaAnim = animateFloatAsState(targetValue = buttonAlpha, animationSpec = tween(delayMillis = 200), label = "alpha animation")

    // Tactile Squish Micro-interaction
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .pressSquish(interactionSource, 0.95f)
            .graphicsLayer(alpha = alphaAnim.value),
        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
        colors = ButtonDefaults.buttonColors(containerColor = color),
        border = when {
            isFocusedItem -> androidx.compose.foundation.BorderStroke(
                3.dp,
                if (isSelected && !highlightBorder) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.primary
            )
            isSelected && highlightBorder -> androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
            isPending -> androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
            else -> null
        },
        contentPadding = PaddingValues(dimensions.paddingMedium),
        interactionSource = interactionSource
    ) {
        Text(
            text = buildAnnotatedString {
                append(text)
                if (notesText.isNotBlank()) {
                    withStyle(style = SpanStyle(fontStyle = FontStyle.Italic, fontSize = 12.sp)) {
                        append("\n($notesText)")
                    }
                }
            },
            color = textColor,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** A front/back pair shown in the Matching "show correct" dialog. */
data class StudyCardPair(val front: String, val back: String)
