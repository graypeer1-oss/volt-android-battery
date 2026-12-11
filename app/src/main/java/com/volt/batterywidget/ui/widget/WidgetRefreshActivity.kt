package com.volt.batterywidget.ui.widget

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.volt.batterywidget.work.BatteryRefreshCoordinator
import com.volt.batterywidget.work.VoltWorkScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Internal trampoline Activity for user-initiated widget refresh.
 *
 * HiOS Griffin blocks PendingIntent broadcasts for dead 3rd-party packages (`3rd-died`)
 * after swiping the companion app from Recents. Launching an internal translucent Activity
 * via Glance `actionStartActivity` is a foreground user-initiated action, executes
 * [BatteryRefreshCoordinator.refreshNow] directly, and finishes without opening the
 * companion app or adding a Recents entry.
 */
class WidgetRefreshActivity : ComponentActivity() {

    private var activeRefreshJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disableTransitionAnimations()
        handleRefreshIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRefreshIntent(intent)
    }

    private fun handleRefreshIntent(incomingIntent: Intent?) {
        if (!isValidRefreshIntentAction(incomingIntent?.action)) {
            if (activeRefreshJob?.isActive != true) {
                finishWithoutAnimation()
            }
            return
        }

        if (!shouldStartRefresh(activeRefreshJob)) {
            return
        }

        val appContext = applicationContext
        activeRefreshJob = lifecycleScope.launch {
            executeRefresh(
                onComplete = { _ ->
                    if (!isFinishing && !isDestroyed) {
                        finishWithoutAnimation()
                    }
                },
                performRefresh = {
                    withTimeout(REFRESH_TIMEOUT_MILLIS) {
                        BatteryRefreshCoordinator.refreshNow(
                            context = appContext,
                            showRefreshingIndicator = false
                        )
                    }
                },
                ensurePeriodic = {
                    withTimeout(PERIODIC_TIMEOUT_MILLIS) {
                        VoltWorkScheduler.ensurePeriodicRefreshAndAwait(appContext)
                    }
                }
            )
        }
    }

    private fun disableTransitionAnimations() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun finishWithoutAnimation() {
        finish()
        disableTransitionAnimations()
    }

    companion object {
        private const val TAG = "WidgetRefreshActivity"
        private const val REFRESH_TIMEOUT_MILLIS = 6_000L
        private const val PERIODIC_TIMEOUT_MILLIS = 2_000L
        const val ACTION_MANUAL_REFRESH = "com.volt.batterywidget.ACTION_MANUAL_REFRESH"

        internal fun isValidRefreshIntentAction(action: String?): Boolean {
            return action == ACTION_MANUAL_REFRESH
        }

        internal fun shouldStartRefresh(activeJob: Job?): Boolean {
            return activeJob?.isActive != true
        }

        internal suspend fun executeRefresh(
            onComplete: (Boolean) -> Unit,
            performRefresh: suspend () -> Boolean,
            ensurePeriodic: suspend () -> Unit
        ): Boolean {
            var refreshSucceeded = false
            return try {
                refreshSucceeded = try {
                    performRefresh()
                } catch (timeout: TimeoutCancellationException) {
                    Log.w(TAG, "Timed out awaiting widget battery refresh", timeout)
                    false
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to perform widget battery refresh", e)
                    false
                }

                // Periodic schedule check is best-effort and must not fail manual refresh result.
                try {
                    ensurePeriodic()
                } catch (timeout: TimeoutCancellationException) {
                    Log.w(TAG, "Timed out awaiting periodic battery refresh schedule", timeout)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to ensure periodic battery refresh schedule", e)
                }

                refreshSucceeded
            } finally {
                onComplete(refreshSucceeded)
            }
        }
    }
}
