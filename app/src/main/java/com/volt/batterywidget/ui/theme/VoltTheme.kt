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
    val LightBackground = Color(0xFFF4F5F7)
    val LightCard = Color(0xFFFFFFFF)
    val LightBorder = Color(0xFFE5E8EE)
    val LightTextPrimary = Color(0xFF111315)
    val LightTextSecondary = Color(0xFF5C616B)
    val LightSegmentedBg = Color(0xFFE5E8EE)
    val LightAccent = Color(0xFF265D42)
    val LightPillBg = Color(0xFFEEF3EF)
    val LightPreviewStage = Color(0xFFDCE5EE)

    val DarkBackground = Color(0xFF111315)
    val DarkCard = Color(0xFF1C1F24)
    val DarkBorder = Color(0xFF2A2F37)
    val DarkTextPrimary = Color(0xFFF8F9FB)
    val DarkTextSecondary = Color(0xFF9AA1AC)
    val DarkSegmentedBg = Color(0xFF111315)
    val DarkSegmentedActive = Color(0xFF2A2F37)
    val DarkAccent = Color(0xFF7FD3A8)
    val DarkPillBg = Color(0xFF161E1A)
    val DarkPreviewStage = Color(0xFF121D1A)
}

private val VoltLightScheme = lightColorScheme(
    primary = Color(0xFF1A1C1E),
    onPrimary = Color(0xFFFFFFFF),
    secondary = VoltPalette.LightAccent,
    onSecondary = Color(0xFFFFFFFF),
    background = VoltPalette.LightBackground,
    onBackground = VoltPalette.LightTextPrimary,
    surface = VoltPalette.LightCard,
    onSurface = VoltPalette.LightTextPrimary,
    surfaceVariant = VoltPalette.LightSegmentedBg,
    onSurfaceVariant = VoltPalette.LightTextSecondary,
    outline = VoltPalette.LightBorder
)

private val VoltDarkScheme = darkColorScheme(
    primary = Color(0xFFECEFF4),
    onPrimary = Color(0xFF111315),
    secondary = VoltPalette.DarkAccent,
    onSecondary = Color(0xFF111315),
    background = VoltPalette.DarkBackground,
    onBackground = VoltPalette.DarkTextPrimary,
    surface = VoltPalette.DarkCard,
    onSurface = VoltPalette.DarkTextPrimary,
    surfaceVariant = VoltPalette.DarkSegmentedActive,
    onSurfaceVariant = VoltPalette.DarkTextSecondary,
    outline = VoltPalette.DarkBorder
)

@Composable
fun VoltTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VoltDarkScheme else VoltLightScheme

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
        return resolveWidgetColorsFromAccent(
            baseAccentArgb = baseAccentArgb,
            preferences = preferences,
            freshness = freshness,
            isDark = isDark
        )
    }

    fun resolveWidgetColorsFromAccent(
        baseAccentArgb: Int,
        preferences: VoltUiPreferences,
        freshness: ReadingFreshness,
        isDark: Boolean
    ): ResolvedWidgetColors {
        val isHighContrast = preferences.contrastLevel == ContrastLevel.HIGH
        val transparencyPercent = preferences.backgroundTransparencyPercent.coerceIn(0, 100)
        val surfaceAlpha = (100 - transparencyPercent) / 100f
        val isVisuallyTransparent = transparencyPercent >= 50 || preferences.surfaceStyle == SurfaceStyle.TRANSPARENT

        val baseSurface = if (isDark) VoltPalette.DarkCard else VoltPalette.LightCard
        val surfaceArgb = if (transparencyPercent >= 100) {
            Color.Transparent.toArgb()
        } else {
            baseSurface.copy(alpha = surfaceAlpha).toArgb()
        }

        val primaryTextArgb = if (isDark) {
            VoltPalette.DarkTextPrimary.toArgb()
        } else {
            VoltPalette.LightTextPrimary.toArgb()
        }

        val secondaryTextArgb = when {
            isHighContrast -> primaryTextArgb
            isDark -> VoltPalette.DarkTextSecondary.toArgb()
            else -> VoltPalette.LightTextSecondary.toArgb()
        }

        val trackAlpha = when {
            isHighContrast && isVisuallyTransparent -> 0.42f
            isHighContrast -> 0.28f
            isVisuallyTransparent -> 0.24f
            else -> 0.16f
        }

        val accentColor = Color(baseAccentArgb)
        val effectiveArcArgb = if (freshness == ReadingFreshness.STALE) {
            accentColor.copy(alpha = 0.48f).toArgb()
        } else {
            baseAccentArgb
        }

        val trackBase = if (isDark) VoltPalette.DarkTextPrimary else VoltPalette.LightTextPrimary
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
