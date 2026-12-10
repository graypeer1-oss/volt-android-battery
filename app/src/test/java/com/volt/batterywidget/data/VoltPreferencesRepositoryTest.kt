package com.volt.batterywidget.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.volt.batterywidget.domain.AccentMode
import com.volt.batterywidget.domain.AppThemeMode
import com.volt.batterywidget.domain.BatteryChargeStatus
import com.volt.batterywidget.domain.BatteryReading
import com.volt.batterywidget.domain.ContrastLevel
import com.volt.batterywidget.domain.ManualPaletteColor
import com.volt.batterywidget.domain.SurfaceStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class VoltPreferencesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createRepository(scope: CoroutineScope, fileName: String = "volt_test.preferences_pb"): VoltPreferencesRepository {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, fileName) }
        )
        return VoltPreferencesRepository(dataStore)
    }

    @Test
    fun `transparent surface persists across color, accent, contrast, and battery updates`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope)

        // Default is ADAPTIVE
        assertEquals(SurfaceStyle.ADAPTIVE, repo.getPreferences().surfaceStyle)

        // User selects TRANSPARENT
        repo.setSurfaceStyle(SurfaceStyle.TRANSPARENT)
        assertEquals(SurfaceStyle.TRANSPARENT, repo.getPreferences().surfaceStyle)

        // Change manual color -> TRANSPARENT must remain
        repo.setManualColor(ManualPaletteColor.COBALT)
        assertEquals(SurfaceStyle.TRANSPARENT, repo.getPreferences().surfaceStyle)
        assertEquals(ManualPaletteColor.COBALT, repo.getPreferences().manualColor)
        assertEquals(AccentMode.MANUAL, repo.getPreferences().accentMode)

        // Change accent mode back to SYSTEM -> TRANSPARENT must remain
        repo.setAccentMode(AccentMode.SYSTEM)
        assertEquals(SurfaceStyle.TRANSPARENT, repo.getPreferences().surfaceStyle)

        // Change contrast -> TRANSPARENT must remain
        repo.setContrastLevel(ContrastLevel.HIGH)
        assertEquals(SurfaceStyle.TRANSPARENT, repo.getPreferences().surfaceStyle)
        assertEquals(ContrastLevel.HIGH, repo.getPreferences().contrastLevel)

        // Simulate battery refresh cycle (WorkManager / widget tap) -> TRANSPARENT must remain
        repo.setRefreshing(true)
        assertEquals(SurfaceStyle.TRANSPARENT, repo.preferencesFlow.first().surfaceStyle)

        repo.recordReading(
            BatteryReading(
                percent = 82,
                status = BatteryChargeStatus.CHARGING,
                timestampMillis = 1_700_000_000_000L,
                source = "ACTION_BATTERY_CHANGED",
                isValid = true
            )
        )
        assertEquals(SurfaceStyle.TRANSPARENT, repo.getPreferences().surfaceStyle)
        assertEquals(82, repo.getSnapshot().percent)
    }

    @Test
    fun `transparent surface persists across repository re-instantiation and toggles back and forth`() = runTest(UnconfinedTestDispatcher()) {
        val file = File(tempFolder.root, "volt_reopen.preferences_pb")

        val job1 = Job()
        val scope1 = CoroutineScope(UnconfinedTestDispatcher() + job1)
        val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { file })
        val repo1 = VoltPreferencesRepository(ds1)

        repo1.setSurfaceStyle(SurfaceStyle.TRANSPARENT)
        repo1.setManualColor(ManualPaletteColor.SAGE)
        assertEquals(SurfaceStyle.TRANSPARENT, repo1.getPreferences().surfaceStyle)
        job1.cancelAndJoin()

        // Simulate reopening app / new Glance session reading same DataStore file
        val ds2 = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        val repo2 = VoltPreferencesRepository(ds2)
        assertEquals(SurfaceStyle.TRANSPARENT, repo2.getPreferences().surfaceStyle)
        assertEquals(ManualPaletteColor.SAGE, repo2.getPreferences().manualColor)

        // Toggle TRANSPARENT -> ADAPTIVE -> TRANSPARENT
        repo2.setSurfaceStyle(SurfaceStyle.ADAPTIVE)
        assertEquals(SurfaceStyle.ADAPTIVE, repo2.getPreferences().surfaceStyle)

        repo2.setSurfaceStyle(SurfaceStyle.TRANSPARENT)
        assertEquals(SurfaceStyle.TRANSPARENT, repo2.getPreferences().surfaceStyle)
        assertEquals(100, repo2.getPreferences().backgroundTransparencyPercent)
    }

    @Test
    fun `background transparency slider persists 0 to 100 and syncs with surface style`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope, "volt_transparency.preferences_pb")

        assertEquals(0, repo.getPreferences().backgroundTransparencyPercent)

        repo.setBackgroundTransparency(45)
        assertEquals(45, repo.getPreferences().backgroundTransparencyPercent)
        assertEquals(SurfaceStyle.ADAPTIVE, repo.getPreferences().surfaceStyle)

        repo.setBackgroundTransparency(100)
        assertEquals(100, repo.getPreferences().backgroundTransparencyPercent)
        assertEquals(SurfaceStyle.TRANSPARENT, repo.getPreferences().surfaceStyle)

        repo.setSurfaceStyle(SurfaceStyle.ADAPTIVE)
        assertEquals(0, repo.getPreferences().backgroundTransparencyPercent)
        assertEquals(SurfaceStyle.ADAPTIVE, repo.getPreferences().surfaceStyle)

        // Clamps out-of-range values
        repo.setBackgroundTransparency(150)
        assertEquals(100, repo.getPreferences().backgroundTransparencyPercent)
        repo.setBackgroundTransparency(-20)
        assertEquals(0, repo.getPreferences().backgroundTransparencyPercent)
    }

    @Test
    fun `app theme mode defaults to system and persists light or dark selection`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(backgroundScope, "volt_theme.preferences_pb")

        assertEquals(AppThemeMode.SYSTEM, repo.getPreferences().appThemeMode)

        repo.setAppThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, repo.getPreferences().appThemeMode)

        repo.setAppThemeMode(AppThemeMode.DARK)
        assertEquals(AppThemeMode.DARK, repo.getPreferences().appThemeMode)
    }
}
