package net.ericclark.studiare.screens.Dialogs

import net.ericclark.studiare.rememberDesktopSafeDialogTopPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Remove
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import net.ericclark.studiare.*
import net.ericclark.studiare.R
import net.ericclark.studiare.components.FloatingFilterOverlay
import net.ericclark.studiare.components.TagChip
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.*
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.draw.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass

@Composable
fun ManualSetCreatorDialog(
    parentDeck: DeckWithCards,
    viewModel: FlashcardViewModel,
    onDismiss: () -> Unit
) {
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val dimensions = LocalStudiareDimensions.current
    var setName by rememberSaveable { mutableStateOf("") }
    val selectedCards = remember { mutableStateListOf<Card>() }
    val allTags by viewModel.tags.collectAsState()

    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // See rememberDesktopSafeDialogTopPadding's doc comment: a centered Card capped at a
        // fraction of the full window height can otherwise poke up under the desktop chrome.
        Box(
            modifier = Modifier.fillMaxSize().padding(top = rememberDesktopSafeDialogTopPadding()),
            contentAlignment = Alignment.Center
        ) {
        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.95f)
        ) {
            Column(
                modifier = Modifier
                    .padding(dimensions.paddingLarge)
                    .fillMaxSize()
            ) {
                Text(
                    text = getText(R.string.pick_and_choose),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(dimensions.spacingSmall))
                OutlinedTextField(
                    value = setName,
                    onValueChange = { setName = it },
                    label = { Text(getText(R.string.default_set_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                )
                Spacer(Modifier.height(dimensions.spacingMedium))

                PickAndChooseListsAndControls(
                    parentDeckCards = parentDeck.cards,
                    selectedCards = selectedCards,
                    allTags = allTags,
                    isWide = windowWidthSizeClass != WindowWidthSizeClass.Compact,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )

                Spacer(Modifier.height(dimensions.spacingMedium))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, shape = RoundedCornerShape(dimensions.cornerRadiusButton)) { Text(getText(R.string.cancel)) }
                    Spacer(Modifier.width(dimensions.spacingSmall))
                    Button(
                        onClick = {
                            viewModel.createSet(parentDeck.deck.id, setName, selectedCards.map { it.id })
                            onDismiss()
                        },
                        enabled = setName.isNotBlank() && selectedCards.isNotEmpty(),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Text(getText(R.string.save_set))
                    }
                }
            }
        }
        }
    }
}

@Composable
fun ManualSetEditorDialog(
    navController: NavController,
    parentDeck: DeckWithCards,
    setForEditing: DeckWithCards,
    viewModel: FlashcardViewModel,
    onDismiss: () -> Unit
) {
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val dimensions = LocalStudiareDimensions.current
    var setName by rememberSaveable { mutableStateOf(setForEditing.deck.name) }
    val selectedCards = remember { mutableStateListOf(*setForEditing.cards.toTypedArray()) }
    val allTags by viewModel.tags.collectAsState()

    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // See rememberDesktopSafeDialogTopPadding's doc comment: a centered Card capped at a
        // fraction of the full window height can otherwise poke up under the desktop chrome.
        Box(
            modifier = Modifier.fillMaxSize().padding(top = rememberDesktopSafeDialogTopPadding()),
            contentAlignment = Alignment.Center
        ) {
        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.95f)
        ) {
            Column(
                modifier = Modifier
                    .padding(dimensions.paddingLarge)
                    .fillMaxSize()
            ) {
                Text(
                    text = getText(R.string.set_edit),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(dimensions.spacingSmall))
                OutlinedTextField(
                    value = setName,
                    onValueChange = { setName = it },
                    label = { Text(getText(R.string.default_set_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                )
                Spacer(Modifier.height(dimensions.spacingMedium))

                PickAndChooseListsAndControls(
                    parentDeckCards = parentDeck.cards,
                    selectedCards = selectedCards,
                    allTags = allTags,
                    isWide = windowWidthSizeClass != WindowWidthSizeClass.Compact,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )

                Spacer(Modifier.height(dimensions.spacingMedium))
                if (windowWidthSizeClass != WindowWidthSizeClass.Compact) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = {
                            onDismiss()
                            navController.navigate("deckEditor?deckId=${setForEditing.deck.id}")
                        },
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton)) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(getText(R.string.full_editor))
                        }

                        Row {
                            TextButton(onClick = onDismiss, shape = RoundedCornerShape(dimensions.cornerRadiusButton)) { Text(getText(R.string.cancel)) }
                            Spacer(Modifier.width(dimensions.spacingSmall))
                            Button(
                                onClick = {
                                    viewModel.updateSet(setForEditing.deck.id, setName, selectedCards.map { it.id })
                                    onDismiss()
                                },
                                enabled = setName.isNotBlank() && selectedCards.isNotEmpty(),
                                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                            ) {
                                Text(getText(R.string.save_changes))
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                navController.navigate("deckEditor?deckId=${setForEditing.deck.id}")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(getText(R.string.full_editor))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismiss, shape = RoundedCornerShape(dimensions.cornerRadiusButton)) { Text(getText(R.string.cancel)) }
                            Spacer(Modifier.width(dimensions.spacingSmall))
                            Button(
                                onClick = {
                                    viewModel.updateSet(setForEditing.deck.id, setName, selectedCards.map { it.id })
                                    onDismiss()
                                },
                                enabled = setName.isNotBlank() && selectedCards.isNotEmpty(),
                                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                            ) {
                                Text(getText(R.string.save_changes))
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
 * Shared sort/filter toolbar + Available/Selected lists for both [ManualSetCreatorDialog] and
 * [ManualSetEditorDialog] — ported from the Pick & Choose redesign prototyped in the debug UI
 * playground (`UiPlaygroundScreen.kt`'s `PickAndChooseRedesignPlayground`): sort/filter options
 * matching the deck editors' own, Material 3 Expressive controls (a scrolling chip row + filter
 * icon button on wide, an `ExposedDropdownMenuBox` sort field + the same filter icon button on
 * compact), and on compact a draggable-divider split showing both lists at once instead of tabs.
 */
@Composable
private fun PickAndChooseListsAndControls(
    parentDeckCards: List<Card>,
    selectedCards: SnapshotStateList<Card>,
    allTags: List<TagDefinition>,
    isWide: Boolean,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    val tagLookup = remember(allTags) { allTags.associateBy { it.name } }

    var sortMode by remember { mutableStateOf(DeckSortMode.A_TO_Z) }
    var filterOverlayVisible by remember { mutableStateOf(false) }
    var filterText by remember { mutableStateOf("") }
    val selectedTagNames = remember { mutableStateListOf<String>() }
    var selectedDifficulty by remember { mutableStateOf<Int?>(null) }
    val selectedKnownStates = remember { mutableStateListOf<Boolean>() }
    var cardToPreview by remember { mutableStateOf<Card?>(null) }

    // Compact's split-view pane divider: how tall the Selected pane is, in px, dragged between
    // minPanePx and maxPanePx. The dialog's own fillMaxHeight(0.95f) bounds this Column's total
    // height, so the Available pane below it can just weight(1f) to fill whatever's left.
    val density = LocalDensity.current
    val minPanePx = with(density) { 80.dp.toPx() }
    val maxPanePx = with(density) { 500.dp.toPx() }
    var selectedPanePx by remember { mutableFloatStateOf(with(density) { 220.dp.toPx() }) }

    fun matches(card: Card): Boolean {
        if (filterText.isNotBlank() && !card.front.contains(filterText, ignoreCase = true)) return false
        if (selectedTagNames.isNotEmpty() && card.tags.none { it in selectedTagNames }) return false
        if (selectedDifficulty != null && card.difficulty.value != selectedDifficulty) return false
        if (selectedKnownStates.isNotEmpty() && card.isKnown !in selectedKnownStates) return false
        return true
    }

    val matchingAvailable = parentDeckCards.filter { it !in selectedCards && matches(it) }
    val matchingSelected = selectedCards.filter(::matches)
    val available = sortedManualSetCards(matchingAvailable, sortMode)
    val selected = sortedManualSetCards(matchingSelected, sortMode)
    val activeFilterCount = selectedTagNames.size + (if (selectedDifficulty != null) 1 else 0) + selectedKnownStates.size

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
        if (isWide) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                ) {
                    DeckSortMode.entries.forEach { option ->
                        SequencedSelectionChip(
                            selected = option == sortMode,
                            onClick = { sortMode = option },
                            label = { Text(option.asString(), maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Spacer(Modifier.width(dimensions.spacingSmall))
                BadgedBox(badge = { if (activeFilterCount > 0) Badge { Text("$activeFilterCount") } }) {
                    FilledTonalIconButton(onClick = { filterOverlayVisible = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = getText(R.string.filter))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)) {
                PickChooseColumn(
                    title = "${getText(R.string.available)} (${available.size})",
                    cards = available,
                    tagLookup = tagLookup,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    isSelected = false,
                    onToggle = { card -> selectedCards.add(card) },
                    onLongPress = { card -> cardToPreview = card }
                )
                PickChooseColumn(
                    title = "${getText(R.string.selected_label)} (${selected.size})",
                    cards = selected,
                    tagLookup = tagLookup,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    isSelected = true,
                    onToggle = { card -> selectedCards.remove(card) },
                    onLongPress = { card -> cardToPreview = card }
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                PickChooseSortDropdown(sortMode = sortMode, onSortModeChange = { sortMode = it }, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(dimensions.spacingSmall))
                BadgedBox(badge = { if (activeFilterCount > 0) Badge { Text("$activeFilterCount") } }) {
                    FilledTonalIconButton(onClick = { filterOverlayVisible = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = getText(R.string.filter))
                    }
                }
            }

            // No tabs — both panes stay visible at once, split by a draggable divider instead of
            // switching between them.
            Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                PickChooseColumn(
                    title = "${getText(R.string.selected_label)} (${selected.size})",
                    cards = selected,
                    tagLookup = tagLookup,
                    modifier = Modifier.fillMaxWidth().height(with(density) { selectedPanePx.toDp() }),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    isSelected = true,
                    onToggle = { card -> selectedCards.remove(card) },
                    onLongPress = { card -> cardToPreview = card }
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { delta ->
                                selectedPanePx = (selectedPanePx + delta).coerceIn(minPanePx, maxPanePx)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            // Clamped to fully round regardless (radius > half the 4dp height),
                            // same as every other drag-handle grabber — not part of the chip/badge
                            // pill audit, just using the house token instead of a bare literal.
                            .clip(RoundedCornerShape(dimensions.cornerRadiusSmall))
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }

                PickChooseColumn(
                    title = "${getText(R.string.available)} (${available.size})",
                    cards = available,
                    tagLookup = tagLookup,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    isSelected = false,
                    onToggle = { card -> selectedCards.add(card) },
                    onLongPress = { card -> cardToPreview = card }
                )
            }
        }
    }

    FloatingFilterOverlay(
        visible = filterOverlayVisible,
        filterText = filterText,
        onFilterTextChange = { filterText = it },
        onDismiss = { filterOverlayVisible = false },
        availableTags = allTags,
        selectedTags = selectedTagNames.toSet(),
        onToggleTag = { tag -> if (tag in selectedTagNames) selectedTagNames.remove(tag) else selectedTagNames.add(tag) },
        showQuickFilters = true,
        selectedDifficulty = selectedDifficulty,
        onDifficultySelected = { selectedDifficulty = it },
        selectedKnownStates = selectedKnownStates.toSet(),
        onToggleKnown = { known -> if (known in selectedKnownStates) selectedKnownStates.remove(known) else selectedKnownStates.add(known) }
    )

    // Same full-screen card viewer a long-press opens on a study-session card — reused as-is
    // here for a long-press on a Pick & Choose row, showing the card's front side + its notes.
    cardToPreview?.let { card ->
        FullScreenCardViewerDialog(
            text = card.frontRichText ?: card.front,
            isRichText = card.frontRichText != null,
            notes = card.frontNotes,
            tags = card.tags.mapNotNull { tagLookup[it] },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onDismiss = { cardToPreview = null }
        )
    }
}

/** Mirrors [DeckSortMode]'s real card-order semantics exactly, same `when` block
 * `net.ericclark.studiare.screens.Screens.SimpleEditorScreen`'s `sortedCards` uses. */
private fun sortedManualSetCards(cards: List<Card>, sortMode: DeckSortMode): List<Card> = when (sortMode) {
    DeckSortMode.A_TO_Z -> cards.sortedBy { it.front.lowercase() }
    DeckSortMode.Z_TO_A -> cards.sortedByDescending { it.front.lowercase() }
    DeckSortMode.ONE_TO_FIVE -> cards.sortedWith(compareBy<Card> { it.difficulty.value }.thenBy { it.front.lowercase() })
    DeckSortMode.FIVE_TO_ONE -> cards.sortedWith(compareByDescending<Card> { it.difficulty.value }.thenBy { it.front.lowercase() })
    DeckSortMode.DATE_ADDED_OLD_TO_NEW -> cards.sortedWith(compareBy<Card> { it.createdAt }.thenBy { it.front.lowercase() })
    DeckSortMode.DATE_ADDED_NEW_TO_OLD -> cards.sortedWith(compareByDescending<Card> { it.createdAt }.thenBy { it.front.lowercase() })
    DeckSortMode.DATE_MODIFIED_NEW_TO_OLD -> cards.sortedWith(compareByDescending<Card> { it.updatedAt }.thenBy { it.front.lowercase() })
    DeckSortMode.DATE_MODIFIED_OLD_TO_NEW -> cards.sortedWith(compareBy<Card> { it.updatedAt }.thenBy { it.front.lowercase() })
}

/**
 * Compact layout's sort control — the exact labeled `ExposedDropdownMenuBox` + `DropdownMenu`
 * pattern [net.ericclark.studiare.screens.Dialogs.ExportDecksDialog]'s format picker uses: a
 * single-pick field that closes the menu on selection.
 */
@Composable
private fun PickChooseSortDropdown(sortMode: DeckSortMode, onSortModeChange: (DeckSortMode) -> Unit, modifier: Modifier = Modifier) {
    val dimensions = LocalStudiareDimensions.current
    var menuExpanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = menuExpanded,
        onExpandedChange = { menuExpanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = sortMode.asString(),
            onValueChange = {},
            readOnly = true,
            label = { Text(getText(R.string.sort)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            textStyle = MaterialTheme.typography.bodyLarge,
            singleLine = true,
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            DeckSortMode.entries.forEach { option ->
                val isSelected = option == sortMode
                DropdownMenuItem(
                    text = { Text(option.asString()) },
                    onClick = { onSortModeChange(option); menuExpanded = false },
                    trailingIcon = if (isSelected) { { Icon(Icons.Filled.Check, contentDescription = null) } } else null,
                    colors = if (isSelected) {
                        MenuDefaults.itemColors(
                            textColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            trailingIconColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    } else {
                        MenuDefaults.itemColors()
                    },
                    modifier = Modifier
                        .padding(horizontal = dimensions.spacingSmall)
                        .let {
                            if (isSelected) it.clip(RoundedCornerShape(dimensions.cornerRadiusMedium)).background(MaterialTheme.colorScheme.tertiaryContainer)
                            else it
                        }
                )
            }
        }
    }
}

// Matches SettingsComponents.kt's private InfoGroupCornerLarge/Small exactly, for the same
// "About phone"-style joined-card look: only the group's outer top/bottom edge gets the large
// radius, every other corner (including each row's own opposite edge) stays small.
private val PickChooseCardCornerLarge = 24.dp
private val PickChooseCardCornerSmall = 4.dp

@Composable
private fun PickChooseColumn(
    title: String?,
    cards: List<Card>,
    tagLookup: Map<String, TagDefinition>,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    isSelected: Boolean,
    onToggle: (Card) -> Unit,
    onLongPress: (Card) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    Column(modifier = modifier) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = dimensions.spacingSmall))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            // A 2dp gap instead of spacingSmall, same as InfoCardGroup, so the stack of cards
            // reads as one continuous rounded group rather than fully separate cards.
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (cards.isEmpty()) {
                Text(
                    getText(R.string.no_cards_match_filters),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(dimensions.paddingSmall)
                )
            }
            cards.forEachIndexed { index, card ->
                val isFirst = index == 0
                val isLast = index == cards.lastIndex
                val shape = RoundedCornerShape(
                    topStart = if (isFirst) PickChooseCardCornerLarge else PickChooseCardCornerSmall,
                    topEnd = if (isFirst) PickChooseCardCornerLarge else PickChooseCardCornerSmall,
                    bottomStart = if (isLast) PickChooseCardCornerLarge else PickChooseCardCornerSmall,
                    bottomEnd = if (isLast) PickChooseCardCornerLarge else PickChooseCardCornerSmall
                )
                Card(
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = containerColor),
                    // The whole card toggles add/remove now, not just its trailing button (the
                    // button stays only as a visual affordance of which way tapping will go), and
                    // a long-press opens the same full-screen card viewer study sessions use.
                    modifier = Modifier.fillMaxWidth().combinedClickable(
                        onClick = { onToggle(card) },
                        onLongClick = { onLongPress(card) }
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = dimensions.paddingMedium, vertical = dimensions.paddingSmall),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Front text + tags share one scrollable row instead of stacking, so a
                        // long front/tag combination scrolls horizontally in place instead of
                        // wrapping or growing the card's height; the toggle button stays pinned
                        // outside this scrollable area.
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                        ) {
                            Text(card.front, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                            card.tags.forEach { tagName ->
                                val def = tagLookup[tagName]
                                TagChip(text = tagName, colorHex = def?.color ?: "#9E9E9E")
                            }
                        }
                        Spacer(Modifier.width(dimensions.spacingSmall))
                        IconButton(onClick = { onToggle(card) }) {
                            Icon(
                                if (isSelected) Icons.Default.Remove else Icons.Default.Add,
                                contentDescription = getText(if (isSelected) R.string.card_remove else R.string.card_add)
                            )
                        }
                    }
                }
            }
        }
    }
}
