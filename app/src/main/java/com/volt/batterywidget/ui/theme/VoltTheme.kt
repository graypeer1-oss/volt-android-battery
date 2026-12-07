package com.volt.batterywidget.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.volt.batterywidget.domain.AccentMode
import com.volt.batterywidget.domain.ContrastLevel
import com.volt.batterywidget.domain.ManualPaletteColor
import com.volt.batterywidget.domain.ReadingFreshness
import com.volt.batterywidget.domain.SurfaceStyle
import com.volt.batterywidget.domain.VoltUiPreferences

object VoltPalette {
    val LightBackground = Color(0xFFF6F7F9)
    val LightCard = Color(0xFFFFFFFF)
    val LightBorder = Color(0xFFE3E6EB)
    val LightTextPrimary = Color(0xFF141619)
    val LightTextSecondary = Color(0xFF5A626E)

    val DarkBackground = Color(0xFF111316)
    val DarkCard = Color(0xFF1A1D22)
    val DarkBorder = Color(0xFF2B3038)
    val DarkTextPrimary = Color(0xFFF2F4F8)
    val DarkTextSecondary = Color(0xFFA2AAB6)
}

private val VoltLightScheme = lightColorScheme(
    primary = Color(0xFF1A1C1E),
    onPrimary = Color(0xFFFFFFFF),
    background = VoltPalette.LightBackground,
    onBackground = VoltPalette.LightTextPrimary,
    surface = VoltPalette.LightCard,
    onSurface = VoltPalette.LightTextPrimary,
    surfaceVariant = Color(0xFFECEFF4),
    onSurfaceVariant = VoltPalette.LightTextSecondary,
    outline = VoltPalette.LightBorder
)

private val VoltDarkScheme = darkColorScheme(
    primary = Color(0xFFECEFF4),
    onPrimary = Color(0xFF141619),
    background = VoltPalette.DarkBackground,
    onBackground = VoltPalette.DarkTextPrimary,
    surface = VoltPalette.DarkCard,
    onSurface = VoltPalette.DarkTextPrimary,
    surfaceVariant = Color(0xFF23272E),
    onSurfaceVariant = VoltPalette.DarkTextSecondary,
    outline = VoltPalette.DarkBorder
)

@Composable
fun VoltTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> VoltDarkScheme
        else -> VoltLightScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

data class ResolvedWidgetColors(
    val surfaceArgb: Int,
    val primaryTextArgb: Int,
    val secondaryTextArgb: Int,
    val accentArcArgb: Int,
    val trackArgb: Int,
    val trackAlpha: Float
)

object VoltColorResolver {
    fun resolveSystemAccentArgb(context: Context, isDark: Boolean): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scheme = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            scheme.primary.toArgb()
        } else {
            val fallback = if (isDark) ManualPaletteColor.GRAPHITE.darkHex else ManualPaletteColor.GRAPHITE.lightHex
            fallback.toInt()
        }
    }

    fun resolveWidgetColors(
        context: Context,
        preferences: VoltUiPreferences,
        freshness: ReadingFreshness,
        isDark: Boolean
    ): ResolvedWidgetColors {
        val baseAccentArgb = when (preferences.accentMode) {
            AccentMode.SYSTEM -> resolveSystemAccentArgb(context, isDark)
            AccentMode.MANUAL -> {
                val hex = if (isDark) preferences.manualColor.darkHex else preferences.manualColor.lightHex
                hex.toInt()
            }
        }

        val isHighContrast = preferences.contrastLevel == ContrastLevel.HIGH
        val surfaceArgb = when (preferences.surfaceStyle) {
            SurfaceStyle.ADAPTIVE -> {
                if (isDark) Color(0xFF1A1D22).toArgb() else Color(0xFFFFFFFF).toArgb()
            }
            SurfaceStyle.TRANSPARENT -> Color.Transparent.toArgb()
        }

        val primaryTextArgb = when {
            preferences.surfaceStyle == SurfaceStyle.TRANSPARENT && !isDark -> Color(0xFF141619).toArgb()
            isDark -> Color(0xFFF2F4F8).toArgb()
            else -> Color(0xFF141619).toArgb()
        }

        val secondaryTextArgb = when {
            isHighContrast -> primaryTextArgb
            isDark -> Color(0xFFA2AAB6).toArgb()
            else -> Color(0xFF5A626E).toArgb()
        }

        val trackAlpha = when {
            isHighContrast && preferences.surfaceStyle == SurfaceStyle.TRANSPARENT -> 0.42f
            isHighContrast -> 0.28f
            preferences.surfaceStyle == SurfaceStyle.TRANSPARENT -> 0.24f
            else -> 0.16f
        }

        val accentColor = Color(baseAccentArgb)
        val effectiveArcArgb = if (freshness == ReadingFreshness.STALE) {
            accentColor.copy(alpha = 0.48f).toArgb()
        } else {
            baseAccentArgb
        }

        val trackBase = if (isDark) Color(0xFFF2F4F8) else Color(0xFF141619)
        val trackArgb = trackBase.copy(alpha = trackAlpha).toArgb()

        return ResolvedWidgetColors(
            surfaceArgb = surfaceArgb,
            primaryTextArgb = primaryTextArgb,
            secondaryTextArgb = secondaryTextArgb,
            accentArcArgb = effectiveArcArgb,
            trackArgb = trackArgb,
            trackAlpha = trackAlpha
        )
    }
}
