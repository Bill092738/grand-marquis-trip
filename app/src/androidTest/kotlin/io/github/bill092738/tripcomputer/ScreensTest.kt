package io.github.bill092738.tripcomputer

import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.bill092738.tripcomputer.data.DEFAULT_CAR
import io.github.bill092738.tripcomputer.data.FuelRecord
import io.github.bill092738.tripcomputer.data.Trip
import io.github.bill092738.tripcomputer.ui.MainViewModel
import io.github.bill092738.tripcomputer.ui.Preset
import io.github.bill092738.tripcomputer.ui.Screen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Opens every page both ways up: a page that cannot be drawn takes the process down, and this test with it. */
@RunWith(AndroidJUnit4::class)
class ScreensTest {
    @Test fun everyPageOpens() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as App
        val trips = app.db.trips()
        val fuel = app.db.fuel()
        val (trip, fill) = runBlocking {
            trips.addVehicle(DEFAULT_CAR)
            fuel.save(FuelRecord(timestamp = 1, gallons = 10.0, totalCost = 30.0, odometerMi = 1.0, stationNote = "test"))
            trips.insert(Trip(startTime = 1, endTime = 2, note = "test")) to fuel.all().first().first { it.timestamp == 1L }.id
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                for (way in listOf(SCREEN_ORIENTATION_LANDSCAPE, SCREEN_ORIENTATION_PORTRAIT)) {
                    scenario.onActivity { it.requestedOrientation = way }
                    Thread.sleep(1500)
                    for (screen in listOf(
                        Screen.Dashboard, Screen.History, Screen.Detail(trip), Screen.Fuel, Screen.FuelEntry(0), Screen.FuelEntry(fill),
                        Screen.Settings, Screen.SetupList, Screen.Months, Screen.Stations, Screen.Backup, Screen.Fun, Screen.Receipt, Screen.Sprint, Screen.Auto, Screen.Upkeep, Screen.UpkeepEntry(0, Preset.OIL), Screen.Dashboard,
                    )) {
                        scenario.onActivity { it.viewModels<MainViewModel>().value.open(screen) }
                        Thread.sleep(500)
                        assertEquals("$screen", Lifecycle.State.RESUMED, scenario.state)
                    }
                }
            }
        } finally {
            runBlocking { trips.delete(trip); fuel.delete(fill) }
        }
    }
}
