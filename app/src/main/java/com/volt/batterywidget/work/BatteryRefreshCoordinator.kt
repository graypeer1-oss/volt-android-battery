package com.volt.batterywidget.work

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.volt.batterywidget.data.AndroidBatteryReader
import com.volt.batterywidget.data.VoltPreferencesRepository
import com.volt.batterywidget.ui.widget.VoltGlanceWidget
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object BatteryRefreshCoordinator {
    private val refreshMutex = Mutex()

    suspend fun refreshNow(context: Context, showRefreshingIndicator: Boolean = false) {
        val appContext = context.applicationContext
        val repository = VoltPreferencesRepository(appContext)
        val reader = AndroidBatteryReader(appContext)

        refreshMutex.withLock {
            if (showRefreshingIndicator) {
                repository.setRefreshing(true)
                updateAllWidgetInstances(appContext)
            }

            val reading = reader.readCurrent()
            repository.recordReading(reading)
            updateAllWidgetInstances(appContext)
        }
    }

    suspend fun updateWidgetsOnly(context: Context) {
        updateAllWidgetInstances(context.applicationContext)
    }

    private suspend fun updateAllWidgetInstances(appContext: Context) {
        val widget = VoltGlanceWidget()
        val manager = GlanceAppWidgetManager(appContext)
        val glanceIds = manager.getGlanceIds(VoltGlanceWidget::class.java)
        for (glanceId in glanceIds) {
            widget.update(appContext, glanceId)
        }
    }
}
