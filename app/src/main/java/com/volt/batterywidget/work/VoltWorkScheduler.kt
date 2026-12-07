package com.volt.batterywidget.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object VoltWorkScheduler {
    const val PERIODIC_WORK_NAME = "volt_periodic_battery_refresh"
    const val MIN_INTERVAL_MINUTES = 15L

    fun ensurePeriodicRefresh(context: Context) {
        val request = PeriodicWorkRequestBuilder<BatteryRefreshWorker>(
            MIN_INTERVAL_MINUTES,
            TimeUnit.MINUTES
        ).build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
