package net.ericclark.studiare.screens.UI_Components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class TreePanesLayoutTest {

    @Test
    fun computeMaxVisibleTreePanesReturnsOneOnCompactWidth() {
        assertEquals(1, computeMaxVisibleTreePanes(360.dp, 380.dp, isCompactWidth = true))
        assertEquals(1, computeMaxVisibleTreePanes(599.dp, 340.dp, isCompactWidth = true))
        assertEquals(1, computeMaxVisibleTreePanes(1200.dp, 340.dp, isCompactWidth = true))
    }

    @Test
    fun computeMaxVisibleTreePanesMirrorsTileColumnsWithMinimumTwoAboveCompact() {
        // Medium width (600..839dp) where availableWidth / deckTileWidth < 2 still gets floor of 2.
        assertEquals(2, computeMaxVisibleTreePanes(600.dp, 380.dp, isCompactWidth = false))
        assertEquals(2, computeMaxVisibleTreePanes(720.dp, 420.dp, isCompactWidth = false))

        // Wider screens scale directly with computeColumns(availableWidth, deckTileWidth).
        assertEquals(2, computeMaxVisibleTreePanes(840.dp, 380.dp, isCompactWidth = false))
        assertEquals(3, computeMaxVisibleTreePanes(1140.dp, 380.dp, isCompactWidth = false))
        assertEquals(4, computeMaxVisibleTreePanes(1520.dp, 380.dp, isCompactWidth = false))

        // Density variations (Compact 340dp vs Comfortable 420dp tile width).
        assertEquals(3, computeMaxVisibleTreePanes(1020.dp, 340.dp, isCompactWidth = false))
        assertEquals(2, computeMaxVisibleTreePanes(1020.dp, 420.dp, isCompactWidth = false))
        assertEquals(3, computeMaxVisibleTreePanes(1260.dp, 420.dp, isCompactWidth = false))
    }

    @Test
    fun computeVisibleTreePaneLevelsCompactShowsDeepestActiveLevelOnly() {
        assertEquals(listOf(0), computeVisibleTreePaneLevels(totalLevels = 1, maxVisiblePanes = 1))
        assertEquals(listOf(1), computeVisibleTreePaneLevels(totalLevels = 2, maxVisiblePanes = 1))
        assertEquals(listOf(2), computeVisibleTreePaneLevels(totalLevels = 3, maxVisiblePanes = 1))
        assertEquals(listOf(3), computeVisibleTreePaneLevels(totalLevels = 4, maxVisiblePanes = 1))
    }

    @Test
    fun computeVisibleTreePaneLevelsShowsAllLevelsWhenWithinCapacity() {
        assertEquals(listOf(0), computeVisibleTreePaneLevels(totalLevels = 1, maxVisiblePanes = 3))
        assertEquals(listOf(0, 1), computeVisibleTreePaneLevels(totalLevels = 2, maxVisiblePanes = 3))
        assertEquals(listOf(0, 1, 2), computeVisibleTreePaneLevels(totalLevels = 3, maxVisiblePanes = 3))
        assertEquals(listOf(0, 1), computeVisibleTreePaneLevels(totalLevels = 2, maxVisiblePanes = 2))
    }

    @Test
    fun computeVisibleTreePaneLevelsLocksLevel1AndShowsMostRecentRightPanes() {
        // Exact spec example: 3 visible panes at depth 4 -> show level 1 (0), hide level 2 (1),
        // show level 3 (2) and level 4 (3).
        assertEquals(listOf(0, 2, 3), computeVisibleTreePaneLevels(totalLevels = 4, maxVisiblePanes = 3))

        // Deeper nesting with 3 panes -> show level 1 (0), hide levels 2 & 3, show levels 4 & 5.
        assertEquals(listOf(0, 3, 4), computeVisibleTreePaneLevels(totalLevels = 5, maxVisiblePanes = 3))

        // 2 visible panes at depth 3 -> show level 1 (0), hide level 2 (1), show level 3 (2).
        assertEquals(listOf(0, 2), computeVisibleTreePaneLevels(totalLevels = 3, maxVisiblePanes = 2))

        // 4 visible panes at depth 5 -> show level 1 (0), hide level 2 (1), show levels 3, 4, 5.
        assertEquals(listOf(0, 2, 3, 4), computeVisibleTreePaneLevels(totalLevels = 5, maxVisiblePanes = 4))
    }
}
