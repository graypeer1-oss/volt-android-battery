package com.volt.batterywidget.ui.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.volt.batterywidget.data.VoltPreferencesRepository
import com.volt.batterywidget.domain.AppThemeMode
import com.volt.batterywidget.domain.BatterySnapshot
import com.volt.batterywidget.domain.FreshnessEvaluator
import com.volt.batterywidget.domain.ReadingFreshness
import com.volt.batterywidget.domain.SurfaceStyle
import com.volt.batterywidget.domain.VoltUiPreferences
import com.volt.batterywidget.domain.WidgetCopyFormatter
import com.volt.batterywidget.ui.theme.VoltColorResolver
import com.volt.batterywidget.work.BatteryRefreshCoordinator

class VoltGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = VoltPreferencesRepository(context)
        val initialPrefs = repository.getPreferences()
        val initialSnapshot = repository.getSnapshot()

        provideContent {
            val prefs by repository.preferencesFlow.collectAsState(initial = initialPrefs)
            val snapshot by repository.snapshotFlow.collectAsState(initial = initialSnapshot)
            VoltWidgetContent(
                preferences = prefs,
                snapshot = snapshot
            )
        }
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        BatteryRefreshCoordinator.refreshNow(context, showRefreshingIndicator = false)
    }
}

@Composable
private fun VoltWidgetContent(
    preferences: VoltUiPreferences,
    snapshot: BatterySnapshot
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val config = context.resources.configuration
    val systemDark = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val isDark = when (preferences.appThemeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val freshness = FreshnessEvaluator.evaluate(snapshot, System.currentTimeMillis())
    val colors = VoltColorResolver.resolveWidgetColors(
        context = context,
        preferences = preferences,
        freshness = freshness,
        isDark = isDark
    )

    val percentText = WidgetCopyFormatter.formatPercent(snapshot.percent)
    val metrics = WidgetLayoutCalculator.calculate(
        widthDp = size.width.value,
        heightDp = size.height.value,
        percentText = percentText,
        fontScale = config.fontScale
    )

    key(
        preferences,
        snapshot.percent,
        snapshot.status,
        snapshot.timestampMillis,
        freshness,
        size.width.value,
        size.height.value
    ) {
        val isFullyTransparent = preferences.backgroundTransparencyPercent >= 100
        val containerModifier = if (isFullyTransparent) {
            GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .background(Color.Transparent)
                .clickable(actionRunCallback<RefreshWidgetAction>())
        } else {
            GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .cornerRadius(24.dp)
                .background(Color(colors.surfaceArgb))
                .clickable(actionRunCallback<RefreshWidgetAction>())
        }

        Box(
            modifier = containerModifier.padding(metrics.containerPaddingDp.dp),
            contentAlignment = Alignment.Center
        ) {
            when (metrics.mode) {
                WidgetLayoutMode.HORIZONTAL_3X1 -> HorizontalWidgetLayout(
                    snapshot = snapshot,
                    freshness = freshness,
                    metrics = metrics,
                    arcColorArgb = colors.accentArcArgb,
                    trackColorArgb = colors.trackArgb,
                    primaryTextArgb = colors.primaryTextArgb,
                    secondaryTextArgb = colors.secondaryTextArgb
                )
                WidgetLayoutMode.COMPACT_1X1 -> CompactWidgetLayout(
                    snapshot = snapshot,
                    freshness = freshness,
                    metrics = metrics,
                    arcColorArgb = colors.accentArcArgb,
                    trackColorArgb = colors.trackArgb,
                    primaryTextArgb = colors.primaryTextArgb
                )
                WidgetLayoutMode.STANDARD_SQUARE -> StandardWidgetLayout(
                    snapshot = snapshot,
                    freshness = freshness,
                    metrics = metrics,
                    arcColorArgb = colors.accentArcArgb,
                    trackColorArgb = colors.trackArgb,
                    primaryTextArgb = colors.primaryTextArgb,
                    secondaryTextArgb = colors.secondaryTextArgb
                )
            }
        }
    }
}

@Composable
private fun CompactWidgetLayout(
    snapshot: BatterySnapshot,
    freshness: ReadingFreshness,
    metrics: WidgetLayoutMetrics,
    arcColorArgb: Int,
    trackColorArgb: Int,
    primaryTextArgb: Int
) {
    val ringDp = metrics.ringDp.dp
    val density = LocalContext.current.resources.displayMetrics.density
    val bitmap = RingBitmapRenderer.renderRingBitmap(
        sizePx = (metrics.ringDp * density).toInt(),
        strokePx = metrics.strokeDp * density,
        percent = snapshot.percent,
        status = snapshot.status,
        freshness = freshness,
        arcColorArgb = arcColorArgb,
        trackColorArgb = trackColorArgb,
        showCompactBolt = true
    )

    val percentText = WidgetCopyFormatter.formatPercent(snapshot.percent)
    val statusText = WidgetCopyFormatter.formatStatusLabel(snapshot, freshness)

    Box(
        modifier = GlanceModifier
            .size(ringDp)
            .clickable(actionRunCallback<RefreshWidgetAction>()),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = "Заряд $percentText, $statusText",
            modifier = GlanceModifier.fillMaxSize()
        )
        Text(
            text = percentText,
            style = TextStyle(
                color = ColorProvider(Color(primaryTextArgb)),
                fontSize = metrics.valueFontSp.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        )
    }
}

@Composable
private fun StandardWidgetLayout(
    snapshot: BatterySnapshot,
    freshness: ReadingFreshness,
    metrics: WidgetLayoutMetrics,
    arcColorArgb: Int,
    trackColorArgb: Int,
    primaryTextArgb: Int,
    secondaryTextArgb: Int
) {
    val ringDp = metrics.ringDp.dp
    val density = LocalContext.current.resources.displayMetrics.density
    val bitmap = RingBitmapRenderer.renderRingBitmap(
        sizePx = (metrics.ringDp * density).toInt(),
        strokePx = metrics.strokeDp * density,
        percent = snapshot.percent,
        status = snapshot.status,
        freshness = freshness,
        arcColorArgb = arcColorArgb,
        trackColorArgb = trackColorArgb,
        showCompactBolt = false
    )

    val percentText = WidgetCopyFormatter.formatPercent(snapshot.percent)
    val statusText = WidgetCopyFormatter.formatStatusLabel(snapshot, freshness)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(actionRunCallback<RefreshWidgetAction>()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier.size(ringDp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = "Заряд $percentText",
                modifier = GlanceModifier.fillMaxSize()
            )
            Text(
                text = percentText,
                style = TextStyle(
                    color = ColorProvider(Color(primaryTextArgb)),
                    fontSize = metrics.valueFontSp.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            )
        }
        Spacer(modifier = GlanceModifier.height(metrics.statusSpacerDp.dp))
        Text(
            text = statusText,
            maxLines = 1,
            style = TextStyle(
                color = ColorProvider(Color(secondaryTextArgb)),
                fontSize = metrics.statusFontSp.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        )
    }
}

@Composable
private fun HorizontalWidgetLayout(
    snapshot: BatterySnapshot,
    freshness: ReadingFreshness,
    metrics: WidgetLayoutMetrics,
    arcColorArgb: Int,
    trackColorArgb: Int,
    primaryTextArgb: Int,
    secondaryTextArgb: Int
) {
    val ringDp = metrics.ringDp.dp
    val density = LocalContext.current.resources.displayMetrics.density
    val bitmap = RingBitmapRenderer.renderRingBitmap(
        sizePx = (metrics.ringDp * density).toInt(),
        strokePx = metrics.strokeDp * density,
        percent = snapshot.percent,
        status = snapshot.status,
        freshness = freshness,
        arcColorArgb = arcColorArgb,
        trackColorArgb = trackColorArgb,
        showCompactBolt = false
    )

    val percentText = WidgetCopyFormatter.formatPercent(snapshot.percent)
    val statusText = WidgetCopyFormatter.formatStatusLabel(snapshot, freshness)

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .clickable(actionRunCallback<RefreshWidgetAction>()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier.size(ringDp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = "Заряд $percentText",
                modifier = GlanceModifier.fillMaxSize()
            )
            Text(
                text = percentText,
                style = TextStyle(
                    color = ColorProvider(Color(primaryTextArgb)),
                    fontSize = metrics.valueFontSp.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            )
        }
        Spacer(modifier = GlanceModifier.width(12.dp))
        Spacer(modifier = GlanceModifier.defaultWeight())
        Text(
            text = statusText,
            maxLines = 2,
            style = TextStyle(
                color = ColorProvider(Color(secondaryTextArgb)),
                fontSize = metrics.statusFontSp.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End
            )
        )
    }
}
