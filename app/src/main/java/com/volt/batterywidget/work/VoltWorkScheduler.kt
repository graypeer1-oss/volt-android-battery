package com.volt.batterywidget.work

import android.content.Context
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import java.util.concurrent.TimeUnit

object VoltWorkScheduler {
    const val PERIODIC_WORK_NAME = "volt_periodic_battery_refresh"
    const val MANUAL_REFRESH_WORK_NAME = "volt_manual_battery_refresh"
    const val MIN_INTERVAL_MINUTES = 15L
    internal val MANUAL_REFRESH_WORK_POLICY = ExistingWorkPolicy.KEEP

    fun ensurePeriodicRefresh(context: Context): Operation {
        val request = PeriodicWorkRequestBuilder<BatteryRefreshWorker>(
            MIN_INTERVAL_MINUTES,
            TimeUnit.MINUTES
        ).build()

        return WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    suspend fun ensurePeriodicRefreshAndAwait(context: Context) {
        ensurePeriodicRefresh(context).await()
    }

    fun enqueueManualRefresh(context: Context): Operation {
        val request = buildManualRefreshWorkRequest()
        return WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            MANUAL_REFRESH_WORK_NAME,
            MANUAL_REFRESH_WORK_POLICY,
            request
        )
    }

    suspend fun enqueueManualRefreshAndAwait(context: Context) {
        enqueueManualRefresh(context).await()
    }

    internal fun buildManualRefreshWorkRequest(
        sdkInt: Int = Build.VERSION.SDK_INT
    ): OneTimeWorkRequest {
        val builder = OneTimeWorkRequestBuilder<BatteryRefreshWorker>()
        if (shouldUseExpeditedWork(sdkInt)) {
            builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        }
        return builder.build()
    }

    internal fun shouldUseExpeditedWork(sdkInt: Int): Boolean {
        return sdkInt >= Build.VERSION_CODES.S
    }
}
