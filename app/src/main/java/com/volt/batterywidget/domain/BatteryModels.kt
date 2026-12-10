package com.volt.batterywidget.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class BatteryChargeStatus {
    CHARGING,
    DISCHARGING,
    FULL,
    NOT_CHARGING,
    UNKNOWN
}

enum class ReadingFreshness {
    FRESH,
    LAST_KNOWN,
    STALE,
    UNAVAILABLE,
    REFRESHING
}

enum class AccentMode {
    SYSTEM,
    MANUAL
}

enum class ManualPaletteColor(
    val displayNameRu: String,
    val lightHex: Long,
    val darkHex: Long
) {
    GRAPHITE("Графит", 0xFF1A1C1EL, 0xFFECEFF4L),
    SAGE("Шалфей", 0xFF265D42L, 0xFF7FD3A8L),
    COBALT("Кобальт", 0xFF1F5696L, 0xFF7FB5F8L),
    SAND("Песок", 0xFF7B5427L, 0xFFE2B57EL),
    INDIGO("Индиго", 0xFF48459BL, 0xFFA6A3F7L),
    TERRACOTTA("Терракота", 0xFF8F3F34L, 0xFFF0998CL)
}

enum class SurfaceStyle(val displayNameRu: String) {
    ADAPTIVE("Адаптивный"),
    TRANSPARENT("Прозрачный")
}

enum class ContrastLevel(val displayNameRu: String) {
    STANDARD("Стандарт"),
    HIGH("Высокий")
}

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class BatteryReading(
    val percent: Int?,
    val status: BatteryChargeStatus,
    val timestampMillis: Long,
    val source: String,
    val isValid: Boolean
)

data class BatterySnapshot(
    val percent: Int?,
    val status: BatteryChargeStatus,
    val timestampMillis: Long?,
    val source: String?,
    val lastRefreshFailed: Boolean,
    val isRefreshing: Boolean
)

data class VoltUiPreferences(
    val accentMode: AccentMode = AccentMode.SYSTEM,
    val manualColor: ManualPaletteColor = ManualPaletteColor.GRAPHITE,
    val surfaceStyle: SurfaceStyle = SurfaceStyle.ADAPTIVE,
    val backgroundTransparencyPercent: Int = 0,
    val contrastLevel: ContrastLevel = ContrastLevel.STANDARD,
    val appThemeMode: AppThemeMode = AppThemeMode.SYSTEM
)

data class VoltWidgetState(
    val snapshot: BatterySnapshot,
    val preferences: VoltUiPreferences,
    val freshness: ReadingFreshness
)

object BatteryNormalizer {
    // Matches Android BatteryManager.BATTERY_STATUS_* constants without requiring Android runtime in JVM tests.
    const val STATUS_UNKNOWN = 1
    const val STATUS_CHARGING = 2
    const val STATUS_DISCHARGING = 3
    const val STATUS_NOT_CHARGING = 4
    const val STATUS_FULL = 5

    /**
     * Normalizes raw battery level and scale into 0..100%.
     * Preserves valid 0% and returns null for missing/invalid/sentinel readings (e.g., -1).
     */
    fun normalizePercent(rawLevel: Int, rawScale: Int): Int? {
        if (rawLevel < 0 || rawScale <= 0 || rawLevel > rawScale) {
            return null
        }
        return ((rawLevel.toDouble() / rawScale.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
    }

    /**
     * Maps Android BatteryManager status and plugged flags without inferring status from percentage.
     */
    fun mapStatus(rawStatus: Int, rawPlugged: Int): BatteryChargeStatus {
        return when (rawStatus) {
            STATUS_CHARGING -> BatteryChargeStatus.CHARGING
            STATUS_DISCHARGING -> BatteryChargeStatus.DISCHARGING
            STATUS_FULL -> BatteryChargeStatus.FULL
            STATUS_NOT_CHARGING -> {
                if (rawPlugged != 0) BatteryChargeStatus.NOT_CHARGING else BatteryChargeStatus.DISCHARGING
            }
            STATUS_UNKNOWN -> BatteryChargeStatus.UNKNOWN
            else -> BatteryChargeStatus.UNKNOWN
        }
    }
}

object FreshnessEvaluator {
    // Defined for WORK-006: 3x the minimum 15-minute WorkManager interval to account for Doze/OEM delays.
    const val DEFAULT_STALE_THRESHOLD_MILLIS: Long = 45L * 60L * 1000L

    fun evaluate(
        snapshot: BatterySnapshot,
        nowMillis: Long,
        staleThresholdMillis: Long = DEFAULT_STALE_THRESHOLD_MILLIS
    ): ReadingFreshness {
        if (snapshot.isRefreshing) {
            return ReadingFreshness.REFRESHING
        }
        val ts = snapshot.timestampMillis
        if (snapshot.percent == null || ts == null || ts <= 0L) {
            return ReadingFreshness.UNAVAILABLE
        }
        val ageMillis = (nowMillis - ts).coerceAtLeast(0L)
        if (ageMillis >= staleThresholdMillis) {
            return ReadingFreshness.STALE
        }
        return if (snapshot.lastRefreshFailed) {
            ReadingFreshness.LAST_KNOWN
        } else {
            ReadingFreshness.FRESH
        }
    }
}

object WidgetCopyFormatter {
    fun formatPercent(percent: Int?): String {
        return if (percent != null) "$percent%" else "—%"
    }

    fun formatBaseStatus(status: BatteryChargeStatus): String {
        return when (status) {
            BatteryChargeStatus.CHARGING -> "Заряжается"
            BatteryChargeStatus.DISCHARGING -> "Разряжается"
            BatteryChargeStatus.FULL -> "Полный заряд"
            BatteryChargeStatus.NOT_CHARGING -> "Не заряжается"
            BatteryChargeStatus.UNKNOWN -> "Статус неизвестен"
        }
    }

    fun formatStatusLabel(
        snapshot: BatterySnapshot,
        freshness: ReadingFreshness,
        locale: Locale = Locale.forLanguageTag("ru")
    ): String {
        return when (freshness) {
            ReadingFreshness.REFRESHING -> "Обновление…"
            ReadingFreshness.UNAVAILABLE -> {
                if (snapshot.status == BatteryChargeStatus.UNKNOWN) {
                    "Получение…"
                } else {
                    formatBaseStatus(snapshot.status)
                }
            }
            ReadingFreshness.STALE -> {
                val time = formatTime(snapshot.timestampMillis, locale)
                if (time != null) "Данные устарели · $time" else "Данные устарели"
            }
            ReadingFreshness.LAST_KNOWN -> {
                val base = formatBaseStatus(snapshot.status)
                val time = formatTime(snapshot.timestampMillis, locale)
                if (time != null) "$base · ~$time" else base
            }
            ReadingFreshness.FRESH -> formatBaseStatus(snapshot.status)
        }
    }

    fun formatTime(timestampMillis: Long?, locale: Locale = Locale.forLanguageTag("ru")): String? {
        if (timestampMillis == null || timestampMillis <= 0L) return null
        val formatter = SimpleDateFormat("HH:mm", locale)
        return formatter.format(Date(timestampMillis))
    }
}
