package net.ericclark.studiare.screens.Dialogs

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import net.ericclark.studiare.screens.UI_Components.dialogKeyboardNav
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.util.*
import net.ericclark.studiare.*
import net.ericclark.studiare.R
import net.ericclark.studiare.components.*
import net.ericclark.studiare.ui.theme.*
import net.ericclark.studiare.data.*
import androidx.compose.foundation.LocalIndication

@Composable
fun ImportSelectionDialog(
    data: ImportSelectionData,
    onDismiss: () -> Unit,
    onConfirm: (selectedToImport: Set<String>, selectedToOverwrite: Set<String>) -> Unit
) {
    val allDecks = remember(data) { data.parsedDecks.map { it.deck } }
    val selectedImportIds =
        remember(data) { mutableStateListOf(*allDecks.map { it.id }.toTypedArray()) }
    val selectedOverwriteIds =
        remember(data) { mutableStateListOf(*data.conflictingDeckIds.toTypedArray()) }
    // Sets start collapsed under their main deck — only a summary shows until expanded.
    val expandedDeckIds = remember(data) { mutableStateSetOf<String>() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val areAllSelected = selectedImportIds.size == allDecks.size && allDecks.isNotEmpty()
    val deckGroups = remember(data) {
        val naturalOrderComparator = Comparator<String> { s1, s2 ->
            val regex = Regex("\\d+|\\D+")
            val matches1 = regex.findAll(s1).map { it.value }.toList()
            val matches2 = regex.findAll(s2).map { it.value }.toList()

            for (i in 0 until minOf(matches1.size, matches2.size)) {
                val m1 = matches1[i]
                val m2 = matches2[i]
                if (m1 != m2) {
                    val n1 = m1.toLongOrNull()
                    val n2 = m2.toLongOrNull()
                    if (n1 != null && n2 != null) {
                        return@Comparator n1.compareTo(n2)
                    }
                    return@Comparator m1.compareTo(m2, ignoreCase = true)
                }
            }
            matches1.size.compareTo(matches2.size)
        }
        val mainDecks = allDecks.filter { it.parentDeckId == null }.sortedBy { it.name }
        val setsByParentId =
            allDecks.filter { it.parentDeckId != null }.groupBy { it.parentDeckId!! }
        val setComparator =
            Comparator<Deck> { d1, d2 -> naturalOrderComparator.compare(d1.name, d2.name) }
        mainDecks.map { mainDeck ->
            mainDeck to (setsByParentId[mainDeck.id]?.sortedWith(
                setComparator
            ) ?: emptyList())
        }
    }

    val dimensions = net.ericclark.studiare.ui.theme.LocalStudiareDimensions.current
    AnimatedDialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        val maxDialogHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.9f).dp
        Surface(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .widthIn(min = 280.dp, max = 560.dp)
                .heightIn(min = 280.dp, max = maxDialogHeight)
                .dialogKeyboardNav(onDismiss = onDismiss)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(dimensions.paddingLarge)) {
                Text(
                    getText(R.string.select_decks_to_import),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(dimensions.spacingSmall))
                val selectAllInteractionSource = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            if (areAllSelected) selectedImportIds.clear()
                            else {
                                selectedImportIds.clear()
                                selectedImportIds.addAll(allDecks.map { it.id })
                            }
                        },
                        interactionSource = selectAllInteractionSource,
                        modifier = Modifier
                            .pressSquish(selectAllInteractionSource, 0.95f)
                            .withShortcut(Key.A, "A") {
                                if (areAllSelected) selectedImportIds.clear()
                                else {
                                    selectedImportIds.clear()
                                    selectedImportIds.addAll(allDecks.map { it.id })
                                }
                            },
                        contentPadding = PaddingValues(horizontal = dimensions.paddingSmall, vertical = 4.dp),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Text(if (areAllSelected) getText(R.string.deselect_all_button) else getText(R.string.all_select))
                    }
                    Text(
                        "${selectedImportIds.size} / ${allDecks.size} selected",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(end = dimensions.paddingSmall)
                    )
                }
                // Material3's own visual-only scrollbar modifier - see DeckSetPickerGrid
                // (DeckSetPicker.kt) for the same pattern on the shared deck/set tree. Chained
                // before (outer to) the end-padding so it draws against the full bordered box's
                // size, not the already-inset content area.
                val scrollIndicatorState = listState.scrollIndicatorState
                val scrollbarModifier = if (scrollIndicatorState != null) {
                    Modifier
                        .nonInteractiveScrollbar(
                            state = scrollIndicatorState,
                            orientation = androidx.compose.foundation.gestures.Orientation.Vertical,
                            isFadeEnabled = false
                        )
                        .padding(end = 10.dp)
                } else Modifier
                Box(modifier = Modifier.heightIn(min = 150.dp, max = maxDialogHeight * 0.6f).fillMaxWidth()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(dimensions.cornerRadiusSmall))
                            .then(scrollbarModifier)
                    ) {
                    deckGroups.forEach { (mainDeck, sets) ->
                        item(key = mainDeck.id) {
                            val isExpanded = mainDeck.id in expandedDeckIds
                            // Only counts sets that will actually be overwritten: still checked
                            // for import AND still set to Overwrite — unchecking a set (or
                            // flipping it to New Copy) means it's skipped/copied instead, so it
                            // drops out of this count as soon as the user changes either toggle.
                            val willOverwriteCount = sets.count {
                                it.id in data.conflictingDeckIds && it.id in selectedImportIds && it.id in selectedOverwriteIds
                            }
                            val collapsedSummary = when {
                                sets.isEmpty() || isExpanded -> null
                                willOverwriteCount > 0 -> pluralStringResource(R.plurals.import_sets_overwrite_summary, sets.size, willOverwriteCount, sets.size)
                                else -> pluralStringResource(R.plurals.import_sets_summary, sets.size, sets.size)
                            }
                            ImportDeckItem(
                                deck = mainDeck,
                                isConflicting = mainDeck.id in data.conflictingDeckIds,
                                isSelected = mainDeck.id in selectedImportIds,
                                isOverwrite = mainDeck.id in selectedOverwriteIds,
                                onToggleSelected = {
                                    // Toggling the parent deck cascades to every one of its sets
                                    // too (both directions) — individual sets can still be
                                    // re-toggled afterward via their own checkbox once expanded.
                                    if (mainDeck.id in selectedImportIds) {
                                        selectedImportIds.remove(mainDeck.id)
                                        selectedImportIds.removeAll(sets.map { it.id })
                                    } else {
                                        selectedImportIds.add(mainDeck.id)
                                        sets.forEach { if (it.id !in selectedImportIds) selectedImportIds.add(it.id) }
                                    }
                                },
                                onToggleOverwrite = {
                                    if (mainDeck.id in selectedOverwriteIds) selectedOverwriteIds.remove(mainDeck.id) else selectedOverwriteIds.add(mainDeck.id)
                                },
                                hasChildren = sets.isNotEmpty(),
                                isExpanded = isExpanded,
                                onToggleExpanded = {
                                    if (isExpanded) expandedDeckIds.remove(mainDeck.id) else expandedDeckIds.add(mainDeck.id)
                                },
                                collapsedSummary = collapsedSummary,
                                collapsedSummaryIsWarning = willOverwriteCount > 0
                            )
                        }
                        if (mainDeck.id in expandedDeckIds) {
                            items(sets, key = { it.id }) { set ->
                                ImportDeckItem(
                                    deck = set,
                                    isConflicting = set.id in data.conflictingDeckIds,
                                    isSelected = set.id in selectedImportIds,
                                    isOverwrite = set.id in selectedOverwriteIds,
                                    onToggleSelected = {
                                        if (set.id in selectedImportIds) selectedImportIds.remove(set.id) else selectedImportIds.add(set.id)
                                    },
                                    onToggleOverwrite = {
                                        if (set.id in selectedOverwriteIds) selectedOverwriteIds.remove(set.id) else selectedOverwriteIds.add(set.id)
                                    },
                                    isSet = true
                                )
                            }
                        }
                    }
                }
                }
                Spacer(Modifier.height(dimensions.spacingLarge))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) { Text(getText(R.string.cancel)) }
                    Spacer(Modifier.width(dimensions.spacingSmall))
                    Button(
                        onClick = { onConfirm(selectedImportIds.toSet(), selectedOverwriteIds.toSet()) },
                        enabled = selectedImportIds.isNotEmpty(),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = if (selectedImportIds.isNotEmpty()) {
                            Modifier.withShortcut(Key.I, "I") { onConfirm(selectedImportIds.toSet(), selectedOverwriteIds.toSet()) }
                        } else Modifier
                    ) { Text(getText(R.string.import_selected)) }
                }
            }
        }
    }
}

@Composable
internal fun ImportDeckItem(
    deck: Deck,
    isConflicting: Boolean,
    isSelected: Boolean,
    isOverwrite: Boolean,
    onToggleSelected: () -> Unit,
    onToggleOverwrite: () -> Unit,
    isSet: Boolean = false,
    hasChildren: Boolean = false,
    isExpanded: Boolean = false,
    onToggleExpanded: () -> Unit = {},
    collapsedSummary: String? = null,
    collapsedSummaryIsWarning: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val chevronRotation by animateFloatAsState(if (isExpanded) 180f else 0f, label = "importDeckChevron")
    Column(
        Modifier
            .fillMaxWidth()
            .pressSquish(interactionSource, 0.95f)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) { onToggleSelected() }
            .padding(vertical = 12.dp, horizontal = 16.dp)
            .padding(start = if (isSet) 24.dp else 0.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Checkbox(checked = isSelected, onCheckedChange = null)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(deck.name, style = MaterialTheme.typography.bodyLarge)
                if (!isConflicting) {
                    Text(
                        getText(R.string.import_no_conflict),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            if (hasChildren) {
                val chevronInteractionSource = remember { MutableInteractionSource() }
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) getText(R.string.collapse) else getText(R.string.expand),
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = chevronInteractionSource,
                            indication = LocalIndication.current
                        ) { onToggleExpanded() }
                        .graphicsLayer { rotationZ = chevronRotation }
                        .padding(4.dp)
                )
            }
        }
        if (isConflicting) {
            // Same checkmark-on-selected FilterChip style as Create Study Session's Category/Mode
            // rows (TypedChipGrid's showCheckmarkWhenSelected = true) rather than the plain
            // color-only pill — the selected chip here does grow (the checkmark), but
            // TypedChipGrid's own measure-stable-state→partition→scrollable-row algorithm (see
            // project_chip_grid_selection_growth_stable_rows memory) keeps that from ever
            // reflowing which line a chip sits on.
            Box(modifier = Modifier.padding(start = 40.dp, top = 4.dp)) {
                net.ericclark.studiare.screens.UI_Components.TypedChipGrid(
                    items = listOf(true, false),
                    selected = isOverwrite,
                    labelFor = { if (it) getText(R.string.overwrite) else getText(R.string.new_copy) },
                    onSelected = { overwrite -> if (overwrite != isOverwrite) onToggleOverwrite() },
                    showCheckmarkWhenSelected = true
                )
            }
            if (isSelected && isOverwrite) {
                Text(
                    getText(if (isSet) R.string.import_overwrite_warning_set else R.string.import_overwrite_warning),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 40.dp, top = 4.dp)
                )
            }
        }
        if (collapsedSummary != null) {
            Text(
                collapsedSummary,
                style = MaterialTheme.typography.labelMedium,
                color = if (collapsedSummaryIsWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(start = 40.dp, top = 4.dp)
            )
        }
    }
}

@Composable
fun TopSliderDialogSection(
    options: List<String>,
    selectedMode: String,
    onModeChange: (String) -> Unit
) {
    net.ericclark.studiare.screens.UI_Components.ConnectedButtonGroup(
        items = options,
        selected = selectedMode,
        onSelected = onModeChange,
        labelFor = { it },
        modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp),
        equalWidth = options.size <= 2
    )
}


@Composable
fun DuplicateWarningDialog(
    result: DuplicateCheckResult,
    onDismiss: () -> Unit,
    onConfirmRemove: () -> Unit,
    onConfirmSaveAnyway: () -> Unit
) {
    val dimensions = net.ericclark.studiare.ui.theme.LocalStudiareDimensions.current
    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        dismissOnScrimClick = false
    ) {
        Surface(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .widthIn(min = 280.dp, max = 560.dp)
                .dialogKeyboardNav(onDismiss = onDismiss)
        ) {
            Column(modifier = Modifier.padding(dimensions.paddingLarge)) {
                Text(getText(R.string.duplicates_found), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(dimensions.spacingSmall))
                Column {
                    Text(stringResource(R.string.duplicates_found_message, result.deckName))
                    Spacer(Modifier.height(16.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 150.dp)) {
                        items(result.duplicates) { duplicate ->
                            Text(
                                stringResource(
                                    R.string.duplicate_item_format,
                                    duplicate.text,
                                    duplicate.count
                                ), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(dimensions.spacingLarge))
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onConfirmRemove,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withShortcut(Key.R, "R") { onConfirmRemove() }
                    ) { Text(getText(R.string.remove_and_save)) }
                    TextButton(
                        onClick = onConfirmSaveAnyway,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withCtrlShortcut(Key.S, "Ctrl+S", aliasKeys = listOf(Key.Enter, Key.NumPadEnter)) { onConfirmSaveAnyway() }
                    ) { Text(getText(R.string.save_anyway)) }
                    TextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) { Text(getText(R.string.cancel)) }
                }
            }
        }
    }
}

/**
 * The Decks/Set Manager screens' deck sort controls — the Sort tab's body in their shared
 * [net.ericclark.studiare.screens.UI_Components.SortShortcutsSheetHost] sheet. Live-apply, not
 * staged: picking a sort mode both applies it and closes the sheet immediately (matching this
 * content's previous home in a standalone dialog, where picking an item closed it the same way);
 * only the "show pinned first" switch doesn't close it, since it's not a one-shot pick.
 */
@Composable
fun DeckSortContent(
    currentSortMode: DeckSortMode,
    showPinnedFirst: Boolean,
    onDismiss: () -> Unit,
    onSortModeSelected: (DeckSortMode) -> Unit,
    onShowPinnedFirstChange: (Boolean) -> Unit,
    extraContent: (@Composable () -> Unit)? = null
) {
    val dimensions = LocalStudiareDimensions.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        net.ericclark.studiare.screens.UI_Components.SideSheetSection(
            title = getText(R.string.sort_decks_sets_header),
            description = getText(R.string.sort_decks_sets_desc),
            showDivider = extraContent != null
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Text(getText(R.string.show_pinned_first), modifier = Modifier.weight(1f))
                StudiareSwitch(checked = showPinnedFirst, onCheckedChange = onShowPinnedFirstChange)
            }
            net.ericclark.studiare.screens.UI_Components.DeckSortPicker(
                sortMode = currentSortMode,
                onSortModeChange = onSortModeSelected,
                includeDifficulty = false
            )
        }
        extraContent?.invoke()
    }
}
