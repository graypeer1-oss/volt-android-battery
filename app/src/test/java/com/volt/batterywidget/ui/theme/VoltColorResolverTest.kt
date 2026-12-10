package com.volt.batterywidget.ui.theme

import com.volt.batterywidget.domain.AccentMode
import com.volt.batterywidget.domain.ContrastLevel
import com.volt.batterywidget.domain.ManualPaletteColor
import com.volt.batterywidget.domain.ReadingFreshness
import com.volt.batterywidget.domain.SurfaceStyle
import com.volt.batterywidget.domain.VoltUiPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class VoltColorResolverTest {

    private fun alphaOf(argb: Int): Int = (argb ushr 24) and 0xFF

    @Test
    fun `background transparency affects only surface alpha while keeping ring and text opaque`() {
        val basePrefs = VoltUiPreferences(
            accentMode = AccentMode.MANUAL,
            manualColor = ManualPaletteColor.INDIGO,
            surfaceStyle = SurfaceStyle.ADAPTIVE,
            backgroundTransparencyPercent = 0,
            contrastLevel = ContrastLevel.STANDARD
        )

        val opaque = VoltColorResolver.resolveWidgetColorsFromAccent(
            baseAccentArgb = ManualPaletteColor.INDIGO.darkHex.toInt(),
            preferences = basePrefs.copy(backgroundTransparencyPercent = 0),
            freshness = ReadingFreshness.FRESH,
            isDark = true
        )
        assertEquals(255, alphaOf(opaque.surfaceArgb))
        assertEquals(255, alphaOf(opaque.accentArcArgb))
        assertEquals(255, alphaOf(opaque.primaryTextArgb))
        assertEquals(255, alphaOf(opaque.secondaryTextArgb))

        val half = VoltColorResolver.resolveWidgetColorsFromAccent(
            baseAccentArgb = ManualPaletteColor.INDIGO.darkHex.toInt(),
            preferences = basePrefs.copy(backgroundTransparencyPercent = 50),
            freshness = ReadingFreshness.FRESH,
            isDark = true
        )
        assertEquals(128, alphaOf(half.surfaceArgb))
        assertEquals(255, alphaOf(half.accentArcArgb))
        assertEquals(255, alphaOf(half.primaryTextArgb))
        assertEquals(255, alphaOf(half.secondaryTextArgb))

        val fullTransparent = VoltColorResolver.resolveWidgetColorsFromAccent(
            baseAccentArgb = ManualPaletteColor.INDIGO.darkHex.toInt(),
            preferences = basePrefs.copy(backgroundTransparencyPercent = 100, surfaceStyle = SurfaceStyle.TRANSPARENT),
            freshness = ReadingFreshness.FRESH,
            isDark = true
        )
        assertEquals(0, alphaOf(fullTransparent.surfaceArgb))
        assertEquals(255, alphaOf(fullTransparent.accentArcArgb))
        assertEquals(255, alphaOf(fullTransparent.primaryTextArgb))
        assertEquals(255, alphaOf(fullTransparent.secondaryTextArgb))
    }
}
