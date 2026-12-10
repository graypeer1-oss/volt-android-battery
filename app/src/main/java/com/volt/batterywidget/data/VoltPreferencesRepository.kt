package com.volt.batterywidget.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.volt.batterywidget.domain.AccentMode
import com.volt.batterywidget.domain.AppThemeMode
import com.volt.batterywidget.domain.BatteryChargeStatus
import com.volt.batterywidget.domain.BatteryReading
import com.volt.batterywidget.domain.BatterySnapshot
import com.volt.batterywidget.domain.ContrastLevel
import com.volt.batterywidget.domain.ManualPaletteColor
import com.volt.batterywidget.domain.SurfaceStyle
import com.volt.batterywidget.domain.VoltUiPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.voltDataStore: DataStore<Preferences> by preferencesDataStore(name = "volt_preferences")

class VoltPreferencesRepository internal constructor(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.applicationContext.voltDataStore)

    private object Keys {
        val ACCENT_MODE = stringPreferencesKey("accent_mode")
        val MANUAL_COLOR = stringPreferencesKey("manual_color")
        val SURFACE_STYLE = stringPreferencesKey("surface_style")
        val BACKGROUND_TRANSPARENCY = intPreferencesKey("background_transparency")
        val CONTRAST_LEVEL = stringPreferencesKey("contrast_level")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")

        val LAST_PERCENT = intPreferencesKey("last_percent")
        val LAST_STATUS = stringPreferencesKey("last_status")
        val LAST_TIMESTAMP = longPreferencesKey("last_timestamp")
        val LAST_SOURCE = stringPreferencesKey("last_source")
        val LAST_REFRESH_FAILED = booleanPreferencesKey("last_refresh_failed")
        val IS_REFRESHING = booleanPreferencesKey("is_refreshing")
        val INITIALIZED_WIDGET_IDS = stringSetPreferencesKey("initialized_widget_ids")
    }

    val preferencesFlow: Flow<VoltUiPreferences> = dataStore.data.map { prefs ->
        mapPreferences(prefs)
    }

    val snapshotFlow: Flow<BatterySnapshot> = dataStore.data.map { prefs ->
        mapSnapshot(prefs)
    }

    suspend fun getPreferences(): VoltUiPreferences {
        return mapPreferences(dataStore.data.first())
    }

    suspend fun getSnapshot(): BatterySnapshot {
        return mapSnapshot(dataStore.data.first())
    }

    suspend fun getInitializedWidgetIds(): Set<Int> {
        return parseWidgetIds(dataStore.data.first()[Keys.INITIALIZED_WIDGET_IDS])
    }

    suspend fun setAccentMode(mode: AccentMode) {
        dataStore.edit { prefs ->
            prefs[Keys.ACCENT_MODE] = mode.name
        }
    }

    suspend fun setManualColor(color: ManualPaletteColor) {
        dataStore.edit { prefs ->
            prefs[Keys.MANUAL_COLOR] = color.name
            prefs[Keys.ACCENT_MODE] = AccentMode.MANUAL.name
        }
    }

    suspend fun setSurfaceStyle(style: SurfaceStyle) {
        dataStore.edit { prefs ->
            prefs[Keys.SURFACE_STYLE] = style.name
            prefs[Keys.BACKGROUND_TRANSPARENCY] = when (style) {
                SurfaceStyle.ADAPTIVE -> 0
                SurfaceStyle.TRANSPARENT -> 100
            }
        }
    }

    suspend fun setBackgroundTransparency(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        dataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_TRANSPARENCY] = clamped
            prefs[Keys.SURFACE_STYLE] = if (clamped >= 100) {
                SurfaceStyle.TRANSPARENT.name
            } else {
                SurfaceStyle.ADAPTIVE.name
            }
        }
    }

    suspend fun setContrastLevel(level: ContrastLevel) {
        dataStore.edit { prefs ->
            prefs[Keys.CONTRAST_LEVEL] = level.name
        }
    }

    suspend fun setAppThemeMode(mode: AppThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.APP_THEME_MODE] = mode.name
        }
    }

    suspend fun setRefreshing(refreshing: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.IS_REFRESHING] = refreshing
        }
    }

    suspend fun recordReading(reading: BatteryReading) {
        dataStore.edit { prefs ->
            applyReading(prefs, reading)
        }
    }

    suspend fun recordRefreshFailure() {
        dataStore.edit { prefs ->
            prefs[Keys.IS_REFRESHING] = false
            prefs[Keys.LAST_REFRESH_FAILED] = true
        }
    }

    suspend fun reconcileInitializedWidgetIds(activeWidgetIds: Set<Int>) {
        dataStore.edit { prefs ->
            val current = parseWidgetIds(prefs[Keys.INITIALIZED_WIDGET_IDS])
            val reconciled = current.intersect(activeWidgetIds)
            if (reconciled != current) {
                prefs[Keys.INITIALIZED_WIDGET_IDS] = reconciled.map(Int::toString).toSet()
            }
        }
    }

    suspend fun recordInitialWidgetReading(
        appWidgetId: Int,
        activeWidgetIds: Set<Int>?,
        reading: BatteryReading?
    ): BatterySnapshot {
        val updated = dataStore.edit { prefs ->
            val current = parseWidgetIds(prefs[Keys.INITIALIZED_WIDGET_IDS])
            val nextIds = if (activeWidgetIds != null) {
                current.intersect(activeWidgetIds) + appWidgetId
            } else {
                // Unknown active IDs (resolver failure): preserve existing marks without pruning.
                current + appWidgetId
            }
            prefs[Keys.INITIALIZED_WIDGET_IDS] = nextIds.map(Int::toString).toSet()

            if (reading != null) {
                applyReading(prefs, reading)
            } else {
                prefs[Keys.IS_REFRESHING] = false
                prefs[Keys.LAST_REFRESH_FAILED] = true
            }
        }
        return mapSnapshot(updated)
    }

    private fun applyReading(prefs: MutablePreferences, reading: BatteryReading) {
        prefs[Keys.IS_REFRESHING] = false
        if (reading.isValid && reading.percent != null) {
            val existingTimestamp = prefs[Keys.LAST_TIMESTAMP]
            // Guard against an older reading overwriting a fresher snapshot.
            if (existingTimestamp == null || reading.timestampMillis >= existingTimestamp) {
                prefs[Keys.LAST_PERCENT] = reading.percent
                prefs[Keys.LAST_STATUS] = reading.status.name
                prefs[Keys.LAST_TIMESTAMP] = reading.timestampMillis
                prefs[Keys.LAST_SOURCE] = reading.source
                prefs[Keys.LAST_REFRESH_FAILED] = false
            }
        } else {
            // Preserve prior valid snapshot and timestamp without making it look fresh.
            prefs[Keys.LAST_REFRESH_FAILED] = true
        }
    }

    private fun parseWidgetIds(raw: Set<String>?): Set<Int> {
        if (raw.isNullOrEmpty()) return emptySet()
        return raw.mapNotNull { it.toIntOrNull() }.toSet()
    }

    private fun mapPreferences(prefs: Preferences): VoltUiPreferences {
        val accentMode = prefs[Keys.ACCENT_MODE]?.let { name ->
            AccentMode.entries.firstOrNull { it.name == name }
        } ?: AccentMode.SYSTEM

        val manualColor = prefs[Keys.MANUAL_COLOR]?.let { name ->
            ManualPaletteColor.entries.firstOrNull { it.name == name }
        } ?: ManualPaletteColor.GRAPHITE

        val surfaceStyle = prefs[Keys.SURFACE_STYLE]?.let { name ->
            SurfaceStyle.entries.firstOrNull { it.name == name }
        } ?: SurfaceStyle.ADAPTIVE

        val backgroundTransparencyPercent = prefs[Keys.BACKGROUND_TRANSPARENCY]
            ?.coerceIn(0, 100)
            ?: if (surfaceStyle == SurfaceStyle.TRANSPARENT) 100 else 0

        val contrastLevel = prefs[Keys.CONTRAST_LEVEL]?.let { name ->
            ContrastLevel.entries.firstOrNull { it.name == name }
        } ?: ContrastLevel.STANDARD

        val appThemeMode = prefs[Keys.APP_THEME_MODE]?.let { name ->
            AppThemeMode.entries.firstOrNull { it.name == name }
        } ?: AppThemeMode.SYSTEM

        return VoltUiPreferences(
            accentMode = accentMode,
            manualColor = manualColor,
            surfaceStyle = surfaceStyle,
            backgroundTransparencyPercent = backgroundTransparencyPercent,
            contrastLevel = contrastLevel,
            appThemeMode = appThemeMode
        )
    }

    private fun mapSnapshot(prefs: Preferences): BatterySnapshot {
        val percent = prefs[Keys.LAST_PERCENT]?.takeIf { it in 0..100 }
        val status = prefs[Keys.LAST_STATUS]?.let { name ->
            BatteryChargeStatus.entries.firstOrNull { it.name == name }
        } ?: BatteryChargeStatus.UNKNOWN
        val timestamp = prefs[Keys.LAST_TIMESTAMP]
        val source = prefs[Keys.LAST_SOURCE]
        val lastFailed = prefs[Keys.LAST_REFRESH_FAILED] ?: false
        val isRefreshing = prefs[Keys.IS_REFRESHING] ?: false

        return BatterySnapshot(
            percent = percent,
            status = status,
            timestampMillis = timestamp,
            source = source,
            lastRefreshFailed = lastFailed,
            isRefreshing = isRefreshing
        )
    }
}
