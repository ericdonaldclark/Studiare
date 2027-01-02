package net.ericclark.studiare.screens.UI_Components

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

/** Cardinal direction for card-level keyboard navigation across deck and set tiles. */
internal enum class TileNavDirection { LEFT, RIGHT, UP, DOWN }

/**
 * Identifies a keyboard-focused tile inside [DeckSetGrid]:
 * - `setIndex == null` targets the top-level deck/set tile at `deckGroups[deckIndex].first`.
 * - `setIndex != null` targets the inline child set tile at `deckGroups[deckIndex].second[setIndex]`.
 */
internal data class TileFocusTarget(
    val deckIndex: Int,
    val setIndex: Int? = null
)

/** Outcome of stepping focus in a direction, including pane-boundary handoff signals. */
internal sealed class TileNavResult {
    data class MoveTo(val target: TileFocusTarget) : TileNavResult()
    data object BoundaryLeft : TileNavResult()
    data object BoundaryRight : TileNavResult()
    data object Stay : TileNavResult()
}

/**
 * Lightweight bridge allowing a parent screen (`DecksScreen` or `SetManagerScreen`) whose root
 * owns Compose focus via `autoFocusable` to route keyboard events to whichever [DeckSetGrid] pane
 * is currently active without fighting over nested `FocusRequester`s.
 */
class TileGridKeyDispatcher {
    private var activeOwner: Any? = null
    internal var onKeyEvent: ((KeyEvent) -> Boolean)? = null
    internal var onActivateFocus: (() -> Unit)? = null
    internal var onClearFocus: (() -> Unit)? = null

    /**
     * Registers [owner] as the active keyboard handler. Paired with [unregister] so an exiting
     * composable inside `AnimatedContent` never wipes out the newly-entering composable's handler
     * when its exit animation finishes.
     */
    internal fun register(
        owner: Any,
        onKeyEvent: (KeyEvent) -> Boolean,
        onActivateFocus: () -> Unit,
        onClearFocus: () -> Unit
    ) {
        activeOwner = owner
        this.onKeyEvent = onKeyEvent
        this.onActivateFocus = onActivateFocus
        this.onClearFocus = onClearFocus
    }

    internal fun unregister(owner: Any) {
        if (activeOwner === owner) {
            activeOwner = null
            onKeyEvent = null
            onActivateFocus = null
            onClearFocus = null
        }
    }

    fun dispatch(event: KeyEvent): Boolean = onKeyEvent?.invoke(event) ?: false
    fun activateFocus() { onActivateFocus?.invoke() }
    fun clearFocus() { onClearFocus?.invoke() }
}

/**
 * Non-consuming pointer press observer (`PointerEventPass.Initial`) that clears the visible
 * keyboard focus ring whenever the user touches the screen or clicks with a mouse, implementing
 * `:focus-visible` behavior without interfering with clicks, long-presses, or scrolling.
 */
internal fun Modifier.clearKeyboardFocusOnPointerDown(
    onPointerDown: () -> Unit
): Modifier = pointerInput(onPointerDown) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press) {
                onPointerDown()
            }
        }
    }
}

/**
 * Pure spatial navigation step for [LegacyArrangement] (chunked [columns]-wide grid of deck tiles,
 * each with an optional horizontal sub-set carousel directly below it):
 * - When [current] is `null` (lazy start), lands immediately on `TileFocusTarget(firstVisibleDeckIndex, null)`.
 * - `LEFT`/`RIGHT` move across deck cards in the grid row (or across sub-set tiles when inside a
 *   carousel), emitting [TileNavResult.BoundaryLeft]/[TileNavResult.BoundaryRight] at the outer
 *   edges so 2-column split can hand focus cleanly between Column 1 and Column 2.
 * - `DOWN` steps from a deck card into its sub-set row (when visible), or moves directly to the
 *   deck card in the next grid row.
 * - `UP` steps from a sub-set row back to its parent deck card, or moves up to the previous grid
 *   row (entering that deck's sub-set row if visible so vertical movement stays continuous).
 */
internal fun stepGridTileFocus(
    current: TileFocusTarget?,
    direction: TileNavDirection,
    deckCount: Int,
    setCounts: List<Int>,
    columns: Int,
    displaySetsUnderDecks: Boolean,
    lastSetIndexForDeck: (Int) -> Int = { 0 },
    firstVisibleDeckIndex: Int = 0
): TileNavResult {
    if (deckCount <= 0) return TileNavResult.Stay
    val safeCols = columns.coerceAtLeast(1)
    if (current == null) {
        return TileNavResult.MoveTo(TileFocusTarget(firstVisibleDeckIndex.coerceIn(0, deckCount - 1), null))
    }

    val dIdx = current.deckIndex.coerceIn(0, deckCount - 1)
    val setsHere = if (displaySetsUnderDecks) (setCounts.getOrNull(dIdx) ?: 0) else 0
    val sIdx = current.setIndex?.takeIf { it in 0 until setsHere }

    return when (direction) {
        TileNavDirection.RIGHT -> {
            if (sIdx != null) {
                if (sIdx < setsHere - 1) {
                    TileNavResult.MoveTo(TileFocusTarget(dIdx, sIdx + 1))
                } else {
                    val isRightEdgeCol = (dIdx % safeCols == safeCols - 1) || (dIdx == deckCount - 1)
                    if (isRightEdgeCol) TileNavResult.BoundaryRight
                    else TileNavResult.MoveTo(TileFocusTarget(dIdx + 1, null))
                }
            } else {
                val isRightEdgeCol = (dIdx % safeCols == safeCols - 1) || (dIdx == deckCount - 1)
                if (isRightEdgeCol) TileNavResult.BoundaryRight
                else TileNavResult.MoveTo(TileFocusTarget(dIdx + 1, null))
            }
        }
        TileNavDirection.LEFT -> {
            if (sIdx != null) {
                if (sIdx > 0) {
                    TileNavResult.MoveTo(TileFocusTarget(dIdx, sIdx - 1))
                } else if (dIdx % safeCols == 0) {
                    TileNavResult.BoundaryLeft
                } else {
                    TileNavResult.MoveTo(TileFocusTarget(dIdx - 1, null))
                }
            } else {
                if (dIdx % safeCols == 0) TileNavResult.BoundaryLeft
                else TileNavResult.MoveTo(TileFocusTarget(dIdx - 1, null))
            }
        }
        TileNavDirection.DOWN -> {
            if (sIdx == null && setsHere > 0) {
                val targetSet = lastSetIndexForDeck(dIdx).coerceIn(0, setsHere - 1)
                TileNavResult.MoveTo(TileFocusTarget(dIdx, targetSet))
            } else {
                val nextDeck = dIdx + safeCols
                if (nextDeck < deckCount) {
                    TileNavResult.MoveTo(TileFocusTarget(nextDeck, null))
                } else {
                    TileNavResult.Stay
                }
            }
        }
        TileNavDirection.UP -> {
            if (sIdx != null) {
                TileNavResult.MoveTo(TileFocusTarget(dIdx, null))
            } else {
                val prevDeck = dIdx - safeCols
                if (prevDeck >= 0) {
                    val prevSets = if (displaySetsUnderDecks) (setCounts.getOrNull(prevDeck) ?: 0) else 0
                    val targetSet = if (prevSets > 0) {
                        lastSetIndexForDeck(prevDeck).coerceIn(0, prevSets - 1)
                    } else null
                    TileNavResult.MoveTo(TileFocusTarget(prevDeck, targetSet))
                } else {
                    TileNavResult.Stay
                }
            }
        }
    }
}

/**
 * Builds the sequential visual order of all tiles in [FlowArrangement] (`Deck 0, Set 0.0, Set 0.1,
 * ..., Deck 1, ...`).
 */
internal fun buildFlowTileOrder(
    deckCount: Int,
    setCounts: List<Int>,
    displaySetsUnderDecks: Boolean
): List<TileFocusTarget> = buildList {
    for (d in 0 until deckCount) {
        add(TileFocusTarget(d, null))
        if (displaySetsUnderDecks) {
            val count = setCounts.getOrNull(d) ?: 0
            for (s in 0 until count) add(TileFocusTarget(d, s))
        }
    }
}

/**
 * Pure spatial navigation step for [FlowArrangement] (decks and sets flowing sequentially in a
 * single wrapped `FlowRow`):
 * - `LEFT`/`RIGHT` step sequentially across decks and their adjacent sub-sets (emitting boundary
 *   signals at the start/end of the list).
 * - `UP`/`DOWN` use measured [itemBounds] (in scroll-container coordinates) to pick the nearest
 *   tile in the visual row strictly above or below [current], breaking ties by horizontal center
 *   distance.
 */
internal fun stepFlowTileFocus(
    current: TileFocusTarget?,
    direction: TileNavDirection,
    deckCount: Int,
    setCounts: List<Int>,
    displaySetsUnderDecks: Boolean,
    itemBounds: Map<TileFocusTarget, Rect>,
    firstVisibleDeckIndex: Int = 0
): TileNavResult {
    val ordered = buildFlowTileOrder(deckCount, setCounts, displaySetsUnderDecks)
    if (ordered.isEmpty()) return TileNavResult.Stay
    if (current == null) {
        val start = TileFocusTarget(firstVisibleDeckIndex.coerceIn(0, deckCount - 1), null)
        return TileNavResult.MoveTo(if (start in ordered) start else ordered.first())
    }

    val curIdx = ordered.indexOf(current).takeIf { it >= 0 } ?: 0
    val curTarget = ordered[curIdx]

    return when (direction) {
        TileNavDirection.RIGHT -> {
            if (curIdx < ordered.lastIndex) TileNavResult.MoveTo(ordered[curIdx + 1])
            else TileNavResult.BoundaryRight
        }
        TileNavDirection.LEFT -> {
            if (curIdx > 0) TileNavResult.MoveTo(ordered[curIdx - 1])
            else TileNavResult.BoundaryLeft
        }
        TileNavDirection.DOWN, TileNavDirection.UP -> {
            val curRect = itemBounds[curTarget]
            if (curRect == null) {
                // Fallback when bounds haven't reported yet: jump to next/prev deck
                val nextDeck = if (direction == TileNavDirection.DOWN) curTarget.deckIndex + 1 else curTarget.deckIndex - 1
                if (nextDeck in 0 until deckCount) TileNavResult.MoveTo(TileFocusTarget(nextDeck, null))
                else TileNavResult.Stay
            } else {
                val verticalTolerance = 8f
                val candidates = ordered.mapNotNull { target ->
                    if (target == curTarget) return@mapNotNull null
                    val rect = itemBounds[target] ?: return@mapNotNull null
                    val isValid = if (direction == TileNavDirection.DOWN) {
                        rect.top >= curRect.bottom - verticalTolerance
                    } else {
                        rect.bottom <= curRect.top + verticalTolerance
                    }
                    if (isValid) target to rect else null
                }
                if (candidates.isEmpty()) return TileNavResult.Stay

                // Group candidates by closest visual row (nearest top for DOWN, nearest bottom for UP)
                val nearestRowEdge = if (direction == TileNavDirection.DOWN) {
                    candidates.minOf { it.second.top }
                } else {
                    candidates.maxOf { it.second.bottom }
                }
                // Sets are bottom-aligned against taller decks in FlowRow, so allow generous row
                // height tolerance (~deck height) by bucketing items whose vertical range overlaps
                // the nearest row band.
                val rowBandCandidates = candidates.filter { (_, rect) ->
                    if (direction == TileNavDirection.DOWN) {
                        rect.top <= nearestRowEdge + 120f && rect.center.y >= curRect.bottom
                    } else {
                        rect.bottom >= nearestRowEdge - 120f && rect.center.y <= curRect.top
                    }
                }.ifEmpty { candidates }

                val best = rowBandCandidates.minByOrNull { (_, rect) ->
                    val dx = abs(rect.center.x - curRect.center.x)
                    val dy = abs(rect.center.y - curRect.center.y)
                    dx * 1.5f + dy * 0.25f
                }?.first
                if (best != null) TileNavResult.MoveTo(best) else TileNavResult.Stay
            }
        }
    }
}
