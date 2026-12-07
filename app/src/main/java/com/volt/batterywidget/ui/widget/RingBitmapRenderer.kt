package com.volt.batterywidget.ui.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.volt.batterywidget.domain.BatteryChargeStatus
import com.volt.batterywidget.domain.ReadingFreshness

object RingBitmapRenderer {

    /**
     * Renders a PURE 1:13 ring bitmap with Round cap for Glance RemoteViews.
     */
    fun renderRingBitmap(
        sizePx: Int,
        strokePx: Float,
        percent: Int?,
        status: BatteryChargeStatus,
        freshness: ReadingFreshness,
        arcColorArgb: Int,
        trackColorArgb: Int,
        showCompactBolt: Boolean
    ): Bitmap {
        val safeSize = sizePx.coerceAtLeast(48)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val inset = strokePx / 2f + 2f
        val rect = RectF(inset, inset, safeSize - inset, safeSize - inset)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            color = trackColorArgb
            if (freshness == ReadingFreshness.STALE) {
                pathEffect = DashPathEffect(floatArrayOf(strokePx * 1.4f, strokePx * 1.1f), 0f)
            }
        }
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)

        if (percent != null && percent > 0 && freshness != ReadingFreshness.UNAVAILABLE) {
            val sweepAngle = (360f * (percent.coerceIn(0, 100) / 100f))
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeWidth = strokePx
                color = arcColorArgb
            }
            canvas.drawArc(rect, -90f, sweepAngle, false, arcPaint)
        }

        if (showCompactBolt && status == BatteryChargeStatus.CHARGING) {
            drawCompactChargingBolt(canvas, safeSize.toFloat(), arcColorArgb)
        }

        return bitmap
    }

    private fun drawCompactChargingBolt(canvas: Canvas, sizePx: Float, colorArgb: Int) {
        val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = colorArgb
        }
        val cx = sizePx / 2f
        val cy = sizePx * 0.75f
        val scale = sizePx / 72f

        val path = Path().apply {
            moveTo(cx + 1.5f * scale, cy - 6.5f * scale)
            lineTo(cx - 4.0f * scale, cy + 0.5f * scale)
            lineTo(cx - 0.3f * scale, cy + 0.5f * scale)
            lineTo(cx - 1.5f * scale, cy + 6.5f * scale)
            lineTo(cx + 4.0f * scale, cy - 0.5f * scale)
            lineTo(cx + 0.3f * scale, cy - 0.5f * scale)
            close()
        }
        canvas.drawPath(path, boltPaint)
    }
}
