package net.ericclark.studiare.screens.UI_Components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.ripple
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import java.util.*
import net.ericclark.studiare.*
import net.ericclark.studiare.R
import net.ericclark.studiare.components.*
import net.ericclark.studiare.ui.theme.*
import net.ericclark.studiare.data.*
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.MaterialTheme.shapes
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.SplitButtonDefaults
import androidx.navigation.NavController
import androidx.compose.runtime.livedata.observeAsState
import net.ericclark.studiare.screens.Dialogs.studyRouteFor

/**
 * Live content-measured sizing thresholds for [DeckListItem] and [SetListItem] at the current
 * locale, density, typography, and font scale. Measuring the localized strings ("Study", "N Sets",
 * "M Cards") via [androidx.compose.ui.text.rememberTextMeasurer] prevents wrapping/clipping in
 * longer translations or larger system font scales without forcing oversized fixed card widths.
 */
internal data class DeckTileMetrics(
    val studySplitWidth: Dp,
    val setsPillWidth: Dp,
    val fullActionsDeckWidth: Dp,
    val minDeckTileWidth: Dp,
    val minSetTileWidth: Dp
)

@Composable
internal fun rememberDeckTileMetrics(dimensions: StudiareDimensions): DeckTileMetrics {
    val density = LocalDensity.current
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    val studyText = getText(R.string.study)
    val sampleSetsText = stringResource(R.string.sets_count_simple, 99)
    val sampleCardsText = pluralStringResource(R.plurals.cards_count, 999, 999)
    val studyLabelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
    val setsLabelStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    val cardsLabelStyle = MaterialTheme.typography.labelSmall

    return remember(
        dimensions,
        density,
        studyText,
        sampleSetsText,
        sampleCardsText,
        studyLabelStyle,
        setsLabelStyle,
        cardsLabelStyle
    ) {
        val studyTextWidthDp = with(density) {
            textMeasurer.measure(
                text = studyText,
                style = studyLabelStyle,
                maxLines = 1,
                softWrap = false
            ).size.width.toDp()
        }
        val setsTextWidthDp = with(density) {
            textMeasurer.measure(
                text = sampleSetsText,
                style = setsLabelStyle,
                maxLines = 1,
                softWrap = false
            ).size.width.toDp()
        }
        val cardsTextWidthDp = with(density) {
            textMeasurer.measure(
                text = sampleCardsText,
                style = cardsLabelStyle,
                maxLines = 1,
                softWrap = false
            ).size.width.toDp()
        }

        // Leading button (16dp start + 12dp end padding + 20dp icon + 8dp spacing + label + 4dp safety)
        // + 2dp split gap + 48dp trailing chevron button.
        val studySplitWidth = 60.dp + studyTextWidthDp + 2.dp + 48.dp
        // 12dp start + 16dp tree icon + 6dp gap + widest pill text line + 12dp end.
        val setsPillWidth = 46.dp + maxOf(setsTextWidthDp, cardsTextWidthDp)
        val cardHorizontalPadding = dimensions.paddingMedium.coerceAtLeast(dimensions.cornerRadiusMedium) * 2

        val fullActionsDeckWidth = cardHorizontalPadding + 144.dp + dimensions.spacingSmall + studySplitWidth
        val compactActionsDeckWidth = cardHorizontalPadding + 96.dp + dimensions.spacingSmall + studySplitWidth
        val minTopRowDeckWidth = cardHorizontalPadding + 112.dp + dimensions.spacingSmall + setsPillWidth
        val minDeckTileWidth = maxOf(compactActionsDeckWidth, minTopRowDeckWidth)
        val minSetTileWidth = maxOf(dimensions.setTileWidth, cardHorizontalPadding + studySplitWidth + 4.dp)

        DeckTileMetrics(
            studySplitWidth = studySplitWidth,
            setsPillWidth = setsPillWidth,
            fullActionsDeckWidth = fullActionsDeckWidth,
            minDeckTileWidth = minDeckTileWidth,
            minSetTileWidth = minSetTileWidth
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckListItem(
    deck: DeckSummary,
    dimensions: StudiareDimensions,
    setsCount: Int,
    modifier: Modifier = Modifier,
    onStudy: (String?) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onManageSets: () -> Unit,
    onTogglePin: (() -> Unit)? = null,
    showManageSetsButton: Boolean = true,
    tapOpensStudy: Boolean = true,
    index: Int = -1,
    activeSession: ActiveSession? = null,
    onResumeSession: (ActiveSession) -> Unit = {},
    onRestartSession: (ActiveSession) -> Unit = {},
    onCreateSession: () -> Unit = {},
    // Both null by default, used only by the Pinned screen's Sets carousel (which renders sets
    // full-size via this composable, same as Set Manager does) to show a set's parent-deck path
    // (e.g. "Nouns -> Set 1", or "Nouns...Set 1" with generations skipped when nested more than
    // one level deep under another set) instead of the set's bare name. Every other caller leaves
    // these null and gets the original plain-name behavior.
    displayName: String? = null,
    fullPathTooltip: String? = null,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onLongClick: () -> Unit = {},
    isKeyboardFocused: Boolean = false,
    isKeyboardPaneActive: Boolean = true,
    onNumberShortcut: (() -> Unit)? = null,
    studyMenuExpanded: Boolean? = null,
    onStudyMenuExpandedChange: ((Boolean) -> Unit)? = null,
    coachTipController: CoachTipController? = null
) {
    val cardInteractionSource = remember { MutableInteractionSource() }
    val isCardFocused by cardInteractionSource.collectIsFocusedAsState()
    val showFocusRing = isKeyboardFocused || isCardFocused
    val cardBorderColor =
        if (showFocusRing) MaterialTheme.colorScheme.primary else Color.Transparent

    val density = LocalDensity.current
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    val tileMetrics = rememberDeckTileMetrics(dimensions)
    val mediumStyle = MaterialTheme.typography.headlineMedium.copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph)
    val smallStyle = MaterialTheme.typography.headlineSmall.copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph)
    val compactTitleStyle = MaterialTheme.typography.titleLarge.copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph)
    // The reference — "the card size this tile already has today" — is Headline Small's own
    // 3-line height (2 * its line height; see the Playground's doc comment for the full
    // derivation of why 2x, not 3x, is the right reference), computed analytically from font
    // metrics so it tracks the device's font-size/accessibility settings the same way real
    // rendering does, rather than a hardcoded pixel value.
    val smallBaselineHeightPx = with(density) {
        2f * MaterialTheme.typography.headlineSmall.lineHeight.toPx()
    }
    // Seeded at *this* — minLines/maxLines below pin the name to exactly 3 lines of whichever
    // style nameStyle resolves to, and nameStyle resolves to mediumStyle unless the title is too
    // long to fit it (confirmed via logging: every real-world title tried so far fits mediumStyle,
    // so this is the overwhelmingly common case, not the exception) — so 3 lines of mediumStyle is
    // what nameHeightPx almost always actually settles to, not smallBaselineHeightPx above (2 lines
    // of smallStyle, a completely different style *and* line count). Seeding from smallBaselineHeightPx
    // was still off by a full ~123px in the common case — onTextLayout only fires once real
    // measurement completes, one frame after this first one, so whatever this starts at is what gap
    // below briefly renders with, and every deck tile's gap visibly snapped once that arrived.
    val defaultNameHeightPx = with(density) { 3f * mediumStyle.lineHeight.toPx() }
    var nameHeightPx by remember(density) { mutableFloatStateOf(defaultNameHeightPx) }
    fun onNameTextLayout(result: androidx.compose.ui.text.TextLayoutResult) {
        nameHeightPx = result.size.height.toFloat()
    }
    val extraVsSmallBaselineDp = with(density) { (nameHeightPx - smallBaselineHeightPx).toDp() }
    val basePaddingV = dimensions.paddingMedium.coerceAtLeast(dimensions.cornerRadiusMedium)
    // This tile only ever shows the combined pill (no "Production Row" alternative — that was a
    // Playground-only comparison option), so there's exactly one slack budget to drain. Unlike an
    // earlier version of this logic, any deficit beyond that slack is NOT taken out of the card's
    // own padding — at Compact spacing, paddingLarge/spacingSmall shrink far more than the name's
    // extra height does, which drove paddingV to 0 and broke top/bottom padding while horizontal
    // padding (basePaddingV, untouched by this math) stayed normal (confirmed on-device). The
    // tile is allowed to grow taller instead in that case, rather than sacrificing padding.
    val combinedPillSlack = dimensions.paddingLarge + dimensions.spacingSmall
    val gap = (combinedPillSlack - extraVsSmallBaselineDp).coerceAtLeast(0.dp)

    CoachTooltipAnchor(
        stepId = "home_first_deck_multiselect",
        controller = coachTipController,
        positioning = TooltipAnchorPosition.Below,
        highlightShape = RoundedCornerShape(dimensions.cornerRadiusMedium)
    ) {
    SelectableTileOverlay(selected = selected, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(dimensions.cornerRadiusMedium)) {
    ElevatedCard(
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = dimensions.cardElevation,
            pressedElevation = 8.dp
        ),
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .pressSquish(cardInteractionSource, 0.98f)
            .let {
                if (isKeyboardPaneActive && index in 0..8) {
                    val keyMap = listOf(
                        Key.One,
                        Key.Two,
                        Key.Three,
                        Key.Four,
                        Key.Five,
                        Key.Six,
                        Key.Seven,
                        Key.Eight,
                        Key.Nine
                    )
                    it.withShortcut(keyMap[index], "${index + 1}") {
                        onNumberShortcut?.invoke() ?: onStudy(null)
                    }
                } else it
            }
            .border(
                if (isKeyboardFocused) 3.dp else if (isCardFocused) 6.dp else 0.dp,
                cardBorderColor,
                RoundedCornerShape(dimensions.cornerRadiusMedium)
            )
            .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
            .combinedClickable(
                interactionSource = cardInteractionSource,
                indication = LocalIndication.current,
                onLongClick = onLongClick
            ) {
                if (selectionMode) {
                    onToggleSelect()
                } else {
                    // On deck tiles, tapping opens study sessions (a deck with no cards goes to its sets).
                    // Set tiles pass tapOpensStudy = false: tapping opens the set's sets page and only the
                    // Study button opens sessions.
                    if (tapOpensStudy && deck.totalCards > 0) onStudy(null) else onManageSets()
                }
            }
    ) {
        // At small (Compact) padding, the fixed corner radius crowds the name/count into the
        // top-left corner; keep at least as much clearance as the corner itself needs.
        Column(modifier = Modifier.padding(basePaddingV)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                val titleText = displayName ?: deck.deck.name
                // weight(1f) goes on this outer Box, not on TooltipBox/TextWithOverflowTooltip's
                // own modifier param: Material3's TooltipBox wraps its modifier two layout levels
                // deep inside an unmodified Box (BasicTooltipBox's `Box { ... WrappedAnchor(
                // modifier = modifier) ... }`), so Row never sees the weight ParentData on its
                // direct child and treats it as unweighted — which let the name's own internal
                // fillMaxWidth() silently claim the whole row, squeezing the pill/chip beside it
                // down to nothing (confirmed on-device before this fix).
                BoxWithConstraints(modifier = Modifier.weight(1f).padding(end = dimensions.spacingSmall)) {
                    // Decide Medium-vs-Small up front by measuring against this box's own resolved
                    // width, instead of rendering Medium first and only downgrading to Small after
                    // onTextLayout reports overflow — that two-pass retry was visibly flashing
                    // (render at the larger size, then resize/rewrap down to Small a frame or two
                    // later) whenever a long title didn't fit Medium, confirmed on-device.
                    val maxWidthPx = with(density) { maxWidth.roundToPx() }
                    val nameStyle = remember(titleText, maxWidthPx, mediumStyle, smallStyle, compactTitleStyle) {
                        val mediumFits = !textMeasurer.measure(
                            text = titleText,
                            style = mediumStyle,
                            maxLines = 3,
                            constraints = Constraints(maxWidth = maxWidthPx)
                        ).hasVisualOverflow
                        if (mediumFits) {
                            mediumStyle
                        } else {
                            val smallFits = !textMeasurer.measure(
                                text = titleText,
                                style = smallStyle,
                                maxLines = 3,
                                constraints = Constraints(maxWidth = maxWidthPx)
                            ).hasVisualOverflow
                            if (smallFits) smallStyle else compactTitleStyle
                        }
                    }
                    if (fullPathTooltip != null) {
                        // Generations were skipped in titleText (e.g. "Nouns...Set 1") — always
                        // show the full path on tooltip, not just when the (already-shortened)
                        // text itself overflows, since the point is the display text hides real
                        // segments regardless of whether it happens to fit.
                        TooltipBox(
                            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                                positioning = TooltipAnchorPosition.Below
                            ),
                            tooltip = { PlainTooltip { Text(fullPathTooltip) } },
                            state = rememberTooltipState(isPersistent = true)
                        ) {
                            Text(
                                text = titleText,
                                style = nameStyle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                minLines = 3,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = ::onNameTextLayout
                            )
                        }
                    } else {
                        TextWithOverflowTooltip(
                            text = titleText,
                            style = nameStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            minLines = 3,
                            maxLines = 3,
                            onTextLayout = ::onNameTextLayout
                        )
                    }
                }

                if (showManageSetsButton) {
                    // Combined pressable pill: tapping anywhere (the Sets line, the Cards line,
                    // or the icon) opens Manage Sets — one control instead of a separate chip +
                    // button, matching the UI Playground's "Combined Pill" deck tile design.
                    CoachTooltipAnchor(
                        stepId = "home_first_deck_sets",
                        controller = coachTipController,
                        positioning = TooltipAnchorPosition.Below,
                        highlightShape = RoundedCornerShape(8.dp)
                    ) {
                    Surface(
                        onClick = onManageSets,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = if (isKeyboardFocused) {
                            Modifier.withShortcut(Key.S, "S") { onManageSets() }
                        } else Modifier
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            net.ericclark.studiare.components.MaterialSymbol(
                                codepoint = net.ericclark.studiare.components.MaterialSymbols.NOTE_STACK,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                size = 16.dp
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(
                                    stringResource(R.string.sets_count_simple, setsCount),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    pluralStringResource(R.plurals.cards_count, deck.totalCards, deck.totalCards),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    }
                } else {
                    // No manage-sets caller currently passes showManageSetsButton = false, but
                    // keep the card count visible (as before) if one ever does — just not
                    // clickable, since there's no Manage Sets destination to open here.
                    SuggestionChip(
                        onClick = { },
                        label = { Text(pluralStringResource(R.plurals.cards_count, deck.totalCards, deck.totalCards)) },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = null
                    )
                }
            }

            // Matches the Playground's two-spacer sequence exactly: a fixed small gap, then the
            // computed compensation gap. Missing this fixed one (ported separately from `gap`
            // below) was exactly a dimensions.spacingSmall-sized height shortfall versus the
            // Playground reference, confirmed on-device.
            Spacer(Modifier.height(dimensions.spacingSmall))
            Spacer(Modifier.height(gap))

            // One line: the Study split button never wraps. When the card is too narrow for all
            // three secondary icon buttons alongside the localized Study split button, Pin and
            // Delete collapse into an overflow menu while Edit stays directly accessible.
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val pinLabel = if (deck.deck.parentDeckId == null) {
                    if (deck.deck.isPinned) getText(R.string.unpin_deck) else getText(R.string.pin_deck)
                } else {
                    if (deck.deck.isPinned) getText(R.string.unpin_set) else getText(R.string.pin_set)
                }
                val pinTint by animateColorAsState(
                    targetValue = if (deck.deck.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "pinColor"
                )
                val fullRowNeededWidth = 144.dp + dimensions.spacingSmall + tileMetrics.studySplitWidth
                val collapseSecondaryActions = onTogglePin != null && maxWidth < fullRowNeededWidth
                var showDeckOverflow by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.weight(1f))
                    val editInteractionSource = remember { MutableInteractionSource() }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TooltipIconButton(
                            description = getText(R.string.edit),
                            onClick = onEdit,
                            interactionSource = editInteractionSource,
                            modifier = Modifier
                                .pressSquish(editInteractionSource, 0.85f)
                                .let { m -> if (isKeyboardFocused) m.withShortcut(Key.E, "E") { onEdit() } else m }
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                getText(R.string.edit),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (collapseSecondaryActions) {
                            val moreInteractionSource = remember { MutableInteractionSource() }
                            Box {
                                TooltipIconButton(
                                    description = getText(R.string.options_more),
                                    onClick = { showDeckOverflow = true },
                                    interactionSource = moreInteractionSource,
                                    modifier = Modifier
                                        .pressSquish(moreInteractionSource, 0.85f)
                                        .let { m ->
                                            if (isKeyboardFocused) {
                                                m.withShortcut(Key.P, "P") { onTogglePin?.invoke() }
                                                    .withShortcut(Key.D, "D") { onDelete() }
                                            } else m
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        getText(R.string.options_more),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DropdownMenu(
                                    expanded = showDeckOverflow,
                                    onDismissRequest = { showDeckOverflow = false }
                                ) {
                                    if (onTogglePin != null) {
                                        DropdownMenuItem(
                                            text = { Text(pinLabel) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.PushPin,
                                                    contentDescription = null,
                                                    tint = if (deck.deck.isPinned) MaterialTheme.colorScheme.primary else LocalContentColor.current
                                                )
                                            },
                                            onClick = {
                                                showDeckOverflow = false
                                                onTogglePin()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(getText(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showDeckOverflow = false
                                            onDelete()
                                        }
                                    )
                                }
                            }
                        } else {
                            if (onTogglePin != null) {
                                val pinInteractionSource = remember { MutableInteractionSource() }
                                TooltipIconButton(
                                    description = pinLabel,
                                    onClick = onTogglePin,
                                    interactionSource = pinInteractionSource,
                                    modifier = Modifier
                                        .pressSquish(pinInteractionSource, 0.85f)
                                        .let { m -> if (isKeyboardFocused) m.withShortcut(Key.P, "P") { onTogglePin() } else m }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = pinLabel,
                                        tint = pinTint
                                    )
                                }
                            }

                            val deleteInteractionSource = remember { MutableInteractionSource() }
                            TooltipIconButton(
                                description = getText(R.string.delete),
                                onClick = onDelete,
                                interactionSource = deleteInteractionSource,
                                modifier = Modifier
                                    .pressSquish(deleteInteractionSource, 0.85f)
                                    .let { m -> if (isKeyboardFocused) m.withShortcut(Key.D, "D") { onDelete() } else m }
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    getText(R.string.delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    StudySplitButton(
                        onStudyMain = { onStudy(null) },
                        onResumeSession = activeSession?.let { session -> { onResumeSession(session) } },
                        onRestartSession = activeSession?.let { session -> { onRestartSession(session) } },
                        onCreateSession = onCreateSession,
                        enabled = deck.totalCards > 0,
                        expandedOverride = studyMenuExpanded,
                        onExpandedChange = onStudyMenuExpandedChange,
                        leadingButtonModifier = if (isKeyboardFocused && deck.totalCards > 0) {
                            Modifier.withShortcut(Key.Enter, "↵") { onStudy(null) }
                        } else Modifier,
                        trailingButtonModifier = if (isKeyboardFocused && deck.totalCards > 0) {
                            Modifier.withShortcut(Key.M, "M") {
                                onStudyMenuExpandedChange?.invoke(true)
                            }
                        } else Modifier
                    )
                }
            }
        }
    }
    }
    }
}

@Composable
fun SetListItem(
    deck: DeckSummary,
    dimensions: StudiareDimensions,
    onStudy: (String?) -> Unit,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
    onManageSets: () -> Unit = {},
    onTogglePin: (() -> Unit)? = null,
    activeSession: ActiveSession? = null,
    onResumeSession: (ActiveSession) -> Unit = {},
    onRestartSession: (ActiveSession) -> Unit = {},
    onCreateSession: () -> Unit = {},
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onLongClick: () -> Unit = {},
    isKeyboardFocused: Boolean = false,
    overflowExpanded: Boolean? = null,
    onOverflowExpandedChange: ((Boolean) -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val showFocusRing = isKeyboardFocused || isFocused
    val borderColor = if (showFocusRing) MaterialTheme.colorScheme.primary else Color.Transparent
    var internalOverflow by remember { mutableStateOf(false) }
    val showOverflow = overflowExpanded ?: internalOverflow
    fun setShowOverflow(open: Boolean) {
        if (onOverflowExpandedChange != null) onOverflowExpandedChange(open)
        else internalOverflow = open
    }
    val setTileWidth = rememberDeckTileMetrics(dimensions).minSetTileWidth

    SelectableTileOverlay(selected = selected, shape = RoundedCornerShape(dimensions.cornerRadiusMedium)) {
    Card(
        modifier = Modifier
            // Width stays independent of deckWidth so peeking set tiles continue to signal
            // horizontal scrollability, while still expanding if needed for longer localized
            // "Study" labels or larger font scales. Height remains content-driven.
            .width(setTileWidth)
            .let { m ->
                if (isKeyboardFocused) {
                    m.withShortcut(Key.E, "E") { onEdit() }
                        .withShortcut(Key.P, "P") { onTogglePin?.invoke() }
                        .withShortcut(Key.D, "D") { onDelete() }
                        .withShortcut(Key.S, "S") { onManageSets() }
                } else m
            }
            .border(
                if (isKeyboardFocused) 3.dp else if (isFocused) 6.dp else 0.dp,
                borderColor,
                RoundedCornerShape(dimensions.cornerRadiusMedium)
            )
            .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
            .onRightClick { setShowOverflow(true) }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onLongClick = onLongClick
            ) {
                // Tapping elsewhere in the tile opens this set's Study Hub, same as tapping the
                // split button's main action — it no longer jumps to the PARENT deck's set
                // manager (that was never this set's own manager to begin with). Drilling into
                // this set's own sets is now only reachable via the overflow menu's "Manage".
                if (selectionMode) onToggleSelect() else onStudy(null)
            },
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                // Same corner-clearance floor as DeckListItem, above.
                .padding(dimensions.paddingMedium.coerceAtLeast(dimensions.cornerRadiusMedium))
        ) {
            // Top-right corner, same as DeckListItem's Manage Sets button — not next to the
            // Study button below, which has no room to spare on this tile's fixed setTileWidth.
            //
            // The overflow trigger is a plain Icon with an explicit 24dp clickable/ripple box, NOT
            // TooltipIconButton/IconButton — Material3's IconButton enforces an internal minimum
            // 48dp interactive size no matter what size modifier you give it, and the card count
            // below it was being placed relative to that button's un-shifted, oversized reserved
            // slot — leaving a visible gap between the overflow dots and the count once the name
            // could wrap to 2 lines (confirmed on-device: fine for a 1-line name by coincidence,
            // visibly wrong for a 2-line one). This exact fix — ported from the UI Playground's
            // set tile experiment, which hit and solved this same problem first — replaces the
            // whole pixel-measured offset mechanism: with no hidden minimum size to correct for,
            // plain Alignment.Top placement puts the glyph exactly where it's placed, and the card
            // count just follows it directly in normal Column flow, snug underneath, with no
            // measurement or offset modifier needed at all.
            val overflowInteractionSource = remember { MutableInteractionSource() }

            // A custom Layout instead of Row/Column: two earlier attempts at this (matching the
            // count's own layout-box bottom to the name's layout-box bottom via
            // fillMaxHeight()+SpaceBetween, then hand-computing a spacer from
            // TextLayoutResult.getLineBottom() on both texts) were both confirmed wrong on-device —
            // box edges and estimated line-bottoms don't reliably track the actual glyph positions.
            // This uses Compose's own AlignmentLine mechanism instead (the same one Row's
            // alignByBaseline/alignBy use under the hood): each Text placeable exposes its true
            // baseline position via placeable[LastBaseline]/[FirstBaseline], computed by the text
            // layout engine itself rather than estimated by hand, so the count's single line is
            // placed with its baseline exactly on the name's last (second) line's baseline.
            Layout(
                modifier = Modifier.fillMaxWidth(),
                content = {
                    // 0: name — allowed to wrap to 2 lines (minLines = maxLines = 2), matching the
                    // UI Playground's set tile experiment.
                    TextWithOverflowTooltip(
                        text = deck.deck.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        minLines = 2,
                        maxLines = 2
                    )

                    // 1: overflow trigger — a plain Icon with an explicit 24dp clickable/ripple box,
                    // NOT TooltipIconButton/IconButton (Material3's IconButton enforces an internal
                    // minimum 48dp interactive size no matter what size modifier you give it, which
                    // broke this exact alignment earlier in this file's history).
                    Box {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = getText(R.string.options_more),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(24.dp)
                                .let { m -> if (isKeyboardFocused) m.withShortcut(Key.M, "M") { setShowOverflow(true) } else m }
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = overflowInteractionSource,
                                    indication = ripple(bounded = false, radius = 20.dp),
                                    onClickLabel = getText(R.string.options_more)
                                ) { setShowOverflow(true) }
                        )
                        DropdownMenu(expanded = showOverflow, onDismissRequest = { setShowOverflow(false) }) {
                            DropdownMenuItem(
                                text = { Text(getText(R.string.edit)) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = { setShowOverflow(false); onEdit() }
                            )
                            if (onTogglePin != null) {
                                val pinned = deck.deck.isPinned
                                DropdownMenuItem(
                                    text = { Text(getText(if (pinned) R.string.unpin_set else R.string.pin_set)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.PushPin,
                                            contentDescription = null,
                                            tint = if (pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current
                                        )
                                    },
                                    onClick = { setShowOverflow(false); onTogglePin() }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(getText(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { setShowOverflow(false); onDelete() }
                            )
                            DropdownMenuItem(
                                text = { Text(getText(R.string.manage_sets)) },
                                // This set's OWN manager (its children), not the parent deck's —
                                // see onManageSets' doc comment on the composable's callers.
                                leadingIcon = {
                                    net.ericclark.studiare.components.MaterialSymbol(
                                        codepoint = net.ericclark.studiare.components.MaterialSymbols.NOTE_STACK,
                                        contentDescription = null,
                                        size = 24.dp
                                    )
                                },
                                onClick = { setShowOverflow(false); onManageSets() }
                            )
                        }
                    }

                    // 2: card count — positioned in the measure block below by baseline alignment
                    // against the name's last line, not by a guessed/computed offset.
                    Text(
                        pluralStringResource(R.plurals.cards_count_lowercase, deck.totalCards, deck.totalCards),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            ) { measurables, constraints ->
                val (nameMeasurable, iconMeasurable, countMeasurable) = measurables

                // Icon and count are measured first, at their own natural size (loose min), since
                // the name gets whatever width is left over after them (same split the old
                // weight(1f) Row gave the name).
                val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
                val iconPlaceable = iconMeasurable.measure(looseConstraints)
                val countPlaceable = countMeasurable.measure(looseConstraints)
                val rightColumnWidth = maxOf(iconPlaceable.width, countPlaceable.width)
                val nameWidth = (constraints.maxWidth - rightColumnWidth).coerceAtLeast(0)
                val namePlaceable = nameMeasurable.measure(constraints.copy(minWidth = nameWidth, maxWidth = nameWidth))

                val nameBaseline = namePlaceable[LastBaseline]
                val countBaseline = countPlaceable[FirstBaseline]
                val countY = if (nameBaseline != AlignmentLine.Unspecified && countBaseline != AlignmentLine.Unspecified) {
                    // Never let the count creep up over the icon, however short the name turns
                    // out to be (e.g. a short name that doesn't actually wrap, where the 2-line
                    // reserved box is mostly blank) — the icon's own height is the floor.
                    (nameBaseline - countBaseline).coerceAtLeast(iconPlaceable.height)
                } else {
                    iconPlaceable.height
                }

                val totalHeight = maxOf(namePlaceable.height, countY + countPlaceable.height)
                layout(constraints.maxWidth, totalHeight) {
                    namePlaceable.placeRelative(0, 0)
                    iconPlaceable.placeRelative(constraints.maxWidth - iconPlaceable.width, 0)
                    countPlaceable.placeRelative(constraints.maxWidth - countPlaceable.width, countY)
                }
            }

            // Same fixed gap DeckListItem uses between its content block and the button row.
            Spacer(Modifier.height(dimensions.paddingLarge))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                StudySplitButton(
                    onStudyMain = { onStudy(null) },
                    onResumeSession = activeSession?.let { session -> { onResumeSession(session) } },
                    onRestartSession = activeSession?.let { session -> { onRestartSession(session) } },
                    onCreateSession = onCreateSession,
                    enabled = deck.totalCards > 0,
                    leadingButtonModifier = if (isKeyboardFocused && deck.totalCards > 0) {
                        Modifier.withShortcut(Key.Enter, "↵") { onStudy(null) }
                    } else Modifier
                )
            }
        }
    }
    }
}

@Composable
fun LoadingOverlay(message: String? = null) {
    val dimensions = LocalStudiareDimensions.current
    val displayMessage = message ?: getText(R.string.processing)
    AnimatedDialog(onDismissRequest = { }) {
        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusDialog),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularWavyProgressIndicator(
                    modifier = Modifier.size(56.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(text = displayMessage, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
fun StudySplitButton(
    onStudyMain: () -> Unit,
    onResumeSession: (() -> Unit)? = null,
    onRestartSession: (() -> Unit)? = null,
    onCreateSession: (() -> Unit)? = {},
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    includeText: Boolean = true,
    expandedOverride: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    leadingButtonModifier: Modifier = Modifier,
    trailingButtonModifier: Modifier = Modifier
) {
    var internalExpanded by remember { mutableStateOf(false) }
    val expanded = expandedOverride ?: internalExpanded
    fun setExpanded(open: Boolean) {
        if (onExpandedChange != null) onExpandedChange(open)
        else internalExpanded = open
    }
    val dimensions = LocalStudiareDimensions.current
    LaunchedEffect(enabled) {
        if (!enabled) setExpanded(false)
    }

    // M3's own split button spec uses a fixed 4.dp "inner corner" for the facing edge regardless
    // of the button's overall size (SplitButtonSmallTokens.InnerCornerCornerSize) - a small fixed
    // constant rather than this app's own cornerRadiusSmall, which scales with spacing mode
    // (6/8/12.dp across Compact/Normal/Comfortable) and was too pronounced a curve once scaled up,
    // especially in Comfortable mode.
    val innerCorner = 4.dp

    // 1. Create the asymmetric shape for the Left (Leading) button. The facing (end) corner is
    // gently curved (innerCorner) rather than a flat 0.dp, so there's no straight edge to begin
    // with. Fully static regardless of `expanded`: SplitButtonDefaults.LeadingButton has no
    // `checked` parameter at all (only SplitButtonDefaults.TrailingButton does, since only the
    // trailing button owns the toggle), so the leading button never reacts to the trailing one
    // being pressed/expanded.
    val leadingShape = RoundedCornerShape(
        topStart = dimensions.cornerRadiusButton,
        bottomStart = dimensions.cornerRadiusButton,
        topEnd = innerCorner,
        bottomEnd = innerCorner
    )

    // 2. Create the asymmetric shape for the Right (Trailing) button - same gentle curve on its
    // own facing (start) corner, matching the leading button's.
    val trailingShape = RoundedCornerShape(
        topStart = innerCorner,
        bottomStart = innerCorner,
        topEnd = dimensions.cornerRadiusButton,
        bottomEnd = dimensions.cornerRadiusButton
    )

    Box(modifier = modifier.onRightClick { if (enabled) setExpanded(true) }) {
        SplitButtonLayout(
            leadingButton = {
                SplitButtonDefaults.LeadingButton(
                    onClick = onStudyMain,
                    enabled = enabled,
                    // checkedShape is never consulted here - LeadingButton has no `checked`
                    // parameter at all, so it can't react to the trailing button being
                    // pressed/expanded regardless of what's set here. Repeating `shape` rather
                    // than leaving this an unexplained null.
                    shapes = androidx.compose.material3.SplitButtonShapes(
                        shape = leadingShape,
                        pressedShape = leadingShape,
                        checkedShape = leadingShape
                    ),
                    modifier = leadingButtonModifier.then(if (!includeText) Modifier.width(64.dp) else Modifier)
                ) {
                    if (includeText) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize)
                        )
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(getText(R.string.study), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    } else {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            },
            trailingButton = {
                SplitButtonDefaults.TrailingButton(
                    checked = expanded,
                    onCheckedChange = { setExpanded(it) },
                    enabled = enabled,
                    modifier = trailingButtonModifier,
                    // checkedShape was forced to the same flat trailingShape as the resting state,
                    // which is the actual bug this whole component had: it silently threw away the
                    // library's built-in "morph to a full circle when checked" animation (and, with
                    // it, the checked-state tonal highlight, which Surface draws as a state-layer
                    // tint keyed off the *shape* transition, not something set separately here) -
                    // the chevron's own manual rotation (below) was the only motion left standing.
                    // CircleShape is M3's own default checkedShape (SplitButtonDefaults.TrailingCheckedShape);
                    // naming it explicitly here since trailingShape above already overrides shape/
                    // pressedShape away from the library's own default.
                    shapes = androidx.compose.material3.SplitButtonShapes(
                        shape = trailingShape,
                        pressedShape = trailingShape,
                        checkedShape = CircleShape
                    )
                ) {
                    val rotation by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (expanded) 180f else 0f,
                        label = "Trailing Icon Rotation"
                    )
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = getText(R.string.options_more),
                        modifier = Modifier.graphicsLayer { rotationZ = rotation }
                    )
                }
            }
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { setExpanded(false) },
            shape = RoundedCornerShape(dimensions.cornerRadiusLarge),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            DropdownMenuItem(
                text = { Text(getText(R.string.resume_last_session)) },
                leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                enabled = onResumeSession != null,
                onClick = { setExpanded(false); onResumeSession?.invoke() }
            )
            DropdownMenuItem(
                text = { Text(getText(R.string.restart_last_session)) },
                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                enabled = onRestartSession != null,
                onClick = { setExpanded(false); onRestartSession?.invoke() }
            )
            if (onCreateSession != null) {
                DropdownMenuItem(
                    text = { Text(getText(R.string.create_session_label)) },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                    onClick = { setExpanded(false); onCreateSession() }
                )
            }
        }
    }
}

/**
 * Resolves, resumes, restarts and starts fresh sessions for "the most recently touched session for
 * a given deck," for the Study split button's dropdown (Resume/Restart/Create Session). Mirrors the
 * resume/restart pattern already used for saved-session tiles in the navigation drawer tree
 * (NavigationDrawerNode.kt/NavigationDrawerTree.kt) — same pendingResume-then-navigate
 * LaunchedEffect, same restart confirmation dialog — just generalized from "the tile the user
 * tapped" to "whichever session is newest for this deck." Restarting also resumes into the reset
 * session (not just resetting it in place), the same way Resume does, since a restarted session has
 * nothing useful to look at until it's actually opened. Call [rememberDeckSessionActions] once per
 * screen (not once per deck row), so its dialogs and navigation effect aren't duplicated per row.
 */
class DeckSessionActions internal constructor(
    private val sessions: List<ActiveSession>,
    private val onResumeAction: (ActiveSession) -> Unit,
    private val onRestartAction: (ActiveSession) -> Unit,
    private val onCreateSessionAction: (String) -> Unit
) {
    fun latestFor(deckId: String): ActiveSession? =
        sessions.filter { it.deckId == deckId }.maxByOrNull { it.lastAccessed }

    fun resume(session: ActiveSession) = onResumeAction(session)
    fun restart(session: ActiveSession) = onRestartAction(session)
    fun startNewSession(deckId: String) = onCreateSessionAction(deckId)
}

@Composable
fun rememberDeckSessionActions(
    viewModel: net.ericclark.studiare.FlashcardViewModel,
    navController: NavController
): DeckSessionActions {
    val allActiveSessions by viewModel.allActiveSessions.collectAsState()
    val allDecksWithCards by viewModel.allDecks.observeAsState(emptyList())
    var pendingResume by remember { mutableStateOf<ActiveSession?>(null) }
    var sessionToRestart by remember { mutableStateOf<ActiveSession?>(null) }
    var newSessionDeckId by remember { mutableStateOf<String?>(null) }

    val activeStudyState = viewModel.studyState
    LaunchedEffect(activeStudyState?.sessionId, pendingResume) {
        val pending = pendingResume
        if (pending != null && activeStudyState?.sessionId == pending.id) {
            navController.navigate(studyRouteFor(pending.mode))
            pendingResume = null
        }
    }

    sessionToRestart?.let { session ->
        ConfirmationDialog(
            title = getText(R.string.restart_session_title),
            text = getText(R.string.restart_session_desc),
            onConfirm = {
                val reset = viewModel.restartSession(session)
                sessionToRestart = null
                pendingResume = reset
                viewModel.resumeStudySession(reset)
            },
            onDismiss = { sessionToRestart = null }
        )
    }

    LaunchedEffect(newSessionDeckId) {
        val deckId = newSessionDeckId ?: return@LaunchedEffect
        // Falls back to the same last-used category the Study Hub's own "+ Create Session" FAB
        // defaults to (StudyScreens.kt).
        allDecksWithCards.find { it.deck.id == deckId }?.let { deck ->
            viewModel.requestCreateSession(deck, viewModel.lastStudyCategory.value)
        }
        newSessionDeckId = null
    }

    return remember(allActiveSessions, allDecksWithCards) {
        DeckSessionActions(
            sessions = allActiveSessions,
            onResumeAction = { session -> pendingResume = session; viewModel.resumeStudySession(session) },
            onRestartAction = { session -> sessionToRestart = session },
            onCreateSessionAction = { deckId -> newSessionDeckId = deckId }
        )
    }
}
