package net.ericclark.studiare.screens.UI_Components

import net.ericclark.studiare.TooltipFilledTonalIconButton
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import net.ericclark.studiare.*
import net.ericclark.studiare.components.ColorSwatch
import net.ericclark.studiare.components.SimpleColorPicker
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.*
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip

/** As many of [sections] (in order) as fit on one line at [maxWidthPx], joined by " · ", followed
 * by "N More" for however many don't fit — found by trying from "show everything" down to "show
 * just one" and taking the first candidate [textMeasurer] reports no overflow for, the same
 * measure-before-first-draw approach used elsewhere to avoid a visible resize/truncate flash. */
private fun fitSectionsSubtitle(
    sections: List<String>,
    maxWidthPx: Int,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    style: androidx.compose.ui.text.TextStyle,
    moreFormat: String
): String {
    if (sections.isEmpty()) return ""
    fun candidate(shownCount: Int): String {
        val shown = sections.take(shownCount).joinToString(" · ")
        val remaining = sections.size - shownCount
        return if (remaining > 0) "$shown · ${String.format(moreFormat, remaining)}" else shown
    }
    fun fits(text: String): Boolean = !textMeasurer.measure(
        text = text,
        style = style,
        maxLines = 1,
        constraints = Constraints(maxWidth = maxWidthPx)
    ).hasVisualOverflow

    for (shownCount in sections.size downTo 1) {
        val text = candidate(shownCount)
        if (fits(text)) return text
    }
    // Not even one section plus "N More" fits (extremely narrow) — let the Text's own
    // maxLines/ellipsis below handle the rest rather than showing nothing.
    return candidate(1)
}

/** Phone settings list row: title and subtitle, opens the category's page on tap. [subtitle] is
 * this category's section names — as many as fit on one line are joined by interpuncts, with the
 * rest collapsed into a trailing "N More" (see [fitSectionsSubtitle]). */
@Composable
internal fun SettingsCategoryRow(
    title: String,
    subtitle: List<String>,
    dimensions: StudiareDimensions,
    isKeyboardFocused: Boolean = false,
    onClick: () -> Unit
) {
    val rowShape = RoundedCornerShape(dimensions.cornerRadiusMedium)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .let { m ->
                if (isKeyboardFocused) {
                    m.padding(horizontal = 8.dp, vertical = 2.dp)
                        .border(3.dp, MaterialTheme.colorScheme.primary, rowShape)
                        .clip(rowShape)
                } else m
            }
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (isKeyboardFocused) (dimensions.paddingLarge - 8.dp).coerceAtLeast(8.dp) else dimensions.paddingLarge,
                vertical = if (isKeyboardFocused) 18.dp else 20.dp
            )
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        if (subtitle.isNotEmpty()) {
            val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
            val subtitleStyle = MaterialTheme.typography.bodyMedium
            val moreFormat = getText(R.string.settings_subtitle_more)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val maxWidthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
                val displayedSubtitle = remember(subtitle, maxWidthPx, subtitleStyle) {
                    fitSectionsSubtitle(subtitle, maxWidthPx, textMeasurer, subtitleStyle, moreFormat)
                }
                Text(
                    text = displayedSubtitle,
                    style = subtitleStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * The "#" circle to the left of a [ColorPickerRow]'s divider — opens a hex-entry dialog for that
 * row. [activeHexColor] is non-null when the row's current color is the one last typed in through
 * this same button, in which case the circle fills with that color and picks up the same
 * selected-style highlight border [ColorSwatch] uses, just without its checkmark (the "#" stays put
 * so the button is still recognizable).
 */
@Composable
private fun HexEntryCircle(activeHexColor: String?, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val parsedColor = activeHexColor?.let { net.ericclark.studiare.components.parseHexColor(it) }
    Box(
        modifier = Modifier
            .size(40.dp)
            .pressSquish(interactionSource, 0.85f)
            .clip(CircleShape)
            .background(parsedColor ?: MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = if (parsedColor != null) 3.dp else 1.dp,
                color = if (parsedColor != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "#",
            style = MaterialTheme.typography.titleMedium,
            color = if (parsedColor != null && parsedColor.luminance() <= 0.5f) Color.White
                else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * One color slot in the Custom Theme dialog. Left of the divider: a fixed, always-present swatch
 * ([presetColor]) showing whichever color this slot got from the last top preset button pressed
 * (or the dialog's starting value before any preset is pressed) — it never moves when the user
 * picks a swatch from the palette on the right or types a hex code, only when a preset is pressed
 * again — plus a "#" button that opens a hex-entry dialog for this one slot. Right of the divider:
 * the normal preset palette. [color]'s checkmark can land on both sides at once if the active value
 * happens to equal both the frozen preset color and one of the palette swatches.
 */
@Composable
fun ColorPickerRow(
    label: String,
    color: String,
    presetColor: String,
    lastEnteredHex: String?,
    onHexEntryRequested: () -> Unit,
    description: String? = null,
    onColorChange: (String) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        if (description != null) {
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ColorSwatch(
                hexColor = presetColor,
                isSelected = presetColor.equals(color, ignoreCase = true),
                onClick = { onColorChange(presetColor) }
            )
            Spacer(Modifier.width(dimensions.spacingSmall))
            HexEntryCircle(
                activeHexColor = lastEnteredHex?.takeIf { it.equals(color, ignoreCase = true) },
                onClick = onHexEntryRequested
            )
            Spacer(Modifier.width(dimensions.spacingSmall))
            VerticalDivider(modifier = Modifier.height(40.dp))
            Spacer(Modifier.width(dimensions.spacingSmall))
            // Reusing the SimpleColorPicker from Tags.kt
            SimpleColorPicker(
                selectedColor = color,
                onColorSelected = onColorChange,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun SettingsInfoRow(
    label: String,
    value: String,
    isAlternate: Boolean = false,
    onClick: (() -> Unit)? = null,
    // Defaults to a tint of the surrounding surface, which washes out to near-invisible when the
    // container itself is already that same tone (e.g. DeckStats' surfaceContainerHigh card) —
    // callers in that situation should pass a color that actually contrasts against their own background.
    alternateColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f),
    // Color.Unspecified preserves the default "inherit LocalContentColor" behavior — only stats/
    // difficulty-highlight rows (tertiary) should pass an explicit override.
    valueColor: Color = Color.Unspecified
) {
    val background = if (isAlternate) alternateColor else Color.Transparent
    // Label and value share the row's width; on a narrow pane they stack instead, so neither gets squeezed
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        val valueStyle = MaterialTheme.typography.titleMedium
        if (maxWidth >= 320.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(end = 12.dp))
                Text(value, style = valueStyle, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f), color = valueColor)
            }
        } else {
            Column {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                Text(value, style = valueStyle, fontWeight = FontWeight.Bold, color = valueColor)
            }
        }
    }
}

private val InfoGroupCornerLarge = 24.dp
private val InfoGroupCornerSmall = 4.dp

/**
 * An Android-Settings-"About phone"-styled group of label/value rows: a plain (non-collapsible)
 * section label followed by each row in its own [Card], with a small gap between them. Only the
 * group's first and last rows get the large corner radius on their outer edge — every other
 * corner (including the first/last row's inner edge) uses the small radius, so the stack of cards
 * reads as one continuous rounded group rather than a single card or fully separate ones.
 */
@Composable
internal fun InfoCardGroup(
    title: String,
    rows: List<Pair<String, String>>,
    rowOnClick: (Int) -> (() -> Unit)? = { null },
    // Color.Unspecified preserves the default "inherit onSurfaceVariant" value color — only
    // stats/difficulty-highlight rows (tertiary) should pass an explicit override.
    rowValueColor: @Composable (Int) -> Color = { Color.Unspecified },
    // Defaults to a tint that contrasts against Settings' own page background — a caller whose
    // surrounding container is already that same tone (e.g. DeckStats' side-sheet tab, which sits
    // on a surfaceContainerHigh sheet) should pass one that actually contrasts against its own
    // background instead, same reasoning as SettingsInfoRow's alternateColor used to need.
    rowContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { index, (label, value) ->
            val isFirst = index == 0
            val isLast = index == rows.lastIndex
            val shape = RoundedCornerShape(
                topStart = if (isFirst) InfoGroupCornerLarge else InfoGroupCornerSmall,
                topEnd = if (isFirst) InfoGroupCornerLarge else InfoGroupCornerSmall,
                bottomStart = if (isLast) InfoGroupCornerLarge else InfoGroupCornerSmall,
                bottomEnd = if (isLast) InfoGroupCornerLarge else InfoGroupCornerSmall
            )
            InfoCardRow(label, value, shape, onClick = rowOnClick(index), valueColor = rowValueColor(index), containerColor = rowContainerColor)
        }
    }
}

@Composable
internal fun InfoCardRow(
    label: String,
    value: String,
    shape: RoundedCornerShape,
    onClick: (() -> Unit)? = null,
    valueColor: Color = Color.Unspecified,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
            // Both colors are explicit (not inherited from the Card's own derived content color)
            // so the label/value contrast stays consistent no matter which containerColor a
            // caller passes — DeckStats' surfaceContainerHighest override washed this out when
            // the label just inherited the Card's content color instead of a fixed one.
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = if (valueColor == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else valueColor
            )
        }
    }
}

/**
 * A settings row for a segmented-button control. On the wide two-pane settings layout, the title
 * and description sit in a left column with the segmented buttons sized to their own content and
 * anchored to the right — mirroring the two-pane settings screen's own split, without introducing
 * a second real pane. On the single-column phone layout ([isWideScreen] false), this renders
 * exactly as before: title above, full-width segmented row, optional description below.
 */
@Composable
internal fun SettingsSegmentedSetting(
    isWideScreen: Boolean,
    description: String? = null,
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
    segmented: @Composable (Modifier) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val segmentedWidth = 440.dp
    val titleMinWidth = 200.dp
    // Title beside the fixed-width buttons only when there's room for both; otherwise stack them like the phone
    // layout, so the title is never squeezed into a narrow column.
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val sideBySide = isWideScreen && maxWidth >= segmentedWidth + titleMinWidth + dimensions.spacingLarge
        if (sideBySide) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = dimensions.spacingLarge)) {
                    title()
                    if (description != null) {
                        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                // ConnectedButtonGroup's own "wrap content" sizing comes out narrower than its labels need,
                // so it gets a concrete width to divide among its items.
                segmented(Modifier.width(segmentedWidth))
            }
        } else {
            // Title above, full-width segmented row, optional description below.
            Column(modifier = Modifier.fillMaxWidth()) {
                title()
                segmented(Modifier.fillMaxWidth())
                if (description != null) {
                    Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

/** A settings row with a title, description and trailing switch; the whole row toggles it. */
@Composable
internal fun SettingSwitchItem(title: String, description: String, checked: Boolean, modifier: Modifier = Modifier, onCheckedChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        trailingContent = { StudiareSwitch(checked = checked, onCheckedChange = onCheckedChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }
    )
}

/** A horizontally-scrolling row of pill `FilterChip`s, generic over any typed item — same visual shape as [ShortcutCategoryChips] but keyed by value instead of a display string, so callers don't need a label↔item round-trip. */
/** The same chips as [TypedChipRow], with every option visible at once and wrapping onto new lines. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> TypedChipGrid(
    items: List<T>,
    selected: T,
    labelFor: @Composable (T) -> String,
    onSelected: (T) -> Unit,
    /** Optional leading icon per item, shown regardless of selected state - stays in place (not
     *  replaced) when [showCheckmarkWhenSelected] adds a checkmark to the left of it. */
    iconFor: (@Composable (T) -> androidx.compose.ui.graphics.vector.ImageVector)? = null,
    /** True only for CreateStudySessionDialog.kt's Setup tab (Category/Mode): shows a checkmark to
     *  the left of (Category's) icon or (Mode's, which has none) the label on the selected chip,
     *  instead of relying on color alone, same as [SequencedSelectionChip]'s filter/sort chips. A
     *  selected chip is wider than an unselected one (the checkmark's icon, plus a small gap when
     *  there's also an [iconFor] icon to sit beside) - reserving that extra width (on the chip or
     *  on the row) to keep every line's wrapping stable turned out not to hold up in practice, so
     *  instead each line is decided purely from every chip's *unselected* width (which chip is
     *  selected never changes which line it's assigned to), and rendered as its own horizontally
     *  scrolling row - if the selected chip's growth would overflow its line, that line just
     *  scrolls (or its last chip sits slightly past the edge) instead of anything reflowing. */
    showCheckmarkWhenSelected: Boolean = false,
    /** Centers each row's chips instead of left-aligning them - e.g. Difficulty Weighting's 1-5
     *  row, which (unlike Setup's Category/Mode grids) reads better centered under its section. */
    centered: Boolean = false
) {
    val dimensions = LocalStudiareDimensions.current

    @Composable
    fun ChipLeadingIcon(item: T, isSelected: Boolean) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (iconFor != null) {
                // With an icon, this leadingIcon slot is non-null whether or not the chip is
                // selected (the icon's always there), so M3's own enter/exit animation for the
                // slot as a whole never fires here - the checkmark's appearance needs its own
                // explicit animation instead, or it just snaps in/out.
                AnimatedVisibility(
                    visible = showCheckmarkWhenSelected && isSelected,
                    enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
                    exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
                        Spacer(Modifier.width(4.dp))
                    }
                }
                Icon(iconFor(item), contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
            } else if (showCheckmarkWhenSelected && isSelected) {
                // No icon (Mode): this leadingIcon slot itself goes from null to non-null on
                // selection, so M3's own AnimatedVisibility around the whole slot already animates
                // this appearing/disappearing - wrapping it again here would double the animation.
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
            }
        }
    }

    @Composable
    fun Chip(item: T, isSelected: Boolean) {
        FilterChip(
            selected = isSelected,
            onClick = { onSelected(item) },
            label = { Text(labelFor(item), maxLines = 1, softWrap = false) },
            leadingIcon = if (iconFor != null || (showCheckmarkWhenSelected && isSelected)) {
                { ChipLeadingIcon(item, isSelected) }
            } else null,
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onTertiaryContainer
            ),
            // Squared, not pill — the app's one shape system now (chips/buttons/badges all use
            // the same rounded-rect scale; only true circles stay full-round).
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
        )
    }

    if (!showCheckmarkWhenSelected || items.isEmpty()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (centered) Arrangement.spacedBy(dimensions.spacingSmall, Alignment.CenterHorizontally)
                else Arrangement.spacedBy(dimensions.spacingSmall),
            verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
        ) {
            items.forEach { item -> Chip(item, selected == item) }
        }
        return
    }

    SubcomposeLayout(modifier = Modifier.fillMaxWidth()) { constraints ->
        // Every chip's own *unselected* width - never the currently-selected one's, so which chip
        // happens to be selected can't change this partitioning, only re-measuring the actual
        // items (a different filter/sort/deck, a locale change, etc.) can.
        val naturalWidths = items.mapIndexed { index, item ->
            subcompose("measure-$index") {
                Box(
                    modifier = Modifier
                        .focusGroup()
                        .focusProperties {
                            canFocus = false
                            onEnter = { cancelFocusChange() }
                        }
                ) {
                    Chip(item, isSelected = false)
                }
            }.first().measure(Constraints()).width
        }
        val spacingPx = dimensions.spacingSmall.roundToPx()

        val rows = mutableListOf<MutableList<Int>>()
        var currentRowWidth = 0
        naturalWidths.forEachIndexed { index, width ->
            val currentRow = rows.lastOrNull()
            if (currentRow == null || currentRowWidth + spacingPx + width > constraints.maxWidth) {
                rows.add(mutableListOf(index))
                currentRowWidth = width
            } else {
                currentRow.add(index)
                currentRowWidth += spacingPx + width
            }
        }

        val contentPlaceable = subcompose("content") {
            Column(verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                rows.forEach { rowIndices ->
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = if (centered) Arrangement.spacedBy(dimensions.spacingSmall, Alignment.CenterHorizontally)
                            else Arrangement.spacedBy(dimensions.spacingSmall)
                    ) {
                        rowIndices.forEach { index ->
                            val item = items[index]
                            Chip(item, selected == item)
                        }
                    }
                }
            }
        }.first().measure(constraints)

        layout(contentPlaceable.width, contentPlaceable.height) {
            contentPlaceable.placeRelative(0, 0)
        }
    }
}

/**
 * M3 Expressive's replacement for the deprecated `SegmentedButton`: a row of connected
 * [ToggleButton]s sharing one pill-shaped group — full-round outer corners, small inner corners
 * where buttons meet — with the selected item picking out a filled color and (by default) a leading
 * checkmark. Verified against the real M3 1.5.0-alpha15 sources (`ButtonGroupDefaults.connected*ButtonShapes`,
 * the official `SingleSelectConnectedButtonGroupSample`), not guessed.
 *
 * @param iconFor overrides the default checkmark-when-selected leading icon, e.g. for an item that
 *   needs a different icon when selected (a "Custom" theme option showing an edit icon). Receives
 *   `(item, isSelected)`; return nothing to omit the icon for that item/state. When [labelFor] is
 *   null, this becomes the button's entire content (an icon-only button, e.g. a grid/tree view toggle) —
 *   the caller must supply its own `contentDescription` on the icon in that case.
 * @param contentPadding overrides each button's content padding — e.g. for an icon-only group
 *   that needs to be narrow enough to sit in a top app bar's navigation-icon slot. `null` (the
 *   default) keeps every existing call site's current sizing (`ToggleButton`'s own default).
 * @param equalWidth when true (the default — every existing call site), each button gets an
 *   equal share of the row via `Modifier.weight(1f)`. When false, each button is sized in
 *   proportion to its own content (label, plus the checkmark/icon when selected) instead of all
 *   being forced equal — but the group as a whole still fills [modifier]'s width exactly, same as
 *   the equal-width layout: every button's natural (content-driven) width is scaled up by the same
 *   factor so the widths still sum to the available width, just unevenly distributed instead of
 *   split equally.
 * @param perButtonModifier applied to every button in addition to its sizing modifier (weight or
 *   computed width) — e.g. `Modifier.focusProperties { canFocus = false }` to keep a toolbar
 *   group from stealing focus from whatever text field it's editing.
 * @param uncheckedShape overrides every button's own *unchecked* shape with this single uniform
 *   shape, instead of the default leading/trailing buttons' asymmetric (one rounded corner, one
 *   square corner) shape that only looks right as part of a longer connected row. Checked buttons
 *   are unaffected — they already use the same full-round shape regardless of position. `null`
 *   (the default, every existing call site) keeps the standard position-based shapes.
 * @param alwaysShowIcon when `iconFor` draws an icon regardless of checked state (unlike the
 *   checked-only icons of e.g. the theme-mode group), this keeps the icon/label spacer present
 *   on every button instead of only the checked one - otherwise the icon and label render
 *   touching each other on unchecked buttons.
 */
@Composable
internal fun <T> ConnectedButtonGroup(
    items: List<T>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    labelFor: (@Composable (T) -> String)? = null,
    iconFor: (@Composable (T, Boolean) -> Unit)? = null,
    contentPadding: PaddingValues? = null,
    equalWidth: Boolean = true,
    perButtonModifier: Modifier = Modifier,
    enabled: Boolean = true,
    uncheckedShape: Shape? = null,
    alwaysShowIcon: Boolean = false,
    stackIconAboveLabel: Boolean = false,
    colors: ToggleButtonColors? = null,
    externalFocusedItem: T? = null,
) {
    val keyboardFocusVisible = LocalKeyboardFocusVisible.current
    val baseIndication = LocalBaseIndication.current
    val ringColor = MaterialTheme.colorScheme.primary
    val insetColor = MaterialTheme.colorScheme.surfaceContainerHigh

    @Composable
    fun ButtonContent(index: Int, item: T, checked: Boolean, buttonModifier: Modifier, isMeasurePass: Boolean = false) {
        var isFocused by remember { mutableStateOf(false) }
        val buttonShapes = when (index) {
            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes(shape = uncheckedShape ?: ButtonGroupDefaults.connectedLeadingButtonShape)
            items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes(shape = uncheckedShape ?: ButtonGroupDefaults.connectedTrailingButtonShape)
            else -> ButtonGroupDefaults.connectedMiddleButtonShapes(shape = uncheckedShape ?: ShapeDefaults.Small)
        }
        val activeShape = if (checked) buttonShapes.checkedShape else buttonShapes.shape
        // Native keyboard focus is now rendered by M3 1.5.0's built-in InsetRing via
        // KeyboardFocusRingScope; keep the manual shape-exact ring only for state-driven menus
        // (externalFocusedItem, e.g. EditorModeTitleDropdown) where the button isn't natively focused.
        val focusRingMod = if (!isMeasurePass && externalFocusedItem == item) {
            Modifier.drawWithContent {
                drawContent()
                val outline = activeShape.createOutline(size, layoutDirection, this)
                if (checked) {
                    drawOutline(outline = outline, color = insetColor, style = Stroke(width = 6.dp.toPx()))
                }
                drawOutline(outline = outline, color = ringColor, style = Stroke(width = 3.dp.toPx()))
            }
        } else Modifier
        val measureFocusMod = if (isMeasurePass) {
            Modifier.focusProperties { canFocus = false }
        } else Modifier

        val renderToggle: @Composable () -> Unit = {
            ToggleButton(
                checked = checked,
                onCheckedChange = { onSelected(item) },
                enabled = enabled,
                modifier = buttonModifier
                    .then(perButtonModifier)
                    .then(measureFocusMod)
                    .then(focusRingMod)
                    .semantics { role = Role.RadioButton },
                shapes = buttonShapes,
                colors = colors ?: ToggleButtonDefaults.colors(),
                contentPadding = contentPadding ?: ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight)
            ) {
            if (stackIconAboveLabel && (checked || alwaysShowIcon) && iconFor != null && labelFor != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(Modifier.size(ToggleButtonDefaults.IconSize)) { iconFor(item, checked) }
                    Text(labelFor(item), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                when {
                    // Only reserve the icon slot while checked — an unchecked button has no icon
                    // at all here (same as the default-checkmark branch below), so its label sits
                    // alone and centers correctly, matching every other ConnectedButtonGroup.
                    (checked || alwaysShowIcon) && iconFor != null && labelFor != null -> {
                        Box(Modifier.size(ToggleButtonDefaults.IconSize)) { iconFor(item, checked) }
                        Spacer(Modifier.size(ToggleButtonDefaults.IconSpacing))
                    }
                    iconFor != null -> iconFor(item, checked)
                    checked -> {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(ToggleButtonDefaults.IconSize))
                        Spacer(Modifier.size(ToggleButtonDefaults.IconSpacing))
                    }
                }
                if (labelFor != null) {
                    Text(labelFor(item), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            }
        }
        if (baseIndication != null) {
            CompositionLocalProvider(LocalIndication provides baseIndication) {
                renderToggle()
            }
        } else {
            renderToggle()
        }
    }

    if (equalWidth) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
        ) {
            items.forEachIndexed { index, item ->
                ButtonContent(index, item, item == selected, Modifier.weight(1f))
            }
        }
    } else {
        // Two subcompose passes per button: the first ("measure-N") composes each button just to
        // read its own natural (unconstrained) width, never placed or drawn; the second
        // ("place-N") recomposes it at the exact width this pass computed, which is then placed.
        // A single Measurable can't be `measure()`d twice in one layout pass, so a fresh slot per
        // pass is the standard SubcomposeLayout pattern for "size to content, but scaled to fill."
        SubcomposeLayout(modifier = modifier) { constraints ->
            val spacingPx = ButtonGroupDefaults.ConnectedSpaceBetween.roundToPx()
            val totalSpacing = spacingPx * (items.size - 1).coerceAtLeast(0)
            val looseConstraints = Constraints(maxHeight = constraints.maxHeight)
            val naturalWidths = items.mapIndexed { index, item ->
                subcompose("measure-$index") {
                    ButtonContent(index, item, item == selected, Modifier, isMeasurePass = true)
                }.first().measure(looseConstraints).width
            }
            val availableForButtons = (constraints.maxWidth - totalSpacing).coerceAtLeast(0)
            val sumNatural = naturalWidths.sum()
            val scale = if (sumNatural > 0) availableForButtons.toFloat() / sumNatural else 1f
            val targetWidths = naturalWidths.map { (it * scale).roundToInt().coerceAtLeast(0) }.toMutableList()
            if (targetWidths.isNotEmpty()) {
                // Rounding each width independently can leave the total a pixel or two off the
                // exact available width; put the whole remainder on the last button rather than
                // let the group's total width drift from what equalWidth would have filled.
                val diff = availableForButtons - targetWidths.sum()
                targetWidths[targetWidths.lastIndex] = (targetWidths.last() + diff).coerceAtLeast(0)
            }
            val placeables = items.mapIndexed { index, item ->
                subcompose("place-$index") {
                    ButtonContent(index, item, item == selected, Modifier)
                }.first().measure(
                    Constraints(
                        minWidth = targetWidths[index],
                        maxWidth = targetWidths[index],
                        maxHeight = constraints.maxHeight
                    )
                )
            }
            val height = placeables.maxOfOrNull { it.height } ?: 0
            layout(constraints.maxWidth, height) {
                var x = 0
                placeables.forEach { placeable ->
                    placeable.placeRelative(x, 0)
                    x += placeable.width + spacingPx
                }
            }
        }
    }
}

@Composable
internal fun <T> TypedChipRow(
    items: List<T>,
    selected: T,
    labelFor: @Composable (T) -> String,
    onSelected: (T) -> Unit,
    centered: Boolean = false
) {
    val dimensions = LocalStudiareDimensions.current
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = if (centered) Arrangement.spacedBy(dimensions.spacingSmall, Alignment.CenterHorizontally)
            else Arrangement.spacedBy(dimensions.spacingSmall)
    ) {
        items.forEach { item ->
            FilterChip(
                selected = selected == item,
                onClick = { onSelected(item) },
                label = { Text(labelFor(item), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
            )
        }
    }
}

/**
 * One language's voice: its name, what it's for and its size, with progress, a queued note, and the cancel,
 * download or delete control. Shared by Settings → Audio & Voice and the first-run voice prompt.
 */
@Composable
internal fun VoiceLanguageRow(
    languageName: String,
    sizeText: String,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    isQueued: Boolean,
    progress: Float,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null
) {
    val dimensions = LocalStudiareDimensions.current
    ListItem(
        leadingContent = leading,
        headlineContent = { Text(languageName, fontWeight = FontWeight.SemiBold) },
        supportingContent = {
            Column {
                Text(stringResource(R.string.voice_model_desc, languageName, sizeText), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (isDownloading) {
                    Spacer(Modifier.height(dimensions.spacingSmall))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                } else if (isQueued) {
                    Text(getText(R.string.voice_queued), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    isDownloading -> TextButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.cancel)) }
                    isDownloaded -> {
                        Icon(androidx.compose.material.icons.Icons.Default.Check, null, tint = Color(0xFF22C55E), modifier = Modifier.size(20.dp))
                        if (onDelete != null) {
                            Spacer(Modifier.width(dimensions.spacingSmall))
                            TooltipFilledTonalIconButton(
                                description = getText(R.string.delete),
                                onClick = onDelete,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) { Icon(androidx.compose.material.icons.Icons.Default.Delete, getText(R.string.delete)) }
                        }
                    }
                    else -> TooltipFilledTonalIconButton(description = getText(R.string.download), onClick = onDownload) {
                        Icon(androidx.compose.material.icons.Icons.Default.Download, getText(R.string.download))
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}

