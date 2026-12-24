package net.ericclark.studiare.screens.UI_Components

import androidx.compose.ui.unit.dp
import net.ericclark.studiare.ui.theme.ComfortableDimensions
import net.ericclark.studiare.ui.theme.CompactDimensions
import net.ericclark.studiare.ui.theme.NormalDimensions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckGridLayoutTest {

    @Test
    fun narrowPhone_shrinksOuterPaddingOnlyAsNeededToFitMinTileWidth() {
        val layout = resolveDeckGridLayout(
            availableWidth = 360.dp,
            preferredTileWidth = 352.dp,
            minTileWidth = 304.dp,
            columnGap = 32.dp,
            preferredOuterPadding = 32.dp
        )

        assertEquals(1, layout.columns)
        assertEquals(28.dp.value, layout.outerHorizontalPadding.value, 0.01f)
        assertEquals(304.dp.value, layout.deckWidth.value, 0.01f)
    }

    @Test
    fun standardPhone_keepsFullOuterPaddingAndFillsRow() {
        val layout = resolveDeckGridLayout(
            availableWidth = 412.dp,
            preferredTileWidth = 352.dp,
            minTileWidth = 304.dp,
            columnGap = 32.dp,
            preferredOuterPadding = 32.dp
        )

        assertEquals(1, layout.columns)
        assertEquals(32.dp.value, layout.outerHorizontalPadding.value, 0.01f)
        assertEquals(348.dp.value, layout.deckWidth.value, 0.01f)
    }

    @Test
    fun foldable673dp_comfortable_unlocksTwoColumnsWithMinimalOuterPaddingShrink() {
        val layout = resolveDeckGridLayout(
            availableWidth = 673.dp,
            preferredTileWidth = 352.dp,
            minTileWidth = 304.dp,
            columnGap = 32.dp,
            preferredOuterPadding = 32.dp
        )

        assertEquals(2, layout.columns)
        assertEquals(16.5f, layout.outerHorizontalPadding.value, 0.01f)
        assertEquals(304.dp.value, layout.deckWidth.value, 0.01f)
        // Tiles + gap + outer padding fill the row completely with no trailing void.
        val total = layout.deckWidth * layout.columns + 32.dp * (layout.columns - 1) + layout.outerHorizontalPadding * 2
        assertEquals(673.dp.value, total.value, 0.01f)
    }

    @Test
    fun foldable700dp_comfortable_fitsTwoColumnsWithAlmostFullOuterPadding() {
        val layout = resolveDeckGridLayout(
            availableWidth = 700.dp,
            preferredTileWidth = 352.dp,
            minTileWidth = 304.dp,
            columnGap = 32.dp,
            preferredOuterPadding = 32.dp
        )

        assertEquals(2, layout.columns)
        assertEquals(30.dp.value, layout.outerHorizontalPadding.value, 0.01f)
        assertEquals(304.dp.value, layout.deckWidth.value, 0.01f)
    }

    @Test
    fun foldable760dp_comfortable_fitsTwoFullActionColumns() {
        val layout = resolveDeckGridLayout(
            availableWidth = 760.dp,
            preferredTileWidth = 352.dp,
            minTileWidth = 304.dp,
            columnGap = 32.dp,
            preferredOuterPadding = 32.dp
        )

        assertEquals(2, layout.columns)
        assertEquals(12.dp.value, layout.outerHorizontalPadding.value, 0.01f)
        assertEquals(352.dp.value, layout.deckWidth.value, 0.01f)
    }

    @Test
    fun tabletAndDesktop_keepFullOuterPaddingAndFillRowEvenly() {
        val tablet = resolveDeckGridLayout(
            availableWidth = 840.dp,
            preferredTileWidth = 352.dp,
            minTileWidth = 304.dp,
            columnGap = 32.dp,
            preferredOuterPadding = 32.dp
        )
        assertEquals(2, tablet.columns)
        assertEquals(32.dp.value, tablet.outerHorizontalPadding.value, 0.01f)
        assertEquals(372.dp.value, tablet.deckWidth.value, 0.01f)

        val desktop = resolveDeckGridLayout(
            availableWidth = 1280.dp,
            preferredTileWidth = 352.dp,
            minTileWidth = 304.dp,
            columnGap = 32.dp,
            preferredOuterPadding = 32.dp
        )
        assertEquals(3, desktop.columns)
        assertEquals(32.dp.value, desktop.outerHorizontalPadding.value, 0.01f)
        assertEquals(384.dp.value, desktop.deckWidth.value, 0.01f)
    }

    @Test
    fun longerLocalizedLabels_stillFitTwoColumnsOn700dpFoldableWithoutClipping() {
        // Wider measured Study split button (e.g. Spanish "Estudiar" / scaled font).
        val layout = resolveDeckGridLayout(
            availableWidth = 700.dp,
            preferredTileWidth = 370.dp,
            minTileWidth = 322.dp,
            columnGap = 32.dp,
            preferredOuterPadding = 32.dp
        )

        assertEquals(2, layout.columns)
        assertEquals(12.dp.value, layout.outerHorizontalPadding.value, 0.01f)
        assertTrue(layout.deckWidth >= 322.dp)
    }

    @Test
    fun desktopSplitSnapStops_matchResolvedColumnCountOneToOne() {
        val configs = listOf(
            Triple(CompactDimensions, 316.dp, 268.dp),
            Triple(NormalDimensions, 332.dp, 284.dp),
            Triple(ComfortableDimensions, 352.dp, 304.dp)
        )

        configs.forEach { (dims, fullWidth, minWidth) ->
            val stops = computeDecksColumnSnapWidths(
                screenWidth = 1920.dp,
                dimensions = dims,
                minPaneWidth = 320.dp,
                columnTileWidth = fullWidth
            )
            assertTrue("Expected at least 3 snap stops on 1920dp desktop", stops.size >= 3)
            stops.forEachIndexed { idx, stopWidth ->
                val expectedCols = idx + 1
                val layout = resolveDeckGridLayout(
                    availableWidth = stopWidth,
                    preferredTileWidth = fullWidth,
                    minTileWidth = minWidth,
                    columnGap = dims.spacingLarge,
                    preferredOuterPadding = dims.paddingLarge
                )
                assertEquals(
                    "Stop $expectedCols should render exactly $expectedCols columns",
                    expectedCols,
                    layout.columns
                )
                assertEquals(dims.paddingLarge.value, layout.outerHorizontalPadding.value, 0.01f)
                assertEquals(fullWidth.value, layout.deckWidth.value, 0.05f)
            }
        }
    }
}
