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
    private const val MIN_STANDARD_RING_DP = 52f

    fun calculate(
        widthDp: Float,
        heightDp: Float,
        percentText: String,
        fontScale: Float = 1f
    ): WidgetLayoutMetrics {
        val safeWidth = widthDp.coerceAtLeast(44f)
        val safeHeight = heightDp.coerceAtLeast(44f)
        val isThreeDigitsOrDash = percentText.length >= 4 // e.g., "100%"
        val safeFontScale = fontScale.coerceIn(0.85f, 1.5f)

        val isHorizontal = safeWidth >= 170f &&
            safeHeight < 126f &&
            (safeWidth / safeHeight) >= 1.45f

        if (isHorizontal) {
            val padding = (safeHeight * 0.11f).coerceIn(8f, 12f)
            val usableHeight = (safeHeight - padding * 2f).coerceAtLeast(40f)
            val ring = (usableHeight * 0.90f).coerceIn(44f, 84f)
            val stroke = (ring / PURE_STROKE_RATIO).coerceAtLeast(3.6f)
            val fontScaleRatio = if (isThreeDigitsOrDash) 0.23f else 0.26f
            val valueFont = (ring * fontScaleRatio).coerceIn(12f, 22f)
            val statusFont = (usableHeight * 0.19f).coerceIn(11f, 15f)
            return WidgetLayoutMetrics(
                mode = WidgetLayoutMode.HORIZONTAL_3X1,
                containerPaddingDp = padding,
                ringDp = ring,
                strokeDp = stroke,
                valueFontSp = valueFont,
                statusFontSp = statusFont,
                statusSpacerDp = 0f
            )
        }

        if (safeWidth >= 104f && safeHeight >= 122f) {
            val minSide = min(safeWidth, safeHeight)
            val padding = (minSide * 0.07f).coerceIn(8f, 14f)
            val usableWidth = safeWidth - padding * 2f
            val usableHeight = safeHeight - padding * 2f
            val spacer = (usableHeight * 0.045f).coerceIn(4f, 8f)
            val statusFont = (minSide * 0.085f).coerceIn(12f, 15f)
            val reservedStatusHeight = statusFont * safeFontScale * 1.45f + 6f
            val maxByHeight = usableHeight - reservedStatusHeight - spacer

            if (usableWidth >= 72f && maxByHeight >= MIN_STANDARD_RING_DP) {
                val targetByWidth = usableWidth * SQUARE_TARGET_WIDTH_RATIO
                val ring = min(targetByWidth, maxByHeight).coerceAtLeast(MIN_STANDARD_RING_DP)
                val stroke = (ring / PURE_STROKE_RATIO).coerceAtLeast(4f)
                val fontScaleRatio = if (isThreeDigitsOrDash) 0.25f else 0.29f
                val valueFont = (ring * fontScaleRatio).coerceIn(15f, 38f)

                return WidgetLayoutMetrics(
                    mode = WidgetLayoutMode.STANDARD_SQUARE,
                    containerPaddingDp = padding,
                    ringDp = ring,
                    strokeDp = stroke,
                    valueFontSp = valueFont,
                    statusFontSp = statusFont,
                    statusSpacerDp = spacer
                )
            }
        }

        val minSide = min(safeWidth, safeHeight)
        val padding = (minSide * 0.08f).coerceIn(4f, 10f)
        val usableSide = (minSide - padding * 2f).coerceAtLeast(36f)
        val ring = (usableSide * 0.92f).coerceIn(36f, 96f)
        val stroke = (ring / PURE_STROKE_RATIO).coerceAtLeast(3.2f)
        val fontScaleRatio = if (isThreeDigitsOrDash) 0.23f else 0.27f
        val valueFont = (ring * fontScaleRatio).coerceIn(11f, 24f)

        return WidgetLayoutMetrics(
            mode = WidgetLayoutMode.COMPACT_1X1,
            containerPaddingDp = padding,
            ringDp = ring,
            strokeDp = stroke,
            valueFontSp = valueFont,
            statusFontSp = 11f,
            statusSpacerDp = 0f
        )
    }
}
