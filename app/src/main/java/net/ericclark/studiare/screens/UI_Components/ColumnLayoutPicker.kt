package net.ericclark.studiare.screens.UI_Components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.ericclark.studiare.R
import net.ericclark.studiare.components.MaterialSymbol
import net.ericclark.studiare.components.MaterialSymbols
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.onRightClick
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.StudiareDimensions
import net.ericclark.studiare.ui.theme.pressSquish

/**
 * Computes the column-1 snap widths for the desktop Tiles split view: determines how many total
 * full-action columns `N` fit across Column 1 + Column 2 (accounting for the divider, outer
 * horizontal padding on both panes, and internal gaps), computes one shared tile width across all
 * `N` columns, and returns stop `k` (0-indexed `k - 1`, `1 <= k < N`) sized to `k` columns at that
 * shared width. That way Column 1 (`k` Deck columns) and Column 2 (`N - k` Set columns) always
 * resolve to the exact same tile width instead of dumping all extra horizontal slack into Column 2.
 * Shared between DecksScreen and Settings so both surfaces present identical column choices.
 */
internal fun computeDecksColumnSnapWidths(
    screenWidth: Dp,
    dimensions: StudiareDimensions,
    minPaneWidth: Dp = 320.dp,
    dividerThickness: Dp = DividerDefaults.Thickness,
    columnTileWidth: Dp = dimensions.deckTileWidth
): List<Dp> {
    val outerPaddingTotal = dimensions.paddingLarge * 4
    val availableForTilesAndGaps = screenWidth - dividerThickness - outerPaddingTotal
    val totalColumns = ((availableForTilesAndGaps + dimensions.spacingLarge * 2 + 0.5.dp) /
        (columnTileWidth + dimensions.spacingLarge)).toInt()
    if (totalColumns < 2) return emptyList()

    val sharedTileWidth =
        (availableForTilesAndGaps - dimensions.spacingLarge * (totalColumns - 2)) / totalColumns
    return buildList {
        for (k in 1 until totalColumns) {
            val width = sharedTileWidth * k +
                dimensions.spacingLarge * (k - 1) +
                dimensions.paddingLarge * 2
            val rightWidth = screenWidth - dividerThickness - width
            if (rightWidth < minPaneWidth) break
            add(width)
        }
    }
}

/**
 * Windows 11 Snap Layouts / ChromeOS Multitask-inspired column-count selector. Dynamically renders
 * one miniature proportional split-window schematic tile per entry in [snapStops] (recomputed from
 * the current window width and spacing mode).
 *
 * Set [showContainer] to `true` when embedding inline (e.g. inside Column 2's placeholder, where
 * [androidx.compose.foundation.layout.FlowRow] wraps to the pane width) and `false` when placing
 * inside a [DropdownMenu] (where explicit chunked rows size the popup tightly to the tiles with
 * no trailing dead space).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnLayoutSnapPicker(
    snapStops: List<Dp>,
    screenWidth: Dp,
    selectedStopIndex: Int,
    onSelectStop: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showContainer: Boolean = true,
    includeSingleOption: Boolean = false,
    showTitle: Boolean = true,
    wrapFlow: Boolean = showContainer,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    fillWidthColumns: Int? = null
) {
    val dimensions = LocalStudiareDimensions.current
    val safeScreenWidth = screenWidth.coerceAtLeast(1.dp)
    val allItems = buildList {
        if (includeSingleOption) add(-1)
        snapStops.indices.forEach { add(it) }
    }

    val innerContent: @Composable () -> Unit = {
        Column(
            modifier = if (showContainer || (!wrapFlow && fillWidthColumns == null)) {
                Modifier.padding(dimensions.paddingMedium)
            } else {
                Modifier.fillMaxWidth()
            },
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
        ) {
            if (showTitle) {
                Text(
                    text = getText(R.string.decks_column_layout_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (fillWidthColumns != null) {
                val cols = fillWidthColumns.coerceAtLeast(1)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    allItems.chunked(cols).forEach { rowIndices ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowIndices.forEach { idx ->
                                if (idx == -1) {
                                    ColumnLayoutSingleTile(
                                        selected = selectedStopIndex == -1,
                                        onClick = { onSelectStop(-1) },
                                        schematicHeight = 56.dp,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    val leftFraction = (snapStops[idx] / safeScreenWidth).coerceIn(0.22f, 0.78f)
                                    ColumnLayoutSplitTile(
                                        deckColumns = idx + 1,
                                        leftFraction = leftFraction,
                                        selected = idx == selectedStopIndex,
                                        onClick = { onSelectStop(idx) },
                                        schematicHeight = 56.dp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            repeat(cols - rowIndices.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else if (wrapFlow) {
                val flowArrangement = when (horizontalAlignment) {
                    Alignment.Start -> Arrangement.spacedBy(12.dp, Alignment.Start)
                    Alignment.End -> Arrangement.spacedBy(12.dp, Alignment.End)
                    else -> Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                }
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = flowArrangement,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (includeSingleOption) {
                        ColumnLayoutSingleTile(
                            selected = selectedStopIndex == -1,
                            onClick = { onSelectStop(-1) }
                        )
                    }
                    snapStops.forEachIndexed { idx, stopWidth ->
                        val leftFraction = (stopWidth / safeScreenWidth).coerceIn(0.22f, 0.78f)
                        ColumnLayoutSplitTile(
                            deckColumns = idx + 1,
                            leftFraction = leftFraction,
                            selected = idx == selectedStopIndex,
                            onClick = { onSelectStop(idx) }
                        )
                    }
                }
            } else {
                val columnsPerRow = when {
                    allItems.size <= 3 -> allItems.size.coerceAtLeast(1)
                    allItems.size == 4 -> 2
                    else -> 3
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = horizontalAlignment
                ) {
                    allItems.chunked(columnsPerRow).forEach { rowIndices ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowIndices.forEach { idx ->
                                if (idx == -1) {
                                    ColumnLayoutSingleTile(
                                        selected = selectedStopIndex == -1,
                                        onClick = { onSelectStop(-1) }
                                    )
                                } else {
                                    val leftFraction = (snapStops[idx] / safeScreenWidth).coerceIn(0.22f, 0.78f)
                                    ColumnLayoutSplitTile(
                                        deckColumns = idx + 1,
                                        leftFraction = leftFraction,
                                        selected = idx == selectedStopIndex,
                                        onClick = { onSelectStop(idx) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showContainer) {
        Surface(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            tonalElevation = 2.dp,
            modifier = modifier
        ) {
            innerContent()
        }
    } else {
        Box(modifier = modifier) {
            innerContent()
        }
    }
}

/**
 * Decks top app bar column-mode connected button group (`[ 1-col ] [ 2-col ]`) where the
 * multi-pane button acts as a split button: while 2-column mode is active (and more than one
 * column stop fits), a trailing chevron button animates in alongside the button-group transition
 * and opens a tightly fitted [DropdownMenu] containing [ColumnLayoutSnapPicker].
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ColumnLayoutSplitButton(
    isTwoColumns: Boolean,
    snapStops: List<Dp>,
    screenWidth: Dp,
    selectedStopIndex: Int,
    onToggleSplitColumns: (Boolean) -> Unit,
    onSelectStop: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val showChevron = isTwoColumns && snapStops.size > 1
    LaunchedEffect(showChevron) {
        if (!showChevron) expanded = false
    }

    val dimensions = LocalStudiareDimensions.current
    val motionScheme = MaterialTheme.motionScheme
    val uncheckedShape = RoundedCornerShape(dimensions.cornerRadiusButton)
    // Matches StudySplitButton's fixed 4.dp facing inner corner (SplitButtonSmallTokens).
    val innerCorner = 4.dp
    val splitLeadingShape = RoundedCornerShape(
        topStart = dimensions.cornerRadiusButton,
        bottomStart = dimensions.cornerRadiusButton,
        topEnd = innerCorner,
        bottomEnd = innerCorner
    )
    val splitTrailingShape = RoundedCornerShape(
        topStart = innerCorner,
        bottomStart = innerCorner,
        topEnd = dimensions.cornerRadiusButton,
        bottomEnd = dimensions.cornerRadiusButton
    )
    val toggleColors = ToggleButtonDefaults.colors()
    val splitTrailingColors = ToggleButtonDefaults.colors(
        containerColor = toggleColors.checkedContainerColor,
        contentColor = toggleColors.checkedContentColor,
        checkedContainerColor = toggleColors.checkedContainerColor,
        checkedContentColor = toggleColors.checkedContentColor
    )

    // Suppresses the 48.dp minimumInteractiveComponentSize margin on these 40.dp icon-only
    // ToggleButtons (same pattern Material 3's own SplitButtonLayout uses internally), so adjacent
    // buttons sit separated by only ButtonGroupDefaults.ConnectedSpaceBetween (2.dp) instead of
    // stacking 4.dp of invisible touch margin on each facing edge.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        // Leading button: single-column mode
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
            tooltip = { PlainTooltip { Text(getText(R.string.decks_one_column)) } },
            state = rememberTooltipState()
        ) {
            ToggleButton(
                checked = !isTwoColumns,
                onCheckedChange = { if (isTwoColumns) onToggleSplitColumns(false) },
                modifier = Modifier.semantics { role = Role.RadioButton },
                shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(shape = uncheckedShape),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                MaterialSymbol(
                    codepoint = MaterialSymbols.VIEW_AGENDA,
                    contentDescription = getText(R.string.decks_one_column),
                    fill = if (!isTwoColumns) 1f else 0f,
                    size = ToggleButtonDefaults.IconSize
                )
            }
        }

        // Trailing group: 2-column button + animated split-button chevron + anchored Snap-Layouts dropdown
        Box(modifier = Modifier.onRightClick { if (showChevron) expanded = true }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                    tooltip = { PlainTooltip { Text(getText(R.string.decks_two_columns)) } },
                    state = rememberTooltipState()
                ) {
                    ToggleButton(
                        checked = isTwoColumns,
                        onCheckedChange = { if (!isTwoColumns) onToggleSplitColumns(true) },
                        modifier = Modifier.semantics { role = Role.RadioButton },
                        shapes = if (showChevron) {
                            ButtonGroupDefaults.connectedTrailingButtonShapes(
                                shape = uncheckedShape,
                                checkedShape = splitLeadingShape
                            )
                        } else {
                            ButtonGroupDefaults.connectedTrailingButtonShapes(shape = uncheckedShape)
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        MaterialSymbol(
                            codepoint = MaterialSymbols.VIEW_COLUMN,
                            contentDescription = getText(R.string.decks_two_columns),
                            fill = if (isTwoColumns) 1f else 0f,
                            size = ToggleButtonDefaults.IconSize
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showChevron,
                    enter = expandHorizontally(
                        animationSpec = motionScheme.defaultSpatialSpec(),
                        expandFrom = Alignment.Start
                    ) + fadeIn(animationSpec = motionScheme.defaultEffectsSpec()),
                    exit = shrinkHorizontally(
                        animationSpec = motionScheme.defaultSpatialSpec(),
                        shrinkTowards = Alignment.Start
                    ) + fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(ButtonGroupDefaults.ConnectedSpaceBetween))
                        TooltipBox(
                            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                            tooltip = { PlainTooltip { Text(getText(R.string.decks_column_layout_options)) } },
                            state = rememberTooltipState()
                        ) {
                            ToggleButton(
                                checked = expanded,
                                onCheckedChange = { expanded = it },
                                colors = splitTrailingColors,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                shapes = ToggleButtonShapes(
                                    shape = splitTrailingShape,
                                    pressedShape = splitTrailingShape,
                                    checkedShape = CircleShape
                                )
                            ) {
                                val rotation by animateFloatAsState(
                                    targetValue = if (expanded) 180f else 0f,
                                    label = "columnLayoutChevronRotation"
                                )
                                Icon(
                                    Icons.Default.ArrowDropDown,
                                    contentDescription = getText(R.string.decks_column_layout_options),
                                    modifier = Modifier
                                        .size(ToggleButtonDefaults.IconSize)
                                        .graphicsLayer { rotationZ = rotation }
                                )
                            }
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                shape = RoundedCornerShape(dimensions.cornerRadiusLarge),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                ColumnLayoutSnapPicker(
                    snapStops = snapStops,
                    screenWidth = screenWidth,
                    selectedStopIndex = selectedStopIndex,
                    onSelectStop = { idx ->
                        expanded = false
                        onSelectStop(idx)
                    },
                    showContainer = false
                )
            }
        }
    }
    }
}

@Composable
private fun ColumnLayoutSingleTile(
    selected: Boolean,
    onClick: () -> Unit,
    schematicHeight: Dp = 48.dp,
    modifier: Modifier = Modifier.width(124.dp)
) {
    ColumnLayoutTileFrame(
        label = getText(R.string.decks_column_layout_single),
        selected = selected,
        onClick = onClick,
        schematicHeight = schematicHeight,
        modifier = modifier
    ) { leftPaneFill, leftPaneBorder, miniCardColor, _, _ ->
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = leftPaneFill,
            border = BorderStroke(1.dp, leftPaneBorder),
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                repeat(4) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(miniCardColor, RoundedCornerShape(2.dp))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(miniCardColor, RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnLayoutSplitTile(
    deckColumns: Int,
    leftFraction: Float,
    selected: Boolean,
    onClick: () -> Unit,
    schematicHeight: Dp = 48.dp,
    modifier: Modifier = Modifier.width(124.dp)
) {
    ColumnLayoutTileFrame(
        label = pluralStringResource(R.plurals.deck_columns_count, deckColumns, deckColumns),
        selected = selected,
        onClick = onClick,
        schematicHeight = schematicHeight,
        modifier = modifier
    ) { leftPaneFill, leftPaneBorder, miniCardColor, rightPaneFill, rightPaneBorder ->
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Left sub-pane with mini deck-column blocks
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = leftPaneFill,
                border = BorderStroke(1.dp, leftPaneBorder),
                modifier = Modifier
                    .weight(leftFraction)
                    .fillMaxHeight()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    repeat(deckColumns) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .background(miniCardColor, RoundedCornerShape(2.dp))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .background(miniCardColor, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
            }

            // Right detail sub-pane
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = rightPaneFill,
                border = BorderStroke(1.dp, rightPaneBorder),
                modifier = Modifier
                    .weight(1f - leftFraction)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(4.dp)
                            .background(rightPaneBorder.copy(alpha = 0.65f), RoundedCornerShape(2.dp))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(rightPaneBorder.copy(alpha = 0.3f), RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnLayoutTileFrame(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    schematicHeight: Dp = 48.dp,
    modifier: Modifier = Modifier.width(124.dp),
    schematic: @Composable (
        leftPaneFill: androidx.compose.ui.graphics.Color,
        leftPaneBorder: androidx.compose.ui.graphics.Color,
        miniCardColor: androidx.compose.ui.graphics.Color,
        rightPaneFill: androidx.compose.ui.graphics.Color,
        rightPaneBorder: androidx.compose.ui.graphics.Color
    ) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val containerColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.secondaryContainer
            isHovered -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        label = "snapTileContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary
            isHovered -> MaterialTheme.colorScheme.outline
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        label = "snapTileBorder"
    )
    val leftPaneFill = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f)
    }
    val leftPaneBorder = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val miniCardColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    val rightPaneFill = if (selected) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.06f)
    }
    val rightPaneBorder = if (selected) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(dimensions.cornerRadiusSmall),
        color = containerColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .hoverable(interactionSource)
            .pressSquish(interactionSource)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(schematicHeight)
            ) {
                schematic(leftPaneFill, leftPaneBorder, miniCardColor, rightPaneFill, rightPaneBorder)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
