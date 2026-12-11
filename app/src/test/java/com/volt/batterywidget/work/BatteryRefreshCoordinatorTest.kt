package com.volt.batterywidget.work

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.volt.batterywidget.data.VoltPreferencesRepository
import com.volt.batterywidget.domain.BatteryChargeStatus
import com.volt.batterywidget.domain.BatteryReading
import com.volt.batterywidget.domain.FreshnessEvaluator
import com.volt.batterywidget.domain.ReadingFreshness
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class BatteryRefreshCoordinatorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createRepository(
        scope: CoroutineScope,
        fileName: String = "volt_coordinator_test.preferences_pb"
    ): VoltPreferencesRepository {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, fileName) }
        )
        return VoltPreferencesRepository(dataStore)
    }

    private suspend fun runInit(
        repo: VoltPreferencesRepository,
        appWidgetId: Int,
        activeWidgetIds: Set<Int>,
        readCurrent: () -> BatteryReading
    ) = BatteryRefreshCoordinator.initializeWidgetIfNeededInternal(
        appWidgetId = appWidgetId,
        resolveActiveWidgetIds = { activeWidgetIds },
        getInitializedWidgetIds = { repo.getInitializedWidgetIds() },
        reconcileInitializedWidgetIds = { repo.reconcileInitializedWidgetIds(it) },
        readCurrent = readCurrent,
        recordInitialWidgetReading = { id, activeIds, reading ->
            repo.recordInitialWidgetReading(id, activeIds, reading)
        },
        getSnapshot = { repo.getSnapshot() }
    )

    @Test
    fun `first widget instance reads battery on empty DataStore and preserves valid zero`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val now = 1_700_000_000_000L

        val snapshot = runInit(
            repo = repo,
            appWidgetId = 101,
            activeWidgetIds = setOf(101),
            readCurrent = {
                BatteryReading(
                    percent = 0,
                    status = BatteryChargeStatus.DISCHARGING,
                    timestampMillis = now,
                    source = "ACTION_BATTERY_CHANGED",
                    isValid = true
                )
            }
        )

        assertEquals(0, snapshot.percent)
        assertFalse(snapshot.lastRefreshFailed)
        assertEquals(ReadingFreshness.FRESH, FreshnessEvaluator.evaluate(snapshot, now + 1_000L))
        assertEquals(setOf(101), repo.getInitializedWidgetIds())
    }

    @Test
    fun `second widget instance performs fresh read even when snapshot already exists`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L
        val t2 = t1 + 5 * 60_000L

        runInit(repo, 101, setOf(101)) {
            BatteryReading(50, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
        }

        val secondSnapshot = runInit(repo, 102, setOf(101, 102)) {
            BatteryReading(58, BatteryChargeStatus.CHARGING, t2, "ACTION_BATTERY_CHANGED", true)
        }

        assertEquals(58, secondSnapshot.percent)
        assertEquals(BatteryChargeStatus.CHARGING, secondSnapshot.status)
        assertEquals(t2, secondSnapshot.timestampMillis)
        assertEquals(setOf(101, 102), repo.getInitializedWidgetIds())
    }

    @Test
    fun `repeated session for already initialized widget id skips battery read`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L
        var readCount = 0

        runInit(repo, 101, setOf(101)) {
            readCount++
            BatteryReading(72, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
        }
        val secondCall = runInit(repo, 101, setOf(101)) {
            readCount++
            BatteryReading(99, BatteryChargeStatus.CHARGING, t1 + 10_000L, "ACTION_BATTERY_CHANGED", true)
        }

        assertEquals(1, readCount)
        assertEquals(72, secondCall.percent)
    }

    @Test
    fun `concurrent initialization for same widget id reads battery only once`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L
        var readCount = 0

        val results = listOf(
            async {
                runInit(repo, 101, setOf(101)) {
                    readCount++
                    BatteryReading(66, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
                }
            },
            async {
                runInit(repo, 101, setOf(101)) {
                    readCount++
                    BatteryReading(66, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
                }
            }
        ).awaitAll()

        assertEquals(1, readCount)
        assertEquals(66, results[0].percent)
        assertEquals(66, results[1].percent)
    }

    @Test
    fun `deleted and restored widget ids are reconciled and re-added widget gets fresh read`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L
        val t2 = t1 + 60 * 60_000L

        runInit(repo, 101, setOf(101)) {
            BatteryReading(45, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
        }

        // Widget 101 deleted/restored as 205
        val restoredSnapshot = runInit(repo, 205, setOf(205)) {
            BatteryReading(81, BatteryChargeStatus.CHARGING, t2, "ACTION_BATTERY_CHANGED", true)
        }

        assertEquals(81, restoredSnapshot.percent)
        assertEquals(setOf(205), repo.getInitializedWidgetIds())
    }

    @Test
    fun `read exception preserves last successful snapshot and marks LAST_KNOWN or STALE`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L

        repo.recordReading(
            BatteryReading(64, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
        )

        val snapshot = runInit(repo, 101, setOf(101)) {
            throw IllegalStateException("Battery service error")
        }

        assertEquals(64, snapshot.percent)
        assertEquals(t1, snapshot.timestampMillis)
        assertTrue(snapshot.lastRefreshFailed)
        assertEquals(ReadingFreshness.LAST_KNOWN, FreshnessEvaluator.evaluate(snapshot, t1 + 5 * 60_000L))
        assertEquals(
            ReadingFreshness.STALE,
            FreshnessEvaluator.evaluate(snapshot, t1 + FreshnessEvaluator.DEFAULT_STALE_THRESHOLD_MILLIS)
        )
    }

    @Test
    fun `unavailable reading on empty DataStore produces UNAVAILABLE rather than zero`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L

        val snapshot = runInit(repo, 101, setOf(101)) {
            BatteryReading(null, BatteryChargeStatus.UNKNOWN, t1, "UNAVAILABLE", false)
        }

        assertNull(snapshot.percent)
        assertNull(snapshot.timestampMillis)
        assertTrue(snapshot.lastRefreshFailed)
        assertEquals(ReadingFreshness.UNAVAILABLE, FreshnessEvaluator.evaluate(snapshot, t1 + 1_000L))
    }

    @Test
    fun `concurrent widget additions do not lose initialized widget ids via stale active list`() = runTest(StandardTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L
        val t2 = t1 + 1_000L
        val liveActiveIds = linkedSetOf(101)
        val events = mutableListOf<String>()
        var totalReads = 0
        var readCountB = 0

        // Step 1: Widget A (101) is already initialized in DataStore.
        runInit(repo, 101, liveActiveIds.toSet()) {
            totalReads++
            BatteryReading(65, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
        }

        val sessionBEnteredMutex = CompletableDeferred<Unit>()
        val allowSessionBToFinish = CompletableDeferred<Unit>()
        val resolverForACalled = CompletableDeferred<Unit>()

        // Step 2-4: Widget B (102) starts, resolves {101, 102}, enters refreshMutex,
        // reads battery, and pauses on controlled barrier while holding refreshMutex.
        liveActiveIds.add(102)
        val sessionB = async {
            BatteryRefreshCoordinator.initializeWidgetIfNeededInternal(
                appWidgetId = 102,
                resolveActiveWidgetIds = {
                    events.add("B_resolver")
                    liveActiveIds.toSet()
                },
                getInitializedWidgetIds = { repo.getInitializedWidgetIds() },
                reconcileInitializedWidgetIds = { repo.reconcileInitializedWidgetIds(it) },
                readCurrent = {
                    events.add("B_read")
                    totalReads++
                    readCountB++
                    BatteryReading(71, BatteryChargeStatus.DISCHARGING, t2, "ACTION_BATTERY_CHANGED", true)
                },
                recordInitialWidgetReading = { id, activeIds, reading ->
                    events.add("B_pause")
                    sessionBEnteredMutex.complete(Unit)
                    allowSessionBToFinish.await()
                    events.add("B_resume")
                    repo.recordInitialWidgetReading(id, activeIds, reading)
                },
                getSnapshot = { repo.getSnapshot() }
            )
        }

        // Advance scheduler until Session B pauses inside refreshMutex.
        runCurrent()
        assertTrue(sessionBEnteredMutex.isCompleted)

        // Step 5-6: While B holds refreshMutex, launch Session A and advance scheduler.
        val sessionA = async {
            BatteryRefreshCoordinator.initializeWidgetIfNeededInternal(
                appWidgetId = 101,
                resolveActiveWidgetIds = {
                    events.add("A_resolver")
                    resolverForACalled.complete(Unit)
                    liveActiveIds.toSet()
                },
                getInitializedWidgetIds = { repo.getInitializedWidgetIds() },
                reconcileInitializedWidgetIds = { repo.reconcileInitializedWidgetIds(it) },
                readCurrent = {
                    events.add("A_read")
                    totalReads++
                    BatteryReading(90, BatteryChargeStatus.CHARGING, t2 + 1_000L, "ACTION_BATTERY_CHANGED", true)
                },
                recordInitialWidgetReading = { id, activeIds, reading ->
                    repo.recordInitialWidgetReading(id, activeIds, reading)
                },
                getSnapshot = { repo.getSnapshot() }
            )
        }
        runCurrent()

        // Key check: if activeWidgetIds were resolved before refreshMutex, resolverForACalled
        // would already be completed here while B still holds refreshMutex.
        assertFalse(resolverForACalled.isCompleted)

        // Step 7-10: Release Session B, let B finish and A run inside refreshMutex.
        allowSessionBToFinish.complete(Unit)
        runCurrent()
        awaitAll(sessionB, sessionA)

        assertTrue(resolverForACalled.isCompleted)
        assertEquals(
            listOf("B_resolver", "B_read", "B_pause", "B_resume", "A_resolver"),
            events
        )
        assertEquals(setOf(101, 102), repo.getInitializedWidgetIds())

        // Subsequent session for B must not call readCurrent().
        runInit(repo, 102, liveActiveIds.toSet()) {
            totalReads++
            readCountB++
            BatteryReading(99, BatteryChargeStatus.CHARGING, t2 + 5_000L, "ACTION_BATTERY_CHANGED", true)
        }
        assertEquals(1, readCountB)
        assertEquals(2, totalReads)
    }

    @Test
    fun `resolver failure on initialized widget preserves all existing widget ids without re-reading`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L
        var readCount = 0

        runInit(repo, 101, setOf(101)) {
            BatteryReading(50, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
        }
        runInit(repo, 102, setOf(101, 102)) {
            BatteryReading(55, BatteryChargeStatus.DISCHARGING, t1 + 1_000L, "ACTION_BATTERY_CHANGED", true)
        }

        val snapshot = BatteryRefreshCoordinator.initializeWidgetIfNeededInternal(
            appWidgetId = 101,
            resolveActiveWidgetIds = { throw IllegalStateException("Glance manager failed") },
            getInitializedWidgetIds = { repo.getInitializedWidgetIds() },
            reconcileInitializedWidgetIds = { repo.reconcileInitializedWidgetIds(it) },
            readCurrent = {
                readCount++
                BatteryReading(99, BatteryChargeStatus.CHARGING, t1 + 2_000L, "ACTION_BATTERY_CHANGED", true)
            },
            recordInitialWidgetReading = { id, activeIds, reading ->
                repo.recordInitialWidgetReading(id, activeIds, reading)
            },
            getSnapshot = { repo.getSnapshot() }
        )

        assertEquals(0, readCount)
        assertEquals(55, snapshot.percent)
        assertEquals(setOf(101, 102), repo.getInitializedWidgetIds())
    }

    @Test
    fun `resolver failure on new widget initializes it while preserving existing widget ids`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L

        runInit(repo, 101, setOf(101)) {
            BatteryReading(50, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
        }
        runInit(repo, 102, setOf(101, 102)) {
            BatteryReading(55, BatteryChargeStatus.DISCHARGING, t1 + 1_000L, "ACTION_BATTERY_CHANGED", true)
        }

        val snapshot = BatteryRefreshCoordinator.initializeWidgetIfNeededInternal(
            appWidgetId = 103,
            resolveActiveWidgetIds = { throw IllegalStateException("Glance manager failed") },
            getInitializedWidgetIds = { repo.getInitializedWidgetIds() },
            reconcileInitializedWidgetIds = { repo.reconcileInitializedWidgetIds(it) },
            readCurrent = {
                BatteryReading(61, BatteryChargeStatus.CHARGING, t1 + 2_000L, "ACTION_BATTERY_CHANGED", true)
            },
            recordInitialWidgetReading = { id, activeIds, reading ->
                repo.recordInitialWidgetReading(id, activeIds, reading)
            },
            getSnapshot = { repo.getSnapshot() }
        )

        assertEquals(61, snapshot.percent)
        assertEquals(setOf(101, 102, 103), repo.getInitializedWidgetIds())
    }

    @Test
    fun `successful resolver prunes truly inactive widget ids`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L

        runInit(repo, 101, setOf(101)) {
            BatteryReading(50, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
        }
        runInit(repo, 102, setOf(101, 102)) {
            BatteryReading(55, BatteryChargeStatus.DISCHARGING, t1 + 1_000L, "ACTION_BATTERY_CHANGED", true)
        }

        // Widget 102 was removed; active list is now {101}.
        runInit(repo, 101, setOf(101)) {
            BatteryReading(60, BatteryChargeStatus.DISCHARGING, t1 + 2_000L, "ACTION_BATTERY_CHANGED", true)
        }

        assertEquals(setOf(101), repo.getInitializedWidgetIds())
    }

    @Test
    fun `resolver CancellationException is rethrown and skips reconciliation`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L
        var reconcileCalled = false
        var caughtCancellation = false

        runInit(repo, 101, setOf(101)) {
            BatteryReading(50, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
        }
        runInit(repo, 102, setOf(101, 102)) {
            BatteryReading(55, BatteryChargeStatus.DISCHARGING, t1 + 1_000L, "ACTION_BATTERY_CHANGED", true)
        }

        try {
            BatteryRefreshCoordinator.initializeWidgetIfNeededInternal(
                appWidgetId = 101,
                resolveActiveWidgetIds = { throw CancellationException("Session cancelled") },
                getInitializedWidgetIds = { repo.getInitializedWidgetIds() },
                reconcileInitializedWidgetIds = {
                    reconcileCalled = true
                    repo.reconcileInitializedWidgetIds(it)
                },
                readCurrent = {
                    BatteryReading(99, BatteryChargeStatus.CHARGING, t1 + 2_000L, "ACTION_BATTERY_CHANGED", true)
                },
                recordInitialWidgetReading = { id, activeIds, reading ->
                    repo.recordInitialWidgetReading(id, activeIds, reading)
                },
                getSnapshot = { repo.getSnapshot() }
            )
        } catch (_: CancellationException) {
            caughtCancellation = true
        }

        assertTrue(caughtCancellation)
        assertFalse(reconcileCalled)
        assertEquals(setOf(101, 102), repo.getInitializedWidgetIds())
    }

    @Test
    fun `DataStore write failure falls back safely without crashing`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val t1 = 1_700_000_000_000L

        val snapshot = BatteryRefreshCoordinator.initializeWidgetIfNeededInternal(
            appWidgetId = 101,
            resolveActiveWidgetIds = { setOf(101) },
            getInitializedWidgetIds = { emptySet() },
            reconcileInitializedWidgetIds = {},
            readCurrent = {
                BatteryReading(77, BatteryChargeStatus.DISCHARGING, t1, "ACTION_BATTERY_CHANGED", true)
            },
            recordInitialWidgetReading = { _, _, _ -> throw IOException("Disk full") },
            getSnapshot = { repo.getSnapshot() }
        )

        assertEquals(77, snapshot.percent)
        assertFalse(snapshot.lastRefreshFailed)
    }

    @Test
    fun `older reading timestamp never overwrites fresher snapshot`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val newerTime = 1_700_000_100_000L
        val olderTime = 1_700_000_000_000L

        repo.recordReading(
            BatteryReading(88, BatteryChargeStatus.CHARGING, newerTime, "ACTION_BATTERY_CHANGED", true)
        )
        repo.recordReading(
            BatteryReading(42, BatteryChargeStatus.DISCHARGING, olderTime, "ACTION_BATTERY_CHANGED", true)
        )

        val snapshot = repo.getSnapshot()
        assertEquals(88, snapshot.percent)
        assertEquals(newerTime, snapshot.timestampMillis)
    }

    @Test
    fun `refreshNowInternal returns true when read persist and widget update succeed`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        val now = 1_700_000_000_000L
        var widgetUpdateCount = 0

        val succeeded = BatteryRefreshCoordinator.refreshNowInternal(
            showRefreshingIndicator = false,
            setRefreshing = { repo.setRefreshing(it) },
            readCurrent = {
                BatteryReading(64, BatteryChargeStatus.CHARGING, now, "ACTION_BATTERY_CHANGED", true)
            },
            recordReading = { repo.recordReading(it) },
            recordRefreshFailure = { repo.recordRefreshFailure() },
            updateWidgets = { widgetUpdateCount++ }
        )

        assertTrue(succeeded)
        assertEquals(1, widgetUpdateCount)
        val snapshot = repo.getSnapshot()
        assertEquals(64, snapshot.percent)
        assertFalse(snapshot.lastRefreshFailed)
    }

    @Test
    fun `refreshNowInternal returns false when battery read throws or returns invalid reading`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)
        var failureRecordedCount = 0
        var widgetUpdateCount = 0

        val failedException = BatteryRefreshCoordinator.refreshNowInternal(
            showRefreshingIndicator = false,
            setRefreshing = { repo.setRefreshing(it) },
            readCurrent = { throw IllegalStateException("Battery read error") },
            recordReading = { repo.recordReading(it) },
            recordRefreshFailure = {
                failureRecordedCount++
                repo.recordRefreshFailure()
            },
            updateWidgets = { widgetUpdateCount++ }
        )

        val failedInvalidReading = BatteryRefreshCoordinator.refreshNowInternal(
            showRefreshingIndicator = false,
            setRefreshing = { repo.setRefreshing(it) },
            readCurrent = {
                BatteryReading(null, BatteryChargeStatus.UNKNOWN, 1_700_000_001_000L, "UNAVAILABLE", false)
            },
            recordReading = { repo.recordReading(it) },
            recordRefreshFailure = {
                failureRecordedCount++
                repo.recordRefreshFailure()
            },
            updateWidgets = { widgetUpdateCount++ }
        )

        assertFalse(failedException)
        assertFalse(failedInvalidReading)
        assertEquals(1, failureRecordedCount)
        assertEquals(2, widgetUpdateCount)
        assertTrue(repo.getSnapshot().lastRefreshFailed)
    }

    @Test
    fun `refreshNowInternal returns false when DataStore persist fails`() = runTest(UnconfinedTestDispatcher()) {
        var widgetUpdateCount = 0

        val succeeded = BatteryRefreshCoordinator.refreshNowInternal(
            showRefreshingIndicator = false,
            setRefreshing = {},
            readCurrent = {
                BatteryReading(55, BatteryChargeStatus.DISCHARGING, 1_700_000_000_000L, "ACTION_BATTERY_CHANGED", true)
            },
            recordReading = { throw IOException("DataStore write failed") },
            recordRefreshFailure = {},
            updateWidgets = { widgetUpdateCount++ }
        )

        assertFalse(succeeded)
        assertEquals(1, widgetUpdateCount)
    }

    @Test
    fun `refreshNowInternal returns false when widget update fails`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)

        val succeeded = BatteryRefreshCoordinator.refreshNowInternal(
            showRefreshingIndicator = false,
            setRefreshing = { repo.setRefreshing(it) },
            readCurrent = {
                BatteryReading(71, BatteryChargeStatus.CHARGING, 1_700_000_000_000L, "ACTION_BATTERY_CHANGED", true)
            },
            recordReading = { repo.recordReading(it) },
            recordRefreshFailure = { repo.recordRefreshFailure() },
            updateWidgets = { throw IllegalStateException("Glance update failed") }
        )

        assertFalse(succeeded)
        assertEquals(71, repo.getSnapshot().percent)
    }
}
