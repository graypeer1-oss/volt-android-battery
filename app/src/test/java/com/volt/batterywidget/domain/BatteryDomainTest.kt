package com.volt.batterywidget.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryDomainTest {

    @Test
    fun `normalizePercent preserves valid zero and standard percentages`() {
        assertEquals(0, BatteryNormalizer.normalizePercent(0, 100))
        assertEquals(78, BatteryNormalizer.normalizePercent(78, 100))
        assertEquals(100, BatteryNormalizer.normalizePercent(100, 100))
        assertEquals(25, BatteryNormalizer.normalizePercent(50, 200))
    }

    @Test
    fun `normalizePercent returns null for sentinel and invalid inputs`() {
        assertNull(BatteryNormalizer.normalizePercent(-1, 100))
        assertNull(BatteryNormalizer.normalizePercent(50, 0))
        assertNull(BatteryNormalizer.normalizePercent(50, -1))
        assertNull(BatteryNormalizer.normalizePercent(120, 100))
    }

    @Test
    fun `mapStatus reads Android status without inferring from percentage`() {
        assertEquals(
            BatteryChargeStatus.CHARGING,
            BatteryNormalizer.mapStatus(BatteryNormalizer.STATUS_CHARGING, rawPlugged = 1)
        )
        assertEquals(
            BatteryChargeStatus.DISCHARGING,
            BatteryNormalizer.mapStatus(BatteryNormalizer.STATUS_DISCHARGING, rawPlugged = 0)
        )
        assertEquals(
            BatteryChargeStatus.FULL,
            BatteryNormalizer.mapStatus(BatteryNormalizer.STATUS_FULL, rawPlugged = 1)
        )
        assertEquals(
            BatteryChargeStatus.NOT_CHARGING,
            BatteryNormalizer.mapStatus(BatteryNormalizer.STATUS_NOT_CHARGING, rawPlugged = 1)
        )
        assertEquals(
            BatteryChargeStatus.DISCHARGING,
            BatteryNormalizer.mapStatus(BatteryNormalizer.STATUS_NOT_CHARGING, rawPlugged = 0)
        )
        assertEquals(
            BatteryChargeStatus.UNKNOWN,
            BatteryNormalizer.mapStatus(BatteryNormalizer.STATUS_UNKNOWN, rawPlugged = 0)
        )
    }

    @Test
    fun `freshness evaluator distinguishes fresh, last known, stale, unavailable and refreshing`() {
        val baseTime = 1_700_000_000_000L
        val validSnapshot = BatterySnapshot(
            percent = 64,
            status = BatteryChargeStatus.DISCHARGING,
            timestampMillis = baseTime,
            source = "ACTION_BATTERY_CHANGED",
            lastRefreshFailed = false,
            isRefreshing = false
        )

        assertEquals(
            ReadingFreshness.FRESH,
            FreshnessEvaluator.evaluate(validSnapshot, baseTime + 5 * 60_000L)
        )

        assertEquals(
            ReadingFreshness.LAST_KNOWN,
            FreshnessEvaluator.evaluate(
                validSnapshot.copy(lastRefreshFailed = true),
                baseTime + 10 * 60_000L
            )
        )

        assertEquals(
            ReadingFreshness.STALE,
            FreshnessEvaluator.evaluate(
                validSnapshot,
                baseTime + FreshnessEvaluator.DEFAULT_STALE_THRESHOLD_MILLIS
            )
        )

        assertEquals(
            ReadingFreshness.REFRESHING,
            FreshnessEvaluator.evaluate(
                validSnapshot.copy(isRefreshing = true),
                baseTime + 5 * 60_000L
            )
        )

        assertEquals(
            ReadingFreshness.UNAVAILABLE,
            FreshnessEvaluator.evaluate(
                validSnapshot.copy(percent = null, timestampMillis = null),
                baseTime + 5 * 60_000L
            )
        )
    }

    @Test
    fun `widget copy formatter produces expected Russian labels`() {
        assertEquals("—%", WidgetCopyFormatter.formatPercent(null))
        assertEquals("0%", WidgetCopyFormatter.formatPercent(0))
        assertEquals("84%", WidgetCopyFormatter.formatPercent(84))

        val base = BatterySnapshot(
            percent = 50,
            status = BatteryChargeStatus.CHARGING,
            timestampMillis = 1_700_000_000_000L,
            source = "ACTION_BATTERY_CHANGED",
            lastRefreshFailed = false,
            isRefreshing = false
        )

        assertEquals("Заряжается", WidgetCopyFormatter.formatStatusLabel(base, ReadingFreshness.FRESH))
        assertEquals(
            "Обновление…",
            WidgetCopyFormatter.formatStatusLabel(base, ReadingFreshness.REFRESHING)
        )
        assertEquals(
            "Получение…",
            WidgetCopyFormatter.formatStatusLabel(
                base.copy(percent = null, status = BatteryChargeStatus.UNKNOWN, timestampMillis = null),
                ReadingFreshness.UNAVAILABLE
            )
        )
    }
}
