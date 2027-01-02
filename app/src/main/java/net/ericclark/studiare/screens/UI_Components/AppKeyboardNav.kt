package net.ericclark.studiare.screens.UI_Components

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleThemeConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import net.ericclark.studiare.DialogTracker
import net.ericclark.studiare.EscapeKeyGuard
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

/** True when keyboard focus navigation is active in the current dialog or side-sheet scope. */
internal val LocalKeyboardFocusVisible = compositionLocalOf { false }

/** Unwrapped base ripple indication, for controls that draw their own shape-exact `3.dp` focus ring. */
internal val LocalBaseIndication = compositionLocalOf<IndicationNodeFactory?> { null }

private val LocalKeyboardFocusRingProvided = compositionLocalOf { false }

private class StripFocusInteractionSource(
    private val upstream: InteractionSource
) : InteractionSource {
    override val interactions = upstream.interactions.filter { it !is FocusInteraction }
}

/**
 * Custom [IndicationNodeFactory] for dialogs and side sheets: preserves native touch/hover ripples
 * via [delegate] while replacing Compose's subtle native focus tint with the same `:focus-visible`
 * `3.dp` primary outline used on decks and sets. A `1.5.dp` [insetColor] hairline right inside the
 * primary stroke keeps the outline crisp even on primary-filled buttons and selected pills.
 */
internal class KeyboardFocusRingIndication(
    private val ringColor: Color,
    private val insetColor: Color,
    private val cornerRadius: Dp,
    private val delegate: IndicationNodeFactory?,
    private val isKeyboardVisible: () -> Boolean
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        KeyboardFocusRingNode(
            interactionSource = interactionSource,
            ringColor = ringColor,
            insetColor = insetColor,
            cornerRadius = cornerRadius,
            delegateFactory = delegate,
            isKeyboardVisible = isKeyboardVisible
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is KeyboardFocusRingIndication) return false
        return ringColor == other.ringColor &&
            insetColor == other.insetColor &&
            cornerRadius == other.cornerRadius &&
            delegate == other.delegate &&
            isKeyboardVisible === other.isKeyboardVisible
    }

    override fun hashCode(): Int {
        var result = ringColor.hashCode()
        result = 31 * result + insetColor.hashCode()
        result = 31 * result + cornerRadius.hashCode()
        result = 31 * result + (delegate?.hashCode() ?: 0)
        result = 31 * result + System.identityHashCode(isKeyboardVisible)
        return result
    }
}

private class KeyboardFocusRingNode(
    private val interactionSource: InteractionSource,
    private val ringColor: Color,
    private val insetColor: Color,
    private val cornerRadius: Dp,
    delegateFactory: IndicationNodeFactory?,
    private val isKeyboardVisible: () -> Boolean
) : DelegatingNode(), DrawModifierNode {

    private val delegateNode: DelegatableNode? =
        delegateFactory?.create(StripFocusInteractionSource(interactionSource))?.let { delegate(it) }

    private var isFocused = false

    override fun onAttach() {
        coroutineScope.launch {
            val activeFocuses = mutableSetOf<FocusInteraction.Focus>()
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> activeFocuses.add(interaction)
                    is FocusInteraction.Unfocus -> activeFocuses.remove(interaction.focus)
                }
                val nowFocused = activeFocuses.isNotEmpty()
                if (nowFocused != isFocused) {
                    isFocused = nowFocused
                    invalidateDraw()
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val delegateDraw = delegateNode as? DrawModifierNode
        if (delegateDraw != null) {
            with(delegateDraw) { draw() }
        } else {
            drawContent()
        }
        if (isFocused && isKeyboardVisible()) {
            val strokePx = 3.dp.toPx()
            val insetStrokePx = 2.5.dp.toPx()
            val maxR = minOf(size.width, size.height) / 2f
            val r = minOf(cornerRadius.toPx(), maxR)
            val innerInset = strokePx + insetStrokePx / 2f
            if (size.width > innerInset * 2f && size.height > innerInset * 2f) {
                val innerR = (r - strokePx).coerceAtLeast(0f)
                drawRoundRect(
                    color = insetColor,
                    topLeft = Offset(innerInset, innerInset),
                    size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
                    cornerRadius = CornerRadius(innerR, innerR),
                    style = Stroke(width = insetStrokePx)
                )
            }
            val halfStroke = strokePx / 2f
            if (size.width > strokePx && size.height > strokePx) {
                val outerR = (r - halfStroke).coerceAtLeast(0f)
                drawRoundRect(
                    color = ringColor,
                    topLeft = Offset(halfStroke, halfStroke),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(outerR, outerR),
                    style = Stroke(width = strokePx)
                )
            }
        }
    }
}

/**
 * Provides `:focus-visible` `3.dp` primary outlines via [LocalIndication] and
 * [LocalKeyboardFocusVisible] for dialogs and side sheets. Turns on automatically when the user
 * presses an arrow key or `Tab`, and clears on any pointer tap.
 */
@Composable
internal fun KeyboardFocusRingScope(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (LocalKeyboardFocusRingProvided.current) {
        if (modifier == Modifier) {
            content()
        } else {
            Box(modifier = modifier) { content() }
        }
        return
    }

    val dimensions = LocalStudiareDimensions.current
    val ringColor = MaterialTheme.colorScheme.primary
    val insetColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val baseIndication = LocalIndication.current as? IndicationNodeFactory
    var keyboardVisible by remember { mutableStateOf(false) }
    val isKeyboardVisibleLambda = remember { { keyboardVisible } }
    val focusIndication = remember(ringColor, insetColor, dimensions.cornerRadiusButton, baseIndication) {
        KeyboardFocusRingIndication(
            ringColor = ringColor,
            insetColor = insetColor,
            cornerRadius = dimensions.cornerRadiusButton,
            delegate = baseIndication,
            isKeyboardVisible = isKeyboardVisibleLambda
        )
    }
    val rippleThemeConfig = remember(keyboardVisible) {
        if (keyboardVisible) {
            RippleThemeConfiguration(
                focus = RippleThemeConfiguration.Focus.InsetRing(
                    outerStrokeInset = 0.dp,
                    outerStrokeWidth = 3.dp,
                    innerStrokeInset = 3.dp,
                    innerStrokeWidth = 2.5.dp
                )
            )
        } else {
            RippleThemeConfiguration(focus = RippleThemeConfiguration.Focus.Opacity)
        }
    }
    val rippleConfig = remember(keyboardVisible, ringColor, insetColor) {
        if (keyboardVisible) {
            RippleConfiguration(
                focus = RippleConfiguration.Focus.InsetRing(
                    outerStrokeColor = ringColor,
                    innerStrokeColor = insetColor
                )
            )
        } else {
            RippleConfiguration()
        }
    }

    CompositionLocalProvider(
        LocalKeyboardFocusRingProvided provides true,
        LocalKeyboardFocusVisible provides keyboardVisible,
        LocalBaseIndication provides baseIndication,
        LocalIndication provides focusIndication,
        LocalRippleThemeConfiguration provides rippleThemeConfig,
        LocalRippleConfiguration provides rippleConfig
    ) {
        Box(
            modifier = modifier
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                        keyboardVisible = false
                    }
                }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && !event.isAltPressed && !event.isCtrlPressed && !event.isMetaPressed) {
                        when (event.key) {
                            Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight, Key.Tab -> {
                                keyboardVisible = true
                            }
                        }
                    }
                    false
                }
        ) {
            content()
        }
    }
}

/** Global dock destinations rendered in [net.ericclark.studiare.MainActivity]. */
enum class DockDestination { HOME, PINNED, RECENTS, SEARCH, SETTINGS }

/**
 * Steps focus along the global dock ([NavigationRail] vertically on wide screens, [NavigationBar]
 * horizontally on compact screens).
 */
internal fun stepDockFocus(
    current: DockDestination?,
    direction: TileNavDirection,
    destinations: List<DockDestination>,
    isWideRail: Boolean
): DockDestination? {
    if (destinations.isEmpty()) return null
    val cur = current ?: return destinations.first()
    val idx = destinations.indexOf(cur).takeIf { it >= 0 } ?: 0
    val delta = if (isWideRail) {
        when (direction) {
            TileNavDirection.UP -> -1
            TileNavDirection.DOWN -> 1
            else -> 0
        }
    } else {
        when (direction) {
            TileNavDirection.LEFT -> -1
            TileNavDirection.RIGHT -> 1
            else -> 0
        }
    }
    if (delta == 0) return cur
    val nextIdx = (idx + delta).coerceIn(0, destinations.lastIndex)
    return destinations[nextIdx]
}

/** Keyboard focus target inside [net.ericclark.studiare.screens.Screens.PinnedScreen]. */
internal sealed class PinnedFocusTarget {
    data class Preset(val presetId: String) : PinnedFocusTarget()
    data class Session(val sessionId: String) : PinnedFocusTarget()
    data class Deck(val deckId: String) : PinnedFocusTarget()
    data class Set(val setId: String) : PinnedFocusTarget()
    data class Card(val cardId: String) : PinnedFocusTarget()
}

/**
 * Pure 2D row-based navigation across Pinned's visible carousels:
 * - `LEFT` / `RIGHT` step within the active carousel.
 * - `UP` / `DOWN` jump between visible carousels, clamping to the target row's last item.
 */
internal fun stepPinnedFocus(
    current: PinnedFocusTarget?,
    direction: TileNavDirection,
    rows: List<List<PinnedFocusTarget>>
): PinnedFocusTarget? {
    val nonEmpty = rows.filter { it.isNotEmpty() }
    if (nonEmpty.isEmpty()) return null
    if (current == null) return nonEmpty.first().first()

    var rowIdx = -1
    var colIdx = -1
    for (r in nonEmpty.indices) {
        val c = nonEmpty[r].indexOf(current)
        if (c >= 0) {
            rowIdx = r
            colIdx = c
            break
        }
    }
    if (rowIdx < 0) return nonEmpty.first().first()

    val row = nonEmpty[rowIdx]
    return when (direction) {
        TileNavDirection.RIGHT -> row[(colIdx + 1).coerceAtMost(row.lastIndex)]
        TileNavDirection.LEFT -> row[(colIdx - 1).coerceAtLeast(0)]
        TileNavDirection.DOWN -> {
            if (rowIdx < nonEmpty.lastIndex) {
                val next = nonEmpty[rowIdx + 1]
                next[colIdx.coerceAtMost(next.lastIndex)]
            } else current
        }
        TileNavDirection.UP -> {
            if (rowIdx > 0) {
                val prev = nonEmpty[rowIdx - 1]
                prev[colIdx.coerceAtMost(prev.lastIndex)]
            } else current
        }
    }
}

/**
 * Pure vertical list navigation for single-column lists such as Recents and Settings categories.
 * Returns the new 0-based index, or `null` if [itemCount] is 0.
 */
internal fun stepVerticalListIndex(
    currentIndex: Int?,
    direction: TileNavDirection,
    itemCount: Int,
    firstVisibleIndex: Int = 0
): Int? {
    if (itemCount <= 0) return null
    if (currentIndex == null) {
        return firstVisibleIndex.coerceIn(0, itemCount - 1)
    }
    val clamped = currentIndex.coerceIn(0, itemCount - 1)
    return when (direction) {
        TileNavDirection.DOWN -> (clamped + 1).coerceAtMost(itemCount - 1)
        TileNavDirection.UP -> (clamped - 1).coerceAtLeast(0)
        else -> clamped
    }
}

/**
 * Pure 2D grid navigation for uniform card grids (e.g., [SimpleEditorScreen]'s adaptive grid).
 * Returns the new 0-based index, or `null` if [itemCount] is 0.
 */
internal fun stepSimpleGridIndex(
    currentIndex: Int?,
    direction: TileNavDirection,
    itemCount: Int,
    columns: Int,
    firstVisibleIndex: Int = 0
): Int? {
    if (itemCount <= 0) return null
    val cols = columns.coerceAtLeast(1)
    if (currentIndex == null) {
        return firstVisibleIndex.coerceIn(0, itemCount - 1)
    }
    val idx = currentIndex.coerceIn(0, itemCount - 1)
    val row = idx / cols
    val col = idx % cols
    return when (direction) {
        TileNavDirection.RIGHT -> if (col + 1 < cols && idx + 1 < itemCount) idx + 1 else idx
        TileNavDirection.LEFT -> if (col > 0) idx - 1 else idx
        TileNavDirection.DOWN -> {
            val next = idx + cols
            when {
                next < itemCount -> next
                (row + 1) * cols < itemCount -> itemCount - 1
                else -> idx
            }
        }
        TileNavDirection.UP -> if (idx - cols >= 0) idx - cols else idx
    }
}

/** Focusable buttons inside [net.ericclark.studiare.screens.Dialogs.UnsavedChangesDialog]. */
internal enum class UnsavedChangesFocus { DISCARD, SAVE }

/**
 * Pure 2D stepping for [net.ericclark.studiare.screens.Dialogs.UnsavedChangesDialog]:
 * any first arrow press highlights the safe default (`SAVE`); `LEFT`/`RIGHT` switch between
 * `DISCARD` and `SAVE`.
 */
internal fun stepUnsavedChangesFocus(
    current: UnsavedChangesFocus?,
    direction: TileNavDirection
): UnsavedChangesFocus {
    if (current == null) return UnsavedChangesFocus.SAVE
    return when (direction) {
        TileNavDirection.LEFT -> UnsavedChangesFocus.DISCARD
        TileNavDirection.RIGHT -> UnsavedChangesFocus.SAVE
        else -> current
    }
}

/** Focusable targets inside [EditorModeTitleDropdown]'s switcher menu. */
internal enum class EditorSwitcherFocus {
    SIMPLE_MODE,
    BULK_MODE,
    DEFAULT_SIMPLE,
    DEFAULT_BULK
}

/**
 * Pure 2D stepping for [EditorModeTitleDropdown]:
 * - First arrow press highlights the currently active editor (`SIMPLE_MODE` or `BULK_MODE`).
 * - `UP`/`DOWN` step between `SIMPLE_MODE`, `BULK_MODE`, and the bottom `Default editor` row
 *   (entering the `Default editor` row on the currently selected default pill).
 * - `LEFT`/`RIGHT` switch between `DEFAULT_SIMPLE` and `DEFAULT_BULK` when on the bottom row.
 */
internal fun stepEditorSwitcherFocus(
    current: EditorSwitcherFocus?,
    direction: TileNavDirection,
    isBulkEditor: Boolean,
    alwaysOpenBulkEditor: Boolean
): EditorSwitcherFocus {
    if (current == null) {
        return if (isBulkEditor) EditorSwitcherFocus.BULK_MODE else EditorSwitcherFocus.SIMPLE_MODE
    }
    val defaultPill = if (alwaysOpenBulkEditor) EditorSwitcherFocus.DEFAULT_BULK else EditorSwitcherFocus.DEFAULT_SIMPLE
    return when (current) {
        EditorSwitcherFocus.SIMPLE_MODE -> when (direction) {
            TileNavDirection.DOWN -> EditorSwitcherFocus.BULK_MODE
            else -> current
        }
        EditorSwitcherFocus.BULK_MODE -> when (direction) {
            TileNavDirection.UP -> EditorSwitcherFocus.SIMPLE_MODE
            TileNavDirection.DOWN -> defaultPill
            else -> current
        }
        EditorSwitcherFocus.DEFAULT_SIMPLE -> when (direction) {
            TileNavDirection.UP -> EditorSwitcherFocus.BULK_MODE
            TileNavDirection.RIGHT -> EditorSwitcherFocus.DEFAULT_BULK
            else -> current
        }
        EditorSwitcherFocus.DEFAULT_BULK -> when (direction) {
            TileNavDirection.UP -> EditorSwitcherFocus.BULK_MODE
            TileNavDirection.LEFT -> EditorSwitcherFocus.DEFAULT_SIMPLE
            else -> current
        }
    }
}

/**
 * Steps a tab index circularly by [delta] (`+1` next tab, `-1` previous tab). Returns `null` if
 * [tabCount] is <= 1 so callers don't trigger redundant tab transitions.
 */
internal fun stepCyclicTabIndex(currentIndex: Int, delta: Int, tabCount: Int): Int? {
    if (tabCount <= 1 || delta == 0) return null
    val safeCurrent = currentIndex.coerceIn(0, tabCount - 1)
    return ((safeCurrent + delta) % tabCount + tabCount) % tabCount
}

/** Keyboard focus target inside [net.ericclark.studiare.screens.Screens.CollectionManagerScreen]. */
internal sealed class CollectionFocusTarget {
    data class Collection(val collectionId: String) : CollectionFocusTarget()
    data class DeckRow(val collectionId: String, val deckId: String) : CollectionFocusTarget()
}

/**
 * Flattens visible collections and the expanded collection's root-deck checklist into a single
 * vertical keyboard-focus sequence.
 */
internal fun buildCollectionFocusItems(
    collectionIds: List<String>,
    expandedCollectionId: String?,
    rootDeckIds: List<String>
): List<CollectionFocusTarget> = buildList {
    collectionIds.forEach { collectionId ->
        add(CollectionFocusTarget.Collection(collectionId))
        if (collectionId == expandedCollectionId) {
            rootDeckIds.forEach { deckId ->
                add(CollectionFocusTarget.DeckRow(collectionId, deckId))
            }
        }
    }
}

/**
 * Pure vertical stepping across [CollectionManagerScreen]'s collections and expanded deck rows.
 */
internal fun stepCollectionFocus(
    current: CollectionFocusTarget?,
    direction: TileNavDirection,
    items: List<CollectionFocusTarget>,
    firstVisibleCollectionId: String? = null
): CollectionFocusTarget? {
    if (items.isEmpty()) return null
    if (current == null) {
        return firstVisibleCollectionId
            ?.let { id -> items.firstOrNull { it == CollectionFocusTarget.Collection(id) } }
            ?: items.first()
    }
    val idx = items.indexOf(current).takeIf { it >= 0 } ?: 0
    return when (direction) {
        TileNavDirection.DOWN -> items[(idx + 1).coerceAtMost(items.lastIndex)]
        TileNavDirection.UP -> items[(idx - 1).coerceAtLeast(0)]
        else -> current
    }
}

/** Keyboard-focusable destination buttons inside [net.ericclark.studiare.screens.Screens.StudyCompletionBody]. */
enum class CompletionFocusButton {
    REVIEW_MISSED,
    NEW_SESSION,
    RESTART,
    BACK_SESSIONS,
    BACK_HOME
}

/**
 * Pure 2D stepping across [StudyCompletionBody]'s destination button grid.
 */
internal fun stepCompletionFocus(
    current: CompletionFocusButton?,
    direction: TileNavDirection,
    showMissedCardsButton: Boolean,
    twoColumn: Boolean
): CompletionFocusButton {
    val rows: List<List<CompletionFocusButton>> = buildList {
        if (showMissedCardsButton) add(listOf(CompletionFocusButton.REVIEW_MISSED))
        if (twoColumn) {
            add(listOf(CompletionFocusButton.NEW_SESSION, CompletionFocusButton.RESTART))
            add(listOf(CompletionFocusButton.BACK_SESSIONS, CompletionFocusButton.BACK_HOME))
        } else {
            add(listOf(CompletionFocusButton.NEW_SESSION))
            add(listOf(CompletionFocusButton.RESTART))
            add(listOf(CompletionFocusButton.BACK_SESSIONS))
            add(listOf(CompletionFocusButton.BACK_HOME))
        }
    }
    if (current == null) {
        return if (direction == TileNavDirection.UP) rows.last().first() else rows.first().first()
    }
    var rowIdx = -1
    var colIdx = -1
    for (r in rows.indices) {
        val c = rows[r].indexOf(current)
        if (c >= 0) {
            rowIdx = r
            colIdx = c
            break
        }
    }
    if (rowIdx < 0) return rows.first().first()
    val row = rows[rowIdx]
    return when (direction) {
        TileNavDirection.RIGHT -> row[(colIdx + 1).coerceAtMost(row.lastIndex)]
        TileNavDirection.LEFT -> row[(colIdx - 1).coerceAtLeast(0)]
        TileNavDirection.DOWN -> {
            if (rowIdx < rows.lastIndex) {
                val next = rows[rowIdx + 1]
                next[colIdx.coerceAtMost(next.lastIndex)]
            } else current
        }
        TileNavDirection.UP -> {
            if (rowIdx > 0) {
                val prev = rows[rowIdx - 1]
                prev[colIdx.coerceAtMost(prev.lastIndex)]
            } else current
        }
    }
}

/** Focusable buttons inside [net.ericclark.studiare.ConfirmationDialog]. */
internal enum class ConfirmationFocusTarget {
    BACKUP_DATA,
    CANCEL,
    CONFIRM
}

/**
 * Pure 2D arrow navigation for [net.ericclark.studiare.ConfirmationDialog]:
 * - Any first arrow press (`UP`/`DOWN`/`LEFT`/`RIGHT`) activates the safe default button
 *   (`CANCEL` for destructive dialogs, `CONFIRM` for non-destructive).
 * - `UP`/`DOWN` move between `BACKUP_DATA` (when shown) and the `CANCEL`/`CONFIRM` row.
 * - `LEFT`/`RIGHT` move strictly between `CANCEL` and `CONFIRM`.
 */
internal fun stepConfirmationFocus(
    current: ConfirmationFocusTarget?,
    direction: TileNavDirection,
    hasBackupData: Boolean,
    isDestructive: Boolean
): ConfirmationFocusTarget {
    val safeDefault = if (isDestructive) ConfirmationFocusTarget.CANCEL else ConfirmationFocusTarget.CONFIRM
    if (current == null) return safeDefault
    return when (direction) {
        TileNavDirection.UP -> if (hasBackupData) ConfirmationFocusTarget.BACKUP_DATA else current
        TileNavDirection.DOWN -> if (current == ConfirmationFocusTarget.BACKUP_DATA) safeDefault else current
        TileNavDirection.LEFT -> if (current == ConfirmationFocusTarget.CONFIRM) ConfirmationFocusTarget.CANCEL else current
        TileNavDirection.RIGHT -> if (current == ConfirmationFocusTarget.CANCEL) ConfirmationFocusTarget.CONFIRM else current
    }
}

/** Which card list has keyboard focus in Pick & Choose ([ManualSetCreatorDialog] / [ManualSetEditorDialog]). */
internal enum class PickChoosePane { AVAILABLE, SELECTED }

/** Focused card position inside Pick & Choose. */
internal data class PickChooseFocus(val pane: PickChoosePane, val index: Int)

/** All keyboard-focusable targets below the Set Name field inside Pick & Choose. */
internal sealed class PickChooseFocusTarget {
    /** Sort chip at [index] (wide) or Sort dropdown at index 0 (compact). */
    data class SortChip(val index: Int) : PickChooseFocusTarget()
    /** Filter icon button at the right end of the toolbar row. */
    data object FilterButton : PickChooseFocusTarget()
    /** Card row at [index] inside Available or Selected. */
    data class CardItem(val pane: PickChoosePane, val index: Int) : PickChooseFocusTarget()
}

/** Result of stepping keyboard focus inside Pick & Choose. */
internal sealed class PickChooseNavResult {
    data class MoveTo(val target: PickChooseFocusTarget) : PickChooseNavResult()
    data object FocusNameField : PickChooseNavResult()
}

/**
 * Full 2D spatial stepping across Pick & Choose's toolbar row (`SortChip`s + `FilterButton`) and
 * card lists (`Available` / `Selected`):
 * - `UP` from the toolbar returns [PickChooseNavResult.FocusNameField].
 * - `LEFT`/`RIGHT` walk across sort chips and onto `FilterButton`.
 * - `DOWN` from the toolbar enters the card lists (from `FilterButton` on wide, prefers Selected).
 * - `UP` from the top row of the card lists returns to the toolbar row.
 */
internal fun stepPickChooseNav(
    current: PickChooseFocusTarget?,
    direction: TileNavDirection,
    sortChipCount: Int,
    activeSortIndex: Int,
    availableCount: Int,
    selectedCount: Int,
    isWide: Boolean
): PickChooseNavResult {
    val lastSortIdx = (sortChipCount - 1).coerceAtLeast(0)
    val safeActiveSortIdx = activeSortIndex.coerceIn(0, lastSortIdx)

    fun firstCardTarget(preferSelectedOnWide: Boolean = false): PickChooseFocusTarget.CardItem? =
        if (isWide) {
            when {
                preferSelectedOnWide && selectedCount > 0 -> PickChooseFocusTarget.CardItem(PickChoosePane.SELECTED, 0)
                availableCount > 0 -> PickChooseFocusTarget.CardItem(PickChoosePane.AVAILABLE, 0)
                selectedCount > 0 -> PickChooseFocusTarget.CardItem(PickChoosePane.SELECTED, 0)
                else -> null
            }
        } else {
            when {
                selectedCount > 0 -> PickChooseFocusTarget.CardItem(PickChoosePane.SELECTED, 0)
                availableCount > 0 -> PickChooseFocusTarget.CardItem(PickChoosePane.AVAILABLE, 0)
                else -> null
            }
        }

    if (current == null) {
        return PickChooseNavResult.MoveTo(PickChooseFocusTarget.SortChip(safeActiveSortIdx))
    }

    return when (current) {
        is PickChooseFocusTarget.SortChip -> when (direction) {
            TileNavDirection.UP -> PickChooseNavResult.FocusNameField
            TileNavDirection.DOWN -> firstCardTarget()?.let { PickChooseNavResult.MoveTo(it) }
                ?: PickChooseNavResult.MoveTo(current)
            TileNavDirection.RIGHT -> if (current.index < lastSortIdx) {
                PickChooseNavResult.MoveTo(PickChooseFocusTarget.SortChip(current.index + 1))
            } else {
                PickChooseNavResult.MoveTo(PickChooseFocusTarget.FilterButton)
            }
            TileNavDirection.LEFT -> if (current.index > 0) {
                PickChooseNavResult.MoveTo(PickChooseFocusTarget.SortChip(current.index - 1))
            } else {
                PickChooseNavResult.MoveTo(current)
            }
        }
        PickChooseFocusTarget.FilterButton -> when (direction) {
            TileNavDirection.UP -> PickChooseNavResult.FocusNameField
            TileNavDirection.DOWN -> firstCardTarget(preferSelectedOnWide = true)?.let { PickChooseNavResult.MoveTo(it) }
                ?: PickChooseNavResult.MoveTo(current)
            TileNavDirection.LEFT -> PickChooseNavResult.MoveTo(PickChooseFocusTarget.SortChip(lastSortIdx))
            TileNavDirection.RIGHT -> PickChooseNavResult.MoveTo(current)
        }
        is PickChooseFocusTarget.CardItem -> {
            val curCard = PickChooseFocus(current.pane, current.index)
            val nextCard = stepPickChooseFocus(curCard, direction, availableCount, selectedCount, isWide)
            if (direction == TileNavDirection.UP && (nextCard == null || nextCard == curCard)) {
                val toolbarTarget = if (isWide && current.pane == PickChoosePane.SELECTED) {
                    PickChooseFocusTarget.FilterButton
                } else {
                    PickChooseFocusTarget.SortChip(safeActiveSortIdx)
                }
                PickChooseNavResult.MoveTo(toolbarTarget)
            } else if (nextCard != null) {
                PickChooseNavResult.MoveTo(PickChooseFocusTarget.CardItem(nextCard.pane, nextCard.index))
            } else {
                PickChooseNavResult.MoveTo(PickChooseFocusTarget.SortChip(safeActiveSortIdx))
            }
        }
    }
}

/**
 * Pure 2D stepping across Pick & Choose's Available and Selected card lists:
 * - On wide layouts (`isWide = true`), Available sits on the left and Selected on the right:
 *   `UP`/`DOWN` walk cards in the active column; `LEFT`/`RIGHT` switch columns at a clamped index.
 * - On compact layouts (`isWide = false`), Selected sits above Available:
 *   `UP`/`DOWN` step smoothly across both panes in vertical order.
 */
internal fun stepPickChooseFocus(
    current: PickChooseFocus?,
    direction: TileNavDirection,
    availableCount: Int,
    selectedCount: Int,
    isWide: Boolean
): PickChooseFocus? {
    if (availableCount <= 0 && selectedCount <= 0) return null
    if (current == null) {
        return if (isWide) {
            if (availableCount > 0) PickChooseFocus(PickChoosePane.AVAILABLE, 0)
            else PickChooseFocus(PickChoosePane.SELECTED, 0)
        } else {
            if (direction == TileNavDirection.UP) {
                if (availableCount > 0) PickChooseFocus(PickChoosePane.AVAILABLE, availableCount - 1)
                else PickChooseFocus(PickChoosePane.SELECTED, selectedCount - 1)
            } else {
                if (selectedCount > 0) PickChooseFocus(PickChoosePane.SELECTED, 0)
                else PickChooseFocus(PickChoosePane.AVAILABLE, 0)
            }
        }
    }

    val curCount = if (current.pane == PickChoosePane.AVAILABLE) availableCount else selectedCount
    if (curCount <= 0) {
        val otherPane = if (current.pane == PickChoosePane.AVAILABLE) PickChoosePane.SELECTED else PickChoosePane.AVAILABLE
        val otherCount = if (otherPane == PickChoosePane.AVAILABLE) availableCount else selectedCount
        return if (otherCount > 0) PickChooseFocus(otherPane, 0) else null
    }
    val safeIdx = current.index.coerceIn(0, curCount - 1)

    return if (isWide) {
        when (direction) {
            TileNavDirection.DOWN -> PickChooseFocus(current.pane, (safeIdx + 1).coerceAtMost(curCount - 1))
            TileNavDirection.UP -> PickChooseFocus(current.pane, (safeIdx - 1).coerceAtLeast(0))
            TileNavDirection.RIGHT -> {
                if (current.pane == PickChoosePane.AVAILABLE && selectedCount > 0) {
                    PickChooseFocus(PickChoosePane.SELECTED, safeIdx.coerceAtMost(selectedCount - 1))
                } else PickChooseFocus(current.pane, safeIdx)
            }
            TileNavDirection.LEFT -> {
                if (current.pane == PickChoosePane.SELECTED && availableCount > 0) {
                    PickChooseFocus(PickChoosePane.AVAILABLE, safeIdx.coerceAtMost(availableCount - 1))
                } else PickChooseFocus(current.pane, safeIdx)
            }
        }
    } else {
        when (direction) {
            TileNavDirection.DOWN -> {
                if (current.pane == PickChoosePane.SELECTED) {
                    if (safeIdx < selectedCount - 1) PickChooseFocus(PickChoosePane.SELECTED, safeIdx + 1)
                    else if (availableCount > 0) PickChooseFocus(PickChoosePane.AVAILABLE, 0)
                    else PickChooseFocus(PickChoosePane.SELECTED, safeIdx)
                } else {
                    PickChooseFocus(PickChoosePane.AVAILABLE, (safeIdx + 1).coerceAtMost(availableCount - 1))
                }
            }
            TileNavDirection.UP -> {
                if (current.pane == PickChoosePane.AVAILABLE) {
                    if (safeIdx > 0) PickChooseFocus(PickChoosePane.AVAILABLE, safeIdx - 1)
                    else if (selectedCount > 0) PickChooseFocus(PickChoosePane.SELECTED, selectedCount - 1)
                    else PickChooseFocus(PickChoosePane.AVAILABLE, safeIdx)
                } else {
                    PickChooseFocus(PickChoosePane.SELECTED, (safeIdx - 1).coerceAtLeast(0))
                }
            }
            TileNavDirection.LEFT, TileNavDirection.RIGHT -> PickChooseFocus(current.pane, safeIdx)
        }
    }
}

/**
 * Shared 2D geometric keyboard navigation for dialogs and side sheets:
 * - Claims initial focus on the container when [autoFocusOnMount] is true so `Esc`, `Alt`, and
 *   the first arrow key work immediately without clicking inside.
 * - Any first arrow press (`Up`/`Down`/`Left`/`Right`) while the container itself holds focus
 *   enters the first focusable child (`FocusDirection.Next`) instead of stranding focus on `Up`.
 * - Once a child control is focused, `Down`/`Up`/`Left`/`Right` use strict 2D geometric focus
 *   directions (`FocusDirection.Down`/`Up`/`Left`/`Right`) so `Down` jumps to the next row below
 *   rather than stepping sideways across button groups, and `Left`/`Right` never wrap or jump the
 *   wrong way. Runs in `.onKeyEvent` (bubbling phase) so text fields and sliders still handle
 *   `Left`/`Right` first.
 */
internal fun Modifier.directionalFormKeyboardNav(
    autoFocusOnMount: Boolean = true,
    reclaimFocusWhenLost: Boolean = false,
    focusRequestTrigger: Int = 0,
    trapFocus: Boolean = false,
    onHasFocusChange: ((Boolean) -> Unit)? = null,
    onPreviewKey: ((androidx.compose.ui.input.key.KeyEvent) -> Boolean)? = null,
    onUnhandledArrow: ((Key) -> Boolean)? = null
): Modifier = composed {
    val containerFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var containerDirectlyFocused by remember { mutableStateOf(false) }
    var hasChildFocus by remember { mutableStateOf(false) }
    var hasRunInitial by remember { mutableStateOf(false) }
    val hasFocusWithin = containerDirectlyFocused || hasChildFocus
    val openDialogs = DialogTracker.openCount.intValue

    LaunchedEffect(hasFocusWithin) {
        onHasFocusChange?.invoke(hasFocusWithin)
    }

    LaunchedEffect(focusRequestTrigger) {
        if (focusRequestTrigger > 0) {
            runCatching { containerFocusRequester.requestFocus() }
            if (!hasFocusWithin) {
                delay(60)
                if (!hasFocusWithin) {
                    runCatching { containerFocusRequester.requestFocus() }
                }
            }
        }
    }

    LaunchedEffect(autoFocusOnMount) {
        if (autoFocusOnMount) {
            runCatching { containerFocusRequester.requestFocus() }
            if (!hasFocusWithin) {
                delay(60)
                if (autoFocusOnMount && !hasFocusWithin && (!reclaimFocusWhenLost || DialogTracker.openCount.intValue == 0)) {
                    runCatching { containerFocusRequester.requestFocus() }
                }
            }
            hasRunInitial = true
        }
    }

    LaunchedEffect(reclaimFocusWhenLost, hasFocusWithin, openDialogs) {
        if (reclaimFocusWhenLost && !hasFocusWithin && openDialogs == 0) {
            if (hasRunInitial) delay(60)
            hasRunInitial = true
            if (reclaimFocusWhenLost && !hasFocusWithin && DialogTracker.openCount.intValue == 0) {
                runCatching { containerFocusRequester.requestFocus() }
            }
        }
    }

    this
        .let { base ->
            if (onPreviewKey != null) base.onPreviewKeyEvent(onPreviewKey) else base
        }
        .onKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
            if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onKeyEvent false
            val isArrow = event.key == Key.DirectionDown ||
                event.key == Key.DirectionUp ||
                event.key == Key.DirectionLeft ||
                event.key == Key.DirectionRight
            if (!isArrow) return@onKeyEvent false

            if (containerDirectlyFocused) {
                focusManager.moveFocus(FocusDirection.Next)
                return@onKeyEvent true
            }

            val moved = when (event.key) {
                Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
                Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                Key.DirectionLeft -> focusManager.moveFocus(FocusDirection.Left)
                Key.DirectionRight -> focusManager.moveFocus(FocusDirection.Right)
                else -> return@onKeyEvent false
            }
            if (!moved && onUnhandledArrow != null) {
                onUnhandledArrow(event.key)
            }
            true
        }
        .focusRequester(containerFocusRequester)
        .onFocusChanged { state ->
            containerDirectlyFocused = state.isFocused
            hasChildFocus = state.hasFocus && !state.isFocused
        }
        .focusProperties {
            // Once a child inside the form has focus, prevent 2D directional searches from
            // bouncing back out onto the enclosing Card/Column container.
            canFocus = !hasChildFocus
            if (trapFocus) {
                onExit = { cancelFocusChange() }
            }
        }
        .focusable()
}

/**
 * Prevents Compose's `BasicTextField` from swallowing `Up` and `Down` arrow keys as no-op cursor
 * moves on `singleLine = true` text fields inside 2D keyboard-navigated forms and side sheets,
 * forwarding them to [androidx.compose.ui.focus.FocusManager.moveFocus] while leaving
 * `Left`/`Right` free for moving the text cursor.
 */
internal fun Modifier.singleLineVerticalFocusEscape(): Modifier = composed {
    val focusManager = LocalFocusManager.current
    this.onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
        when (event.key) {
            Key.DirectionUp -> {
                focusManager.moveFocus(FocusDirection.Up)
                true
            }
            Key.DirectionDown -> {
                focusManager.moveFocus(FocusDirection.Down)
                true
            }
            else -> false
        }
    }
}

/**
 * Convenience modifier for `singleLine = true` `OutlinedTextField`s inside `KeyboardFocusRingScope`
 * dialogs, side sheets, and settings panes: lets `Up`/`Down` step out cleanly while leaving
 * `Left`/`Right` for editing, and draws the matching `3.dp` primary outline when keyboard-focused.
 */
internal fun Modifier.singleLineKeyboardField(shape: Shape): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    val keyboardFocusVisible = LocalKeyboardFocusVisible.current
    val ringColor = MaterialTheme.colorScheme.primary
    this
        .onFocusChanged { isFocused = it.isFocused }
        .singleLineVerticalFocusEscape()
        .then(
            if (isFocused && keyboardFocusVisible) {
                Modifier.border(3.dp, ringColor, shape)
            } else Modifier
        )
}

/**
 * Draws the standard `3.dp` primary keyboard focus ring around controls (such as M3 [Slider])
 * that manage their own `.focusable()` without consuming [LocalIndication].
 */
internal fun Modifier.keyboardFocusRing(shape: Shape): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    val keyboardFocusVisible = LocalKeyboardFocusVisible.current
    val ringColor = MaterialTheme.colorScheme.primary
    this
        .onFocusChanged { isFocused = it.isFocused }
        .drawWithContent {
            drawContent()
            if (isFocused && keyboardFocusVisible) {
                val outline = shape.createOutline(size, layoutDirection, this)
                drawOutline(outline = outline, color = ringColor, style = Stroke(width = 3.dp.toPx()))
            }
        }
}

/**
 * Shared focus & shortcut controller for all dockable (standard) side-sheet hosts
 * ([SessionSheetHost], [DeckEditorSheetHost], [SortShortcutsSheetHost], [ShortcutsSheetHost]):
 * - Stays unfocused on initial mount if already open from persisted state, and auto-focuses
 *   whenever the user opens it from a closed state.
 * - Immediately clears panel focus when closed (`Alt + O`, `Esc`, `Alt + K`, or Close button)
 *   so the main screen regains focus right away without waiting for exit animations.
 * - Registers directional `Alt + ←` / `Alt + →` (respecting [sheetOnLeft]) in
 *   [net.ericclark.studiare.LocalShortcutRegistry] to move keyboard focus into or out of the
 *   open docked sheet without closing it.
 * - Exposes [showFocusSheetHint] / [showFocusMainHint] and localized labels for the centered
 *   `"Alt + ←/→ to focus"` hint badges over the unfocused pane.
 */
internal class DockedSideSheetFocusState(
    val autoFocusOnMount: Boolean,
    val focusRequestTrigger: Int,
    val panelHasFocus: Boolean,
    val onPanelHasFocusChange: (Boolean) -> Unit,
    val requestFocus: () -> Unit,
    val showFocusSheetHint: Boolean,
    val showFocusMainHint: Boolean,
    val focusSheetHintLabel: String,
    val focusMainHintLabel: String
)

@Composable
internal fun rememberDockedSideSheetFocusState(
    isWideLayout: Boolean,
    isOpen: Boolean,
    sheetOnLeft: Boolean
): DockedSideSheetFocusState {
    val ctrlShortcutRegistry = net.ericclark.studiare.LocalCtrlShortcutRegistry.current
    val focusManager = LocalFocusManager.current
    val startedOpen = remember { isOpen }
    var everClosed by remember { mutableStateOf(!startedOpen) }
    var focusRequestTrigger by remember { mutableIntStateOf(0) }
    var panelHasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(isOpen) {
        if (!isOpen) {
            everClosed = true
            if (panelHasFocus) {
                focusManager.clearFocus(force = true)
                panelHasFocus = false
            }
        }
    }

    val focusSheetKey = if (sheetOnLeft) Key.DirectionLeft else Key.DirectionRight
    val focusMainKey = if (sheetOnLeft) Key.DirectionRight else Key.DirectionLeft
    val bridgeOwner = remember { Any() }

    DisposableEffect(isWideLayout, isOpen, panelHasFocus, sheetOnLeft, ctrlShortcutRegistry) {
        if (isWideLayout && isOpen) {
            net.ericclark.studiare.ActivePaneFocusBridge.register(bridgeOwner) {
                if (panelHasFocus) {
                    focusManager.clearFocus(force = true)
                    panelHasFocus = false
                } else {
                    focusRequestTrigger++
                }
            }
            if (ctrlShortcutRegistry != null) {
                if (!panelHasFocus) {
                    val action: () -> Unit = { focusRequestTrigger++ }
                    ctrlShortcutRegistry.register(focusSheetKey, action)
                    onDispose {
                        ctrlShortcutRegistry.unregister(focusSheetKey, action)
                        net.ericclark.studiare.ActivePaneFocusBridge.unregister(bridgeOwner)
                    }
                } else {
                    val action: () -> Unit = {
                        focusManager.clearFocus(force = true)
                        panelHasFocus = false
                    }
                    ctrlShortcutRegistry.register(focusMainKey, action)
                    onDispose {
                        ctrlShortcutRegistry.unregister(focusMainKey, action)
                        net.ericclark.studiare.ActivePaneFocusBridge.unregister(bridgeOwner)
                    }
                }
            } else {
                onDispose { net.ericclark.studiare.ActivePaneFocusBridge.unregister(bridgeOwner) }
            }
        } else {
            net.ericclark.studiare.ActivePaneFocusBridge.unregister(bridgeOwner)
            onDispose {}
        }
    }

    val ctrlLeftHint = net.ericclark.studiare.components.getText(net.ericclark.studiare.R.string.hint_ctrl_left_to_focus)
    val ctrlRightHint = net.ericclark.studiare.components.getText(net.ericclark.studiare.R.string.hint_ctrl_right_to_focus)

    return DockedSideSheetFocusState(
        autoFocusOnMount = everClosed || focusRequestTrigger > 0,
        focusRequestTrigger = focusRequestTrigger,
        panelHasFocus = panelHasFocus,
        onPanelHasFocusChange = { panelHasFocus = it },
        requestFocus = { focusRequestTrigger++ },
        showFocusSheetHint = isWideLayout && isOpen && !panelHasFocus,
        showFocusMainHint = isWideLayout && isOpen && panelHasFocus,
        focusSheetHintLabel = if (sheetOnLeft) ctrlLeftHint else ctrlRightHint,
        focusMainHintLabel = if (sheetOnLeft) ctrlRightHint else ctrlLeftHint
    )
}

/**
 * Convenience keyboard layer for standard modal dialogs: claims initial focus on mount, enables
 * strict 2D geometric arrow navigation trapped inside the dialog, and handles `Esc` via [onDismiss]
 * (suppressing `MainActivity`'s `Esc` KeyUp so closing a dialog never also pops the screen behind it).
 */
internal fun Modifier.dialogKeyboardNav(
    onDismiss: (() -> Unit)? = null,
    autoFocusOnMount: Boolean = true,
    onExtraPreviewKey: ((androidx.compose.ui.input.key.KeyEvent) -> Boolean)? = null
): Modifier = directionalFormKeyboardNav(
    autoFocusOnMount = autoFocusOnMount,
    trapFocus = true,
    onPreviewKey = { event ->
        if (event.type == KeyEventType.KeyDown &&
            event.key == Key.Escape &&
            !event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed &&
            onDismiss != null
        ) {
            EscapeKeyGuard.suppressNextKeyUp = true
            onDismiss()
            return@directionalFormKeyboardNav true
        }
        onExtraPreviewKey?.invoke(event) ?: false
    }
)

/**
 * Shared keyboard layer for all side sheets ([ModalOptionsSheet], [SortShortcutsSheetHost],
 * [SessionSheetHost], [DeckEditorSheetHost], [ShortcutsSheetHost]):
 * - `Esc` closes the sheet (suppressing `MainActivity`'s `Esc` KeyUp so docked sheets don't also
 *   navigate up).
 * - `[` / `]` or `Ctrl + Tab` / `Ctrl + Shift + Tab` cycle tabs when [tabCount] > 1.
 * - Arrow keys use strict 2D geometric navigation via [directionalFormKeyboardNav].
 */
internal fun Modifier.sideSheetKeyboardNav(
    tabCount: Int,
    selectedTabIndex: Int,
    onSelectTabIndex: (Int) -> Unit,
    onClose: () -> Unit,
    autoFocusOnMount: Boolean = true,
    focusRequestTrigger: Int = 0,
    onHasFocusChange: ((Boolean) -> Unit)? = null
): Modifier = this
    .onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown || tabCount <= 1) return@onKeyEvent false
        if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onKeyEvent false
        val tabIdx = when (event.key) {
            Key.One, Key.NumPad1 -> 0
            Key.Two, Key.NumPad2 -> 1
            Key.Three, Key.NumPad3 -> 2
            Key.Four, Key.NumPad4 -> 3
            Key.Five, Key.NumPad5 -> 4
            else -> -1
        }
        if (tabIdx in 0 until tabCount) {
            onSelectTabIndex(tabIdx)
            true
        } else {
            false
        }
    }
    .directionalFormKeyboardNav(
    autoFocusOnMount = autoFocusOnMount,
    focusRequestTrigger = focusRequestTrigger,
    trapFocus = true,
    onHasFocusChange = onHasFocusChange,
    onPreviewKey = { event ->
        if (event.type != KeyEventType.KeyDown) return@directionalFormKeyboardNav false
        when {
            event.key == Key.Escape -> {
                EscapeKeyGuard.suppressNextKeyUp = true
                onClose()
                true
            }
            tabCount > 1 && event.key == Key.Tab && (event.isCtrlPressed || event.isMetaPressed) -> {
                val delta = if (event.isShiftPressed) -1 else 1
                stepCyclicTabIndex(selectedTabIndex, delta, tabCount)?.let(onSelectTabIndex)
                true
            }
            tabCount > 1 && !event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed && event.key == Key.LeftBracket -> {
                stepCyclicTabIndex(selectedTabIndex, -1, tabCount)?.let(onSelectTabIndex)
                true
            }
            tabCount > 1 && !event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed && event.key == Key.RightBracket -> {
                stepCyclicTabIndex(selectedTabIndex, 1, tabCount)?.let(onSelectTabIndex)
                true
            }
            else -> false
        }
    }
)

