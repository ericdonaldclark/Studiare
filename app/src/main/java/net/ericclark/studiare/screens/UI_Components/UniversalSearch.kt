package net.ericclark.studiare.screens.UI_Components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import net.ericclark.studiare.TooltipIconButton
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.BuildConfig
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.PaneDestination
import net.ericclark.studiare.R
import net.ericclark.studiare.components.MaterialSymbol
import net.ericclark.studiare.components.MaterialSymbols
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.Deck
import net.ericclark.studiare.search.RecentSearchItemKey
import net.ericclark.studiare.search.SearchCandidate
import net.ericclark.studiare.search.SearchField
import net.ericclark.studiare.search.SearchResult
import net.ericclark.studiare.search.SearchResultType
import net.ericclark.studiare.search.SettingsSearchRegistry
import net.ericclark.studiare.search.TutorialSearchRegistry
import net.ericclark.studiare.search.directRouteForSettingSearchId
import net.ericclark.studiare.search.resolveRecentSearchItems
import net.ericclark.studiare.search.searchCandidates
import net.ericclark.studiare.search.toDirectSearchResult
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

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
 * same full-screen [UniversalSearchOverlay] rather than expanding in place. Placed in the app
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

/** Builds every currently-searchable item in the app (decks, sets, cards, tags, templates,
 * settings rows, tutorial topics) as flat [SearchCandidate]s. Rebuilt whenever the underlying data
 * changes — cheap enough (a few hundred items at most) that there's no need to cache it beyond
 * that. */
@Composable
fun rememberSearchCandidates(viewModel: FlashcardViewModel): List<SearchCandidate> {
    val allDecksWithCards by viewModel.allDecks.observeAsState(emptyList())
    val tags by viewModel.tags.collectAsState()
    val templateSets by viewModel.templateSets.collectAsState()
    val isDebug = BuildConfig.DEBUG
    val context = androidx.compose.ui.platform.LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current

    return remember(allDecksWithCards, tags, templateSets, isDebug, context, configuration) {
        fun text(resId: Int) = net.ericclark.studiare.components.getText(context, resId)
        val homeLabel = text(R.string.home)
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

        val allDecks = allDecksWithCards.map { it.deck }
        fun navigationPathFor(deck: Deck): List<String> {
            val chain = mutableListOf(deck)
            var current = deck
            while (current.parentDeckId != null) {
                val parent = allDecks.find { it.id == current.parentDeckId } ?: break
                chain.add(0, parent)
                current = parent
            }
            return listOf(homeLabel) + chain.map { it.name }
        }

        val candidates = mutableListOf<SearchCandidate>()

        allDecksWithCards.forEach { deckWithCards ->
            val deck = deckWithCards.deck
            candidates += SearchCandidate(
                type = if (deck.parentDeckId == null) SearchResultType.DECK else SearchResultType.SET,
                id = deck.id,
                name = deck.name,
                fields = listOfNotNull(
                    SearchField(nameFieldLabel, deck.name),
                    deck.description.takeIf { it.isNotBlank() }?.let { SearchField(descFieldLabel, it) }
                ),
                navigationPath = navigationPathFor(deck)
            )
            deckWithCards.cards.forEach { card ->
                val cardFields = mutableListOf<SearchField>()
                if (card.front.isNotBlank()) cardFields += SearchField(frontFieldLabel, card.front)
                if (card.back.isNotBlank()) cardFields += SearchField(backFieldLabel, card.back)
                card.frontNotes.forEach { if (it.content.isNotBlank()) cardFields += SearchField(it.name, it.content) }
                card.backNotes.forEach { if (it.content.isNotBlank()) cardFields += SearchField(it.name, it.content) }
                card.tags.forEach { cardFields += SearchField(tagsFieldLabel, it) }
                candidates += SearchCandidate(
                    // "<deckId>:<cardId>" — carries the owning deck along so navigating to it
                    // doesn't need to re-derive it from Deck.cardIds, which isn't always kept
                    // perfectly in sync with the card's own ownerDeckId.
                    type = SearchResultType.CARD,
                    id = "${deck.id}:${card.id}",
                    name = card.front.ifBlank { card.back.ifBlank { cardLabel } },
                    fields = cardFields,
                    navigationPath = navigationPathFor(deck) + cardLabel
                )
            }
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

/** Resolves [SettingsSearchRegistry] (string resources) and [TutorialSearchRegistry] into
 * candidates — kept separate from [rememberSearchCandidates] since almost nothing it reads changes
 * at runtime (except [SettingsSearchEntry.desktopWidthOnly] via [net.ericclark.studiare.LocalIsDesktopWidth]
 * and locale/configuration changes), but both lists are merged by the caller before matching. */
@Composable
fun rememberStaticSearchCandidates(): List<SearchCandidate> {
    val isDebug = BuildConfig.DEBUG
    val context = androidx.compose.ui.platform.LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    // Mirrors the exact same gate the stopwatch display-frequency Settings row uses for its own
    // visibility, so a row search can't find that it can't actually open right now never shows up
    // here either.
    val isDesktopWidth = net.ericclark.studiare.LocalIsDesktopWidth.current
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
                val fields = buildList {
                    add(SearchField(settingFieldLabel, label))
                    if (entry.optionResIds.isNotEmpty()) {
                        val optionNames = entry.optionResIds.map { text(it) }.distinct().joinToString(", ")
                        if (optionNames.isNotBlank()) add(SearchField(optionsFieldLabel, optionNames))
                    }
                    entry.descriptionResId?.let { descResId ->
                        val desc = text(descResId)
                        if (desc.isNotBlank()) add(SearchField(descFieldLabel, desc))
                    }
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
                    )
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
                )
            )
        }
        settings + tutorial
    }
}

/** Full-screen search overlay — the live text field plus a [LazyColumn] of results grouped by
 * type. Tapping a result closes the overlay and jumps to it via [onNavigate]. */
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
    onDismiss: () -> Unit,
    scopeSubtitle: String = getText(R.string.universal_search_scope)
) {
    val dimensions = LocalStudiareDimensions.current
    var query by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(query) {
        delay(180)
        debouncedQuery = query
    }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val results = remember(debouncedQuery, candidates) { searchCandidates(debouncedQuery, candidates) }
    val grouped = remember(results) { results.groupBy { it.type } }
    val resolvedRecentItems = remember(recentItems, candidates) {
        resolveRecentSearchItems(recentItems, candidates)
    }
    val typeOrder = listOf(
        SearchResultType.DECK, SearchResultType.SET, SearchResultType.CARD, SearchResultType.TAG,
        SearchResultType.TEMPLATE, SearchResultType.SETTING, SearchResultType.TUTORIAL
    )

    fun selectResult(result: SearchResult) {
        onSearchCommitted?.invoke(debouncedQuery.ifBlank { query })
        onItemSelected(result)
        onNavigate(result)
        onDismiss()
    }

    fun selectRecentItem(candidate: SearchCandidate) {
        val result = candidate.toDirectSearchResult()
        onItemSelected(result)
        onNavigate(result)
        onDismiss()
    }

    val topPadding = net.ericclark.studiare.rememberDesktopSafeDialogTopPadding()

    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true, dismissOnClickOutside = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface
        ) {
            // This Dialog is its own platform window (usePlatformDefaultWidth = false, filling
            // the whole screen), so unlike the main Activity content it doesn't automatically get
            // inset-padded away from the status bar or - in Android's desktop-windowing/freeform
            // mode - the window's own caption bar (the title bar with minimize/maximize/close).
            // Same fix as MainActivity's WindowSizeOverlay for the same reason: both insets need
            // padding explicitly here, or the search field renders flush against (or under) that
            // chrome instead of below it.
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(top = topPadding)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(dimensions.paddingMedium)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(
                                text = scopeSubtitle.ifBlank { getText(R.string.universal_search) },
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = getText(R.string.clear))
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).focusRequester(focusRequester)
                    )
                }
                if (query.isBlank()) {
                    val showRecentSearches = recentSearches.isNotEmpty() && onClearRecentSearches != null
                    if (resolvedRecentItems.isNotEmpty() || showRecentSearches) {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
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
                                items(
                                    items = resolvedRecentItems,
                                    key = { "recent-item:${it.type.name}:${it.id}" }
                                ) { candidate ->
                                    RecentItemRow(
                                        candidate = candidate,
                                        onClick = { selectRecentItem(candidate) }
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
                                        TextButton(onClick = onClearRecentSearches) { Text(getText(R.string.clear)) }
                                    }
                                }
                                items(
                                    items = recentSearches,
                                    key = { "recent-query:$it" }
                                ) { recent ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { query = recent }
                                            .padding(horizontal = dimensions.paddingMedium, vertical = dimensions.paddingSmall)
                                    ) {
                                        MaterialSymbol(
                                            codepoint = MaterialSymbols.YOUTUBE_SEARCHED_FOR,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            size = 18.dp
                                        )
                                        Spacer(Modifier.width(dimensions.spacingSmall))
                                        Text(recent, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        typeOrder.forEach { type ->
                            val typeResults = grouped[type].orEmpty()
                            if (typeResults.isNotEmpty()) {
                                items(typeResults) { result ->
                                    SearchResultRow(result = result, onClick = { selectResult(result) })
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
private fun searchResultTypeLabel(type: SearchResultType): String = getText(
    when (type) {
        SearchResultType.DECK -> R.string.search_type_deck
        SearchResultType.SET -> R.string.search_type_set
        SearchResultType.CARD -> R.string.search_type_card
        SearchResultType.TAG -> R.string.search_type_tag
        SearchResultType.TEMPLATE -> R.string.search_type_template
        SearchResultType.SETTING -> R.string.search_type_setting
        SearchResultType.TUTORIAL -> R.string.search_type_help
    }
)

@Composable
private fun RecentItemRow(candidate: SearchCandidate, onClick: () -> Unit) {
    val dimensions = LocalStudiareDimensions.current
    val typeBadgeLabel = searchResultTypeLabel(candidate.type)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = dimensions.paddingMedium, vertical = dimensions.paddingSmall)
    ) {
        MaterialSymbol(
            codepoint = MaterialSymbols.HISTORY,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            size = 18.dp
        )
        Spacer(Modifier.width(dimensions.spacingSmall))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(candidate.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(dimensions.spacingSmall))
                Surface(
                    shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        typeBadgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            if (candidate.navigationPath.isNotEmpty()) {
                Text(
                    text = candidate.navigationPath.joinToString(" > "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SearchResultRow(result: SearchResult, onClick: () -> Unit) {
    val dimensions = LocalStudiareDimensions.current
    val nameFieldLabel = getText(R.string.search_field_name)
    val settingFieldLabel = getText(R.string.search_field_setting)
    val topicFieldLabel = getText(R.string.search_field_topic)
    val typeBadgeLabel = searchResultTypeLabel(result.type)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = dimensions.paddingMedium, vertical = dimensions.paddingSmall)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(result.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(dimensions.spacingSmall))
            Surface(
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    typeBadgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        val isRedundantPrimaryMatch = result.matchedText == result.name &&
            (result.matchedField == nameFieldLabel || result.matchedField == settingFieldLabel || result.matchedField == topicFieldLabel)
        if (!isRedundantPrimaryMatch) {
            Text(
                text = buildBoldedMatch(result.matchedField, result.matchedText, result.matchRange),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
        if (result.navigationPath.isNotEmpty()) {
            Text(
                text = result.navigationPath.joinToString(" > "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1
            )
        }
    }
}

private fun buildBoldedMatch(fieldLabel: String, text: String, range: IntRange): AnnotatedString = buildAnnotatedString {
    append("$fieldLabel: ")
    val safeRange = range.first.coerceIn(0, text.length)..range.last.coerceIn(-1, text.length - 1)
    append(text.substring(0, safeRange.first))
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
        append(text.substring(safeRange.first, (safeRange.last + 1).coerceIn(safeRange.first, text.length)))
    }
    append(text.substring((safeRange.last + 1).coerceIn(0, text.length)))
}

/**
 * Jumps straight to a tapped [SearchResult] using whichever existing navigation mechanism its
 * type already has — the Decks screen's pane stack for Deck/Set, [FlashcardViewModel.deckEditRoute]
 * for Card, and Settings' own open-category state for Tag/Template/Setting — plus
 * [FlashcardViewModel.setPendingHighlight] so the destination scrolls to and flashes the exact item.
 * Tutorial results are handled by the caller directly (opening [net.ericclark.studiare.screens.Dialogs.TutorialDialog]
 * locally), since that's a dialog, not a navigation destination.
 */
fun navigateToSearchResult(
    result: SearchResult,
    viewModel: FlashcardViewModel,
    navController: NavController,
    allDecks: List<Deck>,
    onOpenTutorialTopic: (String) -> Unit
) {
    when (result.type) {
        SearchResultType.DECK -> {
            viewModel.popToPane("deckList")
            viewModel.setPendingHighlight("deckList", result.id)
        }
        SearchResultType.SET -> {
            if (viewModel.deckViewMode.value == 1) {
                // Tree view renders decks and sets inline inside DeckHierarchyTree, so jump
                // directly to deckList and let its ancestor-chain handler expand/select & flash
                // the set instead of pushing Tiles' SetManagerScreen.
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
        SearchResultType.TAG, SearchResultType.TEMPLATE -> {
            viewModel.setSettingsOpenAppToolsSubCategoryId(null)
            viewModel.setSettingsOpenCategoryId("tags")
            viewModel.setPendingHighlight("tags", result.id)
            navController.navigate("settings")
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
                // result.id is already "<categoryId>:<subCategoryId or 'null'>:<labelResId>" (see
                // rememberStaticSearchCandidates) — the exact id each row's own
                // rememberSettingsRowHighlight(...) call checks itself against.
                viewModel.setPendingHighlight("settings-row", result.id)
                navController.navigate("settings")
            }
        }
        SearchResultType.TUTORIAL -> onOpenTutorialTopic(result.id)
    }
}
