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
}
