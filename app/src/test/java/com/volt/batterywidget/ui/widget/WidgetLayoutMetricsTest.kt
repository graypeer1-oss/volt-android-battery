package com.volt.batterywidget.ui.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLayoutMetricsTest {

    @Test
    fun `square widgets use standard square mode and scale ring to ~55-60 percent of usable width`() {
        val sizes = listOf(115f, 160f, 200f, 240f)
        for (side in sizes) {
            val metrics = WidgetLayoutCalculator.calculate(
                widthDp = side,
                heightDp = side,
                percentText = "78%"
            )
            assertEquals(WidgetLayoutMode.STANDARD_SQUARE, metrics.mode)

            val usableWidth = side - metrics.containerPaddingDp * 2f
            val usableHeight = side - metrics.containerPaddingDp * 2f
            val widthRatio = metrics.ringDp / usableWidth

            assertTrue("Expected ratio in 0.55..0.60 for $side, got $widthRatio", widthRatio in 0.54f..0.61f)
            assertTrue("Expected ring + status to fit height for $side", metrics.ringDp + metrics.statusSpacerDp + 18f <= usableHeight)
            assertTrue("Expected stroke ratio near 1:13 for $side", (metrics.ringDp / metrics.strokeDp) in 12f..14f)
        }
    }

    @Test
    fun `three digit percent uses slightly smaller font than two digit percent`() {
        val m78 = WidgetLayoutCalculator.calculate(180f, 180f, "78%")
        val m100 = WidgetLayoutCalculator.calculate(180f, 180f, "100%")
        assertTrue(m100.valueFontSp < m78.valueFontSp)
    }

    @Test
    fun `1x1 compact widget stays compact without clipping`() {
        val metrics = WidgetLayoutCalculator.calculate(64f, 64f, "85%")
        assertEquals(WidgetLayoutMode.COMPACT_1X1, metrics.mode)
        val usableSide = 64f - metrics.containerPaddingDp * 2f
        assertTrue(metrics.ringDp <= usableSide)
        assertTrue(metrics.ringDp >= 40f)
    }

    @Test
    fun `3x1 horizontal widget preserves horizontal layout and fits height`() {
        val metrics = WidgetLayoutCalculator.calculate(220f, 72f, "64%")
        assertEquals(WidgetLayoutMode.HORIZONTAL_3X1, metrics.mode)
        val usableHeight = 72f - metrics.containerPaddingDp * 2f
        assertTrue(metrics.ringDp <= usableHeight)
        assertTrue(metrics.ringDp >= 44f)
    }

    @Test
    fun `insufficient height switches to compact mode instead of clipping status`() {
        val shortSquare = WidgetLayoutCalculator.calculate(140f, 110f, "88%")
        assertEquals(WidgetLayoutMode.COMPACT_1X1, shortSquare.mode)
        val usableHeight = 110f - shortSquare.containerPaddingDp * 2f
        assertTrue(shortSquare.ringDp <= usableHeight)

        val highFontScale = WidgetLayoutCalculator.calculate(128f, 124f, "88%", fontScale = 1.4f)
        assertEquals(WidgetLayoutMode.COMPACT_1X1, highFontScale.mode)
    }

    @Test
    fun `standard square reserves enough height for scaled status text`() {
        val metrics = WidgetLayoutCalculator.calculate(160f, 160f, "88%", fontScale = 1.3f)
        assertEquals(WidgetLayoutMode.STANDARD_SQUARE, metrics.mode)
        val usableHeight = 160f - metrics.containerPaddingDp * 2f
        val minStatusHeight = metrics.statusFontSp * 1.3f * 1.4f
        assertTrue(metrics.ringDp + metrics.statusSpacerDp + minStatusHeight <= usableHeight)
    }
}
