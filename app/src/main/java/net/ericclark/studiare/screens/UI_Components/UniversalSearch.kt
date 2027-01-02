package net.ericclark.studiare.screens.UI_Components

import android.os.Build
import android.view.KeyEvent as AndroidKeyEvent
import android.view.Window
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.ericclark.studiare.*
import net.ericclark.studiare.R
import net.ericclark.studiare.components.MaterialSymbol
import net.ericclark.studiare.components.MaterialSymbols
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import net.ericclark.studiare.screens.Dialogs.studyRouteFor
import net.ericclark.studiare.search.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

/** Secondary quick actions available on highlighted Universal Search / Command Palette rows. */
enum class SearchQuickActionId {
    STUDY_HUB,
    EDIT,
    NEW_SESSION,
    TOGGLE_PIN,
    RESTART_SESSION,
    CUSTOMIZE_PRESET
}

data class SearchQuickAction(
    val id: SearchQuickActionId,
    val key: Key,
    val keyLabel: String,
    val label: String,
    val icon: ImageVector
)

/** Compact-width entry point — sits immediately to the left of whatever side-sheet button is
 * passed alongside it in [net.ericclark.studiare.CustomTopAppBar]'s `sheetButton` slot, since both
 * move together to whichever edge [net.ericclark.studiare.LocalSideSheetOnLeft] picks. */
@Composable
fun UniversalSearchIcon(onClick: () -> Unit, modifier: Modifier = Modifier) {
    TooltipIconButton(description = getText(R.string.universal_search), onClick = onClick, modifier = modifier) {
        Icon(Icons.Default.Search, contentDescription = getText(R.string.universal_search))
    }
}

/** Expanded-width entry point — a small, non-expanding docked bar; tapping/focusing it opens the
 * same [UniversalSearchOverlay] command palette rather than expanding in place. Placed in the app
 * bar's trailing actions area, ahead of the side-sheet button. */
@Composable
fun UniversalSearchBar(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val dimensions = LocalStudiareDimensions.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .widthIn(min = 160.dp, max = 240.dp)
            .height(36.dp)
            .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = getText(R.string.universal_search),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            getText(R.string.universal_search),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** Builds every currently-searchable user item in the app (decks, sets, cards, active sessions,
 * pinned presets, tags, templates) as flat [SearchCandidate]s. */
@Composable
fun rememberSearchCandidates(viewModel: FlashcardViewModel): List<SearchCandidate> {
    val allDecksWithCards by viewModel.allDecks.observeAsState(emptyList())
    val activeSessions by viewModel.activeSessions.collectAsState()
    val presets by viewModel.presets.collectAsState()
    val tags by viewModel.tags.collectAsState()
    val templateSets by viewModel.templateSets.collectAsState()
    val isDebug = BuildConfig.DEBUG
    val context = LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current

    return remember(allDecksWithCards, activeSessions, presets, tags, templateSets, isDebug, context, configuration) {
        fun text(resId: Int) = net.ericclark.studiare.components.getText(context, resId)
        val homeLabel = text(R.string.home)
        val pinnedLabel = text(R.string.pinned)
        val recentsLabel = text(R.string.recents)
        val settingsLabel = text(R.string.settings)
        val tagsTemplatesLabel = text(R.string.tags_and_templates)
        val nameFieldLabel = text(R.string.search_field_name)
        val descFieldLabel = text(R.string.search_field_description)
        val frontFieldLabel = text(R.string.front)
        val backFieldLabel = text(R.string.back)
        val tagsFieldLabel = text(R.string.tags_section_title)
        val cardLabel = text(R.string.search_type_card)
        val tagFieldLabel = text(R.string.search_field_tag)
        val templateFieldLabel = text(R.string.search_field_template)
        val modeFieldLabel = text(R.string.mode)
        val categoryFieldLabel = text(R.string.category)

        val allDecks = allDecksWithCards.map { it.deck }
        val decksById = allDecks.associateBy { it.id }
        val directChildSetCount = allDecks.groupingBy { it.parentDeckId }.eachCount()

        fun navigationPathFor(deck: Deck): List<String> {
            val chain = mutableListOf(deck)
            var current = deck
            while (current.parentDeckId != null) {
                val parent = decksById[current.parentDeckId] ?: break
                chain.add(0, parent)
                current = parent
            }
            return listOf(homeLabel) + chain.map { it.name }
        }

        val candidates = mutableListOf<SearchCandidate>()

        allDecksWithCards.forEach { deckWithCards ->
            val deck = deckWithCards.deck
            val setCount = directChildSetCount[deck.id] ?: 0
            val cardCount = deckWithCards.cards.size
            val deckSubtitle = buildString {
                if (setCount > 0) {
                    append("$setCount ${if (setCount == 1) "Set" else "Sets"} · ")
                }
                append("$cardCount ${if (cardCount == 1) "Card" else "Cards"}")
            }
            candidates += SearchCandidate(
                type = if (deck.parentDeckId == null) SearchResultType.DECK else SearchResultType.SET,
                id = deck.id,
                name = deck.name,
                fields = listOfNotNull(
                    SearchField(nameFieldLabel, deck.name),
                    deck.description.takeIf { it.isNotBlank() }?.let { SearchField(descFieldLabel, it) }
                ),
                navigationPath = navigationPathFor(deck),
                subtitle = deckSubtitle,
                isPinned = deck.isPinned
            )
            deckWithCards.cards.forEach { card ->
                val cardFields = mutableListOf<SearchField>()
                if (card.front.isNotBlank()) cardFields += SearchField(frontFieldLabel, card.front)
                if (card.back.isNotBlank()) cardFields += SearchField(backFieldLabel, card.back)
                card.frontNotes.forEach { if (it.content.isNotBlank()) cardFields += SearchField(it.name, it.content) }
                card.backNotes.forEach { if (it.content.isNotBlank()) cardFields += SearchField(it.name, it.content) }
                card.tags.forEach { cardFields += SearchField(tagsFieldLabel, it) }
                val cardSubtitle = if (card.front.isNotBlank() && card.back.isNotBlank()) {
                    "$backFieldLabel: ${card.back}"
                } else ""
                candidates += SearchCandidate(
                    // "<deckId>:<cardId>" — carries the owning deck along so navigating to it
                    // doesn't need to re-derive it from Deck.cardIds, which isn't always kept
                    // perfectly in sync with the card's own ownerDeckId.
                    type = SearchResultType.CARD,
                    id = "${deck.id}:${card.id}",
                    name = card.front.ifBlank { card.back.ifBlank { cardLabel } },
                    fields = cardFields,
                    navigationPath = navigationPathFor(deck) + cardLabel,
                    subtitle = cardSubtitle,
                    isPinned = card.isPinned
                )
            }
        }

        // Active study sessions (most recently accessed first)
        activeSessions.sortedByDescending { it.lastAccessed }.forEach { session ->
            val deckName = decksById[session.deckId]?.name ?: return@forEach
            val modeName = text(session.mode.labelResId)
            val categoryName = text(session.startedCategory.labelResId)
            val displayName = session.name?.takeIf { it.isNotBlank() } ?: "$deckName · $modeName"
            val progressText = if (session.totalCards > 0) {
                "${session.currentCardIndex.coerceAtMost(session.totalCards)} / ${session.totalCards} cards"
            } else ""
            val subtitle = buildString {
                append(categoryName)
                if (session.name?.isNotBlank() == true) append(" · $modeName")
                if (progressText.isNotEmpty()) append(" · $progressText")
                if (session.timedSessionEnabled) append(" · Timed")
            }
            candidates += SearchCandidate(
                type = SearchResultType.SESSION,
                id = session.id,
                name = displayName,
                fields = listOfNotNull(
                    SearchField(nameFieldLabel, displayName),
                    SearchField(text(R.string.search_type_deck), deckName),
                    SearchField(modeFieldLabel, modeName),
                    SearchField(categoryFieldLabel, categoryName)
                ),
                navigationPath = listOf(recentsLabel, deckName),
                subtitle = subtitle,
                isPinned = session.isPinned
            )
        }

        // Pinned session presets
        presets.forEach { preset ->
            val deckName = decksById[preset.deckId]?.name ?: return@forEach
            val modeName = text(preset.sessionMode.labelResId)
            val categoryName = text(preset.startedCategory.labelResId)
            val displayName = preset.name?.takeIf { it.isNotBlank() } ?: "$categoryName · $modeName"
            val subtitle = buildString {
                append(deckName)
                if (preset.name?.isNotBlank() == true) append(" · $categoryName · $modeName")
            }
            candidates += SearchCandidate(
                type = SearchResultType.PRESET,
                id = preset.id,
                name = displayName,
                fields = listOf(
                    SearchField(nameFieldLabel, displayName),
                    SearchField(text(R.string.search_type_deck), deckName),
                    SearchField(modeFieldLabel, modeName),
                    SearchField(categoryFieldLabel, categoryName)
                ),
                navigationPath = listOf(pinnedLabel, deckName),
                subtitle = subtitle,
                isPinned = true
            )
        }

        tags.forEach { tag ->
            candidates += SearchCandidate(
                type = SearchResultType.TAG,
                id = tag.id,
                name = tag.name,
                fields = listOf(SearchField(tagFieldLabel, tag.name)),
                navigationPath = listOf(settingsLabel, tagsTemplatesLabel, tag.name)
            )
        }
        templateSets.forEach { template ->
            candidates += SearchCandidate(
                type = SearchResultType.TEMPLATE,
                id = template.id,
                name = template.name,
                fields = listOf(SearchField(templateFieldLabel, template.name)),
                navigationPath = listOf(settingsLabel, tagsTemplatesLabel, template.name)
            )
        }

        candidates
    }
}

/** Live app-wide commands surfaced in Universal Search / Command Palette (filtered immediately
 * when the user types `.` or picks the Commands chip). */
@Composable
fun rememberCommandSearchCandidates(viewModel: FlashcardViewModel): List<SearchCandidate> {
    val deckViewMode by viewModel.deckViewMode.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val useSystemTheme by viewModel.useSystemTheme.collectAsState()
    val sideSheetOnLeft by viewModel.sideSheetOnLeft.collectAsState()
    val systemIsDark = isSystemInDarkTheme()
    val isCurrentlyDark = if (useSystemTheme) systemIsDark else themeMode == ThemeMode.DARK
    val context = LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current

    return remember(deckViewMode, isCurrentlyDark, sideSheetOnLeft, context, configuration) {
        fun text(resId: Int) = net.ericclark.studiare.components.getText(context, resId)
        val cmdLabel = text(R.string.search_type_command)
        val descLabel = text(R.string.search_field_description)

        fun cmd(id: String, name: String, subtitle: String, keywords: String, category: String) =
            SearchCandidate(
                type = SearchResultType.COMMAND,
                id = id,
                name = name,
                fields = listOf(
                    SearchField(cmdLabel, name),
                    SearchField(descLabel, "$subtitle $keywords")
                ),
                navigationPath = listOf(cmdLabel, category),
                subtitle = subtitle
            )

        val switchViewName = if (deckViewMode == 1) "Switch Home to Tiles View" else "Switch Home to Tree View"
        val toggleThemeName = if (isCurrentlyDark) "Switch to Light Theme" else "Switch to Dark Theme"
        val toggleSheetName = if (sideSheetOnLeft) "Move Side Sheet to Right" else "Move Side Sheet to Left"

        listOf(
            cmd("cmd:create_deck", "Create New Deck", "Open the deck editor for a new deck", "new add deck create", "Create"),
            cmd("cmd:switch_home_view", switchViewName, "Toggle between Deck Tiles grid and Hierarchy Tree", "tiles tree layout view toggle", "View"),
            cmd("cmd:toggle_theme", toggleThemeName, "Toggle between Light and Dark color schemes", "dark light theme appearance color", "Appearance"),
            cmd("cmd:toggle_side_sheet_edge", toggleSheetName, "Move docked and modal side sheets to the opposite edge", "side sheet panel dock left right", "Layout"),
            cmd("cmd:manage_collections", "Manage Collections", "Create, rename, or organize deck collections", "collections folders groups", "Organize"),
            cmd("cmd:manage_tags", "Manage Tags", "Create, edit, or delete card tags", "tags labels", "Organize"),
            cmd("cmd:manage_templates", "Manage Templates", "Create or edit reusable card field templates", "templates fields layouts", "Organize"),
            cmd("cmd:export_decks", "Export Decks", "Export decks to JSON, CSV, or Anki format", "export backup anki csv json", "Data"),
            cmd("cmd:keyboard_shortcuts", "Show Keyboard Shortcuts", "View all keyboard shortcuts (Ctrl+/)", "shortcuts hotkeys keybindings keyboard", "Help"),
            cmd("cmd:studiare_guide", "Open Studiare Guide", "Browse interactive help topics and tips", "guide tutorial help manual", "Help"),
            cmd("cmd:quick_setup", "Open Quick Setup", "Re-run initial layout and keyboard setup", "setup onboarding wizard quick", "Help"),
            cmd("cmd:go_home", "Go to Home", "Return to Decks screen (Ctrl+1)", "home decks navigate", "Navigation"),
            cmd("cmd:go_pinned", "Go to Pinned", "Open pinned presets, sessions, decks & cards (Ctrl+2)", "pinned navigate", "Navigation"),
            cmd("cmd:go_recents", "Go to Recent Sessions", "Open recently studied sessions (Ctrl+3)", "recents history sessions", "Navigation"),
            cmd("cmd:go_settings", "Go to Settings", "Open app settings (Ctrl+, / Ctrl+4)", "settings preferences options", "Navigation")
        )
    }
}

/** Resolves [SettingsSearchRegistry] (string resources) and [TutorialSearchRegistry] into
 * candidates — kept separate from [rememberSearchCandidates] since almost nothing it reads changes
 * at runtime (except [SettingsSearchEntry.desktopWidthOnly] via [net.ericclark.studiare.LocalIsDesktopWidth]
 * and locale/configuration changes), but both lists are merged by the caller before matching. */
@Composable
fun rememberStaticSearchCandidates(): List<SearchCandidate> {
    val isDebug = BuildConfig.DEBUG
    val context = LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    // Mirrors the exact same gate the stopwatch display-frequency Settings row uses for its own
    // visibility, so a row search can't find that it can't actually open right now never shows up
    // here either.
    val isDesktopWidth = LocalIsDesktopWidth.current
    return remember(isDebug, isDesktopWidth, context, configuration) {
        fun text(resId: Int) = net.ericclark.studiare.components.getText(context, resId)
        val settingsRootLabel = text(R.string.settings)
        val settingFieldLabel = text(R.string.search_field_setting)
        val optionsFieldLabel = text(R.string.search_field_options)
        val descFieldLabel = text(R.string.search_field_description)
        val topicFieldLabel = text(R.string.search_field_topic)
        val guideTitleLabel = text(R.string.studiare_guide_title)
        val conceptsHeaderLabel = text(R.string.guide_search_concepts_header)
        val exploreHeaderLabel = text(R.string.guide_explore_title)

        val settings = SettingsSearchRegistry
            .filter { !it.debugOnly || isDebug }
            .filter { !it.desktopWidthOnly || isDesktopWidth }
            .map { entry ->
                val label = text(entry.labelResId)
                val optionNames = entry.optionResIds.map { text(it) }.distinct().joinToString(", ")
                val desc = entry.descriptionResId?.let { text(it) }.orEmpty()
                val fields = buildList {
                    add(SearchField(settingFieldLabel, label))
                    if (optionNames.isNotBlank()) add(SearchField(optionsFieldLabel, optionNames))
                    if (desc.isNotBlank()) add(SearchField(descFieldLabel, desc))
                }
                SearchCandidate(
                    type = SearchResultType.SETTING,
                    id = "${entry.categoryId}:${entry.subCategoryId}:${entry.labelResId}",
                    name = label,
                    fields = fields,
                    navigationPath = listOfNotNull(
                        settingsRootLabel,
                        text(entry.categoryTitleResId),
                        entry.subCategoryTitleResId?.let { text(it) }
                    ),
                    subtitle = if (optionNames.isNotBlank()) "$optionsFieldLabel: $optionNames" else desc
                )
            }
        val tutorial = TutorialSearchRegistry.map { entry ->
            val title = text(entry.titleResId)
            val combinedBody = entry.bodyResIds.joinToString(" ") { text(it) }
            SearchCandidate(
                type = SearchResultType.TUTORIAL,
                id = entry.topicId,
                name = title,
                fields = listOf(
                    SearchField(topicFieldLabel, title),
                    SearchField(descFieldLabel, combinedBody)
                ),
                navigationPath = listOf(
                    guideTitleLabel,
                    if (entry.isCoreConcept) conceptsHeaderLabel else exploreHeaderLabel,
                    title
                ),
                subtitle = combinedBody
            )
        }
        settings + tutorial
    }
}

private sealed class PaletteVisibleRow {
    data class RecentItem(val candidate: SearchCandidate) : PaletteVisibleRow()
    data class RecentQuery(val query: String) : PaletteVisibleRow()
    data class Result(val result: SearchResult) : PaletteVisibleRow()
}

private fun quickActionsFor(
    type: SearchResultType,
    isPinned: Boolean,
    enabled: Boolean
): List<SearchQuickAction> {
    if (!enabled) return emptyList()
    return when (type) {
        SearchResultType.DECK, SearchResultType.SET -> listOf(
            SearchQuickAction(SearchQuickActionId.STUDY_HUB, Key.S, "S", "Study", Icons.Default.PlayArrow),
            SearchQuickAction(SearchQuickActionId.EDIT, Key.E, "E", "Edit", Icons.Default.Edit),
            SearchQuickAction(SearchQuickActionId.NEW_SESSION, Key.N, "N", "New Session", Icons.Default.Add),
            SearchQuickAction(SearchQuickActionId.TOGGLE_PIN, Key.P, "P", if (isPinned) "Unpin" else "Pin", Icons.Rounded.PushPin)
        )
        SearchResultType.CARD -> listOf(
            SearchQuickAction(SearchQuickActionId.TOGGLE_PIN, Key.P, "P", if (isPinned) "Unpin" else "Pin", Icons.Rounded.PushPin)
        )
        SearchResultType.SESSION -> listOf(
            SearchQuickAction(SearchQuickActionId.RESTART_SESSION, Key.R, "R", "Restart", Icons.Default.Refresh),
            SearchQuickAction(SearchQuickActionId.STUDY_HUB, Key.S, "S", "Study Hub", Icons.Default.FolderOpen)
        )
        SearchResultType.PRESET -> listOf(
            SearchQuickAction(SearchQuickActionId.CUSTOMIZE_PRESET, Key.E, "E", "Customize", Icons.Default.Tune)
        )
        else -> emptyList()
    }
}

private fun primaryActionLabelFor(type: SearchResultType): String = when (type) {
    SearchResultType.DECK -> "Go to Deck on Home"
    SearchResultType.SET -> "Go to Set on Home"
    SearchResultType.CARD -> "Open in Editor"
    SearchResultType.SESSION -> "Resume Session"
    SearchResultType.PRESET -> "Start Session"
    SearchResultType.COMMAND -> "Run Command"
    SearchResultType.SETTING -> "Open Setting"
    SearchResultType.TAG -> "Open Tag"
    SearchResultType.TEMPLATE -> "Open Template"
    SearchResultType.TUTORIAL -> "Open Guide"
}

private fun iconForSearchType(type: SearchResultType): ImageVector = when (type) {
    SearchResultType.COMMAND -> Icons.Default.Terminal
    SearchResultType.DECK -> Icons.Default.Style
    SearchResultType.SET -> Icons.Default.Folder
    SearchResultType.CARD -> Icons.Default.Description
    SearchResultType.SESSION -> Icons.Default.PlayCircleOutline
    SearchResultType.PRESET -> Icons.Rounded.PushPin
    SearchResultType.TAG -> Icons.Default.Tag
    SearchResultType.TEMPLATE -> Icons.Default.DashboardCustomize
    SearchResultType.SETTING -> Icons.Default.Settings
    SearchResultType.TUTORIAL -> Icons.AutoMirrored.Filled.HelpOutline
}

@Composable
private fun filterChipLabel(filter: SearchFilterCategory): String = getText(
    when (filter) {
        SearchFilterCategory.ALL -> R.string.search_filter_all
        SearchFilterCategory.COMMANDS -> R.string.search_filter_commands
        SearchFilterCategory.DECKS_SETS -> R.string.search_filter_decks_sets
        SearchFilterCategory.CARDS -> R.string.search_filter_cards
        SearchFilterCategory.SESSIONS -> R.string.search_filter_sessions
        SearchFilterCategory.SETTINGS -> R.string.search_filter_settings
        SearchFilterCategory.HELP -> R.string.search_filter_help
    }
)

/**
 * Actionable Universal Search / Command Palette:
 * - Floating centered card on desktop/wide screens (`LocalIsDesktopWidth`), full-screen on compact.
 * - Category filter chips with leading checkmark (`Alt + 1–7`), plus `.` shorthand to activate
 *   the Commands chip without Shift (`Backspace` on an empty box resets back to All).
 * - Full keyboard navigation (`↑`/`↓` highlight without leaving the text box, `Enter` executes
 *   primary action, `Alt + S/E/N/P/R` triggers contextual quick actions, Hold `Delete` / `Ctrl+⌫`
 *   clears the query, and `Esc`/`Back` always closes immediately even from inside the text box).
 */
@Composable
fun UniversalSearchOverlay(
    candidates: List<SearchCandidate>,
    recentItems: List<RecentSearchItemKey>,
    onClearRecentItems: () -> Unit,
    onItemSelected: (SearchResult) -> Unit,
    recentSearches: List<String> = emptyList(),
    onClearRecentSearches: (() -> Unit)? = null,
    onSearchCommitted: ((String) -> Unit)? = null,
    onNavigate: (SearchResult) -> Unit,
    onQuickAction: ((SearchResult, SearchQuickActionId) -> Unit)? = null,
    onDismiss: () -> Unit,
    showFilterChips: Boolean = true,
    initialFilter: SearchFilterCategory = SearchFilterCategory.ALL,
    scopeSubtitle: String = getText(R.string.universal_search_scope)
) {
    val dimensions = LocalStudiareDimensions.current
    val isDesktopWidth = LocalIsDesktopWidth.current
    val useFloating = isDesktopWidth

    var query by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(if (showFilterChips) initialFilter else SearchFilterCategory.ALL) }
    var highlightedIndex by remember { mutableIntStateOf(0) }
    var deleteHeldJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val inputFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(query) {
        if (query.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(100)
            debouncedQuery = query
        }
    }

    val effectiveFilter = if (showFilterChips) activeFilter else SearchFilterCategory.ALL
    val isCommandFilter = effectiveFilter == SearchFilterCategory.COMMANDS
    val results = remember(debouncedQuery, candidates, effectiveFilter) {
        searchCandidates(debouncedQuery, candidates, effectiveFilter)
    }
    val resolvedRecentItems = remember(recentItems, candidates) {
        resolveRecentSearchItems(recentItems, candidates)
    }
    val showRecentSearches = recentSearches.isNotEmpty() && onClearRecentSearches != null
    val isBlankDefault = query.isBlank() && effectiveFilter == SearchFilterCategory.ALL

    val navigableRows: List<PaletteVisibleRow> = remember(isBlankDefault, resolvedRecentItems, showRecentSearches, recentSearches, results) {
        if (isBlankDefault) {
            resolvedRecentItems.map { PaletteVisibleRow.RecentItem(it) } +
                if (showRecentSearches) recentSearches.map { PaletteVisibleRow.RecentQuery(it) } else emptyList()
        } else {
            results.map { PaletteVisibleRow.Result(it) }
        }
    }

    LaunchedEffect(navigableRows.size, debouncedQuery, effectiveFilter) {
        highlightedIndex = if (navigableRows.isEmpty()) -1 else 0
    }

    LaunchedEffect(highlightedIndex, navigableRows.size) {
        if (highlightedIndex in navigableRows.indices) {
            val scrollTarget = if (isBlankDefault) {
                var offset = 0
                if (resolvedRecentItems.isNotEmpty()) offset += 1
                if (highlightedIndex >= resolvedRecentItems.size && showRecentSearches) {
                    offset += if (resolvedRecentItems.isNotEmpty()) 2 else 1
                }
                highlightedIndex + offset
            } else {
                highlightedIndex
            }
            val isVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == scrollTarget }
            if (!isVisible) {
                listState.animateScrollToItem(scrollTarget.coerceAtLeast(0))
            }
        }
    }

    val highlightedRow = navigableRows.getOrNull(highlightedIndex)
    val highlightedResult: SearchResult? = when (highlightedRow) {
        is PaletteVisibleRow.RecentItem -> highlightedRow.candidate.toDirectSearchResult()
        is PaletteVisibleRow.Result -> highlightedRow.result
        else -> null
    }

    fun selectResult(result: SearchResult, commitQuery: Boolean = true) {
        if (commitQuery) {
            val q = debouncedQuery.ifBlank { query }
            if (q.isNotBlank()) onSearchCommitted?.invoke(q)
        }
        onItemSelected(result)
        onNavigate(result)
        onDismiss()
    }

    fun runQuickAction(result: SearchResult, actionId: SearchQuickActionId) {
        val handler = onQuickAction ?: return
        onItemSelected(result)
        handler(result, actionId)
        // Pin toggles stay fast/in-place or close — closing matches action execution cleanly.
        onDismiss()
    }

    fun activateRow(row: PaletteVisibleRow) {
        when (row) {
            is PaletteVisibleRow.RecentItem -> selectResult(row.candidate.toDirectSearchResult(), commitQuery = false)
            is PaletteVisibleRow.RecentQuery -> query = row.query
            is PaletteVisibleRow.Result -> selectResult(row.result, commitQuery = true)
        }
    }

    val topPadding = rememberDesktopSafeDialogTopPadding()
    val chipKeys = remember {
        listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven)
    }

    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = useFloating
        ),
        dismissOnScrimClick = useFloating,
        contentAlignment = if (useFloating) Alignment.TopCenter else Alignment.Center,
        scrimColor = if (useFloating) Color.Black.copy(alpha = 0.45f) else null
    ) {
        var dialogHasFocus by remember { mutableStateOf(false) }
        var dismissed by remember { mutableStateOf(false) }
        val dismissOnce = {
            if (!dismissed) {
                dismissed = true
                EscapeKeyGuard.suppressNextKeyUp = true
                onDismiss()
            }
        }
        val containerFocusRequester = remember { FocusRequester() }
        LaunchedEffect(dialogHasFocus) {
            if (!dialogHasFocus) {
                for (attempt in 0 until 6) {
                    if (attempt > 0) delay(40)
                    if (runCatching { inputFocusRequester.requestFocus() }.isSuccess) break
                    runCatching { containerFocusRequester.requestFocus() }
                }
            }
        }

        // Intercept Esc / Back at every Android 14+ Dialog layer so Esc always closes immediately,
        // even while focused inside OutlinedTextField (where IME / predictive-back can otherwise
        // swallow Back when enableOnBackInvokedCallback="true").
        BackHandler(enabled = true) { dismissOnce() }
        val dialogView = LocalView.current
        val dialogWindow = remember(dialogView) {
            var current: Any? = dialogView
            while (current != null) {
                if (current is DialogWindowProvider) return@remember current.window
                current = (current as? android.view.View)?.parent
            }
            null
        }
        DisposableEffect(dialogWindow) {
            val window = dialogWindow
            if (window == null) {
                onDispose {}
            } else {
                val originalCallback = window.callback
                if (originalCallback != null) {
                    window.callback = object : Window.Callback by originalCallback {
                        override fun dispatchKeyEvent(event: AndroidKeyEvent): Boolean {
                            val code = event.keyCode
                            if ((code == AndroidKeyEvent.KEYCODE_ESCAPE || code == AndroidKeyEvent.KEYCODE_BACK) &&
                                !event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed
                            ) {
                                if (event.action == AndroidKeyEvent.ACTION_DOWN || event.action == AndroidKeyEvent.ACTION_UP) {
                                    dismissOnce()
                                }
                                return true
                            }
                            return originalCallback.dispatchKeyEvent(event)
                        }
                    }
                }
                val backCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    OnBackInvokedCallback { dismissOnce() }.also { cb ->
                        window.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                            OnBackInvokedDispatcher.PRIORITY_OVERLAY,
                            cb
                        )
                    }
                } else null
                onDispose {
                    if (originalCallback != null) window.callback = originalCallback
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backCallback != null) {
                        window.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(backCallback)
                    }
                }
            }
        }

        val shellModifier = if (useFloating) {
            Modifier
                .padding(top = topPadding + 48.dp, bottom = 32.dp, start = 24.dp, end = 24.dp)
                .widthIn(min = 360.dp, max = 680.dp)
                .heightIn(min = 240.dp, max = 620.dp)
                .fillMaxWidth()
        } else {
            Modifier.fillMaxSize()
        }

        val handlePaletteKey: (KeyEvent) -> Boolean = keyHandler@{ event ->
            val isMod = event.isCtrlPressed || event.isMetaPressed

            // Hold Delete (~320ms / repeat) or Ctrl+Delete / Ctrl+Backspace clears the entire query.
            if (event.key == Key.Delete || event.key == Key.Backspace) {
                if (event.type == KeyEventType.KeyUp) {
                    deleteHeldJob?.cancel()
                    deleteHeldJob = null
                } else if (event.type == KeyEventType.KeyDown) {
                    if (isMod && query.isNotEmpty()) {
                        deleteHeldJob?.cancel()
                        deleteHeldJob = null
                        query = ""
                        return@keyHandler true
                    }
                    if (event.key == Key.Backspace && !isMod && !event.isAltPressed &&
                        query.isEmpty() && showFilterChips && activeFilter != SearchFilterCategory.ALL
                    ) {
                        activeFilter = SearchFilterCategory.ALL
                        return@keyHandler true
                    }
                    if (event.key == Key.Delete && query.isNotEmpty()) {
                        val repeatCount = (event.nativeKeyEvent as AndroidKeyEvent).repeatCount
                        if (repeatCount >= 1) {
                            deleteHeldJob?.cancel()
                            deleteHeldJob = null
                            query = ""
                            return@keyHandler true
                        }
                        if (deleteHeldJob == null) {
                            deleteHeldJob = coroutineScope.launch {
                                delay(320)
                                query = ""
                                deleteHeldJob = null
                            }
                        }
                        return@keyHandler true
                    }
                }
            }

            if ((event.key == Key.Escape || event.key == Key.Back) && !isMod && !event.isAltPressed) {
                dismissOnce()
                return@keyHandler true
            }

            if (event.type != KeyEventType.KeyDown) return@keyHandler false

            if (event.isAltPressed && (event.key == Key.Backspace || event.key == Key.Delete) && query.isNotEmpty()) {
                query = ""
                return@keyHandler true
            }

            if (event.isAltPressed && !isMod) {
                val activeRes = highlightedResult
                if (activeRes != null && onQuickAction != null) {
                    val matched = quickActionsFor(activeRes.type, activeRes.isPinned, enabled = true)
                        .firstOrNull { it.key == event.key }
                    if (matched != null) {
                        runQuickAction(activeRes, matched.id)
                        return@keyHandler true
                    }
                }
                if (showFilterChips) {
                    val chipIdx = chipKeys.indexOf(event.key)
                    if (chipIdx in SearchFilterCategory.entries.indices) {
                        activeFilter = SearchFilterCategory.entries[chipIdx]
                        return@keyHandler true
                    }
                }
                return@keyHandler false
            }

            if (isMod) return@keyHandler false

            when (event.key) {
                Key.DirectionDown -> {
                    if (navigableRows.isNotEmpty()) {
                        highlightedIndex = (highlightedIndex + 1).coerceAtMost(navigableRows.lastIndex)
                    }
                    true
                }
                Key.DirectionUp -> {
                    if (navigableRows.isNotEmpty()) {
                        highlightedIndex = (highlightedIndex - 1).coerceAtLeast(0)
                    }
                    true
                }
                Key.Enter, Key.NumPadEnter -> {
                    val target = highlightedRow ?: navigableRows.firstOrNull()
                    if (target != null) {
                        activateRow(target)
                        true
                    } else false
                }
                else -> false
            }
        }

        Surface(
            modifier = shellModifier
                .onFocusChanged { dialogHasFocus = it.hasFocus }
                .onPreInterceptKeyBeforeSoftKeyboard(handlePaletteKey)
                .onPreviewKeyEvent(handlePaletteKey)
                .focusRequester(containerFocusRequester)
                .focusable(),
            shape = if (useFloating) RoundedCornerShape(dimensions.cornerRadiusLarge) else RoundedCornerShape(0.dp),
            color = if (useFloating) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
            tonalElevation = if (useFloating) 8.dp else 0.dp,
            shadowElevation = if (useFloating) 16.dp else 0.dp,
            border = if (useFloating) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .let {
                        if (useFloating) it
                        else it.fillMaxSize()
                            .padding(top = topPadding)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    }
            ) {
                // Search header row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = dimensions.paddingMedium,
                            vertical = if (useFloating) dimensions.paddingSmall else dimensions.paddingMedium
                        )
                ) {
                    if (!useFloating) {
                        IconButton(
                            onClick = dismissOnce,
                            modifier = Modifier.hintBadge("Esc")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                        }
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { incoming ->
                            // Leading '.' on an empty search box activates the Commands chip
                            // (no Shift needed!) without leaving a stray '.' in the query.
                            if (showFilterChips && query.isEmpty() && incoming == "." && activeFilter != SearchFilterCategory.COMMANDS) {
                                activeFilter = SearchFilterCategory.COMMANDS
                            } else {
                                query = incoming
                            }
                        },
                        placeholder = {
                            val placeholderText = when {
                                !showFilterChips -> scopeSubtitle.ifBlank { getText(R.string.universal_search) }
                                isCommandFilter -> getText(R.string.universal_search_commands_scope)
                                else -> scopeSubtitle.ifBlank { getText(R.string.universal_search_scope) }
                            }
                            Text(
                                text = placeholderText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isCommandFilter) Icons.Default.Terminal else Icons.Default.Search,
                                contentDescription = null,
                                tint = if (isCommandFilter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                TooltipIconButton(
                                    description = "${getText(R.string.clear)} (Hold Delete / Ctrl+⌫)",
                                    onClick = {
                                        query = ""
                                        runCatching { inputFocusRequester.requestFocus() }
                                    },
                                    modifier = Modifier.hintBadge("Del")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = getText(R.string.clear))
                                }
                            }
                        } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(inputFocusRequester)
                    )
                }

                // Category filter chips with leading checkmark on the selected chip
                AnimatedVisibility(visible = showFilterChips) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = dimensions.paddingMedium, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SearchFilterCategory.entries.forEachIndexed { idx, chip ->
                            val selected = activeFilter == chip
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    activeFilter = chip
                                    runCatching { inputFocusRequester.requestFocus() }
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                                        )
                                    }
                                } else null,
                                label = { Text(filterChipLabel(chip), maxLines = 1) },
                                modifier = Modifier.withShortcut(chipKeys[idx], "${idx + 1}", centerOnTarget = true) {
                                    activeFilter = chip
                                    runCatching { inputFocusRequester.requestFocus() }
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Results / Recents list
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (navigableRows.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(dimensions.paddingLarge),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isBlankDefault) {
                                    if (showFilterChips) getText(R.string.universal_search_scope)
                                    else scopeSubtitle.ifBlank { getText(R.string.universal_search) }
                                } else {
                                    "No results for \"$query\""
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = dimensions.paddingSmall)
                        ) {
                            if (isBlankDefault) {
                                if (resolvedRecentItems.isNotEmpty()) {
                                    item(key = "header:recent_items") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = dimensions.paddingMedium)
                                        ) {
                                            Text(
                                                getText(R.string.recent_items),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = onClearRecentItems) { Text(getText(R.string.clear)) }
                                        }
                                    }
                                    itemsIndexed(
                                        items = resolvedRecentItems,
                                        key = { _, it -> "recent-item:${it.type.name}:${it.id}" }
                                    ) { idx, candidate ->
                                        val directResult = candidate.toDirectSearchResult()
                                        SearchPaletteRow(
                                            result = directResult,
                                            isRecentItem = true,
                                            isHighlighted = highlightedIndex == idx,
                                            quickActions = quickActionsFor(candidate.type, candidate.isPinned, enabled = onQuickAction != null),
                                            onClick = { selectResult(directResult, commitQuery = false) },
                                            onQuickAction = { actionId -> runQuickAction(directResult, actionId) }
                                        )
                                    }
                                }
                                if (showRecentSearches) {
                                    if (resolvedRecentItems.isNotEmpty()) {
                                        item(key = "divider:recent_sections") {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(
                                                    horizontal = dimensions.paddingMedium,
                                                    vertical = dimensions.spacingSmall
                                                )
                                            )
                                        }
                                    }
                                    item(key = "header:recent_searches") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = dimensions.paddingMedium)
                                        ) {
                                            Text(
                                                getText(R.string.recent_searches),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = onClearRecentSearches!!) { Text(getText(R.string.clear)) }
                                        }
                                    }
                                    itemsIndexed(
                                        items = recentSearches,
                                        key = { _, it -> "recent-query:$it" }
                                    ) { qIdx, recent ->
                                        val flatIdx = resolvedRecentItems.size + qIdx
                                        val isHighlighted = highlightedIndex == flatIdx
                                        val rowShape = RoundedCornerShape(dimensions.cornerRadiusSmall)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = dimensions.paddingSmall, vertical = 2.dp)
                                                .clip(rowShape)
                                                .background(if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent)
                                                .then(if (isHighlighted) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, rowShape) else Modifier)
                                                .clickable { query = recent }
                                                .padding(horizontal = dimensions.paddingMedium, vertical = 10.dp)
                                        ) {
                                            MaterialSymbol(
                                                codepoint = MaterialSymbols.YOUTUBE_SEARCHED_FOR,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                size = 18.dp
                                            )
                                            Spacer(Modifier.width(dimensions.spacingSmall))
                                            Text(recent, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                            if (isHighlighted) {
                                                Text(
                                                    text = "↵",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = results,
                                    key = { _, it -> "res:${it.type.name}:${it.id}" }
                                ) { idx, result ->
                                    SearchPaletteRow(
                                        result = result,
                                        isRecentItem = false,
                                        isHighlighted = highlightedIndex == idx,
                                        quickActions = quickActionsFor(result.type, result.isPinned, enabled = onQuickAction != null),
                                        onClick = { selectResult(result, commitQuery = true) },
                                        onQuickAction = { actionId -> runQuickAction(result, actionId) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Keyboard legend footer (desktop/wide layout)
                if (useFloating) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = dimensions.paddingMedium, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeRes = highlightedResult
                        val primaryHint = activeRes?.let { primaryActionLabelFor(it.type) } ?: "Open"
                        val secondarySummary = if (activeRes != null && onQuickAction != null) {
                            quickActionsFor(activeRes.type, activeRes.isPinned, enabled = true)
                                .joinToString(" · ") { "Alt+${it.keyLabel} ${it.label}" }
                        } else ""
                        Text(
                            text = buildString {
                                append("↑↓ Navigate · ↵ $primaryHint")
                                if (secondarySummary.isNotEmpty()) append(" · $secondarySummary")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Hold Del / Ctrl+⌫ Clear · Esc Close",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun searchResultTypeLabel(type: SearchResultType): String = getText(
    when (type) {
        SearchResultType.COMMAND -> R.string.search_type_command
        SearchResultType.DECK -> R.string.search_type_deck
        SearchResultType.SET -> R.string.search_type_set
        SearchResultType.CARD -> R.string.search_type_card
        SearchResultType.SESSION -> R.string.search_type_session
        SearchResultType.PRESET -> R.string.search_type_preset
        SearchResultType.TAG -> R.string.search_type_tag
        SearchResultType.TEMPLATE -> R.string.search_type_template
        SearchResultType.SETTING -> R.string.search_type_setting
        SearchResultType.TUTORIAL -> R.string.search_type_help
    }
)

@Composable
private fun SearchPaletteRow(
    result: SearchResult,
    isRecentItem: Boolean,
    isHighlighted: Boolean,
    quickActions: List<SearchQuickAction>,
    onClick: () -> Unit,
    onQuickAction: (SearchQuickActionId) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val nameFieldLabel = getText(R.string.search_field_name)
    val settingFieldLabel = getText(R.string.search_field_setting)
    val topicFieldLabel = getText(R.string.search_field_topic)
    val cmdFieldLabel = getText(R.string.search_type_command)
    val typeBadgeLabel = searchResultTypeLabel(result.type)
    val rowShape = RoundedCornerShape(dimensions.cornerRadiusSmall)

    val isPrimaryNameMatch = result.matchedField.isNotEmpty() &&
        result.matchedText == result.name &&
        (result.matchedField == nameFieldLabel ||
            result.matchedField == settingFieldLabel ||
            result.matchedField == topicFieldLabel ||
            result.matchedField == cmdFieldLabel)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dimensions.paddingSmall, vertical = 2.dp)
            .clip(rowShape)
            .background(
                if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else Color.Transparent
            )
            .then(
                if (isHighlighted) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, rowShape)
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = dimensions.paddingMedium, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isRecentItem) {
                MaterialSymbol(
                    codepoint = MaterialSymbols.HISTORY,
                    contentDescription = null,
                    tint = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 18.dp
                )
            } else {
                Icon(
                    imageVector = iconForSearchType(result.type),
                    contentDescription = null,
                    tint = if (result.type == SearchResultType.COMMAND || isHighlighted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    val titleAnnotated = if (isPrimaryNameMatch) {
                        buildBoldedRange(result.name, result.matchRange)
                    } else {
                        AnnotatedString(result.name)
                    }
                    Text(
                        text = titleAnnotated,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (result.isPinned) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                        color = if (result.type == SearchResultType.COMMAND) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Text(
                            text = typeBadgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (result.type == SearchResultType.COMMAND) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                if (result.matchedField.isNotEmpty() && !isPrimaryNameMatch) {
                    Text(
                        text = buildBoldedMatch(result.matchedField, result.matchedText, result.matchRange),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (result.subtitle.isNotBlank()) {
                    Text(
                        text = result.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (result.navigationPath.isNotEmpty()) {
                    Text(
                        text = result.navigationPath.joinToString(" > "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isHighlighted) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "↵",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Inline contextual quick-action pills on the currently highlighted row
        if (isHighlighted && quickActions.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 32.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickActions.forEach { action ->
                    Surface(
                        shape = RoundedCornerShape(dimensions.cornerRadiusSmall),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(RoundedCornerShape(dimensions.cornerRadiusSmall))
                            .clickable { onQuickAction(action.id) }
                            .withShortcut(action.key, action.keyLabel, centerOnTarget = true) {
                                onQuickAction(action.id)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Alt+${action.keyLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildBoldedRange(text: String, range: IntRange): AnnotatedString = buildAnnotatedString {
    val start = range.first.coerceIn(0, text.length)
    val endExclusive = (range.last + 1).coerceIn(start, text.length)
    append(text.substring(0, start))
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
        append(text.substring(start, endExclusive))
    }
    append(text.substring(endExclusive))
}

private fun buildBoldedMatch(fieldLabel: String, text: String, range: IntRange): AnnotatedString = buildAnnotatedString {
    append("$fieldLabel: ")
    val start = range.first.coerceIn(0, text.length)
    val endExclusive = (range.last + 1).coerceIn(start, text.length)
    append(text.substring(0, start))
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
        append(text.substring(start, endExclusive))
    }
    append(text.substring(endExclusive))
}

private fun ensureAtDeckListRoute(navController: NavController) {
    val route = navController.currentBackStackEntry?.destination?.route
    if (route != "deckList") {
        if (!navController.popBackStack("deckList", inclusive = false)) {
            navController.navigate("deckList") {
                launchSingleTop = true
            }
        }
    }
}

/**
 * Jumps straight to a selected [SearchResult] or executes a [SearchResultType.COMMAND] /
 * [SearchResultType.SESSION] / [SearchResultType.PRESET] action.
 *
 * Decks and Sets navigate directly to their location on Home (returning to `deckList` first if
 * triggered from Pinned, Recents, Settings, or a study mode).
 */
fun navigateToSearchResult(
    result: SearchResult,
    viewModel: FlashcardViewModel,
    navController: NavController,
    allDecks: List<Deck>,
    onOpenTutorialTopic: (String) -> Unit,
    allDecksWithCards: List<DeckWithCards> = emptyList(),
    onOpenExportDecks: (() -> Unit)? = null,
    onOpenKeyboardShortcuts: (() -> Unit)? = null,
    onGoHome: (() -> Unit)? = null,
    onOpenPinned: (() -> Unit)? = null,
    onOpenRecents: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    systemIsDark: Boolean = false
) {
    when (result.type) {
        SearchResultType.DECK -> {
            ensureAtDeckListRoute(navController)
            viewModel.popToPane("deckList")
            viewModel.setPendingHighlight("deckList", result.id)
        }
        SearchResultType.SET -> {
            ensureAtDeckListRoute(navController)
            if (viewModel.deckViewMode.value == 1) {
                viewModel.popToPane("deckList")
                viewModel.setPendingHighlight("deckList", result.id)
            } else {
                val parentDeckId = allDecks.find { it.id == result.id }?.parentDeckId
                if (parentDeckId != null) {
                    viewModel.pushPaneAfter("deckList", PaneDestination.SetManager(parentDeckId))
                    viewModel.setPendingHighlight("set:$parentDeckId", result.id)
                }
            }
        }
        SearchResultType.CARD -> {
            val deckId = result.id.substringBefore(":")
            val cardId = result.id.substringAfter(":")
            viewModel.setPendingHighlight(deckId, cardId)
            navController.navigate(viewModel.deckEditRoute(deckId))
        }
        SearchResultType.SESSION -> {
            val session = viewModel.activeSessions.value.find { it.id == result.id } ?: return
            viewModel.resumeStudySession(session)
            navController.navigate(studyRouteFor(session.mode))
        }
        SearchResultType.PRESET -> {
            val preset = viewModel.presets.value.find { it.id == result.id } ?: return
            val deckWithCards = allDecksWithCards.find { it.deck.id == preset.deckId } ?: return
            viewModel.startSessionFromPreset(preset, deckWithCards) {
                navController.navigate(studyRouteFor(preset.sessionMode))
            }
        }
        SearchResultType.COMMAND -> {
            executeSearchCommand(
                commandId = result.id,
                viewModel = viewModel,
                navController = navController,
                onOpenExportDecks = onOpenExportDecks,
                onOpenKeyboardShortcuts = onOpenKeyboardShortcuts,
                onGoHome = onGoHome,
                onOpenPinned = onOpenPinned,
                onOpenRecents = onOpenRecents,
                onOpenSettings = onOpenSettings,
                systemIsDark = systemIsDark
            )
        }
        SearchResultType.TAG, SearchResultType.TEMPLATE -> {
            viewModel.setSettingsOpenAppToolsSubCategoryId(null)
            viewModel.setSettingsOpenCategoryId("tags")
            viewModel.setPendingHighlight("tags", result.id)
            if (onOpenSettings != null) onOpenSettings() else navController.navigate("settings")
        }
        SearchResultType.SETTING -> {
            val directRoute = directRouteForSettingSearchId(result.id)
            if (directRoute != null) {
                navController.navigate(directRoute)
            } else {
                val parts = result.id.split(":")
                val categoryId = parts.getOrNull(0)
                val subCategoryId = parts.getOrNull(1)?.takeIf { it != "null" }
                viewModel.setSettingsOpenAppToolsSubCategoryId(subCategoryId)
                viewModel.setSettingsOpenCategoryId(categoryId)
                viewModel.setPendingHighlight("settings-row", result.id)
                if (onOpenSettings != null) onOpenSettings() else navController.navigate("settings")
            }
        }
        SearchResultType.TUTORIAL -> onOpenTutorialTopic(result.id)
    }
}

/** Executes a contextual quick action (`Alt + S / E / N / P / R`) on a highlighted search result. */
fun executeSearchQuickAction(
    result: SearchResult,
    actionId: SearchQuickActionId,
    viewModel: FlashcardViewModel,
    navController: NavController,
    allDecksWithCards: List<DeckWithCards>
) {
    val decksById = allDecksWithCards.associateBy { it.deck.id }
    when (result.type) {
        SearchResultType.DECK, SearchResultType.SET -> {
            val deckWithCards = decksById[result.id] ?: return
            when (actionId) {
                SearchQuickActionId.STUDY_HUB -> {
                    ensureAtDeckListRoute(navController)
                    viewModel.pushPaneAfter("deckList", PaneDestination.StudyModeSelection(deckWithCards.deck.id))
                }
                SearchQuickActionId.EDIT -> {
                    navController.navigate(viewModel.deckEditRoute(deckWithCards.deck.id))
                }
                SearchQuickActionId.NEW_SESSION -> {
                    viewModel.requestCreateSession(deckWithCards, StudyCategory.PRACTICE)
                }
                SearchQuickActionId.TOGGLE_PIN -> {
                    viewModel.toggleDeckPinned(deckWithCards.deck)
                }
                else -> Unit
            }
        }
        SearchResultType.CARD -> {
            if (actionId == SearchQuickActionId.TOGGLE_PIN) {
                val deckId = result.id.substringBefore(":")
                val cardId = result.id.substringAfter(":")
                val card = decksById[deckId]?.cards?.find { it.id == cardId } ?: return
                viewModel.toggleCardPinnedStatus(card)
            }
        }
        SearchResultType.SESSION -> {
            val session = viewModel.activeSessions.value.find { it.id == result.id } ?: return
            when (actionId) {
                SearchQuickActionId.RESTART_SESSION -> {
                    val fresh = viewModel.restartSession(session)
                    viewModel.resumeStudySession(fresh)
                    navController.navigate(studyRouteFor(fresh.mode))
                }
                SearchQuickActionId.STUDY_HUB -> {
                    ensureAtDeckListRoute(navController)
                    viewModel.pushPaneAfter("deckList", PaneDestination.StudyModeSelection(session.deckId))
                }
                else -> Unit
            }
        }
        SearchResultType.PRESET -> {
            if (actionId == SearchQuickActionId.CUSTOMIZE_PRESET) {
                val preset = viewModel.presets.value.find { it.id == result.id } ?: return
                val deckWithCards = decksById[preset.deckId] ?: return
                viewModel.requestCreateSession(deckWithCards, preset.displayCategory(), preset.id)
            }
        }
        else -> Unit
    }
}

private fun executeSearchCommand(
    commandId: String,
    viewModel: FlashcardViewModel,
    navController: NavController,
    onOpenExportDecks: (() -> Unit)?,
    onOpenKeyboardShortcuts: (() -> Unit)?,
    onGoHome: (() -> Unit)?,
    onOpenPinned: (() -> Unit)?,
    onOpenRecents: (() -> Unit)?,
    onOpenSettings: (() -> Unit)?,
    systemIsDark: Boolean
) {
    when (commandId) {
        "cmd:create_deck" -> navController.navigate("deckEditor")
        "cmd:switch_home_view" -> {
            val nextMode = if (viewModel.deckViewMode.value == 1) 0 else 1
            viewModel.setDeckViewMode(nextMode)
        }
        "cmd:toggle_theme" -> {
            val currentlyDark = if (viewModel.useSystemTheme.value) systemIsDark else viewModel.themeMode.value == ThemeMode.DARK
            viewModel.setUseSystemTheme(false)
            viewModel.setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
        }
        "cmd:toggle_side_sheet_edge" -> {
            viewModel.setSideSheetOnLeft(!viewModel.sideSheetOnLeft.value)
        }
        "cmd:manage_collections" -> navController.navigate("collectionManager")
        "cmd:manage_tags", "cmd:manage_templates" -> {
            viewModel.setSettingsOpenAppToolsSubCategoryId(null)
            viewModel.setSettingsOpenCategoryId("tags")
            if (onOpenSettings != null) onOpenSettings() else navController.navigate("settings")
        }
        "cmd:export_decks" -> {
            if (onOpenExportDecks != null) {
                onOpenExportDecks()
            } else {
                viewModel.setSettingsOpenAppToolsSubCategoryId(null)
                viewModel.setSettingsOpenCategoryId("data_backup")
                if (onOpenSettings != null) onOpenSettings() else navController.navigate("settings")
            }
        }
        "cmd:keyboard_shortcuts" -> onOpenKeyboardShortcuts?.invoke()
        "cmd:studiare_guide" -> viewModel.requestShowTutorial()
        "cmd:quick_setup" -> viewModel.requestShowFirstTimeSetup()
        "cmd:go_home" -> {
            if (onGoHome != null) onGoHome() else ensureAtDeckListRoute(navController)
        }
        "cmd:go_pinned" -> {
            if (onOpenPinned != null) onOpenPinned() else navController.navigate("pinned")
        }
        "cmd:go_recents" -> {
            if (onOpenRecents != null) onOpenRecents() else navController.navigate("recents")
        }
        "cmd:go_settings" -> {
            if (onOpenSettings != null) onOpenSettings() else navController.navigate("settings")
        }
    }
}
