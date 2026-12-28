package io.github.bill092738.tripcomputer

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.bill092738.tripcomputer.core.Clock
import io.github.bill092738.tripcomputer.track.CarLink
import io.github.bill092738.tripcomputer.track.TripService
import io.github.bill092738.tripcomputer.ui.driving
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** With the real service, only without a radio. Needs the location permissions and a device that stands still, and deletes the trips it makes. */
@RunWith(AndroidJUnit4::class)
class CarLinkTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as App
    private val trips = app.db.trips()

    private suspend fun trip(there: Boolean) = withTimeout(10_000) { app.tracker.live.first { (it.trip != null) == there }.trip }
    private suspend fun stop() {
        if (app.tracker.live.value.trip == null) return
        app.startService(TripService.intent(app, TripService.STOP))
        trip(false)
    }

    @Before fun clean() = runBlocking { stop() }
    @After fun cleanAgain() = runBlocking { stop() }

    @Test fun theCarStartsAndEndsATrip() = runBlocking {
        val car = CarLink(app, graceMs = 1500)
        car.connected()
        val id = trip(true)!!.id
        car.disconnected()
        delay(300)
        assertFalse("the device has to stand still", app.tracker.live.value.driving(Clock.now()))
        assertNotNull("ended too early", app.tracker.live.value.trip)
        trip(false)
        val done = trips.finished().first().first { it.id == id }
        assertTrue("${done.durationMs(0)}", done.durationMs(0) < 1500)
        trips.delete(id)
    }

    @Test fun backInTimeItGoesOn() = runBlocking {
        val car = CarLink(app, graceMs = 1500)
        car.connected()
        val id = trip(true)!!.id
        car.disconnected()
        delay(500)
        car.connected()
        delay(2500)
        assertTrue(app.tracker.live.value.trip?.id == id)
        stop()
        trips.delete(id)
    }

    @Test fun aTripStartedByHandStays() = runBlocking {
        val car = CarLink(app, graceMs = 500)
        car.startedByHand()
        TripService.start(app)
        val id = trip(true)!!.id
        car.connected()
        car.disconnected()
        delay(1500)
        assertNotNull(app.tracker.live.value.trip)
        stop()
        // Ended by hand: the car, still there, does not start another.
        delay(300)
        assertNull(app.tracker.live.value.trip)
        trips.delete(id)
    }
}
