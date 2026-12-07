package com.volt.batterywidget.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.volt.batterywidget.domain.BatteryChargeStatus
import com.volt.batterywidget.domain.BatteryNormalizer
import com.volt.batterywidget.domain.BatteryReading

class AndroidBatteryReader(
    private val context: Context,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    fun readCurrent(): BatteryReading {
        val now = clock()
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        if (intent != null) {
            val rawLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val rawScale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val rawStatus = intent.getIntExtra(
                BatteryManager.EXTRA_STATUS,
                BatteryManager.BATTERY_STATUS_UNKNOWN
            )
            val rawPlugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)

            val percent = BatteryNormalizer.normalizePercent(rawLevel, rawScale)
            val status = BatteryNormalizer.mapStatus(rawStatus, rawPlugged)

            if (percent != null) {
                return BatteryReading(
                    percent = percent,
                    status = status,
                    timestampMillis = now,
                    source = "ACTION_BATTERY_CHANGED",
                    isValid = true
                )
            }
        }

        // Fallback to BatteryManager capacity property only when sticky intent lacks valid level/scale.
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val capacity = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (capacity != null && capacity in 0..100) {
            return BatteryReading(
                percent = capacity,
                status = BatteryChargeStatus.UNKNOWN,
                timestampMillis = now,
                source = "BATTERY_PROPERTY_CAPACITY",
                isValid = true
            )
        }

        return BatteryReading(
            percent = null,
            status = BatteryChargeStatus.UNKNOWN,
            timestampMillis = now,
            source = "UNAVAILABLE",
            isValid = false
        )
    }
}
