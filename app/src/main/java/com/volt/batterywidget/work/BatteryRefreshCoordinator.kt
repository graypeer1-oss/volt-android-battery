package com.volt.batterywidget.work

import android.content.Context
import androidx.glance.appwidget.updateAll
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
                VoltGlanceWidget().updateAll(appContext)
            }

            val reading = reader.readCurrent()
            repository.recordReading(reading)
            VoltGlanceWidget().updateAll(appContext)
        }
    }

    suspend fun updateWidgetsOnly(context: Context) {
        VoltGlanceWidget().updateAll(context.applicationContext)
    }
}
