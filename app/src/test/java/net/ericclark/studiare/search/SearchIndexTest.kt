package net.ericclark.studiare.search

import net.ericclark.studiare.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchIndexTest {

    @Test
    fun findAccentInsensitiveMatch_matchesPrecomposedAndDecomposedAccents() {
        val mexicoRange = findAccentInsensitiveMatch("Ciudad de México", "mexico")
        assertNotNull(mexicoRange)
        assertEquals("México", "Ciudad de México".substring(mexicoRange!!))

        val culiacanRange = findAccentInsensitiveMatch("Culiacán", "can")
        assertNotNull(culiacanRange)
        assertEquals("cán", "Culiacán".substring(culiacanRange!!))

        val decomposed = "Cafe\u0301 au lait"
        val cafeRange = findAccentInsensitiveMatch(decomposed, "cafe")
        assertNotNull(cafeRange)
        assertEquals("Cafe\u0301", decomposed.substring(cafeRange!!))

        assertNull(findAccentInsensitiveMatch("Aguascalientes", "oaxaca"))
    }

    @Test
    fun searchCandidates_matchesSettingsOptionValuesWithExactRange() {
        val candidates = listOf(
            SearchCandidate(
                type = SearchResultType.SETTING,
                id = "customization:null:${R.string.home_view}",
                name = "Home View",
                fields = listOf(
                    SearchField("Setting", "Home View"),
                    SearchField("Options", "Tiles, Tree")
                ),
                navigationPath = listOf("Settings", "Customization")
            ),
            SearchCandidate(
                type = SearchResultType.SETTING,
                id = "customization:null:${R.string.display_sets}",
                name = "Display Sets",
                fields = listOf(
                    SearchField("Setting", "Display Sets"),
                    SearchField("Options", "Off, Under Decks, Beside Decks")
                ),
                navigationPath = listOf("Settings", "Customization")
            )
        )

        val tilesResults = searchCandidates("tiles", candidates)
        assertEquals(1, tilesResults.size)
        assertEquals("Home View", tilesResults[0].name)
        assertEquals("Options", tilesResults[0].matchedField)
        assertEquals("Tiles", tilesResults[0].matchedText.substring(tilesResults[0].matchRange))

        val underDecksResults = searchCandidates("under decks", candidates)
        assertEquals(1, underDecksResults.size)
        assertEquals("Display Sets", underDecksResults[0].name)
        assertEquals("Under Decks", underDecksResults[0].matchedText.substring(underDecksResults[0].matchRange))
    }

    @Test
    fun registries_includeSettingOptionsAndCoreGuideConcepts() {
        val homeView = SettingsSearchRegistry.first { it.labelResId == R.string.home_view }
        assertTrue(R.string.tiles_view_label in homeView.optionResIds)
        assertTrue(R.string.tree_view_label in homeView.optionResIds)

        val displaySets = SettingsSearchRegistry.first { it.labelResId == R.string.display_sets }
        assertTrue(R.string.display_sets_under_decks_option in displaySets.optionResIds)
        assertTrue(R.string.display_sets_beside_decks_option in displaySets.optionResIds)

        val startupTab = SettingsSearchRegistry.firstOrNull { it.labelResId == R.string.startup_tab }
        assertNotNull(startupTab)
        assertTrue(R.string.home in startupTab!!.optionResIds)

        val coreConcepts = TutorialSearchRegistry.filter { it.isCoreConcept }
        assertEquals(4, coreConcepts.size)
    }

    @Test
    fun recentSearchItemKey_roundTripsIdsWithColonsAndDropsMalformed() {
        val keys = listOf(
            RecentSearchItemKey(SearchResultType.SETTING, "app_tools_info:debug:${R.string.ui_playground}"),
            RecentSearchItemKey(SearchResultType.CARD, "deck-1:card-42"),
            RecentSearchItemKey(SearchResultType.TUTORIAL, "concept:0")
        )
        val encoded = RecentSearchItemKey.encodeList(keys)
        assertEquals(keys, RecentSearchItemKey.decodeList(encoded))

        assertNull(RecentSearchItemKey.decode("plain query without separator"))
        assertNull(RecentSearchItemKey.decode("UNKNOWN_TYPE\u001Eid"))
        assertNull(RecentSearchItemKey.decode("DECK\u001E"))
        assertEquals(emptyList<RecentSearchItemKey>(), RecentSearchItemKey.decodeList(null))
    }

    @Test
    fun prependRecentSearchHelpers_dedupeAndEnforceLimits() {
        var queries = emptyList<String>()
        listOf("alpha", "beta", "gamma", "delta").forEach {
            queries = prependRecentSearchQuery(queries, it, limit = 3)
        }
        assertEquals(listOf("delta", "gamma", "beta"), queries)
        queries = prependRecentSearchQuery(queries, "  BETA ", limit = 3)
        assertEquals(listOf("BETA", "delta", "gamma"), queries)

        var items = emptyList<RecentSearchItemKey>()
        for (i in 1..9) {
            items = prependRecentSearchItem(items, RecentSearchItemKey(SearchResultType.DECK, "d$i"), limit = 7)
        }
        assertEquals(7, items.size)
        assertEquals("d9", items.first().id)
        assertEquals("d3", items.last().id)
        items = prependRecentSearchItem(items, RecentSearchItemKey(SearchResultType.DECK, "d5"), limit = 7)
        assertEquals(7, items.size)
        assertEquals("d5", items.first().id)
    }

    @Test
    fun resolveRecentSearchItems_preservesOrderAndSkipsDeleted() {
        val c1 = SearchCandidate(SearchResultType.DECK, "d1", "Renamed Deck", emptyList(), listOf("Home"))
        val c2 = SearchCandidate(SearchResultType.SETTING, "app_tools_info:debug:${R.string.ui_playground}", "UI Playground", emptyList(), listOf("Settings", "App Tools & Info", "Debug"))
        val stored = listOf(
            RecentSearchItemKey(SearchResultType.SETTING, c2.id),
            RecentSearchItemKey(SearchResultType.DECK, "deleted-deck"),
            RecentSearchItemKey(SearchResultType.DECK, c1.id)
        )
        val resolved = resolveRecentSearchItems(stored, listOf(c1, c2))
        assertEquals(listOf(c2, c1), resolved)
        assertEquals("Renamed Deck", resolved[1].name)
    }

    @Test
    fun directRouteForSettingSearchId_resolvesUiPlaygroundDirectly() {
        assertEquals(
            "uiPlayground",
            directRouteForSettingSearchId("app_tools_info:debug:${R.string.ui_playground}")
        )
        assertNull(directRouteForSettingSearchId("app_tools_info:debug:${R.string.debug}"))
        assertNull(directRouteForSettingSearchId("customization:null:${R.string.theme}"))
    }
}
