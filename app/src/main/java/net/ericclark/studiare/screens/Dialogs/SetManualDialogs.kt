package net.ericclark.studiare.screens.Dialogs

import net.ericclark.studiare.rememberDesktopSafeDialogTopPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import net.ericclark.studiare.*
import net.ericclark.studiare.R
import net.ericclark.studiare.components.FloatingFilterOverlay
import net.ericclark.studiare.components.TagChip
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import net.ericclark.studiare.screens.UI_Components.PickChooseFocusTarget
import net.ericclark.studiare.screens.UI_Components.PickChooseNavResult
import net.ericclark.studiare.screens.UI_Components.PickChoosePane
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.stepCyclicTabIndex
import net.ericclark.studiare.screens.UI_Components.stepPickChooseNav
import net.ericclark.studiare.ui.theme.*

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
    val canSave = setName.isNotBlank() && selectedCards.isNotEmpty()
    val onSave: () -> Unit = {
        if (canSave) {
            viewModel.createSet(parentDeck.deck.id, setName, selectedCards.map { it.id })
            onDismiss()
        }
    }

    ManualSetDialogShell(
        title = getText(R.string.pick_and_choose),
        setName = setName,
        onSetNameChange = { setName = it },
        parentDeckCards = parentDeck.cards,
        selectedCards = selectedCards,
        allTags = allTags,
        isWide = windowWidthSizeClass != WindowWidthSizeClass.Compact,
        autoFocusNameField = true,
        canSave = canSave,
        onSave = onSave,
        onDismiss = onDismiss
    ) {
        Spacer(Modifier.height(dimensions.spacingMedium))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
            ) { Text(getText(R.string.cancel)) }
            Spacer(Modifier.width(dimensions.spacingSmall))
            Button(
                onClick = onSave,
                enabled = canSave,
                shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                modifier = Modifier.withCtrlShortcut(Key.S, "Ctrl+S", aliasKeys = listOf(Key.Enter, Key.NumPadEnter)) { onSave() }
            ) {
                Text(getText(R.string.save_set))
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
    val canSave = setName.isNotBlank() && selectedCards.isNotEmpty()
    val onSave: () -> Unit = {
        if (canSave) {
            viewModel.updateSet(setForEditing.deck.id, setName, selectedCards.map { it.id })
            onDismiss()
        }
    }
    val onOpenFullEditor: () -> Unit = {
        onDismiss()
        navController.navigate("deckEditor?deckId=${setForEditing.deck.id}")
    }

    ManualSetDialogShell(
        title = getText(R.string.set_edit),
        setName = setName,
        onSetNameChange = { setName = it },
        parentDeckCards = parentDeck.cards,
        selectedCards = selectedCards,
        allTags = allTags,
        isWide = windowWidthSizeClass != WindowWidthSizeClass.Compact,
        autoFocusNameField = false,
        canSave = canSave,
        onSave = onSave,
        onDismiss = onDismiss
    ) {
        Spacer(Modifier.height(dimensions.spacingMedium))
        if (windowWidthSizeClass != WindowWidthSizeClass.Compact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenFullEditor,
                    modifier = Modifier.withShortcut(Key.E, "E") { onOpenFullEditor() },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(getText(R.string.full_editor))
                }

                Row {
                    TextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) { Text(getText(R.string.cancel)) }
                    Spacer(Modifier.width(dimensions.spacingSmall))
                    Button(
                        onClick = onSave,
                        enabled = canSave,
                        modifier = Modifier.withCtrlShortcut(Key.S, "Ctrl+S", aliasKeys = listOf(Key.Enter, Key.NumPadEnter)) { onSave() },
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
                    onClick = onOpenFullEditor,
                    modifier = Modifier.fillMaxWidth().withShortcut(Key.E, "E") { onOpenFullEditor() },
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
                    TextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) { Text(getText(R.string.cancel)) }
                    Spacer(Modifier.width(dimensions.spacingSmall))
                    Button(
                        onClick = onSave,
                        enabled = canSave,
                        modifier = Modifier.withCtrlShortcut(Key.S, "Ctrl+S", aliasKeys = listOf(Key.Enter, Key.NumPadEnter)) { onSave() },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Text(getText(R.string.save_changes))
                    }
                }
            }
        }
    }
}

/**
 * Shared Pick & Choose dialog shell with 2D keyboard navigation across the Set Name field,
 * Sort/Filter controls, and Available/Selected card lists:
 * - `Down` / `Enter` / `Esc` leaves the Set Name field into the card lists.
 * - `Up` / `Down` walks cards with a `3.dp` primary outline + auto-scroll (`Up` at the top row
 *   returns to the Set Name field).
 * - `Left` / `Right` switches between Available and Selected columns on wide screens.
 * - `Enter` / `Space` moves the focused card between Available and Selected.
 * - `V` previews the focused card; `F` opens Filter; `[` / `]` cycles Sort mode; `Ctrl + Enter`
 *   or `Ctrl + S` saves.
 */
@Composable
private fun ManualSetDialogShell(
    title: String,
    setName: String,
    onSetNameChange: (String) -> Unit,
    parentDeckCards: List<Card>,
    selectedCards: SnapshotStateList<Card>,
    allTags: List<TagDefinition>,
    isWide: Boolean,
    autoFocusNameField: Boolean,
    canSave: Boolean,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    footer: @Composable () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val tagLookup = remember(allTags) { allTags.associateBy { it.name } }
    val focusManager = LocalFocusManager.current
    val nameFocusRequester = remember { FocusRequester() }
    val listFocusRequester = remember { FocusRequester() }
    var nameFieldHasFocus by remember { mutableStateOf(false) }

    var sortMode by remember { mutableStateOf(DeckSortMode.A_TO_Z) }
    var sortDropdownExpanded by remember { mutableStateOf(false) }
    var filterOverlayVisible by remember { mutableStateOf(false) }
    var filterText by remember { mutableStateOf("") }
    val selectedTagNames = remember { mutableStateListOf<String>() }
    var selectedDifficulty by remember { mutableStateOf<Int?>(null) }
    val selectedKnownStates = remember { mutableStateListOf<Boolean>() }
    var cardToPreview by remember { mutableStateOf<Card?>(null) }
    var focusTarget by remember { mutableStateOf<PickChooseFocusTarget?>(null) }
    val sortRowState = rememberLazyListState()
    val reducedMotion = LocalReducedMotion.current
    val sortModes = remember { DeckSortMode.entries }
    val sortChipCount = if (isWide) sortModes.size else 1
    val activeSortIndex = if (isWide) sortModes.indexOf(sortMode).coerceAtLeast(0) else 0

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

    // Keep card focus clamped when cards move between Available and Selected or filters change.
    LaunchedEffect(available.size, selected.size) {
        val current = focusTarget as? PickChooseFocusTarget.CardItem ?: return@LaunchedEffect
        val curSize = if (current.pane == PickChoosePane.AVAILABLE) available.size else selected.size
        focusTarget = when {
            curSize > 0 -> current.copy(index = current.index.coerceIn(0, curSize - 1))
            current.pane == PickChoosePane.AVAILABLE && selected.isNotEmpty() -> PickChooseFocusTarget.CardItem(PickChoosePane.SELECTED, 0)
            current.pane == PickChoosePane.SELECTED && available.isNotEmpty() -> PickChooseFocusTarget.CardItem(PickChoosePane.AVAILABLE, 0)
            else -> PickChooseFocusTarget.SortChip(activeSortIndex)
        }
    }

    // Auto-scroll the horizontal sort-chip row when stepping through sort chips with Left/Right.
    LaunchedEffect(focusTarget, isWide) {
        if (!isWide) return@LaunchedEffect
        val sortChip = focusTarget as? PickChooseFocusTarget.SortChip ?: return@LaunchedEffect
        if (sortChip.index in sortModes.indices) {
            val isVisible = sortRowState.layoutInfo.visibleItemsInfo.any { it.index == sortChip.index }
            if (!isVisible) {
                if (reducedMotion) sortRowState.scrollToItem(sortChip.index)
                else sortRowState.animateScrollToItem(sortChip.index)
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching {
            if (autoFocusNameField) nameFocusRequester.requestFocus() else listFocusRequester.requestFocus()
        }
    }

    val leaveNameFieldToToolbar: (Boolean) -> Unit = { focusToolbar ->
        focusManager.clearFocus()
        runCatching { listFocusRequester.requestFocus() }
        if (focusToolbar) {
            focusTarget = PickChooseFocusTarget.SortChip(activeSortIndex)
        }
    }

    val focusedCardFocus = focusTarget as? PickChooseFocusTarget.CardItem
    val focusedCard: Card? = focusedCardFocus?.let { f ->
        if (f.pane == PickChoosePane.AVAILABLE) available.getOrNull(f.index)
        else selected.getOrNull(f.index)
    }

    fun applyNavStep(direction: TileNavDirection) {
        when (val result = stepPickChooseNav(focusTarget, direction, sortChipCount, activeSortIndex, available.size, selected.size, isWide)) {
            is PickChooseNavResult.MoveTo -> focusTarget = result.target
            PickChooseNavResult.FocusNameField -> {
                focusTarget = null
                runCatching { nameFocusRequester.requestFocus() }
            }
        }
    }

    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // See rememberDesktopSafeDialogTopPadding's doc comment: a centered Card capped at a
        // fraction of the full window height can otherwise poke up under the desktop chrome.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = rememberDesktopSafeDialogTopPadding())
                .clearKeyboardFocusOnPointerDown { focusTarget = null }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val isMod = event.isCtrlPressed || event.isMetaPressed

                    if (isMod && (event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.S)) {
                        if (canSave) onSave()
                        return@onPreviewKeyEvent true
                    }

                    if (event.key == Key.Escape) {
                        EscapeKeyGuard.suppressNextKeyUp = true
                        when {
                            cardToPreview != null -> cardToPreview = null
                            filterOverlayVisible -> filterOverlayVisible = false
                            sortDropdownExpanded -> sortDropdownExpanded = false
                            nameFieldHasFocus -> leaveNameFieldToToolbar(false)
                            focusTarget != null -> focusTarget = null
                            else -> onDismiss()
                        }
                        return@onPreviewKeyEvent true
                    }

                    if (cardToPreview != null || filterOverlayVisible || sortDropdownExpanded) return@onPreviewKeyEvent false

                    if (nameFieldHasFocus) {
                        if (!isMod && !event.isAltPressed && (event.key == Key.DirectionDown || event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                            leaveNameFieldToToolbar(true)
                            return@onPreviewKeyEvent true
                        }
                        return@onPreviewKeyEvent false
                    }

                    if (isMod || event.isAltPressed) return@onPreviewKeyEvent false

                    when (event.key) {
                        Key.DirectionDown -> { applyNavStep(TileNavDirection.DOWN); true }
                        Key.DirectionUp -> { applyNavStep(TileNavDirection.UP); true }
                        Key.DirectionLeft -> { applyNavStep(TileNavDirection.LEFT); true }
                        Key.DirectionRight -> { applyNavStep(TileNavDirection.RIGHT); true }
                        Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                            when (val t = focusTarget) {
                                is PickChooseFocusTarget.SortChip -> {
                                    if (isWide) {
                                        sortModes.getOrNull(t.index)?.let { sortMode = it }
                                    } else {
                                        sortDropdownExpanded = true
                                    }
                                    true
                                }
                                PickChooseFocusTarget.FilterButton -> {
                                    filterOverlayVisible = true
                                    true
                                }
                                is PickChooseFocusTarget.CardItem -> {
                                    val target = focusedCard
                                    if (target != null) {
                                        if (t.pane == PickChoosePane.AVAILABLE) selectedCards.add(target)
                                        else selectedCards.remove(target)
                                        true
                                    } else false
                                }
                                null -> false
                            }
                        }
                        Key.V -> {
                            val target = focusedCard
                            if (target != null) {
                                cardToPreview = target
                                true
                            } else false
                        }
                        Key.F -> {
                            filterOverlayVisible = true
                            true
                        }
                        Key.LeftBracket -> {
                            stepCyclicTabIndex(sortModes.indexOf(sortMode), -1, sortModes.size)?.let { sortMode = sortModes[it] }
                            true
                        }
                        Key.RightBracket -> {
                            stepCyclicTabIndex(sortModes.indexOf(sortMode), 1, sortModes.size)?.let { sortMode = sortModes[it] }
                            true
                        }
                        else -> false
                    }
                }
                .focusRequester(listFocusRequester)
                .focusable(),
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
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(dimensions.spacingSmall))
                    OutlinedTextField(
                        value = setName,
                        onValueChange = onSetNameChange,
                        label = { Text(getText(R.string.default_set_name)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { leaveNameFieldToToolbar(true) }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(nameFocusRequester)
                            .onFocusChanged { nameFieldHasFocus = it.isFocused },
                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                    )
                    Spacer(Modifier.height(dimensions.spacingMedium))

                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                    ) {
                        if (isWide) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                LazyRow(
                                    state = sortRowState,
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                                ) {
                                    itemsIndexed(sortModes, key = { _, option -> option.name }) { idx, option ->
                                        val isChipFocused = focusTarget == PickChooseFocusTarget.SortChip(idx)
                                        SequencedSelectionChip(
                                            selected = option == sortMode,
                                            onClick = { sortMode = option },
                                            modifier = if (isChipFocused) {
                                                Modifier.border(3.dp, MaterialTheme.colorScheme.primary, FilterChipDefaults.shape)
                                            } else Modifier,
                                            label = { Text(option.asString(), maxLines = 1, softWrap = false) }
                                        )
                                    }
                                }
                                Spacer(Modifier.width(dimensions.spacingSmall))
                                BadgedBox(badge = { if (activeFilterCount > 0) Badge { Text("$activeFilterCount") } }) {
                                    FilledTonalIconButton(
                                        onClick = { filterOverlayVisible = true },
                                        modifier = Modifier
                                            .then(
                                                if (focusTarget == PickChooseFocusTarget.FilterButton) {
                                                    Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                } else Modifier
                                            )
                                            .withShortcut(Key.F, "F") { filterOverlayVisible = true }
                                    ) {
                                        Icon(Icons.Default.FilterList, contentDescription = getText(R.string.filter))
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
                            ) {
                                PickChooseColumn(
                                    title = "${getText(R.string.available)} (${available.size})",
                                    cards = available,
                                    tagLookup = tagLookup,
                                    focusedIndex = if (focusedCardFocus?.pane == PickChoosePane.AVAILABLE) focusedCardFocus.index else null,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    isSelected = false,
                                    onToggle = { card -> selectedCards.add(card) },
                                    onLongPress = { card -> cardToPreview = card }
                                )
                                PickChooseColumn(
                                    title = "${getText(R.string.selected_label)} (${selected.size})",
                                    cards = selected,
                                    tagLookup = tagLookup,
                                    focusedIndex = if (focusedCardFocus?.pane == PickChoosePane.SELECTED) focusedCardFocus.index else null,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    isSelected = true,
                                    onToggle = { card -> selectedCards.remove(card) },
                                    onLongPress = { card -> cardToPreview = card }
                                )
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                PickChooseSortDropdown(
                                    sortMode = sortMode,
                                    onSortModeChange = { sortMode = it },
                                    expanded = sortDropdownExpanded,
                                    onExpandedChange = { sortDropdownExpanded = it },
                                    isKeyboardFocused = focusTarget == PickChooseFocusTarget.SortChip(0),
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(dimensions.spacingSmall))
                                BadgedBox(badge = { if (activeFilterCount > 0) Badge { Text("$activeFilterCount") } }) {
                                    FilledTonalIconButton(
                                        onClick = { filterOverlayVisible = true },
                                        modifier = Modifier
                                            .then(
                                                if (focusTarget == PickChooseFocusTarget.FilterButton) {
                                                    Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                } else Modifier
                                            )
                                            .withShortcut(Key.F, "F") { filterOverlayVisible = true }
                                    ) {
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
                                    focusedIndex = if (focusedCardFocus?.pane == PickChoosePane.SELECTED) focusedCardFocus.index else null,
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
                                    focusedIndex = if (focusedCardFocus?.pane == PickChoosePane.AVAILABLE) focusedCardFocus.index else null,
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    isSelected = false,
                                    onToggle = { card -> selectedCards.add(card) },
                                    onLongPress = { card -> cardToPreview = card }
                                )
                            }
                        }
                    }

                    footer()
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
private fun PickChooseSortDropdown(
    sortMode: DeckSortMode,
    onSortModeChange: (DeckSortMode) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    isKeyboardFocused: Boolean,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current

    val fieldShape = RoundedCornerShape(dimensions.cornerRadiusMedium)
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .then(
                    if (isKeyboardFocused) {
                        Modifier.border(3.dp, MaterialTheme.colorScheme.primary, fieldShape)
                    } else Modifier
                )
        ) {
            OutlinedTextField(
                value = sortMode.asString(),
                onValueChange = {},
                readOnly = true,
                label = { Text(getText(R.string.sort)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                textStyle = MaterialTheme.typography.bodyLarge,
                singleLine = true,
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusGroup()
                    .focusProperties {
                        canFocus = false
                        onEnter = { cancelFocusChange() }
                    }
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            DeckSortMode.entries.forEach { option ->
                val isSelected = option == sortMode
                DropdownMenuItem(
                    text = { Text(option.asString()) },
                    onClick = { onSortModeChange(option); onExpandedChange(false) },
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
    focusedIndex: Int?,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    isSelected: Boolean,
    onToggle: (Card) -> Unit,
    onLongPress: (Card) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val listState = rememberLazyListState()
    val reducedMotion = LocalReducedMotion.current

    LaunchedEffect(focusedIndex, cards.size) {
        val idx = focusedIndex ?: return@LaunchedEffect
        if (idx in cards.indices) {
            val isVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == idx }
            if (!isVisible) {
                if (reducedMotion) listState.scrollToItem(idx) else listState.animateScrollToItem(idx)
            }
        }
    }

    Column(modifier = modifier) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = dimensions.spacingSmall))
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            // A 2dp gap instead of spacingSmall, same as InfoCardGroup, so the stack of cards
            // reads as one continuous rounded group rather than fully separate cards.
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (cards.isEmpty()) {
                item(key = "empty") {
                    Text(
                        getText(R.string.no_cards_match_filters),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(dimensions.paddingSmall)
                    )
                }
            } else {
                itemsIndexed(cards, key = { _, card -> card.id }) { index, card ->
                    val isFirst = index == 0
                    val isLast = index == cards.lastIndex
                    val isFocused = focusedIndex == index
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isFocused) {
                                    Modifier
                                        .border(3.dp, MaterialTheme.colorScheme.primary, shape)
                                        .withShortcut(Key.V, "V") { onLongPress(card) }
                                } else Modifier
                            )
                            .combinedClickable(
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
                            IconButton(
                                onClick = { onToggle(card) },
                                modifier = if (isFocused) Modifier.withShortcut(Key.Enter, "↵") { onToggle(card) } else Modifier
                            ) {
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
}
