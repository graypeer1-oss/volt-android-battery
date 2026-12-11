package com.volt.batterywidget.ui.widget

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRefreshActivityTest {

    @Test
    fun `executeRefresh awaits refresh completion before calling onComplete with true`() = runTest {
        val events = mutableListOf<String>()

        val succeeded = WidgetRefreshActivity.executeRefresh(
            onComplete = { result -> events.add("complete:$result") },
            performRefresh = {
                events.add("refresh_start")
                delay(10)
                events.add("refresh_done")
                true
            },
            ensurePeriodic = {
                events.add("periodic_start")
                delay(5)
                events.add("periodic_done")
            }
        )

        assertTrue(succeeded)
        assertEquals(
            listOf("refresh_start", "refresh_done", "periodic_start", "periodic_done", "complete:true"),
            events
        )
    }

    @Test
    fun `executeRefresh returns false on exception or timeout without false success`() = runTest {
        val completions = mutableListOf<Boolean>()

        val failedCoordinatorResult = WidgetRefreshActivity.executeRefresh(
            onComplete = { completions.add(it) },
            performRefresh = { false },
            ensurePeriodic = {}
        )

        val failedException = WidgetRefreshActivity.executeRefresh(
            onComplete = { completions.add(it) },
            performRefresh = { throw IllegalStateException("Coordinator failure") },
            ensurePeriodic = {}
        )

        val failedTimeout = WidgetRefreshActivity.executeRefresh(
            onComplete = { completions.add(it) },
            performRefresh = {
                withTimeout(1) {
                    delay(50)
                }
                true
            },
            ensurePeriodic = {}
        )

        assertFalse(failedCoordinatorResult)
        assertFalse(failedException)
        assertFalse(failedTimeout)
        assertEquals(listOf(false, false, false), completions)
    }

    @Test
    fun `executeRefresh succeeds even when periodic schedule check fails`() = runTest {
        val events = mutableListOf<String>()

        val succeeded = WidgetRefreshActivity.executeRefresh(
            onComplete = { events.add("complete:$it") },
            performRefresh = {
                events.add("refresh_done")
                true
            },
            ensurePeriodic = {
                events.add("periodic_fail")
                throw IllegalStateException("WorkManager periodic failed")
            }
        )

        assertTrue(succeeded)
        assertEquals(listOf("refresh_done", "periodic_fail", "complete:true"), events)
    }

    @Test
    fun `executeRefresh rethrows CancellationException and still calls onComplete with false`() = runTest {
        val completions = mutableListOf<Boolean>()
        var caughtCancellation = false

        try {
            WidgetRefreshActivity.executeRefresh(
                onComplete = { completions.add(it) },
                performRefresh = { throw CancellationException("Cancelled") },
                ensurePeriodic = {}
            )
        } catch (_: CancellationException) {
            caughtCancellation = true
        }

        assertTrue(caughtCancellation)
        assertEquals(listOf(false), completions)
    }

    @Test
    fun `shouldStartRefresh ignores repeated triggers while job is active and allows after completion`() = runTest {
        assertTrue(WidgetRefreshActivity.shouldStartRefresh(null))

        val gate = CompletableDeferred<Unit>()
        val job = launch { gate.await() }

        assertFalse(WidgetRefreshActivity.shouldStartRefresh(job))

        gate.complete(Unit)
        job.join()

        assertTrue(WidgetRefreshActivity.shouldStartRefresh(job))
    }

    @Test
    fun `isValidRefreshIntentAction accepts only explicit manual refresh action`() {
        assertTrue(WidgetRefreshActivity.isValidRefreshIntentAction(WidgetRefreshActivity.ACTION_MANUAL_REFRESH))
        assertFalse(WidgetRefreshActivity.isValidRefreshIntentAction(null))
        assertFalse(WidgetRefreshActivity.isValidRefreshIntentAction(""))
        assertFalse(WidgetRefreshActivity.isValidRefreshIntentAction("android.intent.action.VIEW"))
    }
}
