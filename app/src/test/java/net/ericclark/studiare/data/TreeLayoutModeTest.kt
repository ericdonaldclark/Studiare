package net.ericclark.studiare.data

import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import org.junit.Assert.assertEquals
import org.junit.Test

class TreeLayoutModeTest {

    @Test
    fun fromIntMapsKnownValuesAndDefaultsUnknownToVertical() {
        assertEquals(TreeLayoutMode.VERTICAL, TreeLayoutMode.fromInt(0))
        assertEquals(TreeLayoutMode.HORIZONTAL, TreeLayoutMode.fromInt(1))
        assertEquals(TreeLayoutMode.PANES, TreeLayoutMode.fromInt(2))
        assertEquals(TreeLayoutMode.VERTICAL, TreeLayoutMode.fromInt(-1))
        assertEquals(TreeLayoutMode.VERTICAL, TreeLayoutMode.fromInt(99))
    }

    @Test
    fun resolveNullUsesPanesOnExpandedByExpandedAndVerticalOtherwise() {
        assertEquals(
            TreeLayoutMode.PANES,
            TreeLayoutMode.resolve(null, WindowWidthSizeClass.Expanded, WindowHeightSizeClass.Expanded)
        )
        assertEquals(
            TreeLayoutMode.VERTICAL,
            TreeLayoutMode.resolve(null, WindowWidthSizeClass.Expanded, WindowHeightSizeClass.Medium)
        )
        assertEquals(
            TreeLayoutMode.VERTICAL,
            TreeLayoutMode.resolve(null, WindowWidthSizeClass.Medium, WindowHeightSizeClass.Expanded)
        )
        assertEquals(
            TreeLayoutMode.VERTICAL,
            TreeLayoutMode.resolve(null, WindowWidthSizeClass.Compact, WindowHeightSizeClass.Medium)
        )
    }

    @Test
    fun resolveHorizontalRequiresExpandedWidthAndFallsBackToVerticalBelowExpanded() {
        assertEquals(
            TreeLayoutMode.HORIZONTAL,
            TreeLayoutMode.resolve(TreeLayoutMode.HORIZONTAL, WindowWidthSizeClass.Expanded, WindowHeightSizeClass.Compact)
        )
        assertEquals(
            TreeLayoutMode.HORIZONTAL,
            TreeLayoutMode.resolve(TreeLayoutMode.HORIZONTAL, WindowWidthSizeClass.Expanded, WindowHeightSizeClass.Medium)
        )
        assertEquals(
            TreeLayoutMode.HORIZONTAL,
            TreeLayoutMode.resolve(TreeLayoutMode.HORIZONTAL, WindowWidthSizeClass.Expanded, WindowHeightSizeClass.Expanded)
        )
        assertEquals(
            TreeLayoutMode.VERTICAL,
            TreeLayoutMode.resolve(TreeLayoutMode.HORIZONTAL, WindowWidthSizeClass.Medium, WindowHeightSizeClass.Expanded)
        )
        assertEquals(
            TreeLayoutMode.VERTICAL,
            TreeLayoutMode.resolve(TreeLayoutMode.HORIZONTAL, WindowWidthSizeClass.Compact, WindowHeightSizeClass.Medium)
        )
    }

    @Test
    fun resolvePanesAndVerticalRespectExplicitChoiceOnAllWidths() {
        for (width in listOf(WindowWidthSizeClass.Compact, WindowWidthSizeClass.Medium, WindowWidthSizeClass.Expanded)) {
            for (height in listOf(WindowHeightSizeClass.Compact, WindowHeightSizeClass.Medium, WindowHeightSizeClass.Expanded)) {
                assertEquals(TreeLayoutMode.PANES, TreeLayoutMode.resolve(TreeLayoutMode.PANES, width, height))
                assertEquals(TreeLayoutMode.VERTICAL, TreeLayoutMode.resolve(TreeLayoutMode.VERTICAL, width, height))
            }
        }
    }
}
