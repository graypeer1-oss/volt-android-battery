package com.volt.batterywidget.work

import android.os.Build
import androidx.work.ExistingWorkPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoltWorkSchedulerTest {

    @Test
    fun `periodic refresh respects minimum 15 minute interval and distinct work names`() {
        assertTrue(VoltWorkScheduler.MIN_INTERVAL_MINUTES >= 15L)
        assertNotEquals(
            VoltWorkScheduler.PERIODIC_WORK_NAME,
            VoltWorkScheduler.MANUAL_REFRESH_WORK_NAME
        )
    }

    @Test
    fun `manual refresh uses KEEP policy so repeated taps do not cancel active worker`() {
        assertEquals(ExistingWorkPolicy.KEEP, VoltWorkScheduler.MANUAL_REFRESH_WORK_POLICY)
    }

    @Test
    fun `expedited manual refresh is enabled only on Android 12 and above`() {
        assertFalse(VoltWorkScheduler.shouldUseExpeditedWork(Build.VERSION_CODES.O))
        assertFalse(VoltWorkScheduler.shouldUseExpeditedWork(Build.VERSION_CODES.R))
        assertTrue(VoltWorkScheduler.shouldUseExpeditedWork(Build.VERSION_CODES.S))
        assertTrue(VoltWorkScheduler.shouldUseExpeditedWork(Build.VERSION_CODES.TIRAMISU))
    }

    @Test
    fun `buildManualRefreshWorkRequest sets expedited flag according to API level`() {
        val android13Request = VoltWorkScheduler.buildManualRefreshWorkRequest(Build.VERSION_CODES.TIRAMISU)
        val android11Request = VoltWorkScheduler.buildManualRefreshWorkRequest(Build.VERSION_CODES.R)

        assertTrue(android13Request.workSpec.expedited)
        assertFalse(android11Request.workSpec.expedited)
        assertEquals(
            BatteryRefreshWorker::class.java.name,
            android13Request.workSpec.workerClassName
        )
    }
}
