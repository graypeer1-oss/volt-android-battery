package com.volt.batterywidget.ui.app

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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.text.style.TextOverflow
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
import com.volt.batterywidget.ui.theme.VoltPalette
import kotlin.math.roundToInt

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
    onBackgroundTransparencyFinished: (Int) -> Unit,
    onSelectContrastLevel: (ContrastLevel) -> Unit,
    onAddWidgetClick: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val freshness = FreshnessEvaluator.evaluate(snapshot, System.currentTimeMillis())

    var previewSize by remember { mutableStateOf(PreviewSize.SIZE_2X2) }
    var previewDarkStage by remember(isDark) { mutableStateOf(isDark) }
    var sliderTransparency by remember(preferences.backgroundTransparencyPercent) {
        mutableFloatStateOf(preferences.backgroundTransparencyPercent.toFloat())
    }

    val effectiveTransparency = sliderTransparency.roundToInt().coerceIn(0, 100)
    val effectivePreferences = preferences.copy(
        backgroundTransparencyPercent = effectiveTransparency,
        surfaceStyle = if (effectiveTransparency >= 100) SurfaceStyle.TRANSPARENT else SurfaceStyle.ADAPTIVE
    )

    val widgetColors = VoltColorResolver.resolveWidgetColors(
        context = context,
        preferences = effectivePreferences,
        freshness = freshness,
        isDark = previewDarkStage
    )

    val appAccentColor = if (isDark) VoltPalette.DarkAccent else VoltPalette.LightAccent
    val appPillBg = if (isDark) VoltPalette.DarkPillBg else VoltPalette.LightPillBg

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
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HeaderSection(
                snapshot = snapshot,
                freshness = freshness,
                accentColor = appAccentColor,
                pillBg = appPillBg,
                onRefreshClick = onRefreshClick
            )

            WidgetPreviewCard(
                previewSize = previewSize,
                onPreviewSizeChange = { previewSize = it },
                previewDarkStage = previewDarkStage,
                onPreviewStageChange = { previewDarkStage = it },
                isAppDark = isDark,
                preferences = effectivePreferences,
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
                accentColor = appAccentColor,
                onSelectAccentMode = onSelectAccentMode,
                onSelectManualColor = onSelectManualColor
            )

            SurfaceStyleSection(
                transparencyPercent = effectiveTransparency,
                sliderValue = sliderTransparency,
                accentColor = appAccentColor,
                onSelectSurfaceStyle = { style ->
                    sliderTransparency = when (style) {
                        SurfaceStyle.ADAPTIVE -> 0f
                        SurfaceStyle.TRANSPARENT -> 100f
                    }
                    onSelectSurfaceStyle(style)
                },
                onSliderValueChange = { sliderTransparency = it },
                onSliderValueChangeFinished = {
                    onBackgroundTransparencyFinished(sliderTransparency.roundToInt().coerceIn(0, 100))
                }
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
    accentColor: Color,
    pillBg: Color,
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
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Снимок: $timeText · ${freshnessLabelRu(freshness)}",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(100.dp))
                .background(pillBg)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(100.dp))
                .clickable(role = Role.Button, onClick = onRefreshClick)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Обновить",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetPreviewCard(
    previewSize: PreviewSize,
    onPreviewSizeChange: (PreviewSize) -> Unit,
    previewDarkStage: Boolean,
    onPreviewStageChange: (Boolean) -> Unit,
    isAppDark: Boolean,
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Предпросмотр виджета",
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PreviewSize.entries.forEach { item ->
                        SegmentedChip(
                            label = item.label,
                            selected = previewSize == item,
                            onClick = { onPreviewSizeChange(item) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Фон предпросмотра",
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PreviewStageToggle(
                    isDarkStage = previewDarkStage,
                    isAppDark = isAppDark,
                    onSelectStage = onPreviewStageChange
                )
            }

            val stageBg = if (previewDarkStage) {
                VoltPalette.DarkPreviewStage
            } else {
                VoltPalette.LightPreviewStage
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(stageBg),
                contentAlignment = Alignment.Center
            ) {
                val baseSizeModifier = when (previewSize) {
                    PreviewSize.SIZE_1X1 -> Modifier.size(96.dp)
                    PreviewSize.SIZE_2X2 -> Modifier.size(150.dp)
                    PreviewSize.SIZE_3X1 -> Modifier
                        .width(248.dp)
                        .height(88.dp)
                }.clip(RoundedCornerShape(24.dp))

                val isFullyTransparent = preferences.backgroundTransparencyPercent >= 100
                val widgetContainerModifier = if (isFullyTransparent) {
                    baseSizeModifier
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(12.dp)
                } else {
                    baseSizeModifier
                        .background(surfaceColor)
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
                                        fontWeight = FontWeight.SemiBold,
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
                                    diameter = 96.dp,
                                    strokeWidth = 7.4.dp,
                                    percent = snapshot.percent,
                                    freshness = freshness,
                                    arcColor = arcColor,
                                    trackColor = trackColor
                                ) {
                                    Text(
                                        text = percentText,
                                        style = TextStyle(
                                            color = primaryTextColor,
                                            fontSize = if (snapshot.percent == 100) 24.sp else 27.sp,
                                            fontWeight = FontWeight.SemiBold,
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
                                            fontWeight = FontWeight.SemiBold,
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
private fun PreviewStageToggle(
    isDarkStage: Boolean,
    isAppDark: Boolean,
    onSelectStage: (Boolean) -> Unit
) {
    val pillBg = if (isAppDark) VoltPalette.DarkSegmentedBg else VoltPalette.LightSegmentedBg
    val activeBg = if (isAppDark) VoltPalette.DarkSegmentedActive else Color.White

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(pillBg)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(false to "Светлый", true to "Тёмный").forEach { (darkOption, label) ->
            val selected = isDarkStage == darkOption
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(if (selected) activeBg else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelectStage(darkOption) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    softWrap = false
                )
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

@Composable
private fun AccentColorSection(
    preferences: VoltUiPreferences,
    isDark: Boolean,
    accentColor: Color,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Палитра",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = preferences.manualColor.displayNameRu,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ManualPaletteColor.entries.forEach { paletteColor ->
                    val swatch = Color(if (isDark) paletteColor.darkHex else paletteColor.lightHex)
                    val isSelected = preferences.manualColor == paletteColor
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.RadioButton) {
                                onSelectManualColor(paletteColor)
                            }
                            .semantics {
                                contentDescription = paletteColor.displayNameRu
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SurfaceStyleSection(
    transparencyPercent: Int,
    sliderValue: Float,
    accentColor: Color,
    onSelectSurfaceStyle: (SurfaceStyle) -> Unit,
    onSliderValueChange: (Float) -> Unit,
    onSliderValueChangeFinished: () -> Unit
) {
    SectionCard(title = "Фон виджета") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SegmentedOption(
                label = SurfaceStyle.ADAPTIVE.displayNameRu,
                selected = transparencyPercent == 0,
                modifier = Modifier.weight(1f),
                onClick = { onSelectSurfaceStyle(SurfaceStyle.ADAPTIVE) }
            )
            SegmentedOption(
                label = SurfaceStyle.TRANSPARENT.displayNameRu,
                selected = transparencyPercent >= 100,
                modifier = Modifier.weight(1f),
                onClick = { onSelectSurfaceStyle(SurfaceStyle.TRANSPARENT) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Прозрачность фона",
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$transparencyPercent%",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
        }

        Slider(
            value = sliderValue,
            onValueChange = onSliderValueChange,
            onValueChangeFinished = onSliderValueChangeFinished,
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "Прозрачность фона виджета"
                }
        )

        if (transparencyPercent >= 50) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "На пёстрых и высококонтрастных обоях читаемость может снижаться; для более предсказуемой читаемости рекомендуется режим «Адаптивный».",
                fontSize = 11.sp,
                lineHeight = 16.sp,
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
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onAddWidgetClick,
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                text = "Добавить виджет на экран",
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (pinStatusMessage != null) {
            Text(
                text = pinStatusMessage,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Text(
            text = "При недоступности автодобавления удерживайте пустое место на рабочем столе → «Виджеты» → найдите «VOLT» и перетащите виджет на экран.",
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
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
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(container)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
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
