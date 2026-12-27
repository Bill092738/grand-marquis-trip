package io.github.bill092738.tripcomputer.core

import io.github.bill092738.tripcomputer.core.TripMeter.Drop
import io.github.bill092738.tripcomputer.core.TripMeter.Step
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LAT = 40.0
private const val LON = -83.0

/** A fix [eastM] metres east and [northM] north of the start, [s] seconds in. */
private fun at(s: Double, eastM: Double, northM: Double = 0.0, speed: Double? = null, accuracy: Float = 4f) =
    Fix((s * 1000).toLong(), LAT + northM / 111_035.0, LON + eastM / 85_394.0, accuracy, speed)

class TripMeterTest {
    private val meter = TripMeter()

    @Test fun distanceMatchesTheEllipsoid() {
        assertEquals(111_035.0, distanceM(39.5, LON, 40.5, LON), 20.0)
        assertEquals(85_394.0, distanceM(LAT, -83.0, LAT, -82.0), 20.0)
        assertEquals(distanceM(0.0, 0.0, 0.0, 0.2), distanceM(0.0, 179.9, 0.0, -179.9), 0.01)
    }

    @Test fun highwayWithNoiseIsWithinOnePercent() {
        val r = Random(1)
        for (s in 0..3600) {
            meter.add(at(s.toDouble(), s * 30.0 + r.nextGaussian() * 2, r.nextGaussian() * 2, 30 + r.nextGaussian() * .3))
        }
        assertEquals(108_000.0, meter.distanceM, 1080.0)
        assertEquals(meter.distanceM, meter.speedDistanceM, 1080.0)
        assertEquals(3_600_000L, meter.movingMs)
    }

    @Test fun standingStillAddsNothing() {
        val r = Random(2)
        for (s in 0..3600) {
            val step = meter.add(at(s.toDouble(), r.nextGaussian() * 2.5, r.nextGaussian() * 2.5, 0.2))
            assertEquals(0.0, (step as Step.Kept).speedMps, 0.0)
        }
        assertEquals(0.0, meter.distanceM, 0.0)
        assertEquals(0L, meter.movingMs)
    }

    @Test fun creepingIsNotLost() {
        for (s in 0..100) meter.add(at(s.toDouble(), s * 0.4, speed = 0.4))
        assertEquals(0.0, meter.distanceM, 0.0)
        meter.add(at(101.0, 45.0, speed = 5.0))
        assertEquals(45.0, meter.distanceM, 0.1)
    }

    @Test fun badFixesAreDropped() {
        meter.add(at(0.0, 0.0, speed = 20.0))
        assertEquals(Step.Dropped(Drop.ACCURACY), meter.add(at(1.0, 20.0, speed = 20.0, accuracy = 31f)))
        assertEquals(Step.Dropped(Drop.TIME), meter.add(at(0.0, 20.0, speed = 20.0)))
        assertEquals(Step.Dropped(Drop.JUMP), meter.add(at(1.0, 500.0, speed = 20.0)))
        meter.add(at(2.0, 40.0, speed = 20.0))
        assertEquals(40.0, meter.distanceM, 0.1)
    }

    @Test fun aWrongStartIsGivenUp() {
        meter.add(at(0.0, 90_000.0, speed = 20.0))
        for (s in 1..20) meter.add(at(s.toDouble(), s * 20.0, speed = 20.0))
        assertEquals(300.0, meter.distanceM, 1.0)
    }

    @Test fun aTunnelIsBridgedWithAStraightLine() {
        meter.add(at(0.0, 0.0, speed = 25.0))
        meter.add(at(60.0, 1500.0, speed = 25.0))
        assertEquals(1500.0, meter.distanceM, 1.0)
        assertEquals(60_000L, meter.movingMs)
    }

    @Test fun aTunnelEndingAtARedLightCounts() {
        meter.add(at(0.0, 0.0, speed = 25.0))
        meter.add(at(60.0, 1500.0, speed = 0.0))
        assertEquals(1500.0, meter.distanceM, 1.0)
    }

    @Test fun anHourInAGarageIsNotMoving() {
        meter.add(at(0.0, 0.0, speed = 2.0))
        meter.add(at(3600.0, 60.0, speed = 2.0))
        assertEquals(60.0, meter.distanceM, 0.1)
        assertEquals(0L, meter.movingMs)
    }

    @Test fun oneWrongSpeedIsNotTheTopSpeed() {
        val speeds = listOf(20.0, 21.0, 40.0, 22.0, 23.0)
        speeds.forEachIndexed { s, v -> meter.add(at(s.toDouble(), s * 21.0, speed = v)) }
        assertEquals(22.0, meter.maxSpeedMps, 0.0)
    }

    @Test fun nothingCountsAcrossABreak() {
        meter.add(at(0.0, 0.0, speed = 20.0))
        meter.breakTrack()
        meter.add(at(60.0, 1000.0, speed = 20.0))
        meter.add(at(61.0, 1020.0, speed = 20.0))
        assertEquals(20.0, meter.distanceM, 0.1)
    }

    @Test fun goesOnFromSavedTotals() {
        val m = TripMeter(1000.0, 50_000, 30.0, 990.0, at(0.0, 0.0, speed = 20.0))
        m.add(at(1.0, 20.0, speed = 20.0))
        assertEquals(1020.0, m.distanceM, 0.1)
        assertEquals(51_000L, m.movingMs)
        assertEquals(30.0, m.maxSpeedMps, 0.0)
    }

    @Test fun worksWithoutAReportedSpeed() {
        meter.add(at(0.0, 0.0))
        val step = meter.add(at(1.0, 15.0)) as Step.Kept
        assertEquals(15.0, step.speedMps, 0.1)
        assertTrue(meter.distanceM > 14.9)
    }

    @Test fun clockFormat() {
        assertEquals("0:00", clock(-5))
        assertEquals("1:05", clock(65_000))
        assertEquals("2:00:09", clock(7_209_000))
        assertEquals(1.609344, Units.KILOMETERS.distance(1.0), 1e-9)
    }
}
