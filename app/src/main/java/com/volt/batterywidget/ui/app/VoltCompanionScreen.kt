package com.volt.batterywidget.ui.app

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.volt.batterywidget.domain.AccentMode
import com.volt.batterywidget.domain.BatterySnapshot
import com.volt.batterywidget.domain.ContrastLevel
import com.volt.batterywidget.domain.FreshnessEvaluator
import com.volt.batterywidget.domain.ManualPaletteColor
import com.volt.batterywidget.domain.ReadingFreshness
import com.volt.batterywidget.domain.SurfaceStyle
import com.volt.batterywidget.domain.VoltUiPreferences
import com.volt.batterywidget.domain.WidgetCopyFormatter
import com.volt.batterywidget.ui.theme.VoltColorResolver

private enum class PreviewSize(val label: String) {
    SIZE_2X2("2×2"),
    SIZE_1X1("1×1"),
    SIZE_3X1("3×1")
}

@Composable
fun VoltCompanionScreen(
    preferences: VoltUiPreferences,
    snapshot: BatterySnapshot,
    pinStatusMessage: String?,
    onRefreshClick: () -> Unit,
    onSelectAccentMode: (AccentMode) -> Unit,
    onSelectManualColor: (ManualPaletteColor) -> Unit,
    onSelectSurfaceStyle: (SurfaceStyle) -> Unit,
    onSelectContrastLevel: (ContrastLevel) -> Unit,
    onAddWidgetClick: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val freshness = FreshnessEvaluator.evaluate(snapshot, System.currentTimeMillis())
    val widgetColors = VoltColorResolver.resolveWidgetColors(
        context = context,
        preferences = preferences,
        freshness = freshness,
        isDark = isDark
    )
    var previewSize by remember { mutableStateOf(PreviewSize.SIZE_2X2) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HeaderSection(
                snapshot = snapshot,
                freshness = freshness,
                onRefreshClick = onRefreshClick
            )

            WidgetPreviewCard(
                previewSize = previewSize,
                onPreviewSizeChange = { previewSize = it },
                preferences = preferences,
                snapshot = snapshot,
                freshness = freshness,
                arcColor = Color(widgetColors.accentArcArgb),
                trackColor = Color(widgetColors.trackArgb),
                surfaceColor = Color(widgetColors.surfaceArgb),
                primaryTextColor = Color(widgetColors.primaryTextArgb),
                secondaryTextColor = Color(widgetColors.secondaryTextArgb)
            )

            AccentColorSection(
                preferences = preferences,
                isDark = isDark,
                onSelectAccentMode = onSelectAccentMode,
                onSelectManualColor = onSelectManualColor
            )

            SurfaceStyleSection(
                surfaceStyle = preferences.surfaceStyle,
                onSelectSurfaceStyle = onSelectSurfaceStyle
            )

            ContrastSection(
                contrastLevel = preferences.contrastLevel,
                onSelectContrastLevel = onSelectContrastLevel
            )

            AddWidgetSection(
                pinStatusMessage = pinStatusMessage,
                onAddWidgetClick = onAddWidgetClick
            )
        }
    }
}

@Composable
private fun HeaderSection(
    snapshot: BatterySnapshot,
    freshness: ReadingFreshness,
    onRefreshClick: () -> Unit
) {
    val timeText = WidgetCopyFormatter.formatTime(snapshot.timestampMillis) ?: "—"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "VOLT",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Снимок: $timeText · ${freshnessLabelRu(freshness)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedButton(
            onClick = onRefreshClick,
            modifier = Modifier.height(48.dp)
        ) {
            Text("Обновить")
        }
    }
}

@Composable
private fun WidgetPreviewCard(
    previewSize: PreviewSize,
    onPreviewSizeChange: (PreviewSize) -> Unit,
    preferences: VoltUiPreferences,
    snapshot: BatterySnapshot,
    freshness: ReadingFreshness,
    arcColor: Color,
    trackColor: Color,
    surfaceColor: Color,
    primaryTextColor: Color,
    secondaryTextColor: Color
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Предпросмотр виджета",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PreviewSize.entries.forEach { item ->
                        SegmentedChip(
                            label = item.label,
                            selected = previewSize == item,
                            onClick = { onPreviewSizeChange(item) }
                        )
                    }
                }
            }

            val previewStageModifier = if (preferences.surfaceStyle == SurfaceStyle.TRANSPARENT) {
                Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            )
                        )
                    )
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.background)
            }

            Box(
                modifier = previewStageModifier,
                contentAlignment = Alignment.Center
            ) {
                val baseSizeModifier = when (previewSize) {
                    PreviewSize.SIZE_1X1 -> Modifier.size(96.dp)
                    PreviewSize.SIZE_2X2 -> Modifier.size(156.dp)
                    PreviewSize.SIZE_3X1 -> Modifier
                        .width(248.dp)
                        .height(88.dp)
                }.clip(RoundedCornerShape(24.dp))

                val widgetContainerModifier = when (preferences.surfaceStyle) {
                    SurfaceStyle.ADAPTIVE -> baseSizeModifier
                        .background(surfaceColor)
                        .padding(12.dp)
                    SurfaceStyle.TRANSPARENT -> baseSizeModifier
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(12.dp)
                }

                Box(
                    modifier = widgetContainerModifier,
                    contentAlignment = Alignment.Center
                ) {
                    val percentText = WidgetCopyFormatter.formatPercent(snapshot.percent)
                    val statusText = WidgetCopyFormatter.formatStatusLabel(snapshot, freshness)

                    when (previewSize) {
                        PreviewSize.SIZE_1X1 -> {
                            ComposeRing(
                                diameter = 72.dp,
                                strokeWidth = 5.5.dp,
                                percent = snapshot.percent,
                                freshness = freshness,
                                arcColor = arcColor,
                                trackColor = trackColor
                            ) {
                                Text(
                                    text = percentText,
                                    style = TextStyle(
                                        color = primaryTextColor,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                        }
                        PreviewSize.SIZE_2X2 -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                ComposeRing(
                                    diameter = 104.dp,
                                    strokeWidth = 8.dp,
                                    percent = snapshot.percent,
                                    freshness = freshness,
                                    arcColor = arcColor,
                                    trackColor = trackColor
                                ) {
                                    Text(
                                        text = percentText,
                                        style = TextStyle(
                                            color = primaryTextColor,
                                            fontSize = if (snapshot.percent == 100) 26.sp else 30.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = statusText,
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = secondaryTextColor,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center
                                    )
                                )
                            }
                        }
                        PreviewSize.SIZE_3X1 -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ComposeRing(
                                    diameter = 64.dp,
                                    strokeWidth = 5.dp,
                                    percent = snapshot.percent,
                                    freshness = freshness,
                                    arcColor = arcColor,
                                    trackColor = trackColor
                                ) {
                                    Text(
                                        text = percentText,
                                        style = TextStyle(
                                            color = primaryTextColor,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                }
                                Text(
                                    text = statusText,
                                    style = TextStyle(
                                        color = secondaryTextColor,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.End
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposeRing(
    diameter: Dp,
    strokeWidth: Dp,
    percent: Int?,
    freshness: ReadingFreshness,
    arcColor: Color,
    trackColor: Color,
    centerContent: @Composable () -> Unit
) {
    Box(
        modifier = Modifier.size(diameter),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val dashEffect = if (freshness == ReadingFreshness.STALE) {
                PathEffect.dashPathEffect(floatArrayOf(strokePx * 1.4f, strokePx * 1.1f), 0f)
            } else {
                null
            }
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, pathEffect = dashEffect)
            )
            if (percent != null && percent > 0 && freshness != ReadingFreshness.UNAVAILABLE) {
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = 360f * (percent.coerceIn(0, 100) / 100f),
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        centerContent()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentColorSection(
    preferences: VoltUiPreferences,
    isDark: Boolean,
    onSelectAccentMode: (AccentMode) -> Unit,
    onSelectManualColor: (ManualPaletteColor) -> Unit
) {
    SectionCard(title = "Цвет кольца") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SegmentedOption(
                label = "Системный (обои)",
                selected = preferences.accentMode == AccentMode.SYSTEM,
                modifier = Modifier.weight(1f),
                onClick = { onSelectAccentMode(AccentMode.SYSTEM) }
            )
            SegmentedOption(
                label = "Ручной выбор",
                selected = preferences.accentMode == AccentMode.MANUAL,
                modifier = Modifier.weight(1f),
                onClick = { onSelectAccentMode(AccentMode.MANUAL) }
            )
        }

        if (preferences.accentMode == AccentMode.MANUAL) {
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ManualPaletteColor.entries.forEach { paletteColor ->
                    val swatch = Color(if (isDark) paletteColor.darkHex else paletteColor.lightHex)
                    val isSelected = preferences.manualColor == paletteColor
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = CircleShape
                            )
                            .clickable(role = Role.RadioButton) {
                                onSelectManualColor(paletteColor)
                            }
                            .semantics {
                                contentDescription = paletteColor.displayNameRu
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun SurfaceStyleSection(
    surfaceStyle: SurfaceStyle,
    onSelectSurfaceStyle: (SurfaceStyle) -> Unit
) {
    SectionCard(title = "Фон виджета") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SurfaceStyle.entries.forEach { style ->
                SegmentedOption(
                    label = style.displayNameRu,
                    selected = surfaceStyle == style,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectSurfaceStyle(style) }
                )
            }
        }
        if (surfaceStyle == SurfaceStyle.TRANSPARENT) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "На пёстрых и высококонтрастных обоях читаемость может снижаться; для более предсказуемой читаемости рекомендуется режим «Адаптивный».",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ContrastSection(
    contrastLevel: ContrastLevel,
    onSelectContrastLevel: (ContrastLevel) -> Unit
) {
    SectionCard(title = "Контрастность") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ContrastLevel.entries.forEach { level ->
                SegmentedOption(
                    label = level.displayNameRu,
                    selected = contrastLevel == level,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectContrastLevel(level) }
                )
            }
        }
    }
}

@Composable
private fun AddWidgetSection(
    pinStatusMessage: String?,
    onAddWidgetClick: () -> Unit
) {
    SectionCard(title = "Добавление на главный экран") {
        Button(
            onClick = onAddWidgetClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text("Добавить виджет на экран")
        }

        if (pinStatusMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = pinStatusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Если кнопка не открыла окно лаунчера: удерживайте пустое место на рабочем столе → «Виджеты» → найдите «VOLT» и перетащите виджет на экран.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SegmentedOption(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val container = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(container)
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SegmentedChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val container = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(container)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun freshnessLabelRu(freshness: ReadingFreshness): String {
    return when (freshness) {
        ReadingFreshness.FRESH -> "актуально"
        ReadingFreshness.LAST_KNOWN -> "последнее известное"
        ReadingFreshness.STALE -> "устарело"
        ReadingFreshness.UNAVAILABLE -> "недоступно"
        ReadingFreshness.REFRESHING -> "обновление…"
    }
}
