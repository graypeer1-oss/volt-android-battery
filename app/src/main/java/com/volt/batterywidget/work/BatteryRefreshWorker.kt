package com.volt.batterywidget.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class BatteryRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            BatteryRefreshCoordinator.refreshNow(applicationContext, showRefreshingIndicator = false)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
