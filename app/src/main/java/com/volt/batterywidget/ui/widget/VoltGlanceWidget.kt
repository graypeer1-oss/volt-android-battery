package com.volt.batterywidget.ui.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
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
import com.volt.batterywidget.domain.BatterySnapshot
import com.volt.batterywidget.domain.FreshnessEvaluator
import com.volt.batterywidget.domain.ReadingFreshness
import com.volt.batterywidget.domain.SurfaceStyle
import com.volt.batterywidget.domain.VoltUiPreferences
import com.volt.batterywidget.domain.WidgetCopyFormatter
import com.volt.batterywidget.ui.theme.VoltColorResolver
import com.volt.batterywidget.work.BatteryRefreshCoordinator

class VoltGlanceWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_1X1 = DpSize(64.dp, 64.dp)
        private val STANDARD_2X2 = DpSize(120.dp, 120.dp)
        private val HORIZONTAL_3X1 = DpSize(210.dp, 72.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_1X1, STANDARD_2X2, HORIZONTAL_3X1)
    )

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
        BatteryRefreshCoordinator.refreshNow(context, showRefreshingIndicator = true)
    }
}

@Composable
private fun VoltWidgetContent(
    preferences: VoltUiPreferences,
    snapshot: BatterySnapshot
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES

    val freshness = FreshnessEvaluator.evaluate(snapshot, System.currentTimeMillis())
    val colors = VoltColorResolver.resolveWidgetColors(
        context = context,
        preferences = preferences,
        freshness = freshness,
        isDark = isDark
    )

    val containerModifier = if (preferences.surfaceStyle == SurfaceStyle.ADAPTIVE) {
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(Color(colors.surfaceArgb))
            .clickable(actionRunCallback<RefreshWidgetAction>())
    } else {
        GlanceModifier
            .fillMaxSize()
            .clickable(actionRunCallback<RefreshWidgetAction>())
    }

    val isHorizontal = size.width >= 180.dp && size.height < 105.dp
    val isCompact = !isHorizontal && (size.width < 105.dp || size.height < 105.dp)

    Box(
        modifier = containerModifier.padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            isHorizontal -> HorizontalWidgetLayout(
                snapshot = snapshot,
                freshness = freshness,
                arcColorArgb = colors.accentArcArgb,
                trackColorArgb = colors.trackArgb,
                primaryTextArgb = colors.primaryTextArgb,
                secondaryTextArgb = colors.secondaryTextArgb
            )
            isCompact -> CompactWidgetLayout(
                snapshot = snapshot,
                freshness = freshness,
                isTiny = size.width < 76.dp || size.height < 76.dp,
                arcColorArgb = colors.accentArcArgb,
                trackColorArgb = colors.trackArgb,
                primaryTextArgb = colors.primaryTextArgb
            )
            else -> StandardWidgetLayout(
                snapshot = snapshot,
                freshness = freshness,
                arcColorArgb = colors.accentArcArgb,
                trackColorArgb = colors.trackArgb,
                primaryTextArgb = colors.primaryTextArgb,
                secondaryTextArgb = colors.secondaryTextArgb
            )
        }
    }
}

@Composable
private fun CompactWidgetLayout(
    snapshot: BatterySnapshot,
    freshness: ReadingFreshness,
    isTiny: Boolean,
    arcColorArgb: Int,
    trackColorArgb: Int,
    primaryTextArgb: Int
) {
    val ringDp: Dp = if (isTiny) 48.dp else 72.dp
    val strokeDp: Dp = if (isTiny) 4.dp else 5.5.dp
    val fontSize = if (isTiny) 12.sp else 18.sp

    val density = LocalContext.current.resources.displayMetrics.density
    val bitmap = RingBitmapRenderer.renderRingBitmap(
        sizePx = (ringDp.value * density).toInt(),
        strokePx = strokeDp.value * density,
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
        modifier = GlanceModifier.size(ringDp),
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
                fontSize = fontSize,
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
    arcColorArgb: Int,
    trackColorArgb: Int,
    primaryTextArgb: Int,
    secondaryTextArgb: Int
) {
    val ringDp = 104.dp
    val strokeDp = 8.dp
    val density = LocalContext.current.resources.displayMetrics.density
    val bitmap = RingBitmapRenderer.renderRingBitmap(
        sizePx = (ringDp.value * density).toInt(),
        strokePx = strokeDp.value * density,
        percent = snapshot.percent,
        status = snapshot.status,
        freshness = freshness,
        arcColorArgb = arcColorArgb,
        trackColorArgb = trackColorArgb,
        showCompactBolt = false
    )

    val percentText = WidgetCopyFormatter.formatPercent(snapshot.percent)
    val statusText = WidgetCopyFormatter.formatStatusLabel(snapshot, freshness)
    val valueFontSize = if (snapshot.percent == 100) 26.sp else 30.sp

    Column(
        modifier = GlanceModifier.fillMaxSize(),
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
                    fontSize = valueFontSize,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            )
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
        Text(
            text = statusText,
            maxLines = 1,
            style = TextStyle(
                color = ColorProvider(Color(secondaryTextArgb)),
                fontSize = 13.sp,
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
    arcColorArgb: Int,
    trackColorArgb: Int,
    primaryTextArgb: Int,
    secondaryTextArgb: Int
) {
    val ringDp = 64.dp
    val strokeDp = 5.dp
    val density = LocalContext.current.resources.displayMetrics.density
    val bitmap = RingBitmapRenderer.renderRingBitmap(
        sizePx = (ringDp.value * density).toInt(),
        strokePx = strokeDp.value * density,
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
            .padding(horizontal = 4.dp),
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
                    fontSize = 16.sp,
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
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End
            )
        )
    }
}
