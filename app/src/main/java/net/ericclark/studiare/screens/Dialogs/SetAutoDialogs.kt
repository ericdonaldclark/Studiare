package net.ericclark.studiare.screens.Dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import net.ericclark.studiare.rememberDesktopSafeDialogTopPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import net.ericclark.studiare.*
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.*
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.directionalFormKeyboardNav
import net.ericclark.studiare.screens.UI_Components.stepVerticalListIndex

@Composable
fun AutomaticSetCreatorDialog(
    parentDeck: DeckWithCards,
    availableTags: List<String>,
    allTagDefinitions: List<TagDefinition>,
    onDismiss: () -> Unit,
    onCreate: (config: AutoSetConfig) -> Unit,
    onPickStartCard: (config: AutoSetConfig) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    // --- State ---
    var setMode by rememberSaveable { mutableStateOf(AutoSetCreationMode.ONE) }

    // Configuration
    var numSets by rememberSaveable { mutableIntStateOf(3) }
    var maxCardsPerSet by rememberSaveable { mutableIntStateOf(25) }

    // Selection State
    var selectionMode by rememberSaveable { mutableStateOf(SelectionMode.ANY) }
    var selectedTags by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val selectedDifficulties = remember {
        mutableStateListOf(*DifficultySetting.entries.map { it.value }.toTypedArray())
    }
    var excludeKnown by rememberSaveable { mutableStateOf(true) }

    // Alphabet State
    var alphabetStart by rememberSaveable { mutableStateOf("A") }
    var alphabetEnd by rememberSaveable { mutableStateOf("Z") }
    var filterSide by rememberSaveable { mutableStateOf(CardSide.FRONT) }

    // Card Order Range State
    val totalCards = parentDeck.cards.size
    var cardOrderStart by rememberSaveable { mutableIntStateOf(1) }
    var cardOrderEnd by rememberSaveable { mutableIntStateOf(if (totalCards > 0) totalCards else 1) }

    // Time Filter State
    var timeValue by rememberSaveable { mutableIntStateOf(7) }
    var timeUnit by rememberSaveable { mutableStateOf(TimeUnit.DAYS) }
    var filterType by rememberSaveable { mutableStateOf(FilterType.EXCLUDE) }

    // Score & Review Count State
    val maxDeckReviews = remember(parentDeck) { parentDeck.cards.maxOfOrNull { it.reviewedCount } ?: 0 }
    var reviewThreshold by rememberSaveable { mutableIntStateOf(0) }
    var reviewDirection by rememberSaveable { mutableStateOf(Direction.ASC) }

    var scoreThreshold by rememberSaveable { mutableIntStateOf(0) }
    var scoreDirection by rememberSaveable { mutableStateOf(Direction.ASC) }

    // Sorting
    var sortMode by rememberSaveable { mutableStateOf(SortMode.RANDOM) }
    var sortDirection by rememberSaveable { mutableStateOf(Direction.ASC) }
    var sortSide by rememberSaveable { mutableStateOf(CardSide.FRONT) }

    // Expansion States
    var selectionExpanded by rememberSaveable { mutableStateOf(false) }
    var sortExpanded by rememberSaveable { mutableStateOf(false) }
    var sizeExpanded by rememberSaveable { mutableStateOf(true) }

    // --- Dynamic Pool Calculation ---
    val availableCardsCount = remember(
        parentDeck, selectionMode, selectedTags, selectedDifficulties.toList(),
        excludeKnown, alphabetStart, alphabetEnd, filterSide, cardOrderStart, cardOrderEnd,
        timeValue, timeUnit, filterType,
        reviewThreshold, reviewDirection, scoreThreshold, scoreDirection
    ) {
        var pool = parentDeck.cards
        if (excludeKnown) pool = pool.filter { !it.isKnown }

        val timeMultiplier = when (timeUnit) {
            TimeUnit.DAYS -> 24 * 60 * 60 * 1000L
            TimeUnit.WEEKS -> 7 * 24 * 60 * 60 * 1000L
            TimeUnit.MONTHS -> 30 * 24 * 60 * 60 * 1000L
            TimeUnit.YEARS -> 365 * 24 * 60 * 60 * 1000L
        }
        val cutoffTime = System.currentTimeMillis() - (timeValue * timeMultiplier)

        pool = when (selectionMode) {
            SelectionMode.DIFFICULTY -> pool.filter { it.difficulty.value in selectedDifficulties }
            SelectionMode.TAGS -> pool.filter { card -> card.tags.any { it in selectedTags } }
            SelectionMode.ALPHABET -> {
                val start = alphabetStart.uppercase()
                val end = alphabetEnd.uppercase()
                pool.filter { card ->
                    val text = if (filterSide == CardSide.FRONT) card.front else card.back
                    val firstChar = text.trim().uppercase(java.util.Locale.getDefault()).firstOrNull()?.toString()
                    firstChar != null && firstChar >= start && firstChar <= end
                }
            }
            SelectionMode.CARD_ORDER -> {
                val s = (cardOrderStart - 1).coerceAtLeast(0)
                val e = (cardOrderEnd - 1).coerceAtMost(parentDeck.cards.size - 1)
                if (s <= e && parentDeck.cards.isNotEmpty()) {
                    val allowedIds = parentDeck.cards.slice(s..e).map { it.id }.toSet()
                    pool.filter { it.id in allowedIds }
                } else {
                    emptyList()
                }
            }
            SelectionMode.REVIEW_DATE -> {
                if (filterType == FilterType.INCLUDE) pool.filter { it.reviewedAt != null && it.reviewedAt >= cutoffTime }
                else pool.filter { it.reviewedAt == null || it.reviewedAt < cutoffTime }
            }
            SelectionMode.INCORRECT_DATE -> {
                if (filterType == FilterType.INCLUDE) pool.filter { card -> card.incorrectAttempts.maxOrNull()?.let { last -> last >= cutoffTime } == true }
                else pool.filter { card -> card.incorrectAttempts.isEmpty() || card.incorrectAttempts.maxOrNull()!! < cutoffTime }
            }
            SelectionMode.REVIEW_COUNT -> {
                if (reviewDirection == Direction.DESC) pool.filter { it.reviewedCount <= reviewThreshold }
                else pool.filter { it.reviewedCount >= reviewThreshold }
            }
            SelectionMode.SCORE -> {
                val getScore: (Card) -> Float = { card ->
                    val total = card.gradedAttempts.size
                    if (total == 0) 0f else (total - card.incorrectAttempts.size).toFloat() / total
                }
                val threshold = scoreThreshold.toFloat() / 100f
                if (scoreDirection == Direction.DESC) pool.filter { getScore(it) <= threshold }
                else pool.filter { getScore(it) >= threshold }
            }
            else -> pool
        }
        pool.size
    }

    // Helper to gather current config
    val currentConfig = AutoSetConfig(
        mode = setMode,
        numSets = numSets,
        maxCardsPerSet = maxCardsPerSet,
        selectionMode = selectionMode,
        selectedTags = selectedTags,
        selectedDifficulties = selectedDifficulties.toList(),
        excludeKnown = excludeKnown,
        sortMode = sortMode,
        sortDirection = sortDirection,
        sortSide = sortSide,
        alphabetStart = alphabetStart,
        alphabetEnd = alphabetEnd,
        filterSide = filterSide,
        cardOrderStart = cardOrderStart,
        cardOrderEnd = cardOrderEnd,
        timeValue = timeValue,
        timeUnit = timeUnit,
        filterType = filterType,
        reviewCountThreshold = reviewThreshold,
        reviewCountDirection = reviewDirection,
        scoreThreshold = scoreThreshold,
        scoreDirection = scoreDirection
    )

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
            modifier = Modifier
                .fillMaxHeight(0.9f)
                .widthIn(min = 280.dp, max = 560.dp)
                .directionalFormKeyboardNav(
                    autoFocusOnMount = true,
                    onPreviewKey = { event ->
                        if (event.type != KeyEventType.KeyDown) return@directionalFormKeyboardNav false
                        val isMod = event.isCtrlPressed || event.isMetaPressed
                        when {
                            event.key == Key.Escape -> { EscapeKeyGuard.suppressNextKeyUp = true; onDismiss(); true }
                            isMod && (event.key == Key.Enter || event.key == Key.NumPadEnter) -> {
                                if (availableCardsCount > 0) onCreate(currentConfig)
                                true
                            }
                            else -> false
                        }
                    }
                ),
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Column(modifier = Modifier.padding(dimensions.paddingMedium)) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = getText(R.string.filter_and_sort),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(dimensions.spacingMedium))

                // 1. Top Slider Section
                TopSliderDialogSection(
                    options = AutoSetCreationMode.entries.map { it.asString() }, // <--- Pass specific options
                    selectedMode = setMode.asString(),
                    onModeChange = { setMode = it.toAutoSetCreationMode() }
                )
                Spacer(Modifier.height(dimensions.spacingMedium))

                // 2. Selection Mode Section
                val selectionState =
                    SelectionSectionState(
                        selectionMode = selectionMode,
                        selectedTags = selectedTags,
                        selectedDifficulties = selectedDifficulties,
                        excludeKnown = excludeKnown,
                        alphabetStart = alphabetStart,
                        alphabetEnd = alphabetEnd,
                        filterSide = filterSide,
                        cardOrderStart = cardOrderStart,
                        cardOrderEnd = cardOrderEnd,
                        timeValue = timeValue,
                        timeUnit = timeUnit,
                        filterType = filterType,
                        reviewThreshold = reviewThreshold,
                        reviewDirection = reviewDirection,
                        scoreThreshold = scoreThreshold,
                        scoreDirection = scoreDirection,
                        availableTags = availableTags,
                        allTagDefinitions = allTagDefinitions,
                        availableCardsCount = availableCardsCount,
                        totalCards = totalCards,
                        maxDeckReviews = maxDeckReviews
                    )

                val selectionActions =
                    SelectionSectionActions(
                        onModeChange = { selectionMode = it },
                        onTagsChange = { selectedTags = it },
                        onDifficultiesChange = { diffs ->
                            selectedDifficulties.clear()
                            selectedDifficulties.addAll(diffs)
                        },
                        onExcludeKnownChange = { excludeKnown = it },
                        onAlphabetStartChange = { alphabetStart = it },
                        onAlphabetEndChange = { alphabetEnd = it },
                        onFilterSideChange = { filterSide = it },
                        onCardOrderStartChange = { cardOrderStart = it },
                        onCardOrderEndChange = { cardOrderEnd = it },
                        onTimeValueChange = { timeValue = it },
                        onTimeUnitChange = { timeUnit = it },
                        onFilterTypeChange = { filterType = it },
                        onReviewThresholdChange = { reviewThreshold = it },
                        onReviewDirectionChange = { reviewDirection = it },
                        onScoreThresholdChange = { scoreThreshold = it },
                        onScoreDirectionChange = { scoreDirection = it }
                    )

                SelectionModeDialogSection(
                    state = selectionState,
                    actions = selectionActions,
                    isExpanded = selectionExpanded,
                    onToggleExpand = { selectionExpanded = !selectionExpanded },
                    alphabetical = true
                )

                // 3. Sort Mode Section
                SortModeDialogSection(
                    sortMode = sortMode,
                    onSortModeChange = { sortMode = it },
                    sortDirection = sortDirection,
                    onSortDirectionChange = { sortDirection = it },
                    sortSide = sortSide,
                    onSortSideChange = { sortSide = it },
                    sortExpanded = sortExpanded,
                    onToggleExpand = { sortExpanded = !sortExpanded },
                    alphabetical = true
                )

                // 4. Quantities Section
                SetQuantitiesDialogSection(
                    setMode = setMode,
                    numSets = numSets,
                    onNumSetsChange = { numSets = it },
                    maxCardsPerSet = maxCardsPerSet,
                    onMaxCardsPerSetChange = { maxCardsPerSet = it },
                    sizeExpanded = sizeExpanded,
                    onToggleExpand = { sizeExpanded = !sizeExpanded },
                    availableCardsCount = availableCardsCount
                )

                Spacer(Modifier.height(dimensions.spacingLarge))

                // Pick Starting Card Button
                val pickInteractionSource = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = { onPickStartCard(currentConfig) },
                    interactionSource = pickInteractionSource,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSquish(pickInteractionSource, 0.95f)
                        .let { m -> if (availableCardsCount > 0) m.withShortcut(Key.P, "P") { onPickStartCard(currentConfig) } else m },
                    enabled = availableCardsCount > 0,
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) {
                    Text(getText(R.string.pick_starting_card))
                }

            }

            // Pinned footer, same layout as the create study session dialog.
            Spacer(Modifier.height(dimensions.spacingSmall))
            val createInteractionSource = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                    modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                ) {
                    Text(getText(R.string.cancel))
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = { onCreate(currentConfig) },
                    interactionSource = createInteractionSource,
                    modifier = Modifier
                        .pressSquish(createInteractionSource, 0.95f)
                        .let { m -> if (availableCardsCount > 0) m.withCtrlShortcut(Key.Enter, "Ctrl+↵", aliasKeys = listOf(Key.NumPadEnter)) { onCreate(currentConfig) } else m },
                    enabled = availableCardsCount > 0,
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) {
                    Text(getText(R.string.create_sets))
                }
            }
            }
        }
        }
    }
}

// Matches SettingsComponents.kt's private InfoGroupCornerLarge/Small exactly, for the same
// "About phone"-style joined-card look: only the group's outer top/bottom edge gets the large
// radius, every other corner (including each row's own opposite edge) stays small.
private val CardRangeCornerLarge = 24.dp
private val CardRangeCornerSmall = 4.dp

@Composable
fun CardRangeSelectionDialog(
    sortedCards: List<Card>,
    viewModel: FlashcardViewModel,
    onDismiss: () -> Unit,
    onConfirm: (startCardId: String) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    var selectedStartCardId by rememberSaveable { mutableStateOf<String?>(null) }
    val rangeListState = rememberLazyListState()
    val rangeFocusRequester = remember { FocusRequester() }
    val reducedMotion = LocalReducedMotion.current
    LaunchedEffect(Unit) { runCatching { rangeFocusRequester.requestFocus() } }
    LaunchedEffect(selectedStartCardId, sortedCards) {
        val targetId = selectedStartCardId ?: return@LaunchedEffect
        val idx = sortedCards.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            val isVisible = rangeListState.layoutInfo.visibleItemsInfo.any { it.index == idx }
            if (!isVisible) {
                if (reducedMotion) rangeListState.scrollToItem(idx) else rangeListState.animateScrollToItem(idx)
            }
        }
    }

    AnimatedDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // See rememberDesktopSafeDialogTopPadding's doc comment: a centered Scaffold capped at a
        // fraction of the full window height can otherwise poke up under the desktop chrome.
        Box(
            modifier = Modifier.fillMaxSize().padding(top = rememberDesktopSafeDialogTopPadding()),
            contentAlignment = Alignment.Center
        ) {
        Scaffold(
            modifier = Modifier
                .widthIn(min = 280.dp, max = 560.dp)
                .fillMaxHeight(0.9f)
                .focusRequester(rangeFocusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Escape -> { EscapeKeyGuard.suppressNextKeyUp = true; onDismiss(); true }
                        Key.DirectionDown -> {
                            val curIdx = selectedStartCardId?.let { id -> sortedCards.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
                            stepVerticalListIndex(curIdx, TileNavDirection.DOWN, sortedCards.size, rangeListState.firstVisibleItemIndex)
                                ?.let { selectedStartCardId = sortedCards[it].id }
                            true
                        }
                        Key.DirectionUp -> {
                            val curIdx = selectedStartCardId?.let { id -> sortedCards.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
                            stepVerticalListIndex(curIdx, TileNavDirection.UP, sortedCards.size, rangeListState.firstVisibleItemIndex)
                                ?.let { selectedStartCardId = sortedCards[it].id }
                            true
                        }
                        Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                            selectedStartCardId?.let(onConfirm)
                            true
                        }
                        else -> false
                    }
                },
            topBar = {
                CustomTopAppBar(
                    viewModel = viewModel,
                    screenId = ShortcutScreen.OTHER,
                    title = {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(getText(R.string.select_starting_card))
                        }
                    },
                    navigationIcon = {}, // Empty to help with centering
                    actions = {
                        TooltipIconButton(
                            description = getText(R.string.close_capitalized),
                            onClick = onDismiss,
                            modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = getText(R.string.close_capitalized))
                        }
                    }
                )
            },
            bottomBar = {
                Surface(
                    shadowElevation = dimensions.cardElevation,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Button(
                        onClick = { selectedStartCardId?.let { onConfirm(it) } },
                        enabled = selectedStartCardId != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimensions.paddingMedium)
                            .let { m ->
                                if (selectedStartCardId != null) m.withCtrlShortcut(Key.Enter, "Ctrl+↵", aliasKeys = listOf(Key.NumPadEnter)) { selectedStartCardId?.let(onConfirm) } else m
                            },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Text(getText(R.string.confirm))
                    }
                }
            }
        ) { padding ->
            Column(modifier = Modifier.padding(padding).padding(dimensions.paddingMedium)) {
                Text(getText(R.string.select_start_card_desc),
                    style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(dimensions.spacingMedium))
                // Settings' "About phone"-style joined card group (InfoCardGroup/InfoCardRow in
                // SettingsComponents.kt): each row its own Card with a small 2dp gap, only the
                // list's outer top/bottom edge getting the large corner radius, instead of one
                // bordered box of zebra-striped rows.
                LazyColumn(state = rangeListState, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    itemsIndexed(sortedCards, key = { _, card -> card.id }) { index, card ->
                        val isSelected = card.id == selectedStartCardId
                        val isFirst = index == 0
                        val isLast = index == sortedCards.lastIndex
                        val shape = RoundedCornerShape(
                            topStart = if (isFirst) CardRangeCornerLarge else CardRangeCornerSmall,
                            topEnd = if (isFirst) CardRangeCornerLarge else CardRangeCornerSmall,
                            bottomStart = if (isLast) CardRangeCornerLarge else CardRangeCornerSmall,
                            bottomEnd = if (isLast) CardRangeCornerLarge else CardRangeCornerSmall
                        )
                        val interactionSource = remember { MutableInteractionSource() }
                        Card(
                            shape = shape,
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
                                )
                                .pressSquish(interactionSource, 0.95f)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = LocalIndication.current
                                ) { selectedStartCardId = card.id }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = dimensions.paddingMedium, vertical = dimensions.paddingSmall),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    card.front,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else LocalContentColor.current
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
fun SetQuantitiesDialogSection(
    setMode: AutoSetCreationMode,
    numSets: Int, onNumSetsChange: (Int) -> Unit,
    maxCardsPerSet: Int, onMaxCardsPerSetChange: (Int) -> Unit,
    sizeExpanded: Boolean, onToggleExpand: () -> Unit,
    availableCardsCount: Int
) {
    val dimensions = LocalStudiareDimensions.current
    DialogSection(
        title = getText(R.string.set_size),
        subtitle = if (setMode == AutoSetCreationMode.MULTIPLE) stringResource(R.string.sets_of_cards_format, numSets, maxCardsPerSet) else stringResource(R.string.max_cards_format, maxCardsPerSet),
        isExpanded = sizeExpanded,
        onToggle = { onToggleExpand() }
    ) {
        Column {
            // --- Dynamic Limit Calculations ---
            val maxCardsLimit = max(1, availableCardsCount).toFloat()
            val maxSetsLimit = if (maxCardsPerSet > 0) {
                kotlin.math.ceil(availableCardsCount.toDouble() / maxCardsPerSet).toFloat()
            } else 2f

            // Ensure valid state
            LaunchedEffect(maxCardsLimit) {
                if (maxCardsPerSet > maxCardsLimit) onMaxCardsPerSetChange(maxCardsLimit.toInt())
            }
            LaunchedEffect(maxSetsLimit) {
                if (numSets > maxSetsLimit) onNumSetsChange(maxSetsLimit.toInt().coerceAtLeast(2))
            }

            if (setMode == AutoSetCreationMode.MULTIPLE) {
                Text(stringResource(R.string.number_of_sets_format, numSets))
                val safeMaxSets = maxSetsLimit.coerceAtLeast(2f)
                Slider(
                    value = numSets.toFloat().coerceIn(2f, safeMaxSets),
                    onValueChange = { onNumSetsChange(it.roundToInt()) },
                    valueRange = 2f..safeMaxSets,
                    steps = (safeMaxSets.toInt() - 2 - 1).coerceAtLeast(0)
                )
                PresetChips(current = numSets, max = safeMaxSets.toInt(), min = 2, onSelect = onNumSetsChange)
            }

            CountPicker(
                label = if (setMode == AutoSetCreationMode.ONE) stringResource(R.string.cards_in_set_format, maxCardsPerSet) else stringResource(R.string.cards_per_set_format, maxCardsPerSet),
                value = maxCardsPerSet,
                max = availableCardsCount,
                onValueChange = onMaxCardsPerSetChange
            )

            // Estimation
            val totalCardsUsed = if (setMode == AutoSetCreationMode.ONE) maxCardsPerSet
            else if (setMode == AutoSetCreationMode.MULTIPLE) numSets * maxCardsPerSet
            else availableCardsCount
            val estimatedSets = if (setMode == AutoSetCreationMode.ONE) 1
            else if (setMode == AutoSetCreationMode.MULTIPLE) numSets
            else kotlin.math.ceil(availableCardsCount.toDouble() / maxCardsPerSet).toInt()

            Text(
                stringResource(R.string.result_sets_estimation, estimatedSets, min(totalCardsUsed, availableCardsCount)),
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = dimensions.paddingSmall)
            )
        }
    }
}
