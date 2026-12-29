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
    fun desktopSplitSnapStops_matchResolvedColumnCountAndEqualTileWidthsAcrossBothPanes() {
        val configs = listOf(
            Triple(CompactDimensions, 316.dp, 268.dp),
            Triple(NormalDimensions, 332.dp, 284.dp),
            Triple(ComfortableDimensions, 352.dp, 304.dp)
        )
        val desktopWidths = listOf(1200.dp, 1440.dp, 1920.dp)
        val divider = 1.dp

        desktopWidths.forEach { screenWidth ->
            configs.forEach { (dims, fullWidth, minWidth) ->
                val stops = computeDecksColumnSnapWidths(
                    screenWidth = screenWidth,
                    dimensions = dims,
                    minPaneWidth = 320.dp,
                    dividerThickness = divider,
                    columnTileWidth = fullWidth
                )
                assertTrue("Expected at least 1 snap stop on $screenWidth", stops.isNotEmpty())
                val totalColumns = stops.size + 1
                stops.forEachIndexed { idx, leftWidth ->
                    val expectedLeftCols = idx + 1
                    val expectedRightCols = totalColumns - expectedLeftCols
                    val rightWidth = screenWidth - divider - leftWidth

                    val leftLayout = resolveDeckGridLayout(
                        availableWidth = leftWidth,
                        preferredTileWidth = fullWidth,
                        minTileWidth = minWidth,
                        columnGap = dims.spacingLarge,
                        preferredOuterPadding = dims.paddingLarge
                    )
                    val rightLayout = resolveDeckGridLayout(
                        availableWidth = rightWidth,
                        preferredTileWidth = fullWidth,
                        minTileWidth = minWidth,
                        columnGap = dims.spacingLarge,
                        preferredOuterPadding = dims.paddingLarge
                    )

                    assertEquals(
                        "Left stop $expectedLeftCols on $screenWidth should render $expectedLeftCols cols",
                        expectedLeftCols,
                        leftLayout.columns
                    )
                    assertEquals(
                        "Right pane for stop $expectedLeftCols on $screenWidth should render $expectedRightCols cols",
                        expectedRightCols,
                        rightLayout.columns
                    )
                    assertEquals(dims.paddingLarge.value, leftLayout.outerHorizontalPadding.value, 0.01f)
                    assertEquals(dims.paddingLarge.value, rightLayout.outerHorizontalPadding.value, 0.01f)
                    assertTrue(leftLayout.deckWidth >= fullWidth - 0.05.dp)
                    assertEquals(
                        "Deck and Set tiles must have equal width on $screenWidth stop $expectedLeftCols",
                        leftLayout.deckWidth.value,
                        rightLayout.deckWidth.value,
                        0.05f
                    )
                }
            }
        }
    }
}
