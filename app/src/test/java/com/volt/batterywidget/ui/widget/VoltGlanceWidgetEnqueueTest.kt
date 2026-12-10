package com.volt.batterywidget.ui.widget

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoltGlanceWidgetEnqueueTest {

    @Test
    fun `enqueueManualRefreshSafely returns true when enqueue succeeds`() = runTest {
        val result = enqueueManualRefreshSafely(
            tag = "Test",
            reason = "test",
            enqueue = { delay(5) }
        )
        assertTrue(result)
    }

    @Test
    fun `enqueueManualRefreshSafely returns false on timeout or exception`() = runTest {
        val timedOut = enqueueManualRefreshSafely(
            tag = "Test",
            reason = "timeout",
            enqueue = { withTimeout(1) { delay(50) } }
        )
        val failed = enqueueManualRefreshSafely(
            tag = "Test",
            reason = "exception",
            enqueue = { throw IllegalStateException("Enqueue failed") }
        )

        assertFalse(timedOut)
        assertFalse(failed)
    }

    @Test
    fun `enqueueManualRefreshSafely rethrows CancellationException`() = runTest {
        var caught = false
        try {
            enqueueManualRefreshSafely(
                tag = "Test",
                reason = "cancel",
                enqueue = { throw CancellationException("Cancelled") }
            )
        } catch (_: CancellationException) {
            caught = true
        }
        assertTrue(caught)
    }
}
