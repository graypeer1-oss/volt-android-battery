package com.volt.batterywidget.ui.widget

import kotlin.math.min

enum class WidgetLayoutMode {
    COMPACT_1X1,
    STANDARD_SQUARE,
    HORIZONTAL_3X1
}

data class WidgetLayoutMetrics(
    val mode: WidgetLayoutMode,
    val containerPaddingDp: Float,
    val ringDp: Float,
    val strokeDp: Float,
    val valueFontSp: Float,
    val statusFontSp: Float,
    val statusSpacerDp: Float
)

object WidgetLayoutCalculator {
    private const val PURE_STROKE_RATIO = 13f
    private const val SQUARE_TARGET_WIDTH_RATIO = 0.59f
    private const val STATUS_RESERVED_HEIGHT_DP = 24f

    fun calculate(
        widthDp: Float,
        heightDp: Float,
        percentText: String
    ): WidgetLayoutMetrics {
        val safeWidth = widthDp.coerceAtLeast(48f)
        val safeHeight = heightDp.coerceAtLeast(48f)
        val isThreeDigitsOrDash = percentText.length >= 4 // e.g., "100%"

        val mode = when {
            safeWidth >= 170f && safeHeight < 105f -> WidgetLayoutMode.HORIZONTAL_3X1
            safeWidth < 96f || safeHeight < 96f -> WidgetLayoutMode.COMPACT_1X1
            else -> WidgetLayoutMode.STANDARD_SQUARE
        }

        return when (mode) {
            WidgetLayoutMode.COMPACT_1X1 -> {
                val padding = 6f
                val usableSide = (min(safeWidth, safeHeight) - padding * 2f).coerceAtLeast(36f)
                val ring = (usableSide * 0.90f).coerceIn(40f, 76f)
                val stroke = (ring / PURE_STROKE_RATIO).coerceAtLeast(3.5f)
                val fontScale = if (isThreeDigitsOrDash) 0.23f else 0.27f
                val valueFont = (ring * fontScale).coerceIn(11f, 20f)
                WidgetLayoutMetrics(
                    mode = mode,
                    containerPaddingDp = padding,
                    ringDp = ring,
                    strokeDp = stroke,
                    valueFontSp = valueFont,
                    statusFontSp = 11f,
                    statusSpacerDp = 0f
                )
            }

            WidgetLayoutMode.HORIZONTAL_3X1 -> {
                val padding = 10f
                val usableHeight = (safeHeight - padding * 2f).coerceAtLeast(44f)
                val ring = (usableHeight * 0.92f).coerceIn(48f, 76f)
                val stroke = (ring / PURE_STROKE_RATIO).coerceAtLeast(4f)
                val fontScale = if (isThreeDigitsOrDash) 0.23f else 0.26f
                val valueFont = (ring * fontScale).coerceIn(13f, 20f)
                val statusFont = (usableHeight * 0.20f).coerceIn(12f, 15f)
                WidgetLayoutMetrics(
                    mode = mode,
                    containerPaddingDp = padding,
                    ringDp = ring,
                    strokeDp = stroke,
                    valueFontSp = valueFont,
                    statusFontSp = statusFont,
                    statusSpacerDp = 0f
                )
            }

            WidgetLayoutMode.STANDARD_SQUARE -> {
                val minSide = min(safeWidth, safeHeight)
                val padding = (minSide * 0.07f).coerceIn(8f, 14f)
                val usableWidth = (safeWidth - padding * 2f).coerceAtLeast(72f)
                val usableHeight = (safeHeight - padding * 2f).coerceAtLeast(72f)
                val spacer = (usableHeight * 0.045f).coerceIn(4f, 8f)

                val targetByWidth = usableWidth * SQUARE_TARGET_WIDTH_RATIO
                val maxByHeight = (usableHeight - STATUS_RESERVED_HEIGHT_DP - spacer).coerceAtLeast(48f)
                val ring = min(targetByWidth, maxByHeight).coerceAtLeast(52f)
                val stroke = (ring / PURE_STROKE_RATIO).coerceAtLeast(4f)

                val fontScale = if (isThreeDigitsOrDash) 0.25f else 0.29f
                val valueFont = (ring * fontScale).coerceIn(15f, 38f)
                val statusFont = (minSide * 0.085f).coerceIn(12f, 15f)

                WidgetLayoutMetrics(
                    mode = mode,
                    containerPaddingDp = padding,
                    ringDp = ring,
                    strokeDp = stroke,
                    valueFontSp = valueFont,
                    statusFontSp = statusFont,
                    statusSpacerDp = spacer
                )
            }
        }
    }
}
