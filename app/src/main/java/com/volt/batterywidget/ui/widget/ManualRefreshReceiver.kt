package com.volt.batterywidget.ui.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.volt.batterywidget.work.VoltWorkScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class ManualRefreshReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_MANUAL_REFRESH) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            executeWithPendingResult(
                onFinish = { pendingResult.finish() },
                ensurePeriodic = {
                    withTimeout(PERIODIC_TIMEOUT_MILLIS) {
                        VoltWorkScheduler.ensurePeriodicRefreshAndAwait(appContext)
                    }
                },
                enqueueManual = {
                    withTimeout(ENQUEUE_TIMEOUT_MILLIS) {
                        VoltWorkScheduler.enqueueManualRefreshAndAwait(appContext)
                    }
                }
            )
        }
    }

    companion object {
        private const val TAG = "ManualRefreshReceiver"
        private const val ENQUEUE_TIMEOUT_MILLIS = 6_000L
        private const val PERIODIC_TIMEOUT_MILLIS = 2_000L
        const val ACTION_MANUAL_REFRESH = "com.volt.batterywidget.ACTION_MANUAL_REFRESH"

        internal suspend fun executeWithPendingResult(
            onFinish: () -> Unit,
            ensurePeriodic: suspend () -> Unit,
            enqueueManual: suspend () -> Unit
        ): Boolean {
            return try {
                val manualSucceeded = try {
                    enqueueManual()
                    true
                } catch (timeout: TimeoutCancellationException) {
                    Log.w(TAG, "Timed out awaiting manual battery refresh enqueue", timeout)
                    false
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to enqueue manual battery refresh", e)
                    false
                }

                // Periodic schedule check is independent and must not block or fail manual enqueue.
                try {
                    ensurePeriodic()
                } catch (timeout: TimeoutCancellationException) {
                    Log.w(TAG, "Timed out awaiting periodic battery refresh schedule", timeout)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to ensure periodic battery refresh schedule", e)
                }

                manualSucceeded
            } finally {
                onFinish()
            }
        }
    }
}
