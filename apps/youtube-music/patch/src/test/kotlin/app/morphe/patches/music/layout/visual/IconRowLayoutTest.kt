/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.music.layout.visual

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

private const val NATIVE_LABEL_INSET_DP = 80

/** The list rows of the RVX screens: a 24 dp icon view, then its end margin, then the label. */
private const val RVX_ICON_VIEW_DP = 24

class IconRowLayoutTest {
    private val combinations = listOf(
        Triple(false, false, "regular native row"),
        Triple(false, true, "regular RVX row"),
        Triple(true, false, "stock-size native row"),
        Triple(true, true, "stock-size RVX row"),
    )

    @Test
    fun labelIsCloserToTheIconThanMusicsNativeRowAndTheIconStaysPut() {
        combinations.forEach { (stockSize, rvxRow, name) ->
            val geometry = iconRowGeometry(stockSize, rvxRow)

            assertTrue("$name label inset ${geometry.titleInsetDp}", geometry.titleInsetDp < NATIVE_LABEL_INSET_DP)
            // The native list and the stock-size RVX rows start their icon at Music's 24 dp row padding.
            // Regular RVX rows used the framework row, which starts it 4 dp earlier.
            val expectedIconStart = if (rvxRow && !stockSize) 20 else 24
            assertEquals("$name icon start", expectedIconStart, geometry.paddingStartDp)
            val frameWidthDp = geometry.titleInsetDp - geometry.paddingStartDp
            assertTrue("$name icon fits the frame", frameWidthDp >= geometry.iconSizeDp)
        }
    }

    @Test
    fun glyphToLabelGapMatchesYouTubeSettingsInEveryStyle() {
        combinations.forEach { (stockSize, rvxRow, name) ->
            val geometry = iconRowGeometry(stockSize, rvxRow)
            val glyphInset = if (stockSize) STOCK_GLYPH_RIGHT_INSET_DP else BOX_GLYPH_RIGHT_INSET_DP

            val gapDp = geometry.titleInsetDp - (geometry.paddingStartDp + geometry.iconSizeDp - glyphInset)

            // YouTube's native settings measure 19.3 dp, Music's native row 25.9 dp (regular) and 35 dp (stock size).
            assertTrue("$name gap $gapDp", abs(gapDp - 21.0) <= 1.0)
        }
    }

    @Test
    fun rvxListRowsLeaveTheSameGapAfterTheGlyph() {
        listOf(false, true).forEach { stockSize ->
            val iconSizeDp = if (stockSize) STOCK_PREFERENCE_ICON_SIZE_DP else DEFAULT_PREFERENCE_ICON_SIZE_DP
            val glyphInset = if (stockSize) STOCK_GLYPH_RIGHT_INSET_DP else BOX_GLYPH_RIGHT_INSET_DP
            val drawnInset = glyphInset * RVX_ICON_VIEW_DP / iconSizeDp

            val gapDp = drawnInset + rvxListIconMarginEndDp(stockSize)

            assertTrue("stock size $stockSize gap $gapDp", abs(gapDp - 21.0) <= 1.0)
        }
    }
}
