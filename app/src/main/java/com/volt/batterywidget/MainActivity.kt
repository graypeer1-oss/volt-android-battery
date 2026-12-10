package com.volt.batterywidget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.volt.batterywidget.data.VoltPreferencesRepository
import com.volt.batterywidget.domain.AppThemeMode
import com.volt.batterywidget.domain.BatteryChargeStatus
import com.volt.batterywidget.domain.BatterySnapshot
import com.volt.batterywidget.domain.VoltUiPreferences
import com.volt.batterywidget.ui.app.VoltCompanionScreen
import com.volt.batterywidget.ui.theme.VoltTheme
import com.volt.batterywidget.ui.widget.VoltWidgetReceiver
import com.volt.batterywidget.work.BatteryRefreshCoordinator
import com.volt.batterywidget.work.VoltWorkScheduler
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        VoltWorkScheduler.ensurePeriodicRefresh(this)

        val repository = VoltPreferencesRepository(applicationContext)

        setContent {
            val scope = rememberCoroutineScope()
            val preferences by repository.preferencesFlow.collectAsState(
                initial = VoltUiPreferences()
            )
            val systemDark = isSystemInDarkTheme()
            val isAppDark = when (preferences.appThemeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            LaunchedEffect(isAppDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isAppDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isAppDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
            }

            VoltTheme(darkTheme = isAppDark) {
                val snapshot by repository.snapshotFlow.collectAsState(
                    initial = BatterySnapshot(
                        percent = null,
                        status = BatteryChargeStatus.UNKNOWN,
                        timestampMillis = null,
                        source = null,
                        lastRefreshFailed = false,
                        isRefreshing = false
                    )
                )
                var pinMessage by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(Unit) {
                    BatteryRefreshCoordinator.refreshNow(applicationContext)
                }

                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    scope.launch {
                        BatteryRefreshCoordinator.refreshNow(applicationContext)
                    }
                }

                VoltCompanionScreen(
                    preferences = preferences,
                    snapshot = snapshot,
                    isDark = isAppDark,
                    pinStatusMessage = pinMessage,
                    onRefreshClick = {
                        scope.launch {
                            BatteryRefreshCoordinator.refreshNow(
                                applicationContext,
                                showRefreshingIndicator = true
                            )
                        }
                    },
                    onSelectAppThemeMode = { mode ->
                        scope.launch {
                            repository.setAppThemeMode(mode)
                            BatteryRefreshCoordinator.updateWidgetsOnly(applicationContext)
                        }
                    },
                    onSelectAccentMode = { mode ->
                        scope.launch {
                            repository.setAccentMode(mode)
                            BatteryRefreshCoordinator.updateWidgetsOnly(applicationContext)
                        }
                    },
                    onSelectManualColor = { color ->
                        scope.launch {
                            repository.setManualColor(color)
                            BatteryRefreshCoordinator.updateWidgetsOnly(applicationContext)
                        }
                    },
                    onSelectSurfaceStyle = { style ->
                        scope.launch {
                            repository.setSurfaceStyle(style)
                            BatteryRefreshCoordinator.updateWidgetsOnly(applicationContext)
                        }
                    },
                    onBackgroundTransparencyFinished = { percent ->
                        scope.launch {
                            repository.setBackgroundTransparency(percent)
                            BatteryRefreshCoordinator.updateWidgetsOnly(applicationContext)
                        }
                    },
                    onSelectContrastLevel = { level ->
                        scope.launch {
                            repository.setContrastLevel(level)
                            BatteryRefreshCoordinator.updateWidgetsOnly(applicationContext)
                        }
                    },
                    onAddWidgetClick = {
                        pinMessage = requestPinVoltWidget()
                    }
                )
            }
        }
    }

    private fun requestPinVoltWidget(): String {
        val appWidgetManager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, VoltWidgetReceiver::class.java)
        return if (appWidgetManager.isRequestPinAppWidgetSupported) {
            val requested = appWidgetManager.requestPinAppWidget(provider, null, null)
            if (requested) {
                "Запрос на добавление виджета отправлен лаунчеру."
            } else {
                "Лаунчер не смог открыть диалог добавления. Используйте инструкцию ниже."
            }
        } else {
            "Автодобавление не поддерживается вашим лаунчером. Используйте инструкцию ниже."
        }
    }
}
