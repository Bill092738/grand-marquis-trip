package io.github.bill092738.tripcomputer

import android.database.sqlite.SQLiteFullException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.bill092738.tripcomputer.core.Fix
import io.github.bill092738.tripcomputer.core.averageMpg
import io.github.bill092738.tripcomputer.core.mpsToMph
import io.github.bill092738.tripcomputer.data.Db
import io.github.bill092738.tripcomputer.data.FuelRecord
import io.github.bill092738.tripcomputer.data.Memory
import io.github.bill092738.tripcomputer.data.TrackPoint
import io.github.bill092738.tripcomputer.data.Trip
import io.github.bill092738.tripcomputer.data.TripDao
import io.github.bill092738.tripcomputer.track.Tracker
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrackerTest {
    private val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, Db::class.java).build()
    private val dao = db.trips()
    private var now = 1_000_000_000_000L
    private var north = 0.0

    private fun tracker() = Tracker(dao) { now }

    /** Drives north at 20 m/s. */
    private suspend fun Tracker.drive(seconds: Int) = repeat(seconds) {
        now += 1000
        north += 20.0
        onFix(Fix(now, 40 + north / 111_035.0, -83.0, 4f, 20.0))
    }

    @After fun close() = db.close()

    @Test fun recordsATrip() = runTest {
        val t = tracker()
        t.drive(5)
        assertNull(dao.active())
        t.start()
        t.drive(101)
        assertEquals(mpsToMph(20.0), t.live.value.speedMph!!, 0.01)
        t.finish()
        assertNull(t.live.value.trip)
        val trip = dao.finished().first().single()
        assertEquals(2020 / 1609.344, trip.distanceMi, 0.02)
        assertEquals(mpsToMph(20.0), trip.maxSpeedMph, 0.01)
        assertEquals(mpsToMph(20.0), trip.avgSpeedMph, 0.5)
        assertEquals(101, dao.pointCount(trip.id))
        assertNotNull(trip.startLat)
        assertTrue(trip.endLat!! > trip.startLat!!)
    }

    /** The car was switched off, and only two minutes later is it sure that the trip is over. */
    @Test fun walkingAwayFromTheCarDoesNotCount() = runTest {
        val t = tracker()
        t.start()
        t.drive(101)
        t.mark()
        val over = now
        val car = 40 + north / 111_035.0
        t.drive(20)
        t.finish(over)
        val trip = dao.finished().first().single()
        assertEquals(over, trip.endTime)
        assertEquals(2000 / 1609.344, trip.distanceMi, 0.01)
        assertEquals(101, dao.pointCount(trip.id))
        assertEquals(car, trip.endLat!!, 1e-9)
        for (m in dao.memories().first()) {
            assertEquals(trip.distanceMi, m.distanceMi, 1e-9)
            assertEquals(101_000L, m.durationMs)
        }
    }

    @Test fun pausesAreLeftOut() = runTest {
        val t = tracker()
        t.start()
        t.drive(51)
        t.pause()
        t.drive(100)
        t.resume()
        t.drive(51)
        t.finish()
        val trip = dao.finished().first().single()
        assertEquals(2000 / 1609.344, trip.distanceMi, 0.03)
        assertEquals(102_000L, trip.durationMs(now))
        assertEquals(1, trip.segment)
        assertEquals(102, dao.pointCount(trip.id))
    }

    @Test fun goesOnAfterTheProcessWasKilled() = runTest {
        tracker().apply { start(); drive(51) }
        now += 60_000
        north += 1200
        val t = tracker()
        assertTrue(t.hasUnfinished())
        t.start()
        t.drive(50)
        t.finish()
        val trip = dao.finished().first().single()
        assertEquals((1000 + 1200 + 1000) / 1609.344, trip.distanceMi, 0.03)
    }

    @Test fun goesOnWhenKilledWhilePaused() = runTest {
        tracker().apply { start(); drive(51); pause() }
        now += 60_000
        north += 1200
        val t = tracker()
        t.start()
        t.drive(5)
        t.resume()
        t.drive(51)
        t.finish()
        assertEquals(2000 / 1609.344, dao.finished().first().single().distanceMi, 0.03)
    }

    @Test fun aTripLeftForLongIsOver() = runTest {
        tracker().apply { start(); drive(51) }
        val end = now
        now += Tracker.GIVE_UP_MS + 1000
        val t = tracker()
        assertFalse(t.hasUnfinished())
        assertEquals(end, dao.finished().first().single().endTime)
        t.start()
        assertEquals(0.0, t.live.value.trip!!.distanceMi, 0.0)
    }

    private suspend fun meters(id: Int) = dao.memory(id).distanceMi * 1609.344

    /** One trip of 1000 m and 51 seconds. */
    private suspend fun Tracker.trip() { start(); drive(51); finish() }

    @Test fun theJourneyGoesOnAfterAShortBreak() = runTest {
        val t = tracker()
        t.trip()
        now += Memory.BREAK_MS - 60_000
        t.trip()
        assertEquals(2000.0, meters(Memory.JOURNEY), 40.0)
        assertEquals(2000.0, meters(Memory.TOTAL), 40.0)
        assertEquals(102_000L, dao.memory(Memory.JOURNEY).durationMs)
        assertEquals(mpsToMph(20.0), dao.memory(Memory.JOURNEY).maxSpeedMph, 0.01)
    }

    @Test fun theJourneyStartsOverAfterALongBreak() = runTest {
        val t = tracker()
        t.trip()
        now += Memory.BREAK_MS + 1000
        assertEquals(1000.0, meters(Memory.JOURNEY), 30.0)
        t.trip()
        assertEquals(1000.0, meters(Memory.JOURNEY), 30.0)
        assertEquals(51_000L, dao.memory(Memory.JOURNEY).durationMs)
        assertEquals(2000.0, meters(Memory.TOTAL), 40.0)
    }

    @Test fun aLongPauseIsABreakToo() = runTest {
        val t = tracker()
        t.start()
        t.drive(51)
        t.pause()
        now += Memory.BREAK_MS + 1000
        t.resume()
        t.drive(51)
        t.finish()
        assertEquals(1000.0, meters(Memory.JOURNEY), 30.0)
        assertEquals(51_000L, dao.memory(Memory.JOURNEY).durationMs)
        assertEquals(2000.0, meters(Memory.TOTAL), 40.0)
        assertEquals(102_000L, dao.memory(Memory.TOTAL).durationMs)
    }

    @Test fun clearingAMemoryLeavesTheTripAlone() = runTest {
        val t = tracker()
        t.start()
        t.drive(51)
        t.clearMemory(Memory.TOTAL)
        assertEquals(0.0, meters(Memory.TOTAL), 0.0)
        t.drive(50)
        t.finish()
        assertEquals(1000.0, meters(Memory.TOTAL), 1.0)
        assertEquals(50_000L, dao.memory(Memory.TOTAL).durationMs)
        assertEquals(2000.0, meters(Memory.JOURNEY), 30.0)
        assertEquals(2000 / 1609.344, dao.finished().first().single().distanceMi, 0.02)
    }

    @Test fun memoriesSurviveAKilledProcess() = runTest {
        tracker().apply { start(); drive(51) }
        now += 60_000
        north += 1200
        tracker().apply { start(); drive(50); finish() }
        val trip = dao.finished().first().single()
        val m = dao.memory(Memory.JOURNEY)
        assertEquals(trip.distanceMi, m.distanceMi, 1e-6)
        assertEquals(trip.durationMs(now), m.durationMs)
        assertEquals(trip.movingMs, m.movingMs)
    }

    /** Eight hours at 1 Hz, killed every 20 minutes, with a tunnel, a stop and useless fixes in every stretch. */
    @Test fun aLongDayLosesNothing() = runTest(timeout = 3.minutes) {
        var meters = 0.0
        val begin = now
        repeat(24) {
            val t = tracker()
            t.start()
            t.drive(900); meters += 900 * 20.0
            repeat(60) { now += 1000; t.onFix(Fix(now, 40 + north / 111_035.0 + it % 3 * 1e-5, -83.0, 8f, 0.1)) }
            repeat(20) { now += 1000; t.onFix(Fix(now, 12.0, 12.0, 500f, 60.0)) }
            now += 40_000; north += 40 * 20.0; meters += 40 * 20.0
            t.drive(180); meters += 180 * 20.0
        }
        tracker().apply { start(); finish() }
        val trip = dao.finished().first().single()
        assertEquals(meters, trip.distanceMi * 1609.344, meters * 0.005)
        assertEquals(now - begin, trip.durationMs(now))
        assertEquals(mpsToMph(20.0), trip.maxSpeedMph, 0.1)
        assertEquals(trip.distanceMi, dao.memory(Memory.TOTAL).distanceMi, 1e-6)
    }

    @Test fun aFullDiskDoesNotStopTheTrip() = runTest {
        var full = false
        val failing = object : TripDao by dao {
            override suspend fun record(point: TrackPoint, trip: Trip, now: Long, topMph: Double) {
                if (full) throw SQLiteFullException()
                dao.record(point, trip, now, topMph)
            }
        }
        val t = Tracker(failing) { now }
        t.start()
        t.drive(51)
        full = true
        t.drive(100)
        full = false
        t.drive(50)
        t.finish()
        assertEquals(4000 / 1609.344, dao.finished().first().single().distanceMi, 0.02)
        assertEquals(4000.0, meters(Memory.JOURNEY), 30.0)
    }

    /** Up at 1 m/s from 200 m. */
    private suspend fun Tracker.climb(seconds: Int, by: Double = 1.0) = repeat(seconds) {
        now += 1000
        north += 20.0
        height += by
        onFix(Fix(now, 40 + north / 111_035.0, -83.0, 4f, 20.0, altitudeM = height, altitudeAccuracyM = 3f))
    }
    private var height = 200.0

    @Test fun climbAndDescentSurviveAKilledProcessAndAreInTheMemories() = runTest {
        tracker().apply { start(); climb(100) }
        now += 5000
        val t = tracker()
        t.start()
        t.climb(100)
        t.clearMemory(Memory.JOURNEY)
        t.climb(50, by = 0.0)
        t.climb(100, by = -1.0)
        t.climb(50, by = 0.0)
        // Another hill, driven while paused.
        t.pause()
        t.climb(300)
        t.resume()
        t.climb(30, by = 0.0)
        t.finish()
        val trip = dao.finished().first().single()
        assertEquals(200.0, trip.climbM!!, 8.0)
        assertEquals(100.0, trip.descentM!!, 3.0)
        assertEquals(trip.climbM!!, dao.memory(Memory.TOTAL).climbM, 1e-6)
        assertEquals(trip.descentM!!, dao.memory(Memory.TOTAL).descentM, 1e-6)
        assertEquals(5.0, dao.memory(Memory.JOURNEY).climbM, 3.0)
        assertEquals(500.0, dao.lastPoint(trip.id)!!.altitudeM!!, 120.0)
        t.start()
        t.drive(20)
        t.finish()
        assertNull(dao.finished().first().first().climbM)
        assertEquals(trip.climbM!!, dao.memory(Memory.TOTAL).climbM, 1e-6)
    }

    @Test fun fillUps() = runTest {
        val fuel = db.fuel()
        // Before any trip, so there is no vehicle yet.
        fuel.save(FuelRecord(timestamp = 2000, gallons = 10.0, totalCost = 0.0, odometerMi = 1180.0))
        fuel.save(FuelRecord(timestamp = 1000, gallons = 12.0, totalCost = 36.0, odometerMi = 1000.0))
        assertEquals(listOf(1000.0, 1180.0), fuel.all().first().map { it.odometerMi })
        assertEquals(18.0, averageMpg(fuel.all().first())!!, 1e-9)
        val last = fuel.all().first().last()
        fuel.save(last.copy(gallons = 9.0))
        assertEquals(20.0, averageMpg(fuel.all().first())!!, 1e-9)
        fuel.delete(last.id)
        assertEquals(1, fuel.all().first().size)
        tracker().trip()
        assertEquals(1000.0, fuel.milesSince(1000).first() * 1609.344, 30.0)
        assertEquals(0.0, fuel.milesSince(now + 1).first(), 0.0)
    }
}
