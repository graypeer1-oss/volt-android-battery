package com.volt.batterywidget.work

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.volt.batterywidget.data.AndroidBatteryReader
import com.volt.batterywidget.data.VoltPreferencesRepository
import com.volt.batterywidget.domain.BatteryChargeStatus
import com.volt.batterywidget.domain.BatteryReading
import com.volt.batterywidget.domain.BatterySnapshot
import com.volt.batterywidget.ui.widget.VoltGlanceWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object BatteryRefreshCoordinator {
    private const val TAG = "BatteryRefreshCoord"
    private val refreshMutex = Mutex()

    suspend fun refreshNow(context: Context, showRefreshingIndicator: Boolean = false): Boolean {
        val appContext = context.applicationContext
        val repository = VoltPreferencesRepository(appContext)
        val reader = AndroidBatteryReader(appContext)

        return refreshNowInternal(
            showRefreshingIndicator = showRefreshingIndicator,
            setRefreshing = { refreshing -> repository.setRefreshing(refreshing) },
            readCurrent = { reader.readCurrent() },
            recordReading = { reading -> repository.recordReading(reading) },
            recordRefreshFailure = { repository.recordRefreshFailure() },
            updateWidgets = { updateAllWidgetInstances(appContext) }
        )
    }

    internal suspend fun refreshNowInternal(
        showRefreshingIndicator: Boolean,
        setRefreshing: suspend (Boolean) -> Unit,
        readCurrent: () -> BatteryReading,
        recordReading: suspend (BatteryReading) -> Unit,
        recordRefreshFailure: suspend () -> Unit,
        updateWidgets: suspend () -> Unit
    ): Boolean {
        return refreshMutex.withLock {
            if (showRefreshingIndicator) {
                try {
                    setRefreshing(true)
                    updateWidgets()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to set refreshing indicator", e)
                }
            }

            val reading = try {
                readCurrent()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Battery read failed during refreshNow", e)
                null
            }
            val readSucceeded = reading != null && reading.isValid && reading.percent != null

            val persistSucceeded = try {
                if (reading != null) {
                    recordReading(reading)
                } else {
                    recordRefreshFailure()
                }
                true
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Failed to persist battery reading in DataStore", e)
                false
            }

            val widgetUpdateSucceeded = try {
                updateWidgets()
                true
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update widget instances after refresh", e)
                false
            }

            readSucceeded && persistSucceeded && widgetUpdateSucceeded
        }
    }

    suspend fun initializeWidgetIfNeeded(
        context: Context,
        appWidgetId: Int
    ): BatterySnapshot {
        val appContext = context.applicationContext
        val repository = VoltPreferencesRepository(appContext)
        val reader = AndroidBatteryReader(appContext)
        val manager = GlanceAppWidgetManager(appContext)

        return initializeWidgetIfNeededInternal(
            appWidgetId = appWidgetId,
            resolveActiveWidgetIds = {
                manager.getGlanceIds(VoltGlanceWidget::class.java)
                    .map { manager.getAppWidgetId(it) }
                    .toSet()
            },
            getInitializedWidgetIds = { repository.getInitializedWidgetIds() },
            reconcileInitializedWidgetIds = { activeIds ->
                repository.reconcileInitializedWidgetIds(activeIds)
            },
            readCurrent = { reader.readCurrent() },
            recordInitialWidgetReading = { id, activeIds, reading ->
                repository.recordInitialWidgetReading(id, activeIds, reading)
            },
            getSnapshot = { repository.getSnapshot() }
        )
    }

    internal suspend fun initializeWidgetIfNeededInternal(
        appWidgetId: Int,
        resolveActiveWidgetIds: suspend () -> Set<Int>,
        getInitializedWidgetIds: suspend () -> Set<Int>,
        reconcileInitializedWidgetIds: suspend (Set<Int>) -> Unit,
        readCurrent: () -> BatteryReading,
        recordInitialWidgetReading: suspend (Int, Set<Int>?, BatteryReading?) -> BatterySnapshot,
        getSnapshot: suspend () -> BatterySnapshot
    ): BatterySnapshot {
        return refreshMutex.withLock {
            // Resolve active widget IDs inside refreshMutex so concurrent sessions
            // cannot reconcile against a stale pre-lock snapshot.
            val activeWidgetIds: Set<Int>? = try {
                resolveActiveWidgetIds() + appWidgetId
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Failed to resolve active widget IDs; skipping reconciliation", e)
                null
            }

            val initializedIds = try {
                getInitializedWidgetIds()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Failed to read initialized widget IDs", e)
                emptySet()
            }

            if (activeWidgetIds != null && initializedIds.any { it !in activeWidgetIds }) {
                try {
                    reconcileInitializedWidgetIds(activeWidgetIds)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to reconcile initialized widget IDs", e)
                }
            }

            if (appWidgetId in initializedIds) {
                return@withLock readSnapshotSafely(getSnapshot, markFailed = false)
            }

            val reading = try {
                readCurrent()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Initial widget battery read failed for appWidgetId=$appWidgetId", e)
                null
            }

            try {
                recordInitialWidgetReading(appWidgetId, activeWidgetIds, reading)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Failed to persist initial widget reading for appWidgetId=$appWidgetId", e)
                val fallback = readSnapshotSafely(getSnapshot, markFailed = true)
                if (reading != null && reading.isValid && reading.percent != null) {
                    val existingTs = fallback.timestampMillis
                    if (existingTs == null || reading.timestampMillis >= existingTs) {
                        BatterySnapshot(
                            percent = reading.percent,
                            status = reading.status,
                            timestampMillis = reading.timestampMillis,
                            source = reading.source,
                            lastRefreshFailed = false,
                            isRefreshing = false
                        )
                    } else {
                        fallback
                    }
                } else {
                    fallback.copy(lastRefreshFailed = true, isRefreshing = false)
                }
            }
        }
    }

    private suspend fun readSnapshotSafely(
        getSnapshot: suspend () -> BatterySnapshot,
        markFailed: Boolean
    ): BatterySnapshot {
        return try {
            getSnapshot()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read fallback snapshot from DataStore", e)
            BatterySnapshot(
                percent = null,
                status = BatteryChargeStatus.UNKNOWN,
                timestampMillis = null,
                source = null,
                lastRefreshFailed = markFailed,
                isRefreshing = false
            )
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
