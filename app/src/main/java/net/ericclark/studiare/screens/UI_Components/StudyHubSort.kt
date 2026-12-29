package net.ericclark.studiare.screens.UI_Components
import net.ericclark.studiare.*
import net.ericclark.studiare.R

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.*
import net.ericclark.studiare.screens.*
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.data.Direction
import net.ericclark.studiare.components.getText
import androidx.compose.ui.input.key.key

/** How many of a crossword's words are fully filled in correctly — shared by [SessionTile]'s progress text/bar and [sessionProgressFraction]. */
internal fun completedCrosswordWordCount(session: ActiveSession): Int {
    if (session.mode != SessionMode.CROSSWORD) return 0
    return session.crosswordWords.count { word ->
        word.word.indices.all { i ->
            val x = if (word.isAcross) word.startX + i else word.startX
            val y = if (word.isAcross) word.startY else word.startY + i
            session.crosswordUserInputs["$x,$y"] == word.word[i].toString()
        }
    }
}

/**
 * Total pairs matched across completed rounds (`currentCardIndex`) plus the active round
 * (`matchedPairs`, which clears on each round advance) — shared by [sessionProgressFraction] and
 * [SessionTile]'s progress text so Matching progress never resets between rounds.
 */
internal fun matchingMatchedPairCount(session: ActiveSession): Int =
    (session.currentCardIndex + session.matchedPairs.distinct().size).coerceIn(0, session.totalCards)

/** A session's completion fraction (0f-1f), per-mode — the same math as [SessionTile]'s progress bar, reused as the sort key for [SessionTileSortMode.PROGRESS]. */
internal fun sessionProgressFraction(session: ActiveSession): Float = when (session.mode) {
    SessionMode.MEMORY -> if (session.totalCards > 0) session.matchedPairs.distinct().size.coerceIn(0, session.totalCards).toFloat() / session.totalCards else 0f
    SessionMode.MATCHING -> if (session.totalCards > 0) matchingMatchedPairCount(session).toFloat() / session.totalCards else 0f
    SessionMode.CROSSWORD -> if (session.crosswordWords.isNotEmpty()) completedCrosswordWordCount(session).toFloat() / session.crosswordWords.size else 0f
    SessionMode.WORD_SEARCH -> if (session.wordSearchWords.isNotEmpty()) session.wordSearchFoundWordIds.size.toFloat() / session.wordSearchWords.size else 0f
    else -> if (session.totalCards > 0) session.currentCardIndex.coerceIn(0, session.totalCards).toFloat() / session.totalCards else 0f
}

/** Orders session tiles against each other within a mode group (or a flattened merge of groups). */
internal fun sortedTiles(sessions: List<ActiveSession>, mode: SessionTileSortMode, direction: Direction): List<ActiveSession> {
    val comparator: Comparator<ActiveSession> = when (mode) {
        SessionTileSortMode.LAST_ACCESSED -> compareBy { it.lastAccessed }
        SessionTileSortMode.DATE_CREATED -> compareBy { it.createdAt }
        SessionTileSortMode.PROGRESS -> compareBy { sessionProgressFraction(it) }
    }
    val ordered = sessions.sortedWith(comparator)
    val directed = if (direction == Direction.DESC) ordered.reversed() else ordered
    // Pinned sessions always float to the top, ahead of every other sort rule - stable sort, so
    // each pinned/unpinned group keeps the relative order it already has from the mode/direction above.
    return directed.sortedByDescending { it.isPinned }
}

/** Orders the outer category rows. */
internal fun sortedCategories(
    categories: List<StudyCategory>,
    mode: GroupSortMode,
    direction: Direction,
    sessionsByCategory: Map<StudyCategory, List<ActiveSession>>,
    context: android.content.Context
): List<StudyCategory> {
    val comparator: Comparator<StudyCategory> = when (mode) {
        GroupSortMode.ALPHABETICAL -> compareBy { it.asString(context) }
        GroupSortMode.MOST_RECENT -> compareBy { sessionsByCategory[it]?.maxOfOrNull { s -> s.lastAccessed } ?: 0L }
        GroupSortMode.SESSION_COUNT -> compareBy { sessionsByCategory[it]?.size ?: 0 }
    }
    val ordered = categories.sortedWith(comparator)
    return if (direction == Direction.DESC) ordered.reversed() else ordered
}

/** Orders the mode-section rows within a category. */
internal fun sortedSections(
    sectionsIn: List<SessionSection>,
    mode: GroupSortMode,
    direction: Direction,
    groupedSessions: Map<String, List<ActiveSession>>
): List<SessionSection> {
    val comparator: Comparator<SessionSection> = when (mode) {
        GroupSortMode.ALPHABETICAL -> compareBy { it.title }
        GroupSortMode.MOST_RECENT -> compareBy { groupedSessions[it.key]?.maxOfOrNull { s -> s.lastAccessed } ?: 0L }
        GroupSortMode.SESSION_COUNT -> compareBy { groupedSessions[it.key]?.size ?: 0 }
    }
    val ordered = sectionsIn.sortedWith(comparator)
    return if (direction == Direction.DESC) ordered.reversed() else ordered
}

/** Serializes the Custom Mode Order dialog's per-category key lists for storage - see [parseModeOrder]. */
internal fun modeOrderToStoredString(order: Map<StudyCategory, List<String>>): String =
    order.entries.joinToString("|") { (category, keys) -> "${category.name}:${keys.joinToString(",")}" }

/**
 * Parses the stored Custom Mode Order string back into a full per-category list of [SessionSection.key]s,
 * one list per category present in [sections]. Falls back to alphabetical-by-title (the dialog's
 * documented default) for any category with nothing stored yet, drops any stale key that no longer
 * matches a real section (e.g. after an app update removes one), and slots any section missing from a
 * stored list (e.g. one added in a later app version) in alphabetically by title among whatever's
 * already there - not always at the end, since an otherwise-untouched (still-alphabetical) stored
 * list should stay fully alphabetical once the gap is patched, rather than jumping its new entry to
 * the back. Storing [SessionSection.key] rather than the localized [SessionSection.title] is what
 * keeps a saved order intact across a locale change.
 */
internal fun parseModeOrder(stored: String?, sections: List<SessionSection>): Map<StudyCategory, List<String>> {
    val titleByKey = sections.associate { it.key to it.title }
    val alphabeticalDefaults = sections.groupBy { it.category }.mapValues { (_, list) -> list.sortedBy { it.title }.map { it.key } }
    val storedByCategory = stored?.takeIf { it.isNotBlank() }?.split("|")?.mapNotNull { entry ->
        val sep = entry.indexOf(":")
        if (sep < 0) return@mapNotNull null
        val category = runCatching { StudyCategory.valueOf(entry.substring(0, sep)) }.getOrNull() ?: return@mapNotNull null
        category to entry.substring(sep + 1).split(",").filter { it.isNotBlank() }
    }?.toMap().orEmpty()

    return alphabeticalDefaults.mapValues { (category, defaultKeys) ->
        val storedKeys = storedByCategory[category] ?: return@mapValues defaultKeys
        val valid = storedKeys.filter { it in defaultKeys }.toMutableList()
        val missing = defaultKeys.filter { it !in valid }
        for (key in missing) {
            val title = titleByKey[key].orEmpty()
            val insertAt = valid.indexOfFirst { (titleByKey[it].orEmpty()) > title }.let { if (it < 0) valid.size else it }
            valid.add(insertAt, key)
        }
        valid
    }
}

/**
 * The Study Hub's in-depth sort/customization controls — the Sort tab's body in both the
 * standalone Study Hub side sheet and [DecksScreen]'s merged Options sheet. Covers all three
 * nesting levels of the populated grid view: whether categories/modes get their own collapsible
 * header at all (`groupBy*`), preset position, custom orders, and how categories, modes, and
 * session tiles are each ordered. Every change applies immediately with live preview; Reset
 * reverts all Study Hub sort/grouping preferences back to defaults immediately.
 */
@Composable
internal fun SessionSortContent(
    viewModel: FlashcardViewModel,
    sections: List<SessionSection>
) {
    val dimensions = LocalStudiareDimensions.current
    val groupByCategory by viewModel.groupByCategory.collectAsState()
    val groupByMode by viewModel.groupByMode.collectAsState()
    val categorySortMode by viewModel.categorySortMode.collectAsState()
    val categorySortDirection by viewModel.categorySortDirection.collectAsState()
    val modeSortMode by viewModel.modeSortMode.collectAsState()
    val modeSortDirection by viewModel.modeSortDirection.collectAsState()
    val tileSortMode by viewModel.sessionTileSortMode.collectAsState()
    val tileSortDirection by viewModel.sessionTileSortDirection.collectAsState()
    val useCustomCategoryOrder by viewModel.useCustomCategoryOrder.collectAsState()
    val customCategoryOrder by viewModel.customCategoryOrder.collectAsState()
    val presetPosition by viewModel.presetPosition.collectAsState()
    val useCustomModeOrder by viewModel.useCustomModeOrder.collectAsState()
    val customModeOrderRaw by viewModel.customModeOrderRaw.collectAsState()
    val customModeOrder = remember(customModeOrderRaw, sections) { parseModeOrder(customModeOrderRaw, sections) }
    var modeOrderCategory by remember { mutableStateOf(StudyCategory.DEFAULT_ORDER.first()) }
    val sectionsByKey = remember(sections) { sections.associateBy { it.key } }

    fun resetToDefaults() {
        viewModel.setGroupByCategory(true)
        viewModel.setGroupByMode(true)
        viewModel.setCategorySortMode(GroupSortMode.MOST_RECENT)
        viewModel.setCategorySortDirection(Direction.DESC)
        viewModel.setModeSortMode(GroupSortMode.MOST_RECENT)
        viewModel.setModeSortDirection(Direction.DESC)
        viewModel.setSessionTileSortMode(SessionTileSortMode.LAST_ACCESSED)
        viewModel.setSessionTileSortDirection(Direction.DESC)
        viewModel.setUseCustomCategoryOrder(false)
        viewModel.setCustomCategoryOrder(StudyCategory.DEFAULT_ORDER)
        viewModel.setPresetPosition(PresetPosition.FIRST)
        viewModel.setUseCustomModeOrder(false)
        viewModel.setCustomModeOrder(modeOrderToStoredString(parseModeOrder(null, sections)))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Every section lives in this one scrollable Column - including Preset
        // Position/Custom Category Order, which used to sit above it as fixed, unscrollable
        // content and could squeeze the rest of the sections down to zero height on short
        // screens (or whenever Custom Category Order's reorder list was expanded), leaving
        // Categories/Modes/Sessions unreachable.
        Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            SideSheetSection(
                title = getText(R.string.sort_section_preset_position),
                description = getText(R.string.sort_section_preset_position_desc)
            ) {
                ConnectedButtonGroup(
                    items = listOf(PresetPosition.HIDE, PresetPosition.FIRST, PresetPosition.LAST),
                    selected = presetPosition,
                    onSelected = { viewModel.setPresetPosition(it) },
                    labelFor = { it.asString() },
                    modifier = Modifier.fillMaxWidth(),
                    equalWidth = false
                )
            }
            SideSheetSection(
                title = getText(R.string.sort_section_custom_category_order),
                description = getText(R.string.sort_section_custom_category_order_desc)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(getText(R.string.use_custom_category_order_label), modifier = Modifier.weight(1f))
                    StudiareSwitch(
                        checked = useCustomCategoryOrder,
                        onCheckedChange = { viewModel.setUseCustomCategoryOrder(it) }
                    )
                }
                if (useCustomCategoryOrder) {
                    ReorderableList(
                        items = customCategoryOrder,
                        onReorder = { viewModel.setCustomCategoryOrder(it) },
                        key = { it }
                    ) { category ->
                        Text(category.asString(), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            SideSheetSection(
                title = getText(R.string.sort_section_custom_mode_order),
                description = getText(R.string.sort_section_custom_mode_order_desc)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(getText(R.string.use_custom_mode_order_label), modifier = Modifier.weight(1f))
                    StudiareSwitch(
                        checked = useCustomModeOrder,
                        onCheckedChange = { viewModel.setUseCustomModeOrder(it) }
                    )
                }
                if (useCustomModeOrder) {
                    // Same "pick a chip, edit the list below it" shape as Settings' Mode
                    // Defaults category/mode chip rows.
                    TypedChipRow(
                        items = StudyCategory.DEFAULT_ORDER,
                        selected = modeOrderCategory,
                        labelFor = { it.asString() },
                        onSelected = { modeOrderCategory = it }
                    )
                    val orderedSections = customModeOrder[modeOrderCategory].orEmpty().mapNotNull { sectionsByKey[it] }
                    ReorderableList(
                        items = orderedSections,
                        onReorder = { newOrder ->
                            val updated = customModeOrder + (modeOrderCategory to newOrder.map { it.key })
                            viewModel.setCustomModeOrder(modeOrderToStoredString(updated))
                        },
                        key = { it.key }
                    ) { section ->
                        Text(section.title, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            SideSheetSection(
                title = getText(R.string.sort_section_categories),
                description = getText(R.string.sort_section_categories_desc)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(getText(R.string.group_by_category_label), modifier = Modifier.weight(1f))
                    StudiareSwitch(
                        checked = groupByCategory,
                        onCheckedChange = { viewModel.setGroupByCategory(it) }
                    )
                }
                GroupSortRow(
                    mode = categorySortMode,
                    onModeChange = { viewModel.setCategorySortMode(it) },
                    direction = categorySortDirection,
                    onDirectionChange = { viewModel.setCategorySortDirection(it) }
                )
            }
            SideSheetSection(
                title = getText(R.string.sort_section_modes),
                description = getText(R.string.sort_section_modes_desc)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(getText(R.string.group_by_mode_label), modifier = Modifier.weight(1f))
                    StudiareSwitch(
                        checked = groupByMode,
                        onCheckedChange = { viewModel.setGroupByMode(it) }
                    )
                }
                GroupSortRow(
                    mode = modeSortMode,
                    onModeChange = { viewModel.setModeSortMode(it) },
                    direction = modeSortDirection,
                    onDirectionChange = { viewModel.setModeSortDirection(it) }
                )
            }
            // No divider here - the content's own HorizontalDivider right below the
            // scrollable content already separates the last section from the Reset button row.
            SideSheetSection(
                title = getText(R.string.sort_section_cards),
                description = getText(R.string.sort_section_cards_desc),
                showDivider = false
            ) {
                TileSortRow(
                    mode = tileSortMode,
                    onModeChange = { viewModel.setSessionTileSortMode(it) },
                    direction = tileSortDirection,
                    onDirectionChange = { viewModel.setSessionTileSortDirection(it) }
                )
            }
        }

        Spacer(Modifier.height(dimensions.spacingMedium))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(dimensions.spacingMedium))

        // Pinned to the bottom below the scrollable content — all edits apply live, and Reset
        // restores every Study Hub sort/grouping preference back to defaults immediately.
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            TextButton(onClick = { resetToDefaults() }) { Text(getText(R.string.reset)) }
        }
    }
}

@Composable
internal fun GroupSortRow(
    mode: GroupSortMode, onModeChange: (GroupSortMode) -> Unit,
    direction: Direction, onDirectionChange: (Direction) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    Column {
        // Filter chips, same checkmark-chip look as Create Study Session's Category/Mode chips
        // (CreateStudySessionDialog.kt) - this is the single-select group being matched to that
        // style, not the ascending/descending toggle below it.
        TypedChipGrid(
            items = GroupSortMode.entries,
            selected = mode,
            labelFor = { it.asString() },
            onSelected = onModeChange,
            showCheckmarkWhenSelected = true
        )
        Spacer(Modifier.height(dimensions.spacingSmall))
        ConnectedButtonGroup(
            items = listOf(Direction.ASC, Direction.DESC),
            selected = direction,
            onSelected = onDirectionChange,
            labelFor = { if (it == Direction.ASC) getText(R.string.ascending) else getText(R.string.descending) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun TileSortRow(
    mode: SessionTileSortMode, onModeChange: (SessionTileSortMode) -> Unit,
    direction: Direction, onDirectionChange: (Direction) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    Column {
        TypedChipGrid(
            items = SessionTileSortMode.entries,
            selected = mode,
            labelFor = { it.asString() },
            onSelected = onModeChange,
            showCheckmarkWhenSelected = true
        )
        Spacer(Modifier.height(dimensions.spacingSmall))
        ConnectedButtonGroup(
            items = listOf(Direction.ASC, Direction.DESC),
            selected = direction,
            onSelected = onDirectionChange,
            labelFor = { if (it == Direction.ASC) getText(R.string.ascending) else getText(R.string.descending) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
