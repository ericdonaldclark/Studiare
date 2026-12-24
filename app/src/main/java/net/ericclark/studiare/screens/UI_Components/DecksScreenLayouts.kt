package net.ericclark.studiare.screens.UI_Components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateBounds
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import java.util.*
import net.ericclark.studiare.*
import net.ericclark.studiare.components.*
import net.ericclark.studiare.ui.theme.*
import net.ericclark.studiare.data.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

internal fun computeColumns(
    availableWidth: androidx.compose.ui.unit.Dp,
    minDeckWidth: androidx.compose.ui.unit.Dp
): Int = (availableWidth / minDeckWidth).toInt().coerceAtLeast(1)

internal data class DeckGridLayoutSpec(
    val columns: Int,
    val deckWidth: androidx.compose.ui.unit.Dp,
    val outerHorizontalPadding: androidx.compose.ui.unit.Dp
)

/**
 * Computes a responsive column count, fluid tile width, and outer horizontal padding for the
 * Decks/Sets tile grid.
 *
 * - Prefers roomy columns that fit all three secondary actions (Edit, Pin, Delete) alongside the
 *   measured localized Study split button at [preferredOuterPadding].
 * - When full-action tiles would only fit 1 column, checks whether compact-action tiles (Edit +
 *   overflow menu + Study split button, at [minTileWidth]) unlock 2 columns (e.g. unfolded
 *   foldables), shrinking outer horizontal padding down toward [minOuterPadding] only as much as
 *   needed to fit them (or to prevent a narrow single-column phone tile from squeezing below
 *   [minTileWidth]).
 * - Stretches tiles evenly across the available row width so there is never an awkward trailing
 *   void on foldables, tablets, or desktops.
 */
internal fun resolveDeckGridLayout(
    availableWidth: androidx.compose.ui.unit.Dp,
    preferredTileWidth: androidx.compose.ui.unit.Dp,
    minTileWidth: androidx.compose.ui.unit.Dp,
    columnGap: androidx.compose.ui.unit.Dp,
    preferredOuterPadding: androidx.compose.ui.unit.Dp,
    minOuterPadding: androidx.compose.ui.unit.Dp = 12.dp
): DeckGridLayoutSpec {
    val safeAvailable = availableWidth.coerceAtLeast(1.dp)
    val safePreferredOuter = preferredOuterPadding.coerceAtLeast(0.dp)
    val safeMinOuter = minOuterPadding.coerceIn(0.dp, safePreferredOuter)
    val safeGap = columnGap.coerceAtLeast(0.dp)
    val safeMinTile = minTileWidth.coerceAtLeast(1.dp)
    val safePreferredTile = preferredTileWidth.coerceAtLeast(safeMinTile)
    val epsilon = 0.5.dp

    fun maxColumnsFor(gridWidth: androidx.compose.ui.unit.Dp, tileMin: androidx.compose.ui.unit.Dp): Int =
        if (gridWidth <= 0.dp) 1
        else ((gridWidth + safeGap + epsilon) / (tileMin + safeGap)).toInt().coerceAtLeast(1)

    val fullPadGridWidth = (safeAvailable - safePreferredOuter * 2).coerceAtLeast(0.dp)
    val minPadGridWidth = (safeAvailable - safeMinOuter * 2).coerceAtLeast(0.dp)

    val fullPadPreferredCols = maxColumnsFor(fullPadGridWidth, safePreferredTile)
    val minPadPreferredCols = maxColumnsFor(minPadGridWidth, safePreferredTile)

    val chosenCols: Int
    val chosenMinTile: androidx.compose.ui.unit.Dp
    when {
        fullPadPreferredCols >= 2 -> {
            chosenCols = fullPadPreferredCols
            chosenMinTile = safePreferredTile
        }
        minPadPreferredCols >= 2 -> {
            chosenCols = minPadPreferredCols
            chosenMinTile = safePreferredTile
        }
        else -> {
            val fullPadCompactCols = maxColumnsFor(fullPadGridWidth, safeMinTile)
            val minPadCompactCols = maxColumnsFor(minPadGridWidth, safeMinTile)
            when {
                fullPadCompactCols >= 2 -> {
                    chosenCols = fullPadCompactCols
                    chosenMinTile = safeMinTile
                }
                minPadCompactCols >= 2 -> {
                    chosenCols = minPadCompactCols
                    chosenMinTile = safeMinTile
                }
                else -> {
                    chosenCols = 1
                    chosenMinTile = safeMinTile
                }
            }
        }
    }

    val requiredGridWidth = chosenMinTile * chosenCols + safeGap * (chosenCols - 1)
    val outerPadding = if (fullPadGridWidth + epsilon >= requiredGridWidth) {
        safePreferredOuter
    } else {
        ((safeAvailable - requiredGridWidth) / 2f).coerceIn(safeMinOuter, safePreferredOuter)
    }

    val resolvedGridWidth = (safeAvailable - outerPadding * 2).coerceAtLeast(1.dp)
    val deckWidth = ((resolvedGridWidth - safeGap * (chosenCols - 1)) / chosenCols).coerceAtLeast(1.dp)

    return DeckGridLayoutSpec(
        columns = chosenCols,
        deckWidth = deckWidth,
        outerHorizontalPadding = outerPadding
    )
}

// The Add-Deck FAB menu floats BottomEnd, offset by dimensions.paddingMedium, over this whole
// grid — without this, the last row's content (especially its Study button) sits right under it.
// 80.dp is ToggleFloatingActionButtonDefaults.containerSizeMedium()'s fixed M3 container height
// (FabMediumTokens.ContainerHeight), not tier-dependent; dimensions.paddingLarge on top is the
// same breathing room the rest of this padding already uses.
internal fun fabBottomClearance(dimensions: StudiareDimensions): androidx.compose.ui.unit.Dp =
    dimensions.paddingLarge + 80.dp + dimensions.paddingMedium

/**
 * Use the flowing layout (sets beside their deck) whenever it's enabled in settings and the
 * window isn't compact-width - this no longer depends on whether column 2 is sharing the width
 * (it used to fall back to the legacy grid whenever a second pane was open), per the user's own
 * call: the setting alone should decide, not how many columns happen to be on screen.
 */
internal fun shouldUseFlowLayout(
    gridLargeScreenLayout: Boolean,
    windowWidthSizeClass: WindowWidthSizeClass
): Boolean =
    gridLargeScreenLayout && windowWidthSizeClass != WindowWidthSizeClass.Compact

@Composable
fun DeckGridContent(
    deckGroups: List<Pair<DeckSummary, List<DeckSummary>>>,
    dimensions: StudiareDimensions,
    navController: NavController,
    viewModel: FlashcardViewModel,
    displaySetsUnderDecks: Boolean,
    onDeleteRequested: (DeckSummary) -> Unit,
    selection: SelectionController,
    useFlowLayout: Boolean = false,
    availableWidth: androidx.compose.ui.unit.Dp? = null,
    animateTileBounds: Boolean = true,
    // No defaults: the Decks screen and Set Manager screen need genuinely different navigation
    // here (different pane-stack anchor keys, and Set Manager's top-level items are sets, not
    // decks, so "edit" means the lightweight set-editor dialog rather than the full deck editor)
    // - every caller must say explicitly what a top-level card's own actions do. This is what
    // lets both screens share this exact grid (column count, tile width, animateBounds) instead
    // of Set Manager hand-maintaining a second copy that kept drifting out of sync with this one.
    onStudyTopLevel: (DeckSummary, String?) -> Unit,
    onEditTopLevel: (DeckSummary) -> Unit,
    onManageSetsTopLevel: (DeckSummary) -> Unit,
    // The key this grid's own universal-search "jump to item" hand-off consumes its pending
    // highlight under - "deckList" for the main Decks screen, "set:$parentId" for Set Manager,
    // matching whatever each screen already pushes a pending highlight under elsewhere.
    highlightScreenId: String = "deckList",
    coachTipController: CoachTipController? = null
) {
    val sessionActions = rememberDeckSessionActions(viewModel, navController)

    @Composable
    fun content(resolvedWidth: androidx.compose.ui.unit.Dp) {
        DeckSetGrid(
            deckGroups = deckGroups,
            dimensions = dimensions,
            navController = navController,
            viewModel = viewModel,
            sessionActions = sessionActions,
            displaySetsUnderDecks = displaySetsUnderDecks,
            onDeleteRequested = onDeleteRequested,
            selection = selection,
            useFlowLayout = useFlowLayout,
            availableWidth = resolvedWidth,
            animateTileBounds = animateTileBounds,
            onStudyTopLevel = onStudyTopLevel,
            onEditTopLevel = onEditTopLevel,
            onManageSetsTopLevel = onManageSetsTopLevel,
            highlightScreenId = highlightScreenId,
            coachTipController = coachTipController
        )
    }

    // Prefer the caller-supplied, already-settled width (e.g. the pane row's un-animated
    // targetPaneWidth) over measuring our own live constraints — see the call site's comment for
    // why: sizing off a width that's still mid-spring forces a full relayout on every animation
    // frame, on top of whatever else is animating.
    if (availableWidth != null) {
        content(availableWidth)
    } else {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            content(maxWidth)
        }
    }
}

/**
 * Container transform between the flowing layout (sets beside their deck) and the legacy layout
 * (sets below their deck, in a scrollable row).
 *
 * Deck/set cards are *not* shared composable instances across the two arrangements (an earlier
 * version of this tried that via movableContentOf, so a card could glide across the mode switch
 * itself). That was reverted: moving a movableContentOf slot between two differently-shaped parent
 * layouts briefly deactivates its node mid-move, and if a forced full-subtree remeasure lands on
 * that exact frame — which is exactly what happens when the Home button backgrounds the Activity —
 * LookaheadScope tries to remeasure the deactivated node and crashes with "measure is called on a
 * deactivated node". This is the same class of jank/stuck-layout risk an even earlier
 * SharedTransitionLayout-based attempt hit for the same reason (bridging two independently
 * composed layouts), just surfacing as a hard crash instead of visual glitches this time.
 *
 * What *is* kept from that attempt: within a single arrangement, reflow (e.g. column count
 * changing because the pane got wider/narrower while staying in the same mode) still glides via
 * [Modifier.animateBounds] inside [LookaheadScope] — that only ever repositions a card within its
 * own arrangement's existing composition tree, never moves it to a different parent, so it doesn't
 * hit the same hazard. The flow<->legacy mode switch itself instead crossfades below.
 *
 * The surrounding pane width keeps animating independently via animateDpAsState (unchanged); this
 * composable still sizes off the settled [availableWidth], not a live/animating one, for the same
 * reason as before — sizing off a width that's still mid-spring would force a full relayout on
 * every animation frame, on top of the crossfade already running.
 */
@Composable
internal fun DeckSetGrid(
    deckGroups: List<Pair<DeckSummary, List<DeckSummary>>>,
    dimensions: StudiareDimensions,
    navController: NavController,
    viewModel: FlashcardViewModel,
    sessionActions: DeckSessionActions,
    displaySetsUnderDecks: Boolean,
    onDeleteRequested: (DeckSummary) -> Unit,
    selection: SelectionController,
    useFlowLayout: Boolean,
    availableWidth: androidx.compose.ui.unit.Dp,
    animateTileBounds: Boolean = true,
    onStudyTopLevel: (DeckSummary, String?) -> Unit,
    onEditTopLevel: (DeckSummary) -> Unit,
    onManageSetsTopLevel: (DeckSummary) -> Unit,
    highlightScreenId: String = "deckList",
    coachTipController: CoachTipController? = null
) {
    val motionScheme = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    // Universal search's "jump to deck" hand-off — DeckListItem/the grid's outer scroll container
    // both use plain Modifier.verticalScroll, not a lazy list, so (unlike Set Manager's
    // LazyVerticalGrid) there's no animateScrollToItem to lean on: each tile records its own
    // position relative to the scroll container as it's laid out, and once the target tile's
    // position is known, the container scrolls to it directly.
    var scrollContainerCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val deckTileOffsets = remember { mutableStateMapOf<String, Int>() }
    var pendingHighlightDeckId by remember { mutableStateOf<String?>(null) }
    var highlightedDeckId by remember { mutableStateOf<String?>(null) }
    // Keyed on the version counter, not Unit — this screen is very often already mounted (the
    // search icon that triggers a jump lives right in its own app bar), so a one-shot
    // LaunchedEffect(Unit) would only ever see whatever was pending *before* this composable was
    // first created, never a highlight requested afterward.
    val pendingHighlightVersion by viewModel.pendingHighlightVersion.collectAsState()
    LaunchedEffect(pendingHighlightVersion) {
        viewModel.consumePendingHighlight(highlightScreenId)?.let { pendingHighlightDeckId = it }
    }
    val deckScrollMarginPx = with(density) { 32.dp.toPx() }.roundToInt()
    LaunchedEffect(pendingHighlightDeckId, deckTileOffsets[pendingHighlightDeckId], scrollContainerCoordinates) {
        val id = pendingHighlightDeckId ?: return@LaunchedEffect
        val y = deckTileOffsets[id] ?: return@LaunchedEffect
        if (scrollContainerCoordinates == null) return@LaunchedEffect
        // Leaves a gap above the tile (the app bar stays visible) instead of scrolling it flush
        // against the very top of the screen.
        scrollState.animateScrollTo((y - deckScrollMarginPx).coerceAtLeast(0))
        highlightedDeckId = id
        pendingHighlightDeckId = null
    }
    val onScrollContainerPositioned: (LayoutCoordinates) -> Unit = { scrollContainerCoordinates = it }
    val onDeckTilePositioned: (String, LayoutCoordinates) -> Unit = { id, coords ->
        scrollContainerCoordinates?.let { container ->
            deckTileOffsets[id] = container.localPositionOf(coords, Offset.Zero).y.roundToInt()
        }
    }

    // Editing a set should go through the same Edit Set dialog the Set Manager screen uses, not
    // straight into the bulk editor - look up the heavy DeckWithCards for both the set and its
    // parent deck (same lookup SetManagerScreen does) once the user taps Edit on a set tile here.
    val allDecksWithCards by viewModel.allDecks.observeAsState(emptyList())
    var setToEdit by remember { mutableStateOf<DeckSummary?>(null) }
    setToEdit?.let { summary ->
        val heavySet = allDecksWithCards.find { it.deck.id == summary.deck.id }
        val heavyParent = heavySet?.deck?.parentDeckId?.let { parentId -> allDecksWithCards.find { it.deck.id == parentId } }
        if (heavySet != null && heavyParent != null) {
            net.ericclark.studiare.screens.Dialogs.ManualSetEditorDialog(
                navController = navController,
                parentDeck = heavyParent,
                setForEditing = heavySet,
                viewModel = viewModel,
                onDismiss = { setToEdit = null }
            )
        }
    }

    val tileMetrics = rememberDeckTileMetrics(dimensions)
    val gridLayout = remember(
        availableWidth,
        tileMetrics.fullActionsDeckWidth,
        tileMetrics.minDeckTileWidth,
        dimensions.spacingLarge,
        dimensions.paddingLarge
    ) {
        resolveDeckGridLayout(
            availableWidth = availableWidth,
            preferredTileWidth = tileMetrics.fullActionsDeckWidth,
            minTileWidth = tileMetrics.minDeckTileWidth,
            columnGap = dimensions.spacingLarge,
            preferredOuterPadding = dimensions.paddingLarge
        )
    }
    val columns = gridLayout.columns
    val deckWidth = gridLayout.deckWidth
    val outerHorizontalPadding = gridLayout.outerHorizontalPadding

    // A card moving many columns at once (e.g. 3 columns -> 1) would otherwise glide slowly
    // across unrelated cards; snap larger reflows to a faster spec instead of a slow diagonal
    // drift, while still keeping it a spatial animation rather than a separate fade path.
    val largeJumpThresholdPx = with(density) { (deckWidth * 2).toPx() }
    val boundsTransform = remember(motionScheme, largeJumpThresholdPx) {
        BoundsTransform { initial, target ->
            val dx = target.left - initial.left
            val dy = target.top - initial.top
            val distance = kotlin.math.sqrt(dx * dx + dy * dy)
            if (distance > largeJumpThresholdPx) motionScheme.fastSpatialSpec() else motionScheme.defaultSpatialSpec()
        }
    }

    // animateBounds' own ApproachLayoutModifierNode falls back to placing a tile at Offset.Zero
    // for any frame before its first real lookahead position has been captured (see
    // BoundsAnimationModifierNode.approachMeasure/layout in the animation-core sources) — on a
    // freshly (re)composed grid, several of these tiles' first real position genuinely isn't
    // captured until a frame or two in, so every one of them would otherwise flash at the
    // coordinate-space origin and then jump to its real spot the instant it resolves. Withholding
    // the modifier until this grid's very first frame has already committed means every tile's
    // *first drawn frame* already uses plain, un-animated layout placement (correct immediately,
    // nothing to jump from) — animateBounds only starts covering genuine *later* reflows (column
    // count changing, etc.), which is the only case it was ever meant for.
    AnimatedContent(
        targetState = useFlowLayout,
        transitionSpec = {
            (fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) +
                scaleIn(initialScale = 0.98f, animationSpec = motionScheme.defaultSpatialSpec()))
                .togetherWith(
                    fadeOut(animationSpec = motionScheme.defaultEffectsSpec()) +
                        scaleOut(targetScale = 0.98f, animationSpec = motionScheme.defaultSpatialSpec())
                )
        },
        label = "deckGridLayoutSwitch"
    ) { flow ->
        // Keyed on flow, not shared across both branches: FlowArrangement and LegacyArrangement
        // are entirely separate composable instances swapped in by this AnimatedContent (e.g. a
        // pane push flips useFlowLayout from true to false), so whichever one mounts needs its
        // own fresh "first frame not yet settled" flag - reusing one flag across both let the
        // newly-mounted arrangement's tiles inherit an already-true gridSettled from the
        // previous arrangement and get animateBounds applied from their very first frame, before
        // LookaheadScope had captured any real position for them. That hit the
        // Offset.Zero-fallback hazard described above, but as a negative-size Constraints crash
        // instead of just a visual jump.
        var firstFrameSettled by remember(flow) { mutableStateOf(false) }
        LaunchedEffect(flow) { firstFrameSettled = true }
        // Also gated on animateTileBounds (see its own doc above DeckSetGrid/DeckGridContent):
        // a sibling pane entering/exiting elsewhere in the screen forces a remeasure of this
        // grid's subtree too, which crashes animateBounds even when this grid's own content and
        // width haven't changed.
        val gridSettled = firstFrameSettled && animateTileBounds
        if (flow) {
            FlowArrangement(
                boundsTransform = boundsTransform,
                gridSettled = gridSettled,
                deckGroups = deckGroups,
                dimensions = dimensions,
                navController = navController,
                viewModel = viewModel,
                sessionActions = sessionActions,
                onDeleteRequested = onDeleteRequested,
                onEditSetRequested = { setToEdit = it },
                selection = selection,
                deckWidth = deckWidth,
                outerHorizontalPadding = outerHorizontalPadding,
                displaySetsUnderDecks = displaySetsUnderDecks,
                scrollState = scrollState,
                highlightedDeckId = highlightedDeckId,
                onScrollContainerPositioned = onScrollContainerPositioned,
                onDeckTilePositioned = onDeckTilePositioned,
                onStudyTopLevel = onStudyTopLevel,
                onEditTopLevel = onEditTopLevel,
                onManageSetsTopLevel = onManageSetsTopLevel,
                coachTipController = coachTipController
            )
        } else {
            LegacyArrangement(
                boundsTransform = boundsTransform,
                gridSettled = gridSettled,
                deckGroups = deckGroups,
                dimensions = dimensions,
                navController = navController,
                viewModel = viewModel,
                sessionActions = sessionActions,
                onDeleteRequested = onDeleteRequested,
                onEditSetRequested = { setToEdit = it },
                selection = selection,
                columns = columns,
                deckWidth = deckWidth,
                outerHorizontalPadding = outerHorizontalPadding,
                displaySetsUnderDecks = displaySetsUnderDecks,
                motionScheme = motionScheme,
                scrollState = scrollState,
                highlightedDeckId = highlightedDeckId,
                onScrollContainerPositioned = onScrollContainerPositioned,
                onDeckTilePositioned = onDeckTilePositioned,
                onStudyTopLevel = onStudyTopLevel,
                onEditTopLevel = onEditTopLevel,
                onManageSetsTopLevel = onManageSetsTopLevel,
                coachTipController = coachTipController
            )
        }
    }
}

/**
 * Legacy arrangement: decks in a chunked grid, each one's sets in a horizontally scrollable row
 * (with a paging-dot indicator) directly below it.
 */
@Composable
internal fun LegacyArrangement(
    boundsTransform: BoundsTransform,
    gridSettled: Boolean,
    deckGroups: List<Pair<DeckSummary, List<DeckSummary>>>,
    dimensions: StudiareDimensions,
    navController: NavController,
    viewModel: FlashcardViewModel,
    sessionActions: DeckSessionActions,
    onDeleteRequested: (DeckSummary) -> Unit,
    onEditSetRequested: (DeckSummary) -> Unit,
    selection: SelectionController,
    columns: Int,
    deckWidth: androidx.compose.ui.unit.Dp,
    outerHorizontalPadding: androidx.compose.ui.unit.Dp = dimensions.paddingLarge,
    displaySetsUnderDecks: Boolean,
    motionScheme: MotionScheme,
    scrollState: ScrollState,
    highlightedDeckId: String? = null,
    onScrollContainerPositioned: (LayoutCoordinates) -> Unit = {},
    onDeckTilePositioned: (String, LayoutCoordinates) -> Unit = { _, _ -> },
    onStudyTopLevel: (DeckSummary, String?) -> Unit,
    onEditTopLevel: (DeckSummary) -> Unit,
    onManageSetsTopLevel: (DeckSummary) -> Unit,
    coachTipController: CoachTipController? = null
) {
    val reducedMotion = LocalReducedMotion.current

    LookaheadScope {
        val lookaheadScope = this
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .onGloballyPositioned(onScrollContainerPositioned)
                .padding(
                    start = outerHorizontalPadding,
                    end = outerHorizontalPadding,
                    // Used to be 0.dp: the grid/tree toggle row that sat above this content
                    // supplied the gap to the app bar on its own. Now that it's moved into the
                    // app bar itself, this needs its own top padding to keep that gap.
                    top = dimensions.paddingLarge,
                    bottom = fabBottomClearance(dimensions)
                ),
            verticalArrangement = Arrangement.spacedBy(dimensions.spacingLarge)
        ) {
            deckGroups.withIndex().toList().chunked(columns).forEach { rowGroups ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(dimensions.spacingLarge)
                ) {
                    rowGroups.forEach { (index, group) ->
                        val (mainDeck, sets) = group
                        key(mainDeck.deck.id) {
                            Column(
                                modifier = Modifier
                                    .width(deckWidth)
                                    .let { if (gridSettled) it.animateBounds(lookaheadScope, boundsTransform = boundsTransform) else it }
                                    .onGloballyPositioned { onDeckTilePositioned(mainDeck.deck.id, it) },
                                verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                            ) {
                                DeckListItem(
                                    deck = mainDeck,
                                    dimensions = dimensions,
                                    modifier = Modifier.highlightFlash(highlightedDeckId == mainDeck.deck.id, dimensions.cornerRadiusMedium),
                                    setsCount = sets.size,
                                    onStudy = { autoOpen -> onStudyTopLevel(mainDeck, autoOpen) },
                                    onEdit = { onEditTopLevel(mainDeck) },
                                    onDelete = { onDeleteRequested(mainDeck) },
                                    onTogglePin = { viewModel.toggleDeckPinned(mainDeck.deck) },
                                    onManageSets = { onManageSetsTopLevel(mainDeck) },
                                    index = index,
                                    activeSession = sessionActions.latestFor(mainDeck.deck.id),
                                    onResumeSession = { sessionActions.resume(it) },
                                    onRestartSession = { sessionActions.restart(it) },
                                    onCreateSession = { sessionActions.startNewSession(mainDeck.deck.id) },
                                    selected = selection.isSelected(mainDeck.deck.id),
                                    selectionMode = selection.inSelectionMode,
                                    onToggleSelect = { selection.toggle(mainDeck.deck.id) },
                                    onLongClick = { selection.enterWith(mainDeck.deck.id) },
                                    coachTipController = if (index == 0) coachTipController else null
                                )

                                // No longer an AnimatedVisibility - DeckGridContent (everything in
                                // this file) is recreated fresh each time the grid/tree toggle
                                // switches back to Grid, so this carousel's own enter transition
                                // replayed on every such switch, not just when the "show sets"
                                // preference was actually turned on or a pane closed.
                                if (sets.isNotEmpty() && displaySetsUnderDecks) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = dimensions.paddingSmall)
                                    ) {
                                        val listState = rememberLazyListState()

                                        LazyRow(
                                            state = listState,
                                            horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                                        ) {
                                            // Deliberately no Modifier.animateBounds here: LazyRow
                                            // recycles off-screen items into a reuse pool
                                            // (deactivating their layout nodes), and a bounds
                                            // animation still tracking a node when it gets
                                            // deactivated crashes the next forced full-subtree
                                            // remeasure (e.g. the one Activity.onPause triggers)
                                            // with "measure is called on a deactivated node".
                                            items(sets, key = { it.deck.id }) { set ->
                                                SetListItem(
                                                    deck = set,
                                                    dimensions = dimensions,
                                                    onStudy = { autoOpen ->
                                                        viewModel.pushPaneAfter("deckList", PaneDestination.StudyModeSelection(set.deck.id, autoOpen))
                                                    },
                                                    onEdit = { onEditSetRequested(set) },
                                                    onDelete = { onDeleteRequested(set) },
                                                    onTogglePin = { viewModel.toggleDeckPinned(set.deck) },
                                                    onManageSets = {
                                                        viewModel.setCurrentDeckId(set.deck.id)
                                                        viewModel.setCurrentSetId(null)
                                                    },
                                                    activeSession = sessionActions.latestFor(set.deck.id),
                                                    onResumeSession = { sessionActions.resume(it) },
                                                    onRestartSession = { sessionActions.restart(it) },
                                                    onCreateSession = { sessionActions.startNewSession(set.deck.id) },
                                                    selected = selection.isSelected(set.deck.id),
                                                    selectionMode = selection.inSelectionMode,
                                                    onToggleSelect = { selection.toggle(set.deck.id) },
                                                    onLongClick = { selection.enterWith(set.deck.id) }
                                                )
                                            }
                                        }

                                        if (sets.size > 1) {
                                            // Staggered fade-in: the dots settle in slightly after
                                            // the row itself, instead of popping in at the same
                                            // instant. Always composed (not gated behind
                                            // AnimatedVisibility) so this row's height is reserved
                                            // from the very first frame — otherwise the dots
                                            // silently appearing ~120ms later pushed every deck
                                            // tile below this one down, a visible reflow. Only the
                                            // alpha animates now; the layout space never changes.
                                            var dotsVisible by remember(mainDeck.deck.id) { mutableStateOf(false) }
                                            LaunchedEffect(mainDeck.deck.id, reducedMotion) {
                                                dotsVisible = false
                                                if (!reducedMotion) delay(120)
                                                dotsVisible = true
                                            }
                                            val dotsAlpha by animateFloatAsState(
                                                targetValue = if (dotsVisible) 1f else 0f,
                                                animationSpec = motionScheme.fastEffectsSpec(),
                                                label = "dotsAlpha"
                                            )

                                            val currentIndex by rememberCarouselIndicatorIndex(listState)

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = dimensions.paddingSmall)
                                                    .graphicsLayer { alpha = dotsAlpha },
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                sets.indices.forEach { dotIndex ->
                                                    val isSelected = dotIndex == currentIndex
                                                    val width by animateDpAsState(
                                                        targetValue = if (isSelected) 24.dp else 8.dp,
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                            stiffness = Spring.StiffnessLow
                                                        ),
                                                        label = "dotWidth"
                                                    )
                                                    val color by animateColorAsState(
                                                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                                        label = "dotColor"
                                                    )

                                                    Box(
                                                        modifier = Modifier
                                                            .padding(horizontal = 4.dp)
                                                            .size(width = width, height = 8.dp)
                                                            .clip(CircleShape)
                                                            .background(color)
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
        }
    }
}

/**
 * Desktop layout: sets flow to the right of their parent deck instead of peeking in a
 * horizontal strip beneath it. Every deck card and every set card is wrapped to the same row
 * height, with sets bottom-aligned within it, so a row of pure set continuations (once a deck's
 * sets run past the end of a line) is exactly as tall as a row that starts with a deck. Wraps via
 * a single continuous [FlowRow]: a deck's sets flow right until they hit the edge, wrap to a new
 * full-height line, and once a deck runs out of sets the next deck continues the same flow.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun FlowArrangement(
    boundsTransform: BoundsTransform,
    gridSettled: Boolean,
    deckGroups: List<Pair<DeckSummary, List<DeckSummary>>>,
    dimensions: StudiareDimensions,
    navController: NavController,
    viewModel: FlashcardViewModel,
    sessionActions: DeckSessionActions,
    onDeleteRequested: (DeckSummary) -> Unit,
    onEditSetRequested: (DeckSummary) -> Unit,
    selection: SelectionController,
    deckWidth: androidx.compose.ui.unit.Dp,
    outerHorizontalPadding: androidx.compose.ui.unit.Dp = dimensions.paddingLarge,
    displaySetsUnderDecks: Boolean,
    scrollState: ScrollState,
    highlightedDeckId: String? = null,
    onScrollContainerPositioned: (LayoutCoordinates) -> Unit = {},
    onDeckTilePositioned: (String, LayoutCoordinates) -> Unit = { _, _ -> },
    onStudyTopLevel: (DeckSummary, String?) -> Unit,
    onEditTopLevel: (DeckSummary) -> Unit,
    onManageSetsTopLevel: (DeckSummary) -> Unit,
    coachTipController: CoachTipController? = null
) {
    LookaheadScope {
        val lookaheadScope = this
        Box(modifier = Modifier.verticalScroll(scrollState).onGloballyPositioned(onScrollContainerPositioned)) {
            // Uses the real FlowRow (not the local wrapper above) so each item can be aligned
            // within its own row: a row's height is naturally whichever item in it is tallest,
            // so a row that starts with a deck is deck-height with its sets bottom-aligned to
            // match, while a row of pure set continuations is just the (shorter) height of a set.
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = outerHorizontalPadding,
                        end = outerHorizontalPadding,
                        // See LegacyArrangement's identical comment — this used to be 0.dp.
                        top = dimensions.paddingLarge,
                        bottom = fabBottomClearance(dimensions)
                    ),
                // Spacing is applied manually below instead of uniformly here, so sets can sit
                // closer together than the gap around each deck.
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingLarge)
            ) {
                deckGroups.forEachIndexed { deckIndex, (mainDeck, sets) ->
                    if (deckIndex > 0) Spacer(Modifier.width(dimensions.spacingLarge))
                    key(mainDeck.deck.id) {
                        Box(
                            modifier = Modifier
                                .width(deckWidth)
                                .align(Alignment.Top)
                                .let { if (gridSettled) it.animateBounds(lookaheadScope, boundsTransform = boundsTransform) else it }
                                .onGloballyPositioned { onDeckTilePositioned(mainDeck.deck.id, it) }
                        ) {
                            DeckListItem(
                                deck = mainDeck,
                                dimensions = dimensions,
                                modifier = Modifier.highlightFlash(highlightedDeckId == mainDeck.deck.id, dimensions.cornerRadiusMedium),
                                setsCount = sets.size,
                                onStudy = { autoOpen -> onStudyTopLevel(mainDeck, autoOpen) },
                                onEdit = { onEditTopLevel(mainDeck) },
                                onDelete = { onDeleteRequested(mainDeck) },
                                onTogglePin = { viewModel.toggleDeckPinned(mainDeck.deck) },
                                onManageSets = { onManageSetsTopLevel(mainDeck) },
                                activeSession = sessionActions.latestFor(mainDeck.deck.id),
                                onResumeSession = { sessionActions.resume(it) },
                                onRestartSession = { sessionActions.restart(it) },
                                onCreateSession = { sessionActions.startNewSession(mainDeck.deck.id) },
                                selected = selection.isSelected(mainDeck.deck.id),
                                selectionMode = selection.inSelectionMode,
                                onToggleSelect = { selection.toggle(mainDeck.deck.id) },
                                onLongClick = { selection.enterWith(mainDeck.deck.id) },
                                coachTipController = if (deckIndex == 0) coachTipController else null
                            )
                        }
                    }
                    if (displaySetsUnderDecks) {
                        sets.forEachIndexed { setIndex, set ->
                            Spacer(Modifier.width(if (setIndex == 0) dimensions.spacingLarge else dimensions.spacingLarge / 2))
                            key(set.deck.id) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Bottom)
                                        .let { if (gridSettled) it.animateBounds(lookaheadScope, boundsTransform = boundsTransform) else it }
                                ) {
                                    SetListItem(
                                        deck = set,
                                        dimensions = dimensions,
                                        onStudy = { autoOpen ->
                                            viewModel.pushPaneAfter("deckList", PaneDestination.StudyModeSelection(set.deck.id, autoOpen))
                                        },
                                        onEdit = { onEditSetRequested(set) },
                                        onDelete = { onDeleteRequested(set) },
                                        onTogglePin = { viewModel.toggleDeckPinned(set.deck) },
                                        onManageSets = {
                                            viewModel.setCurrentDeckId(set.deck.id)
                                            viewModel.setCurrentSetId(null)
                                        },
                                        activeSession = sessionActions.latestFor(set.deck.id),
                                        onResumeSession = { sessionActions.resume(it) },
                                        onRestartSession = { sessionActions.restart(it) },
                                        onCreateSession = { sessionActions.startNewSession(set.deck.id) },
                                        selected = selection.isSelected(set.deck.id),
                                        selectionMode = selection.inSelectionMode,
                                        onToggleSelect = { selection.toggle(set.deck.id) },
                                        onLongClick = { selection.enterWith(set.deck.id) }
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

@Composable
fun FlowRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = modifier,
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = verticalArrangement,
        content = { content() }
    )
}
