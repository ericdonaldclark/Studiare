package net.ericclark.studiare.studymodes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import android.content.res.Configuration
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.rememberMainContentReady
import net.ericclark.studiare.sessionCardContainerTransform
import net.ericclark.studiare.AnimatedDialog
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigation.NavController
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import net.ericclark.studiare.AdaptiveSessionTitle
import net.ericclark.studiare.CustomTopAppBar
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.CardSide
import net.ericclark.studiare.data.StudyState
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.pressSquish
import net.ericclark.studiare.data.*
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.draw.clip
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.autoFocusable
import net.ericclark.studiare.quizButtonTransitionSpec
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.LocalWindowHeightSizeClass
import net.ericclark.studiare.screens.Screens.StudyCompletionScreen

@Composable
fun MemoryScreen(
    navController: NavController,
    viewModel: FlashcardViewModel
) {
    val windowHeightSizeClass = LocalWindowHeightSizeClass.current
    val dimensions = LocalStudiareDimensions.current
    val state = viewModel.studyState ?: return
    val mainContentReady = rememberMainContentReady()
    val context = LocalContext.current
    val toastMessage = viewModel.toastMessage
    // Used to be its own option (MemoryFlipAnimation); removed in favor of the global Reduce Motion setting.
    val reduceMotion by viewModel.reduceMotion.collectAsState()
    // Open by default (to Progress) on extended/desktop-sized displays, where the sheet docks
    // as a standard, always-visible panel rather than a dismissible modal.
    val isDesktopWidth = net.ericclark.studiare.LocalIsDesktopWidth.current
    var sheetTab by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(if (isDesktopWidth && viewModel.sessionSideSheetOpen.value) net.ericclark.studiare.screens.UI_Components.SessionSheetTab.PROGRESS else null)
    }

    // A wrong pair flips back by itself, and a correct pair locks in by itself, after their chosen
    // delay (0 = stays until the user taps/submits). Neither auto-resolves when MemorySubmitAnswer
    // is on — that requires an explicit Submit tap regardless of how long the pair sits there.
    LaunchedEffect(state.memorySelected1, state.memorySelected2, state.memorySubmitAnswer) {
        val first = state.memorySelected1
        val second = state.memorySelected2
        if (first != null && second != null && !state.memorySubmitAnswer) {
            if (first.first != second.first) {
                if (state.memoryWrongPairMs > 0) {
                    kotlinx.coroutines.delay(state.memoryWrongPairMs.toLong())
                    viewModel.clearMemorySelection()
                }
            } else {
                if (state.memoryCorrectPairMs > 0) {
                    kotlinx.coroutines.delay(state.memoryCorrectPairMs.toLong())
                    viewModel.selectMemoryTile(second.first, second.second)
                }
            }
        }
    }

    // Detect Orientation
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Determine which count to use for the Grid — now a per-session mode option (Settings cog in
    // the top bar) instead of a standalone, deck-independent preference.
    val activeColumns = if (isLandscape) state.memoryGridColumnsLandscape else state.memoryGridColumnsPortrait

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            Toast.makeText(context, toastMessage, Toast.LENGTH_LONG).show()
            viewModel.clearToastMessage()
        }
    }

    if (state.isComplete) {
        StudyCompletionScreen(
            navController = navController,
            viewModel = viewModel
        )
        return
    }

    LaunchedEffect(Unit) {
        if (state.memoryActiveCardIds.isEmpty()) {
            viewModel.initMemoryGrid()
        }
    }

    Scaffold(
        modifier = Modifier.sessionCardContainerTransform(state.sessionId),
        topBar = {
            if (windowHeightSizeClass != WindowHeightSizeClass.Compact)
            {
                CustomTopAppBar(
                    viewModel = viewModel,
                    screenId = ShortcutScreen.MEMORY,
                    title = { AdaptiveSessionTitle(state, suppressTimerPill = sheetTab != null && net.ericclark.studiare.LocalIsDesktopWidth.current) },
                    onOpenSessionSheet = { sheetTab = if (sheetTab != null) null else it },
                    navigationIcon = {
                        TooltipIconButton(description = getText(R.string.back), onClick = { viewModel.attemptLeaveStudySession { viewModel.endStudySession(); navController.popBackStack() } }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                        }
                    },
                    actions = {
                        // Board of tiles, no single "current card" to edit — the pencil appears for
                        // consistency with every other mode, but stays disabled the whole session.
                        TooltipIconButton(description = getText(R.string.edit_card), onClick = {}, enabled = false) {
                            Icon(Icons.Default.Edit, contentDescription = getText(R.string.edit_card))
                        }
                    }
                    )
            }
        }


    ) { padding ->
        net.ericclark.studiare.screens.UI_Components.SessionSheetHost(
            state = state,
            viewModel = viewModel,
            screenId = ShortcutScreen.MEMORY,
            sheetTab = sheetTab,
            onTabChange = { sheetTab = it },
            onDismiss = { sheetTab = null },
            padding = padding
        ) { padding ->
        val activeIds = state.memoryActiveCardIds
        val cards = remember(activeIds, state.deckWithCards.cards) { state.deckWithCards.cards.filter { it.id in activeIds } }

        val tiles = remember(activeIds) {
            val list = mutableListOf<Triple<String, CardSide, Card>>()
            cards.forEach { card ->
                list.add(Triple(card.id, CardSide.FRONT, card))
                list.add(Triple(card.id, CardSide.BACK, card))
            }
            list.shuffled(kotlin.random.Random(state.sessionId.hashCode().toLong()))
        }

        val focusRequester = remember { FocusRequester() }
        var focusedIndex by remember { mutableStateOf(0) }

        LaunchedEffect(tiles) {
            if (tiles.isNotEmpty()) {
                focusedIndex = 0
            }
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
                    if (event.type == KeyEventType.KeyDown) {
                        val allActiveMatched = state.memoryActiveCardIds.isNotEmpty() && state.memoryActiveCardIds.all { it in state.successfullyMatchedPairs }

                        if (event.key == Key.Escape || event.key == Key.Backspace) {
                            if (state.memorySelected2 != null) {
                                if (event.key == Key.Escape) net.ericclark.studiare.EscapeKeyGuard.suppressNextKeyUp = true
                                viewModel.selectMemoryTile(state.memorySelected2!!.first, state.memorySelected2!!.second)
                                return@onPreviewKeyEvent true
                            } else if (state.memorySelected1 != null) {
                                if (event.key == Key.Escape) net.ericclark.studiare.EscapeKeyGuard.suppressNextKeyUp = true
                                viewModel.selectMemoryTile(state.memorySelected1!!.first, state.memorySelected1!!.second)
                                return@onPreviewKeyEvent true
                            }
                        }

                        if (event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Spacebar) {
                            if (allActiveMatched) {
                                viewModel.initMemoryGrid()
                                return@onPreviewKeyEvent true
                            }
                            if (state.memorySelected2 != null) {
                                viewModel.selectMemoryTile(state.memorySelected2!!.first, state.memorySelected2!!.second)
                                return@onPreviewKeyEvent true
                            }

                            val tile = tiles.getOrNull(focusedIndex)
                            if (tile != null) {
                                val (id, side, _) = tile
                                val isMatched = id in state.successfullyMatchedPairs
                                val isSelected1 = state.memorySelected1?.first == id && state.memorySelected1?.second == side

                                if (!isMatched && !isSelected1) {
                                    viewModel.selectMemoryTile(id, side)
                                }
                            }
                            return@onPreviewKeyEvent true
                        }

                        when (event.key) {
                            Key.DirectionUp -> {
                                focusedIndex = maxOf(0, focusedIndex - activeColumns)
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionDown -> {
                                focusedIndex = minOf(tiles.size - 1, focusedIndex + activeColumns)
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionLeft -> {
                                focusedIndex = maxOf(0, focusedIndex - 1)
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionRight -> {
                                focusedIndex = minOf(tiles.size - 1, focusedIndex + 1)
                                return@onPreviewKeyEvent true
                            }
                        }
                    }
                    false
                }
        ) {

            // 1. Grid Background
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                MemoryGrid(state, viewModel, activeColumns, tiles, focusedIndex)
            }

            // 2. Overlay (Second Selection)
            androidx.compose.animation.AnimatedVisibility(
                visible = state.memorySelected2 != null,
                enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(
                    initialScale = 0.8f,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                    )
                ),
                exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.8f)
            ) {
                val selected2 = state.memorySelected2
                if (selected2 != null) {
                    val (id, side) = selected2
                    val card = state.deckWithCards.cards.find { it.id == id }
                    val isMatch = state.memorySelected1?.first == id

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.6f)) // Slightly darker overlay
                            .zIndex(20f)
                            .let {
                                // With MemorySubmitAnswer on, only the explicit Submit button below
                                // resolves the pair — a stray tap on the overlay must not count.
                                if (state.memorySubmitAnswer) it else it.clickable { viewModel.selectMemoryTile(id, side) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (card != null) {
                                MemoryTile(
                                    isFaceUp = true,
                                    side = side,
                                    text = if (side == CardSide.FRONT) card.front else card.back,
                                    animateFlip = !reduceMotion,
                                    onClick = { if (!state.memorySubmitAnswer) viewModel.selectMemoryTile(id, side) },
                                    modifier = Modifier
                                        .size(240.dp)
                                        .shadow(dimensions.cardElevation * 2, RoundedCornerShape(dimensions.cornerRadiusLarge)),
                                    textSize = 32.sp
                                )
                            }
                            Spacer(Modifier.height(dimensions.spacingLarge))
                            Surface(
                                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                                color = if (isMatch) Color(0xFF22C55E) else MaterialTheme.colorScheme.error,
                                shadowElevation = dimensions.cardElevation
                            ) {
                                Text(
                                    text = getText(if (isMatch) R.string.match_exclamation else R.string.no_match),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = dimensions.paddingLarge, vertical = dimensions.paddingMedium),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (state.memorySubmitAnswer) {
                                Spacer(Modifier.height(dimensions.spacingLarge))
                                Button(onClick = { viewModel.selectMemoryTile(id, side) }) {
                                    Text(getText(R.string.submit))
                                }
                            }
                        }
                    }
                }
            }

            // 3. Bottom Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(dimensions.paddingSmall)
                    .zIndex(10f)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val allActiveMatched = state.memoryActiveCardIds.isNotEmpty() && state.memoryActiveCardIds.all { it in state.successfullyMatchedPairs }

                    androidx.compose.animation.AnimatedContent(
                        targetState = when {
                            allActiveMatched -> "NEXT"
                            state.memorySelected1 != null -> "SELECTED"
                            else -> "EMPTY"
                        },
                        transitionSpec = quizButtonTransitionSpec(),
                        label = "memoryBottomAnim",
                        contentAlignment = Alignment.Center
                    ) { target ->
                        when (target) {
                            "NEXT" -> {
                                // M3 Expressive: Tactile Squish for the Next button
                                val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

                                Button(
                                    onClick = { viewModel.initMemoryGrid() },
                                    modifier = Modifier
                                        .fillMaxWidth(0.5f)
                                        .defaultMinSize(minHeight = 56.dp) // Bumped to 56dp M3 standard
                                        .pressSquish(interactionSource, 0.95f),
                                    shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                    interactionSource = interactionSource
                                ) {
                                    Text(getText(R.string.next_set), fontSize = 18.sp)
                                }
                            }
                            "SELECTED" -> {
                                val selected1 = state.memorySelected1
                                val card = if (selected1 != null) state.deckWithCards.cards.find { it.id == selected1.first } else null

                                if (selected1 != null && card != null) {
                                    val (id, side) = selected1
                                    // PHASE 5: Squish for the selected card
                                    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth(0.8f)
                                            .height(80.dp)
                                            .pressSquish(interactionSource, 0.95f)
                                            .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
                                            .clickable(
                                                interactionSource = interactionSource,
                                                indication = androidx.compose.material3.ripple()
                                            ) {
                                                viewModel.selectMemoryTile(id, side)
                                            },
                                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                                        elevation = CardDefaults.cardElevation(dimensions.cardElevation),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (side == CardSide.FRONT) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize().padding(dimensions.paddingMedium),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (side == CardSide.FRONT) card.front else card.back,
                                                textAlign = TextAlign.Center,
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = if (side == CardSide.FRONT) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            "EMPTY" -> {
                                Text(
                                    text = getText(R.string.select_matching_tile),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    // M3 Expressive: Stronger typographic hierarchy for instructions
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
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
fun MemoryGrid(
    state: StudyState,
    viewModel: FlashcardViewModel,
    columns: Int,
    tiles: List<Triple<String, CardSide, Card>>,
    focusedIndex: Int
) {
    val dimensions = LocalStudiareDimensions.current
    // Peek: at the start of each round every face-down tile shows its text for the chosen seconds.
    var peeking by remember(tiles) { mutableStateOf(state.memoryPeekSeconds > 0) }
    LaunchedEffect(tiles) {
        if (peeking) {
            kotlinx.coroutines.delay(state.memoryPeekSeconds * 1000L)
            peeking = false
        }
    }
    var scale by remember { mutableFloatStateOf(1f) }
    val transformableState = rememberTransformableState { zoomChange, _, _ ->
        scale = (scale * zoomChange).coerceIn(0.5f, 3f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .transformable(state = transformableState)
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
            ),
        contentAlignment = Alignment.Center
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                top = dimensions.paddingMedium,
                start = dimensions.paddingMedium,
                end = dimensions.paddingMedium,
                bottom = 160.dp // Keep loose for overlay
            ),
            horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
            verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 800.dp)
        ) {
            itemsIndexed(tiles) { index, tile ->
                val (id, side, card) = tile

                val isMatched = id in state.successfullyMatchedPairs
                val isSelected1 = state.memorySelected1?.first == id && state.memorySelected1.second == side
                val isSelected2 = state.memorySelected2?.first == id && state.memorySelected2.second == side

                val isVisible = !isMatched && !isSelected1 && !isSelected2
                val tileText = if (side == CardSide.FRONT) card.front else card.back

                if (isVisible) {
                    // Peek: during the preview every face-down tile shows its text.
                    MemoryTile(
                        isFaceUp = peeking,
                        side = side,
                        text = if (peeking) tileText else "",
                        tileNumber = if (peeking) null else index + 1,
                        isFocused = index == focusedIndex,
                        onClick = { viewModel.selectMemoryTile(id, side) }
                    )
                } else if (isMatched && state.memoryGrayMatched) {
                    // Matched pairs stay on the grid, greyed out, with a small tertiary "matched" badge.
                    Box(modifier = Modifier.aspectRatio(1f)) {
                        Box(modifier = Modifier.fillMaxSize().alpha(0.35f)) {
                            MemoryTile(isFaceUp = true, side = side, text = tileText, onClick = {}, modifier = Modifier.fillMaxSize())
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(20.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    Box(modifier = Modifier.aspectRatio(1f))
                }
            }
        }
    }
}

@Composable
fun MemoryTile(
    isFaceUp: Boolean,
    side: CardSide,
    text: String = "",
    tileNumber: Int? = null,
    isFocused: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.aspectRatio(1f),
    textSize: androidx.compose.ui.unit.TextUnit = MaterialTheme.typography.bodyMedium.fontSize,
    animateFlip: Boolean = false
) {
    val dimensions = LocalStudiareDimensions.current
    val flip = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(isFaceUp) {
        if (animateFlip) {
            flip.animateTo(0f, androidx.compose.animation.core.tween(120))
            flip.animateTo(1f, androidx.compose.animation.core.tween(120))
        }
    }
    val faceDownColor = if (side == CardSide.FRONT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val faceUpColor = if (side == CardSide.FRONT) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val textColor = if (side == CardSide.FRONT) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer

    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    Card(
        modifier = modifier
            .pressSquish(interactionSource, 0.90f) // 0.90f gives a bit more squish for small tiles
            .graphicsLayer { scaleX = flip.value }
            .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple()
            ) { onClick() },
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        elevation = CardDefaults.cardElevation(dimensions.cardElevation),
        colors = CardDefaults.cardColors(containerColor = if (isFaceUp) faceUpColor else faceDownColor),
        border = if (isFocused) androidx.compose.foundation.BorderStroke(6.dp, MaterialTheme.colorScheme.onSurface) else null
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(dimensions.paddingSmall),
            contentAlignment = Alignment.Center
        ) {
            if (!isFaceUp && tileNumber != null) {
                Text(
                    text = tileNumber.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
                )
            }

            if (isFaceUp) {
                Text(
                    text = text,
                    textAlign = TextAlign.Center,
                    fontSize = textSize,
                    color = textColor,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.studiare),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(0.5f),
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.White.copy(alpha = 0.7f))
                )
            }
        }
    }
}