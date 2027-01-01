package net.ericclark.studiare.screens.UI_Components

import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.onRightClick
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.border
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import net.ericclark.studiare.EscapeKeyGuard
import net.ericclark.studiare.autoFocusable
import net.ericclark.studiare.ui.theme.LocalReducedMotion
import net.ericclark.studiare.withShortcut
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.ericclark.studiare.components.*
import net.ericclark.studiare.DifficultySlider
import net.ericclark.studiare.MarkKnownButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.pressSquish
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.TextField
import androidx.compose.ui.res.stringResource
import net.ericclark.studiare.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import net.ericclark.studiare.screens.Screens.SimpleEditorScreen

/**
 * Orders [cards] per [type] — the same logic [SimpleEditorScreen] applies to its own display-only
 * sort, extracted here so Bulk Editor's initial card list matches it instead of just reflecting
 * whatever raw order the deck's stored `cardIds` happens to be in (the two editors showing
 * different orders despite the same `deckSortMode` was a real bug, not just a UI inconsistency).
 */
internal fun sortCardStates(cards: List<CardEditorState>, type: DeckSortMode, pinnedFirst: Boolean = true): List<CardEditorState> {
    val byMode = when (type) {
        DeckSortMode.A_TO_Z -> cards.sortedBy { it.front.value.lowercase() }
        DeckSortMode.Z_TO_A -> cards.sortedByDescending { it.front.value.lowercase() }
        DeckSortMode.ONE_TO_FIVE -> cards.sortedWith(compareBy<CardEditorState> { it.difficulty.value }.thenBy { it.front.value.lowercase() })
        DeckSortMode.FIVE_TO_ONE -> cards.sortedWith(compareByDescending<CardEditorState> { it.difficulty.value }.thenBy { it.front.value.lowercase() })
        DeckSortMode.DATE_ADDED_OLD_TO_NEW -> cards.sortedWith(compareBy<CardEditorState> { it.createdAt.value }.thenBy { it.front.value.lowercase() })
        DeckSortMode.DATE_ADDED_NEW_TO_OLD -> cards.sortedWith(compareByDescending<CardEditorState> { it.createdAt.value }.thenBy { it.front.value.lowercase() })
        DeckSortMode.DATE_MODIFIED_NEW_TO_OLD -> cards.sortedWith(compareBy<CardEditorState> { it.updatedAt.value }.thenBy { it.front.value.lowercase() })
        DeckSortMode.DATE_MODIFIED_OLD_TO_NEW -> cards.sortedWith(compareByDescending<CardEditorState> { it.updatedAt.value }.thenBy { it.front.value.lowercase() })
    }
    // Stable sort: pinned cards float to the top without disturbing byMode's order within each group.
    return if (pinnedFirst) byMode.sortedByDescending { it.isPinned.value } else byMode
}

/**
 * The Bulk Editor's multi-select view — a compact table (checkbox, clipped front/back, overflow
 * menu per row) swapped in for the normal list of fully-expanded [CardEditor] cards. Those cards
 * are full edit forms, too large to usably scan or select against one at a time; this is the
 * screen-specific exception to every other screen's tile-overlay selection model (see the roadmap
 * plan file's "Bulk Editor specifics" section).
 */
@Composable
fun CardSelectionTable(
    cards: List<CardEditorState>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onDeleteOne: (CardEditorState) -> Unit,
    onToggleKnownOne: (CardEditorState) -> Unit,
    onTogglePinOne: (CardEditorState) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    val tableFocusRequester = remember { FocusRequester() }
    var focusedIndex by remember { mutableStateOf<Int?>(null) }
    var menuOpenCardId by remember { mutableStateOf<String?>(null) }
    val reducedMotion = LocalReducedMotion.current

    LaunchedEffect(cards.size) {
        val idx = focusedIndex ?: return@LaunchedEffect
        focusedIndex = if (cards.isEmpty()) null else idx.coerceIn(0, cards.lastIndex)
    }
    LaunchedEffect(focusedIndex, cards.size) {
        val idx = focusedIndex ?: return@LaunchedEffect
        if (idx in cards.indices) {
            val isVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == idx }
            if (!isVisible) {
                if (reducedMotion) listState.scrollToItem(idx) else listState.animateScrollToItem(idx)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .clearKeyboardFocusOnPointerDown { focusedIndex = null }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                val focusedCard = focusedIndex?.let { cards.getOrNull(it) }
                when (event.key) {
                    Key.DirectionDown -> {
                        focusedIndex = stepVerticalListIndex(focusedIndex, TileNavDirection.DOWN, cards.size, listState.firstVisibleItemIndex)
                        focusedIndex != null
                    }
                    Key.DirectionUp -> {
                        focusedIndex = stepVerticalListIndex(focusedIndex, TileNavDirection.UP, cards.size, listState.firstVisibleItemIndex)
                        focusedIndex != null
                    }
                    Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                        if (focusedCard != null) { onToggle(focusedCard.id); true } else false
                    }
                    Key.P -> {
                        if (focusedCard != null) { onTogglePinOne(focusedCard); true } else false
                    }
                    Key.K -> {
                        if (focusedCard != null) { onToggleKnownOne(focusedCard); true } else false
                    }
                    Key.D, Key.Delete -> {
                        if (focusedCard != null) { onDeleteOne(focusedCard); true } else false
                    }
                    Key.M -> {
                        if (focusedCard != null) { menuOpenCardId = focusedCard.id; true } else false
                    }
                    Key.Escape -> {
                        if (menuOpenCardId != null) {
                            EscapeKeyGuard.suppressNextKeyUp = true
                            menuOpenCardId = null
                            true
                        } else if (focusedIndex != null) {
                            EscapeKeyGuard.suppressNextKeyUp = true
                            focusedIndex = null
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .autoFocusable(focusRequester = tableFocusRequester, enabled = menuOpenCardId == null),
        verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall / 2),
        // Extra bottom padding (matching the normal card list's own floating-toolbar clearance)
        // so the last rows aren't hidden behind the selection action bar/Close FAB, which float
        // over this table rather than pushing its layout up.
        contentPadding = PaddingValues(start = dimensions.paddingMedium, end = dimensions.paddingMedium, top = dimensions.paddingSmall, bottom = 120.dp)
    ) {
        itemsIndexed(cards, key = { _, card -> card.id }) { index, card ->
            CardSelectionRow(
                card = card,
                selected = card.id in selected,
                isKeyboardFocused = focusedIndex == index,
                menuExpanded = menuOpenCardId == card.id,
                onMenuExpandedChange = { open -> menuOpenCardId = if (open) card.id else null },
                onToggle = { onToggle(card.id) },
                onDelete = { onDeleteOne(card) },
                onToggleKnown = { onToggleKnownOne(card) },
                onTogglePin = { onTogglePinOne(card) },
                modifier = Modifier.animateItem()
            )
        }
    }
}

@Composable
private fun CardSelectionRow(
    card: CardEditorState,
    selected: Boolean,
    isKeyboardFocused: Boolean,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onToggleKnown: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    val rowShape = RoundedCornerShape(dimensions.cornerRadiusSmall)

    Surface(
        onClick = onToggle,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isKeyboardFocused) {
                    Modifier
                        .border(3.dp, MaterialTheme.colorScheme.primary, rowShape)
                        .withShortcut(Key.Spacebar, "Space") { onToggle() }
                        .withShortcut(Key.P, "P", showBadge = false) { onTogglePin() }
                        .withShortcut(Key.K, "K", showBadge = false) { onToggleKnown() }
                        .withShortcut(Key.D, "D", showBadge = false) { onDelete() }
                } else Modifier
            )
            .onRightClick { onMenuExpandedChange(true) },
        shape = rowShape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = dimensions.paddingSmall, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
        ) {
            Checkbox(checked = selected, onCheckedChange = { onToggle() })
            Text(
                text = card.front.value.ifBlank { "—" },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = card.back.value.ifBlank { "—" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box {
                TooltipIconButton(
                    description = getText(R.string.more_options),
                    onClick = { onMenuExpandedChange(true) },
                    modifier = if (isKeyboardFocused) Modifier.withShortcut(Key.M, "M") { onMenuExpandedChange(true) } else Modifier
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = getText(R.string.more_options))
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { onMenuExpandedChange(false) }) {
                    DropdownMenuItem(
                        text = { Text(if (card.isKnown.value) getText(R.string.mark_as_not_known) else getText(R.string.mark_as_known)) },
                        onClick = { onToggleKnown(); onMenuExpandedChange(false) }
                    )
                    DropdownMenuItem(
                        text = { Text(if (card.isPinned.value) getText(R.string.mark_as_not_pinned) else getText(R.string.mark_as_pinned)) },
                        onClick = { onTogglePin(); onMenuExpandedChange(false) }
                    )
                    DropdownMenuItem(
                        text = { Text(getText(R.string.delete), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { onDelete(); onMenuExpandedChange(false) }
                    )
                }
            }
        }
    }
}

@Composable
fun CardEditor(
    cardState: CardEditorState,
    cardNumber: Int,
    totalCards: Int,
    onDelete: () -> Unit,
    onKnownClick: () -> Unit,
    onPinClick: () -> Unit,
    /** When non-null (Bulk Editor), moves Pin/Unpin into the overflow menu and puts a View Full
     * Screen button in Pin's former top-bar slot. */
    onViewFullScreen: (() -> Unit)? = null,
    /** Null hides the overflow menu entirely (unless Pin is placed there via [onViewFullScreen]) —
     * used by [net.ericclark.studiare.screens.Dialogs.CardEditDialog]'s Create mode, where there's
     * no saved card yet to clone or move. */
    onCloneClick: (() -> Unit)? = null,
    onMoveClick: (() -> Unit)? = null,
    onUseTemplateClick: (() -> Unit)? = null,
    /** Null for the same reason as [onCloneClick] — nothing to clear yet on an unsaved card. */
    onClearDataClick: (() -> Unit)? = null,
    allTags: List<TagDefinition>,
    currentDeckTags: Set<String>,
    tagNormalization: TagNormalizationSettings,
    onUpdateTags: (Set<String>) -> Unit,
    onCreateTag: (String, String) -> Unit,
    onRenameTag: (TagDefinition, String) -> Unit,
    onDeleteTag: (TagDefinition) -> Unit,
    onSetTagNormalization: (TagNormalizationSettings) -> Unit,
    onOpenRichTextEditor: (target: String, initialHtml: String, title: String) -> Unit,
    snackbarHostState: androidx.compose.material3.SnackbarHostState,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    showInfoButton: Boolean = true,
    /** False for the Bulk Editor's trailing blank placeholder card — it can't be deleted until it's edited (and a new placeholder takes its place). */
    canDelete: Boolean = true,
    modifier: Modifier = Modifier,
    normalizationType: NormalizationType = NormalizationType.NONE,
    textCorrections: TextCorrectionSettings = TextCorrectionSettings(),
    /** Where Tab moves focus from this card's last field (Back). Bulk Editor passes the next
     * card's front field so tabbing flows card-to-card; left null (the default) in the Simple
     * Editor's single-card dialog, where there is no next card to jump to. */
    nextCardFocusRequester: FocusRequester? = null,
    /** Where Shift+Tab moves focus from this card's first field (Front); see [nextCardFocusRequester]. */
    previousCardFocusRequester: FocusRequester? = null,
    /** False while the Bulk Editor's own initial jump-to-bottom is still settling (see
     * `cardAnimationsEnabled` in DeckEditorScreen.kt) — note fields that already existed when
     * this card was first composed then render fully visible instead of playing their "note
     * added" entrance animation, which was otherwise growing the scroll-pinned last card's height
     * mid-animation and reading as that card visibly jumping right after opening the screen.
     * Fields added afterward (via the "+" button, once this is already true) still animate in. */
    playNoteEntranceAnimations: Boolean = true,
    coachTipController: CoachTipController? = null,
    /** Enables Alt+<key> action shortcuts (`D` delete, `P` pin, `K` known, `T` tags, `M` menu)
     *  for single-card dialogs ([CardEditDialog]), where only one card is mounted at a time. */
    enableSingleCardShortcuts: Boolean = false,
    /** Highlights this card with the `:focus-visible` `3.dp` primary outline and exposes its
     *  contextual `Alt` shortcut badges when keyboard-focused in Bulk Editor. */
    isKeyboardFocused: Boolean = false,
    /** Programmatically opens this card's overflow menu (from Bulk Editor's `M` shortcut). */
    externalShowOverflowMenu: Boolean = false,
    onDismissExternalOverflowMenu: (() -> Unit)? = null,
    /** Incremented by Bulk Editor's `I` shortcut to toggle this card's Info face. */
    externalInfoToggleCount: Int = 0,
    /** Scroll-aware card-to-card Tab handlers for Bulk Editor so Tab works even when the
     *  adjacent card is currently scrolled out of LazyColumn composition. */
    onTabToNextCard: (() -> Unit)? = null,
    onTabToPreviousCard: (() -> Unit)? = null
) {
    val dimensions = LocalStudiareDimensions.current
    val context = LocalContext.current
    var showInfo by remember { mutableStateOf(false) }
    var lastInfoToggleCount by remember { mutableStateOf(externalInfoToggleCount) }
    LaunchedEffect(externalInfoToggleCount) {
        if (externalInfoToggleCount != lastInfoToggleCount) {
            lastInfoToggleCount = externalInfoToggleCount
            showInfo = !showInfo
        }
    }
    val showCardShortcuts = enableSingleCardShortcuts || isKeyboardFocused
    val cardShape = RoundedCornerShape(dimensions.cornerRadiusMedium)

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isKeyboardFocused) {
                    Modifier.border(3.dp, MaterialTheme.colorScheme.primary, cardShape)
                } else Modifier
            ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = dimensions.cardElevation),
        shape = cardShape,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FlippableCardShell(
            cardNumber = cardNumber,
            totalCards = totalCards,
            showInfo = showInfo,
            onToggleInfo = { showInfo = !showInfo },
            modifier = Modifier.padding(horizontal = dimensions.paddingMedium, vertical = dimensions.paddingSmall),
            showToggleButton = showInfoButton,
            showCardNumberChip = canDelete,
            toggleButtonModifier = if (showCardShortcuts && showInfoButton) {
                Modifier.withShortcut(Key.I, "I") { showInfo = !showInfo }
            } else Modifier,
            frontTopBarExtra = {
                val iconSpacing = dimensions.spacingSmall / 2
                val deleteInteractionSource = remember { MutableInteractionSource() }
                TooltipIconButton(
                    description = getText(R.string.delete),
                    onClick = onDelete,
                    enabled = canDelete,
                    interactionSource = deleteInteractionSource,
                    modifier = Modifier
                        .pressSquish(deleteInteractionSource, 0.85f)
                        .then(
                            if (showCardShortcuts && canDelete) {
                                Modifier.withShortcut(Key.D, "D") { onDelete() }
                            } else Modifier
                        )
                ) {
                    Icon(
                        Icons.Default.Delete,
                        getText(R.string.delete),
                        // onSurfaceVariant, not a dimmed onSurface — the usual 38%-alpha disabled
                        // convention blends against whatever surface color the card happens to
                        // have (dynamic color in particular can land close in lightness to
                        // onSurface itself), which read as near-invisible in light mode and faint
                        // in dark mode. onSurfaceVariant is already full-opacity and specifically
                        // meant to stay legible against a surface container in both themes.
                        tint = if (canDelete) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(iconSpacing))
                val isPinned = cardState.isPinned.value
                val movePinToOverflow = onViewFullScreen != null
                if (onViewFullScreen != null) {
                    val viewInteractionSource = remember { MutableInteractionSource() }
                    TooltipIconButton(
                        description = getText(R.string.view_full_screen),
                        onClick = onViewFullScreen,
                        enabled = canDelete,
                        interactionSource = viewInteractionSource,
                        modifier = Modifier
                            .pressSquish(viewInteractionSource, 0.85f)
                            .then(
                                if (showCardShortcuts && canDelete) {
                                    Modifier.withShortcut(Key.V, "V") { onViewFullScreen() }
                                } else Modifier
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = getText(R.string.view_full_screen),
                            tint = if (canDelete) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                } else {
                    val pinInteractionSource = remember { MutableInteractionSource() }
                    val canPin = canDelete || enableSingleCardShortcuts
                    TooltipIconButton(
                        description = if (isPinned) getText(R.string.mark_as_not_pinned) else getText(R.string.mark_as_pinned),
                        onClick = onPinClick,
                        enabled = canPin,
                        interactionSource = pinInteractionSource,
                        modifier = Modifier
                            .pressSquish(pinInteractionSource, 0.85f)
                            .then(
                                if (showCardShortcuts) {
                                    Modifier.withShortcut(Key.P, "P") { onPinClick() }
                                } else Modifier
                            )
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isPinned) getText(R.string.mark_as_not_pinned) else getText(R.string.mark_as_pinned),
                            // See the Delete icon's tint comment above for why disabled isn't a dimmed
                            // onSurface — but the enabled-and-unpinned case already uses plain
                            // onSurfaceVariant below, so disabled needs its own dimming (0.6 alpha,
                            // not 0.38) to still read as visually distinct from it while staying
                            // legible in both themes.
                            tint = if (!canPin) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                else if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (movePinToOverflow || onCloneClick != null || onMoveClick != null || onUseTemplateClick != null || onClearDataClick != null) {
                    Spacer(Modifier.width(iconSpacing))
                    var showOverflowMenu by remember { mutableStateOf(false) }
                    val menuExpanded = showOverflowMenu || externalShowOverflowMenu
                    val dismissMenu: () -> Unit = {
                        showOverflowMenu = false
                        onDismissExternalOverflowMenu?.invoke()
                    }
                    Box {
                        TooltipIconButton(
                            description = getText(R.string.more_options),
                            onClick = { showOverflowMenu = true },
                            enabled = canDelete,
                            modifier = if (showCardShortcuts && canDelete) {
                                Modifier.withShortcut(Key.M, "M") { showOverflowMenu = true }
                            } else Modifier
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = getText(R.string.more_options),
                                // See the Delete icon's tint comment above.
                                tint = if (canDelete) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = dismissMenu) {
                            if (movePinToOverflow) {
                                DropdownMenuItem(
                                    text = { Text(if (isPinned) getText(R.string.mark_as_not_pinned) else getText(R.string.mark_as_pinned)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                            contentDescription = null,
                                            tint = if (isPinned) MaterialTheme.colorScheme.primary else androidx.compose.material3.LocalContentColor.current
                                        )
                                    },
                                    onClick = { dismissMenu(); onPinClick() }
                                )
                            }
                            if (onCloneClick != null) {
                                DropdownMenuItem(
                                    text = { Text(getText(R.string.clone)) },
                                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                    onClick = { dismissMenu(); onCloneClick() }
                                )
                            }
                            if (onMoveClick != null) {
                                DropdownMenuItem(
                                    text = { Text(getText(R.string.move)) },
                                    leadingIcon = { Icon(Icons.Default.DriveFileMove, contentDescription = null) },
                                    onClick = { dismissMenu(); onMoveClick() }
                                )
                            }
                            if (onUseTemplateClick != null) {
                                DropdownMenuItem(
                                    text = { Text(getText(R.string.use_template)) },
                                    leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                                    onClick = { dismissMenu(); onUseTemplateClick() }
                                )
                            }
                            if (onClearDataClick != null) {
                                DropdownMenuItem(
                                    text = { Text(getText(R.string.clear_data)) },
                                    leadingIcon = { Icon(Icons.Default.RestartAlt, contentDescription = null) },
                                    onClick = { dismissMenu(); onClearDataClick() }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(iconSpacing))
            },
            infoContent = { CardMetadataContent(cardState) },
            frontContent = {
                Column(Modifier
                    .animateContentSize(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
                ) {
                    // --- FRONT ---
                    CardSideEditor(
                        sideLabel = CardSide.FRONT.asString(),
                        plainText = cardState.front.value,
                        onPlainTextChange = { cardState.front.value = it },
                        isRichText = cardState.isFrontRichText.value,
                        onToggleRichText = { isRich ->
                            cardState.isFrontRichText.value = isRich
                            if (!isRich) {
                                cardState.frontRichTextInfo.value = null
                                cardState.front.value = cardState.front.value.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").trim()
                            }
                        },
                        onEditRichTextClick = {
                            onOpenRichTextEditor("front", cardState.frontRichTextInfo.value ?: cardState.front.value, "Edit Front (Rich Text)")
                        },
                        actionIcon = {
                            CoachTooltipAnchor(
                                stepId = "card_editor_extra_fields",
                                controller = coachTipController,
                                positioning = androidx.compose.material3.TooltipAnchorPosition.Below,
                                highlightShape = CircleShape,
                                highlightContainerAlpha = 0.4f
                            ) {
                                TooltipIconButton(description = getText(R.string.add_front_note), onClick = {
                                    cardState.frontNotes.value = cardState.frontNotes.value + NoteField(name = "", content = "", type = MediaType.PLAIN_TEXT)
                                }) {
                                    Icon(Icons.Default.Add, contentDescription = getText(R.string.add_front_note), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        },
                        normalizationType = normalizationType,
                        textCorrections = textCorrections,
                        focusRequester = cardState.frontFocusRequester,
                        nextFocusRequester = cardState.backFocusRequester,
                        previousFocusRequester = previousCardFocusRequester,
                        onTabBackward = onTabToPreviousCard
                    )

                    cardState.frontNotes.value.forEachIndexed { index, note ->
                        val enterTransition = remember { androidx.compose.animation.core.MutableTransitionState(!playNoteEntranceAnimations) }.apply { targetState = true }
                        AnimatedVisibility(
                            visibleState = enterTransition,
                            enter = fadeIn() + expandVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
                        ) {
                            DynamicNoteEditor(
                                note = note,
                                noteIndex = index,
                                snackbarHostState = snackbarHostState,
                                coroutineScope = coroutineScope,
                                onNoteChange = { updatedNote ->
                                    val newList = cardState.frontNotes.value.toMutableList()
                                    newList[index] = updatedNote
                                    cardState.frontNotes.value = newList
                                },
                                onEditRichTextClick = {
                                    onOpenRichTextEditor("frontNote_$index", note.content, "Edit ${note.name}")
                                },
                                onRemove = {
                                    val removedNote = cardState.frontNotes.value[index]
                                    val newList = cardState.frontNotes.value.toMutableList()
                                    newList.removeAt(index)
                                    cardState.frontNotes.value = newList

                                    coroutineScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val result = snackbarHostState.showSnackbar(
                                            message = context.getString(R.string.field_removed_format, removedNote.type.toString()),
                                            actionLabel = context.getString(R.string.undo),
                                            duration = androidx.compose.material3.SnackbarDuration.Short
                                        )
                                        if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                            val restoreList = cardState.frontNotes.value.toMutableList()
                                            restoreList.add(index.coerceIn(0, restoreList.size), removedNote)
                                            cardState.frontNotes.value = restoreList
                                        }
                                    }
                                },
                                normalizationType = normalizationType,
                                textCorrections = textCorrections,
                                onMoveUp = if (index > 0) {
                                    { cardState.frontNotes.value = cardState.frontNotes.value.toMutableList().apply { add(index - 1, removeAt(index)) } }
                                } else null,
                                onMoveDown = if (index < cardState.frontNotes.value.lastIndex) {
                                    { cardState.frontNotes.value = cardState.frontNotes.value.toMutableList().apply { add(index + 1, removeAt(index)) } }
                                } else {
                                    // Last front field's "down" carries it across to the back side instead of disabling.
                                    {
                                        cardState.frontNotes.value = cardState.frontNotes.value.toMutableList().apply { removeAt(index) }
                                        cardState.backNotes.value = listOf(note) + cardState.backNotes.value
                                    }
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(dimensions.spacingMedium))

                    // --- BACK ---
                    CardSideEditor(
                        sideLabel = CardSide.BACK.asString(),
                        plainText = cardState.back.value,
                        onPlainTextChange = { cardState.back.value = it },
                        isRichText = cardState.isBackRichText.value,
                        onToggleRichText = { isRich ->
                            cardState.isBackRichText.value = isRich
                            if (!isRich) {
                                cardState.backRichTextInfo.value = null
                                cardState.back.value = cardState.back.value.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").trim()
                            }
                        },
                        onEditRichTextClick = {
                            onOpenRichTextEditor("back", cardState.backRichTextInfo.value ?: cardState.back.value, "Edit Back (Rich Text)")
                        },
                        actionIcon = {
                            TooltipIconButton(description = getText(R.string.add_back_note), onClick = {
                                cardState.backNotes.value = cardState.backNotes.value + NoteField(name = "", content = "", type = MediaType.PLAIN_TEXT)
                            }) {
                                Icon(Icons.Default.Add, contentDescription = getText(R.string.add_back_note), tint = MaterialTheme.colorScheme.primary)
                            }
                        },
                        normalizationType = normalizationType,
                        textCorrections = textCorrections,
                        focusRequester = cardState.backFocusRequester,
                        nextFocusRequester = nextCardFocusRequester,
                        previousFocusRequester = cardState.frontFocusRequester,
                        onTabForward = onTabToNextCard
                    )

                    cardState.backNotes.value.forEachIndexed { index, note ->
                        val enterTransition = remember { androidx.compose.animation.core.MutableTransitionState(!playNoteEntranceAnimations) }.apply { targetState = true }
                        AnimatedVisibility(
                            visibleState = enterTransition,
                            enter = fadeIn() + expandVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
                        ) {
                            DynamicNoteEditor(
                                note = note,
                                noteIndex = index,
                                snackbarHostState = snackbarHostState,
                                coroutineScope = coroutineScope,
                                onNoteChange = { updatedNote ->
                                    val newList = cardState.backNotes.value.toMutableList()
                                    newList[index] = updatedNote
                                    cardState.backNotes.value = newList
                                },
                                onEditRichTextClick = {
                                    onOpenRichTextEditor("backNote_$index", note.content, "Edit ${note.name}")
                                },
                                onRemove = {
                                    val removedNote = cardState.backNotes.value[index]
                                    val newList = cardState.backNotes.value.toMutableList()
                                    newList.removeAt(index)
                                    cardState.backNotes.value = newList
        
                                    coroutineScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val result = snackbarHostState.showSnackbar(
                                            message = context.getString(R.string.field_removed_format, removedNote.type.toString()),
                                            actionLabel = context.getString(R.string.undo),
                                            duration = androidx.compose.material3.SnackbarDuration.Short
                                        )
                                        if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                            // Was restoring into frontNotes — a removed BACK note's
                                            // Undo silently resurrected it on the wrong side.
                                            val restoreList = cardState.backNotes.value.toMutableList()
                                            restoreList.add(index.coerceIn(0, restoreList.size), removedNote)
                                            cardState.backNotes.value = restoreList
                                        }
                                    }
                                },
                                normalizationType = normalizationType,
                                textCorrections = textCorrections,
                                onMoveUp = if (index > 0) {
                                    { cardState.backNotes.value = cardState.backNotes.value.toMutableList().apply { add(index - 1, removeAt(index)) } }
                                } else {
                                    // First back field's "up" carries it across to the front side instead of disabling.
                                    {
                                        cardState.backNotes.value = cardState.backNotes.value.toMutableList().apply { removeAt(index) }
                                        cardState.frontNotes.value = cardState.frontNotes.value + note
                                    }
                                },
                                onMoveDown = if (index < cardState.backNotes.value.lastIndex) {
                                    { cardState.backNotes.value = cardState.backNotes.value.toMutableList().apply { add(index + 1, removeAt(index)) } }
                                } else null
                            )
                        }
                    }

                    Spacer(Modifier.height(dimensions.spacingSmall))
                    CardTagRow(
                        cardTags = cardState.tags.value,
                        allTags = allTags,
                        currentDeckTags = currentDeckTags,
                        tagNormalization = tagNormalization,
                        onUpdateTags = onUpdateTags,
                        onCreateTag = onCreateTag,
                        onRenameTag = onRenameTag,
                        onDeleteTag = onDeleteTag,
                        onSetTagNormalization = onSetTagNormalization,
                        enableTagShortcut = showCardShortcuts
                    )
        
                    Spacer(Modifier.height(dimensions.spacingSmall))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DifficultySlider(
                            label = stringResource(R.string.difficulty),
                            difficulty = cardState.difficulty.value,
                            onDifficultyChange = { cardState.difficulty.value = it },
                            modifier = Modifier.weight(1f),
                            showShortcutHint = showCardShortcuts
                        )
                        Spacer(Modifier.width(dimensions.spacingMedium))
                        Box(
                            modifier = Modifier
                                .padding(bottom = dimensions.paddingSmall)
                                .size(48.dp)
                                .then(
                                    if (showCardShortcuts) {
                                        Modifier.withShortcut(Key.K, "K") { onKnownClick() }
                                    } else Modifier
                                )
                        ) {
                            MarkKnownButton(
                                isKnown = cardState.isKnown.value,
                                onClick = onKnownClick
                            )
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun CustomVerticalScrollbar(
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 0.dp
) {
    CustomVerticalScrollbarCore(
        modifier = modifier,
        bottomClearance = bottomClearance,
        totalItemsCount = { listState.layoutInfo.totalItemsCount },
        visibleItemsCount = { listState.layoutInfo.visibleItemsInfo.size },
        position = { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset },
        scrollToItem = { index -> listState.scrollToItem(index) }
    )
}

/** Same as the [androidx.compose.foundation.lazy.LazyListState] overload above, for a
 * [androidx.compose.foundation.lazy.grid.LazyGridState] grid (e.g. Simple Editor's card grid)
 * instead of a plain list — [LazyGridState] isn't a [androidx.compose.foundation.lazy.LazyListState]
 * subtype, so this can't just accept either one, but exposes the identical shape/behavior. */
@Composable
fun CustomVerticalScrollbar(
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 0.dp
) {
    CustomVerticalScrollbarCore(
        modifier = modifier,
        bottomClearance = bottomClearance,
        totalItemsCount = { gridState.layoutInfo.totalItemsCount },
        visibleItemsCount = { gridState.layoutInfo.visibleItemsInfo.size },
        position = { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset },
        scrollToItem = { index -> gridState.scrollToItem(index) }
    )
}

@Composable
private fun CustomVerticalScrollbarCore(
    modifier: Modifier,
    // Reserved purely for the drawn thumb — never for the draggable area itself, which always
    // spans the full bar so a drag started near the bottom (where a floating toolbar/FAB may
    // visually sit) still scrolls correctly. Shrinking the touch target to match previously meant
    // the bottom strip wasn't draggable at all; a user grabbing it was being told to look 1-2
    // toolbar-heights higher just to find where dragging "started working."
    bottomClearance: Dp = 0.dp,
    totalItemsCount: () -> Int,
    visibleItemsCount: () -> Int,
    position: () -> Pair<Int, Int>,
    scrollToItem: suspend (Int) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val totalItems = totalItemsCount()
    val density = LocalDensity.current
    var barHeight by remember { mutableStateOf(0f) }
    val clearancePx = with(density) { bottomClearance.toPx() }

    // Only shown for 3 seconds after the list actually moves (a fling/drag on the list itself, or
    // a drag on this scrollbar's own thumb — both change firstVisibleItemIndex/ScrollOffset),
    // rather than sitting on screen permanently. collectLatest restarts the 3-second countdown on
    // every further movement instead of hiding mid-scroll; drop(1) skips the position snapshotFlow
    // emits immediately on first collection, so it doesn't show up uninvited on first composition.
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        snapshotFlow { position() }
            .drop(1)
            .collectLatest {
                visible = true
                delay(2000)
                visible = false
            }
    }

    if (totalItems > 1) {
        Box(
            modifier = modifier
                .onSizeChanged { barHeight = it.height.toFloat() }
                .pointerInput(totalItems, barHeight) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            if (barHeight > 0) {
                                val percentage = (offset.y / barHeight).coerceIn(0f, 1f)
                                val index = (percentage * (totalItems - 1)).toInt()
                                coroutineScope.launch { scrollToItem(index) }
                            }
                        },
                        onVerticalDrag = { change, _ ->
                            if (barHeight > 0) {
                                val percentage = (change.position.y / barHeight).coerceIn(0f, 1f)
                                val index = (percentage * (totalItems - 1)).toInt()
                                coroutineScope.launch { scrollToItem(index) }
                            }
                        }
                    )
                }
        ) {
            AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
                if (barHeight > 0 && totalItems > 0) {
                    // The thumb is drawn within this reduced height only — the drag detection
                    // above still maps against the full, unreduced barHeight.
                    val safeHeight = (barHeight - clearancePx).coerceAtLeast(0f)
                    val visibleItems = visibleItemsCount()
                    val thumbHeightPx = (safeHeight * visibleItems / totalItems).coerceIn(100f, safeHeight)
                    val (firstVisible, _) = position()
                    val maxOffsetPx = (safeHeight - thumbHeightPx).coerceAtLeast(0f)
                    val scrollOffsetPx = ((firstVisible.toFloat() / totalItems) * safeHeight).coerceAtMost(maxOffsetPx)

                    val thumbHeightDp = with(density) { thumbHeightPx.toDp() }
                    val scrollOffsetDp = with(density) { scrollOffsetPx.toDp() }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = scrollOffsetDp)
                            .width(6.dp)
                            .height(thumbHeightDp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun CardSideEditor(
    sideLabel: String,
    plainText: String,
    onPlainTextChange: (String) -> Unit,
    isRichText: Boolean,
    onToggleRichText: (Boolean) -> Unit,
    onEditRichTextClick: () -> Unit,
    modifier: Modifier = Modifier,
    actionIcon: @Composable (() -> Unit)? = null,
    normalizationType: NormalizationType = NormalizationType.NONE,
    textCorrections: TextCorrectionSettings = TextCorrectionSettings(),
    focusRequester: FocusRequester? = null,
    /** Where Tab moves focus from this field; null leaves the key event unconsumed. */
    nextFocusRequester: FocusRequester? = null,
    /** Where Shift+Tab moves focus from this field; null leaves the key event unconsumed. */
    previousFocusRequester: FocusRequester? = null,
    /** Optional scroll-aware Tab handlers (take precedence over raw FocusRequesters). */
    onTabForward: (() -> Unit)? = null,
    onTabBackward: (() -> Unit)? = null
) {
    val dimensions = LocalStudiareDimensions.current
    Column(modifier = modifier) {
        Text(sideLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = dimensions.paddingSmall))
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f)) {
                if (isRichText) {
                    Box(modifier = Modifier.fillMaxWidth().clickable { onEditRichTextClick() }) {
                        TextField(
                            value = plainText.takeIf { it.isNotBlank() } ?: "Click to edit rich text...",
                            onValueChange = {},
                            readOnly = true,
                            enabled = false,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent,
                                disabledTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            trailingIcon = {
                                TextButton(onClick = { onToggleRichText(false) }, shape = RoundedCornerShape(dimensions.cornerRadiusButton)) {
                                    Text(getText(R.string.rich_text))
                                }
                            }
                        )
                    }
                } else {
                    TextField(
                        value = plainText,
                        onValueChange = onPlainTextChange,
                        modifier = Modifier.fillMaxWidth()
                            .normalizeCaseOnFocusLost(normalizationType, plainText, textCorrections, onPlainTextChange)
                            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown || event.key != Key.Tab) return@onPreviewKeyEvent false
                                if (event.isShiftPressed) {
                                    when {
                                        onTabBackward != null -> { onTabBackward(); true }
                                        previousFocusRequester != null -> { runCatching { previousFocusRequester.requestFocus() }; true }
                                        else -> false
                                    }
                                } else {
                                    when {
                                        onTabForward != null -> { onTabForward(); true }
                                        nextFocusRequester != null -> { runCatching { nextFocusRequester.requestFocus() }; true }
                                        else -> false
                                    }
                                }
                            },
                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        trailingIcon = {
                            TextButton(onClick = { onToggleRichText(true) }, shape = RoundedCornerShape(dimensions.cornerRadiusButton)) {
                                Text(getText(R.string.plain_text))
                            }
                        }
                    )
                }
            }
            if (actionIcon != null) {
                actionIcon()
            }
        }
    }
}

@Composable
fun DynamicNoteEditor(
    note: NoteField,
    noteIndex: Int,
    onNoteChange: (NoteField) -> Unit,
    onEditRichTextClick: () -> Unit,
    onRemove: () -> Unit,
    snackbarHostState: androidx.compose.material3.SnackbarHostState,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    normalizationType: NormalizationType = NormalizationType.NONE,
    textCorrections: TextCorrectionSettings = TextCorrectionSettings(),
    /** Null (and hidden, like [onRemove]) at the first/last position — mirrors
     * [net.ericclark.studiare.screens.Dialogs.TemplateRow]'s own up/down buttons. */
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null
) {
    val dimensions = LocalStudiareDimensions.current
    var showTypeDropdown by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val ensureMediaFolder = net.ericclark.studiare.LocalEnsureMediaFolder.current
    val deckName = net.ericclark.studiare.LocalCurrentDeckName.current
    // Set right before launching either picker below, from the Uri [ensureMediaFolder] just
    // resolved — not read from LocalMediaFolderUri at copy time, since that CompositionLocal is
    // fed by an async DataStore write/read-back after a fresh grant and can still lag behind a
    // grant that just succeeded.
    var activeMediaFolderUri by remember { mutableStateOf<String?>(null) }
    // Held between finding a same-named file already in the deck's media subfolder and the user
    // choosing what to do about it via MediaFileConflictDialog below.
    var pendingMediaConflict by remember { mutableStateOf<Pair<Uri, String>?>(null) }

    fun showMediaFolderRequiredSnackbar() {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(getText(context, R.string.media_folder_required))
        }
    }

    fun attachMedia(sourceUri: Uri, prefix: String) {
        val fileName = MediaStorageUtils.displayFileName(context, sourceUri, prefix)
        val existing = MediaStorageUtils.findExistingFile(context, activeMediaFolderUri, deckName, fileName)
        if (existing == null) {
            val storedLocation = MediaStorageUtils.copyMediaToStorage(context, sourceUri, fileName, deckName, activeMediaFolderUri)
            if (storedLocation != null) onNoteChange(note.copy(content = storedLocation)) else showMediaFolderRequiredSnackbar()
        } else {
            pendingMediaConflict = sourceUri to fileName
        }
    }

    pendingMediaConflict?.let { (sourceUri, fileName) ->
        fun resolve(resolution: MediaStorageUtils.ConflictResolution) {
            val storedLocation = MediaStorageUtils.copyMediaToStorage(context, sourceUri, fileName, deckName, activeMediaFolderUri, resolution)
            if (storedLocation != null) onNoteChange(note.copy(content = storedLocation))
            pendingMediaConflict = null
        }
        net.ericclark.studiare.MediaFileConflictDialog(
            fileName = fileName,
            onSkip = { pendingMediaConflict = null },
            onOverwrite = { resolve(MediaStorageUtils.ConflictResolution.OVERWRITE) },
            onRename = { resolve(MediaStorageUtils.ConflictResolution.RENAME) },
            onDismiss = { pendingMediaConflict = null }
        )
    }

    val visualMediaLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { attachMedia(it, "media") } }
    )

    val audioLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent(),
        onResult = { uri -> uri?.let { attachMedia(it, "audio") } }
    )

    val typeDropdown = @Composable {
        Box {
            TextButton(onClick = { showTypeDropdown = true }, shape = RoundedCornerShape(dimensions.cornerRadiusButton)) {
                Text(note.type.toString())
            }
            androidx.compose.material3.DropdownMenu(
                expanded = showTypeDropdown,
                onDismissRequest = { showTypeDropdown = false }
            ) {
                MediaType.entries.forEach { mediaType ->
                    DropdownMenuItem(
                        text = { Text(mediaType.toString()) },
                        onClick = {
                            var newContent = note.content
                            val isOldMedia = note.type in listOf(MediaType.IMAGE, MediaType.VIDEO, MediaType.AUDIO)
                            val isNewMedia = mediaType in listOf(MediaType.IMAGE, MediaType.VIDEO, MediaType.AUDIO)

                            if (isOldMedia != isNewMedia) {
                                newContent = ""
                            }
                            else if (mediaType == MediaType.PLAIN_TEXT && (note.type == MediaType.RICH_TEXT || note.type == MediaType.HTML)) {
                                newContent = newContent.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").trim()
                            }

                            onNoteChange(note.copy(type = mediaType, content = newContent))
                            showTypeDropdown = false
                        }
                    )
                }
            }
        }
    }

    // Standardized M3 Expressive Field Colors
    val textFieldColors = TextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        disabledIndicatorColor = Color.Transparent,
        disabledTextColor = MaterialTheme.colorScheme.onSurface
    )

    // Shapes to merge the two text fields seamlessly
    val topShape = RoundedCornerShape(
        topStart = dimensions.cornerRadiusMedium,
        topEnd = dimensions.cornerRadiusMedium,
        bottomStart = 0.dp,
        bottomEnd = 0.dp
    )
    val bottomShape = RoundedCornerShape(
        topStart = 0.dp,
        topEnd = 0.dp,
        bottomStart = dimensions.cornerRadiusMedium,
        bottomEnd = dimensions.cornerRadiusMedium
    )

    // Reorderable whenever this field has a neighbor to swap with in at least one direction —
    // occupies the same left-edge gutter the plain grouping dot used to sit in, instead of adding
    // new buttons elsewhere on the card.
    val reorderable = onMoveUp != null || onMoveDown != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = dimensions.spacingMedium)
            .height(IntrinsicSize.Max),
        verticalAlignment = Alignment.Top
    ) {
        if (reorderable) {
            // Stacked with no gap and centered down this field's full height, so the shared
            // boundary between the two buttons lands on the divider between the name field
            // (above) and the content field (below) — not just two buttons floating at the top.
            Column(
                modifier = Modifier.width(48.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TooltipIconButton(
                    description = getText(R.string.move_field_up),
                    onClick = { onMoveUp?.invoke() },
                    enabled = onMoveUp != null,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = getText(R.string.move_field_up))
                }
                TooltipIconButton(
                    description = getText(R.string.move_field_down),
                    onClick = { onMoveDown?.invoke() },
                    enabled = onMoveDown != null,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = getText(R.string.move_field_down))
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                // The visual grouping line — only drawn when this field isn't reorderable (the
                // up/down buttons above take its place in that gutter otherwise).
                .let { base ->
                    if (reorderable) base else base.drawBehind {
                        val dotRadius = 4.dp.toPx() // Adjust this value to make the dot larger or smaller
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.4f), // Remove the .copy() if you want a solid color
                            radius = dotRadius,
                            center = androidx.compose.ui.geometry.Offset(
                                x = dotRadius,     // Places the dot right on the left edge
                                y = size.height / 2f    // Centers the dot vertically
                            )
                        )
                    }
                }
                .padding(start = dimensions.paddingMedium) // Indent away from the line
        ) {
            // TOP LINE: Field Name
            TextField(
                value = note.name,
                onValueChange = { onNoteChange(note.copy(name = it)) },
                placeholder = { Text(stringResource(R.string.field_number_placeholder_format, noteIndex + 1)) },
                modifier = Modifier.fillMaxWidth(),
                shape = topShape,
                singleLine = true,
                textStyle = MaterialTheme.typography.labelMedium.copy(color = primaryColor),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedTextColor = primaryColor,
                    unfocusedTextColor = primaryColor,
                    focusedPlaceholderColor = primaryColor.copy(alpha = 0.6f),
                    unfocusedPlaceholderColor = primaryColor.copy(alpha = 0.6f)
                )
            )

            androidx.compose.material3.HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            // BOTTOM LINE: Content
            // A note can hold an internal media file path while still tagged PLAIN_TEXT (e.g.
            // imported/legacy data whose type never got corrected) — shown read-only and truncated
            // like the real media branches below, not as a freely-editable field, since editing it
            // as text would silently turn a file path into arbitrary content on the next save. Use
            // the type dropdown to re-tag it if it's genuinely meant to be plain text.
            if (note.type == MediaType.PLAIN_TEXT && net.ericclark.studiare.components.MediaStorageUtils.isManagedMediaContent(note.content)) {
                TextField(
                    value = net.ericclark.studiare.components.MediaStorageUtils.displayName(context, note.content),
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    modifier = Modifier.fillMaxWidth(),
                    shape = bottomShape,
                    colors = textFieldColors,
                    trailingIcon = typeDropdown
                )
            } else when (note.type) {
                MediaType.PLAIN_TEXT, MediaType.WEB_LINK, MediaType.HTML -> {
                    // The hint says what the box expects for the selected type, and disappears once typing starts
                    val hintRes = when (note.type) {
                        MediaType.WEB_LINK -> R.string.note_hint_web_link
                        MediaType.HTML -> R.string.note_hint_html
                        else -> R.string.note_hint_plain_text
                    }
                    TextField(
                        value = note.content,
                        onValueChange = { onNoteChange(note.copy(content = it)) },
                        placeholder = { Text(stringResource(hintRes)) },
                        modifier = Modifier.fillMaxWidth().let {
                            // Only PLAIN_TEXT is normalized on save (see saveDeckWithCards) — WEB_LINK
                            // and HTML share this same field but must stay untouched.
                            if (note.type == MediaType.PLAIN_TEXT) {
                                it.normalizeCaseOnFocusLost(normalizationType, note.content, textCorrections) { normalized ->
                                    onNoteChange(note.copy(content = normalized))
                                }
                            } else it
                        },
                        shape = bottomShape,
                        colors = textFieldColors,
                        trailingIcon = typeDropdown
                    )
                }
                MediaType.RICH_TEXT -> {
                    Box(modifier = Modifier.fillMaxWidth().clickable { onEditRichTextClick() }) {
                        TextField(
                            value = note.content.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").trim().takeIf { it.isNotBlank() } ?: "Click to edit rich text...",
                            onValueChange = {},
                            readOnly = true,
                            enabled = false,
                            modifier = Modifier.fillMaxWidth(),
                            shape = bottomShape,
                            colors = textFieldColors,
                            leadingIcon = {
                                TooltipIconButton(description = getText(R.string.edit_rich_text), onClick = onEditRichTextClick) {
                                    Icon(Icons.Default.Edit, contentDescription = getText(R.string.edit_rich_text))
                                }
                            },
                            trailingIcon = typeDropdown
                        )
                    }
                }
                MediaType.IMAGE, MediaType.VIDEO -> {
                    val hasMedia = note.content.isNotBlank() && net.ericclark.studiare.components.MediaStorageUtils.isManagedMediaContent(note.content)
                    val displayInfo = if (!hasMedia) "Add Media..." else net.ericclark.studiare.components.MediaStorageUtils.displayName(context, note.content)
                    Box(modifier = Modifier.fillMaxWidth().clickable {
                        val mimeType = if (note.type == MediaType.IMAGE) arrayOf("image/*") else arrayOf("video/*")
                        ensureMediaFolder { grantedFolderUri ->
                            activeMediaFolderUri = grantedFolderUri
                            if (grantedFolderUri != null) visualMediaLauncher.launch(mimeType) else showMediaFolderRequiredSnackbar()
                        }
                    }) {
                        TextField(
                            value = displayInfo,
                            onValueChange = {},
                            readOnly = true,
                            enabled = false,
                            modifier = Modifier.fillMaxWidth(),
                            shape = bottomShape,
                            colors = textFieldColors,
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                            trailingIcon = typeDropdown
                        )
                    }
                }
                MediaType.AUDIO -> {
                    val hasMedia = note.content.isNotBlank() && net.ericclark.studiare.components.MediaStorageUtils.isManagedMediaContent(note.content)
                    val displayInfo = if (!hasMedia) "Add Audio..." else net.ericclark.studiare.components.MediaStorageUtils.displayName(context, note.content)
                    Box(modifier = Modifier.fillMaxWidth().clickable {
                        ensureMediaFolder { grantedFolderUri ->
                            activeMediaFolderUri = grantedFolderUri
                            if (grantedFolderUri != null) audioLauncher.launch("audio/*") else showMediaFolderRequiredSnackbar()
                        }
                    }) {
                        TextField(
                            value = displayInfo,
                            onValueChange = {},
                            readOnly = true,
                            enabled = false,
                            modifier = Modifier.fillMaxWidth(),
                            shape = bottomShape,
                            colors = textFieldColors,
                            leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                            trailingIcon = typeDropdown
                        )
                    }
                }
            }
        }

        TooltipIconButton(description = getText(R.string.remove_note),
            onClick = onRemove,
            modifier = Modifier.padding(start = dimensions.spacingSmall, top = 8.dp)
        ) {
            Icon(Icons.Default.Close, contentDescription = getText(R.string.remove_note), tint = MaterialTheme.colorScheme.error)
        }
    }
}
