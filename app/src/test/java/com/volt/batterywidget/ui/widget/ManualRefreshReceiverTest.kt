package com.volt.batterywidget.ui.widget

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualRefreshReceiverTest {

    @Test
    fun `executeWithPendingResult awaits enqueue completion before calling finish`() = runTest {
        val events = mutableListOf<String>()

        val succeeded = ManualRefreshReceiver.executeWithPendingResult(
            onFinish = { events.add("finish") },
            ensurePeriodic = {
                events.add("periodic_start")
                delay(5)
                events.add("periodic_done")
            },
            enqueueManual = {
                events.add("manual_start")
                delay(10)
                events.add("manual_done")
            }
        )

        assertTrue(succeeded)
        assertEquals(
            listOf("manual_start", "manual_done", "periodic_start", "periodic_done", "finish"),
            events
        )
    }

    @Test
    fun `manual enqueue succeeds even when periodic enqueue fails`() = runTest {
        val events = mutableListOf<String>()

        val succeeded = ManualRefreshReceiver.executeWithPendingResult(
            onFinish = { events.add("finish") },
            ensurePeriodic = {
                events.add("periodic_fail")
                throw IllegalStateException("Periodic schedule failed")
            },
            enqueueManual = {
                events.add("manual_done")
            }
        )

        assertTrue(succeeded)
        assertEquals(listOf("manual_done", "periodic_fail", "finish"), events)
    }

    @Test
    fun `executeWithPendingResult calls finish once when manual enqueue fails or times out`() = runTest {
        var finishCount = 0

        val failedException = ManualRefreshReceiver.executeWithPendingResult(
            onFinish = { finishCount++ },
            ensurePeriodic = {},
            enqueueManual = { throw IllegalStateException("WorkManager unavailable") }
        )

        val failedTimeout = ManualRefreshReceiver.executeWithPendingResult(
            onFinish = { finishCount++ },
            ensurePeriodic = {},
            enqueueManual = {
                withTimeout(1) {
                    delay(50)
                }
            }
        )

        assertFalse(failedException)
        assertFalse(failedTimeout)
        assertEquals(2, finishCount)
    }

    @Test
    fun `executeWithPendingResult rethrows CancellationException and still calls finish once`() = runTest {
        var finishCount = 0
        var caughtCancellation = false

        try {
            ManualRefreshReceiver.executeWithPendingResult(
                onFinish = { finishCount++ },
                ensurePeriodic = {},
                enqueueManual = { throw CancellationException("Cancelled") }
            )
        } catch (_: CancellationException) {
            caughtCancellation = true
        }

        assertTrue(caughtCancellation)
        assertEquals(1, finishCount)
    }
}
