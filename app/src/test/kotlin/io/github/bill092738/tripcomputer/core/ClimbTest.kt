package io.github.bill092738.tripcomputer.core

import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimbTest {
    private var ms = 0L
    private fun ClimbMeter.at(h: Double, accuracy: Float? = 4f, moving: Boolean = true): Double? {
        ms += 1000
        return add(Fix(ms, 41.0, -90.0, 4f, 25.0, altitudeM = h, altitudeAccuracyM = accuracy), moving)
    }
    private fun ClimbMeter.road(seconds: Int, height: (Int) -> Double) = repeat(seconds) { at(height(it)) }

    @Test fun aHillCountsFromFootToTop() {
        val m = ClimbMeter()
        m.road(100) { 200.0 + it }
        m.road(100) { 300.0 }
        m.road(80) { 300.0 - it }
        m.road(100) { 220.0 }
        assertEquals(100.0, m.climbM!!, 1.0)
        assertEquals(80.0, m.descentM!!, 1.0)
    }

    @Test fun lessThanTenMetresIsNotAHill() {
        val m = ClimbMeter()
        m.road(3600) { 200 + 4.5 * sin(it / 60.0) }
        assertEquals(0.0, m.climbM!!, 0.0)
        assertEquals(0.0, m.descentM!!, 0.0)
    }

    @Test fun unknownIsNotZero() {
        val m = ClimbMeter()
        assertNull(m.add(Fix(0, 41.0, -90.0, 4f), true))
        assertNull(m.at(200.0, accuracy = 25f))
        assertNull(m.climbM)
        assertEquals(200.0, m.at(200.0)!!, 0.0)
        assertEquals(0.0, m.climbM!!, 0.0)
    }

    @Test fun badHeightsAndStandingDoNotCount() {
        val m = ClimbMeter()
        m.road(60) { 200.0 }
        repeat(20) { m.at(260.0, accuracy = 30f) }
        m.road(60) { 200.0 }
        repeat(600) { m.at(200 + 30 * sin(it / 50.0), moving = false) }
        repeat(60) { m.at(200.0, moving = false) }
        m.road(60) { 200.0 }
        assertEquals(0.0, m.climbM!!, 0.0)
        assertEquals(0.0, m.descentM!!, 0.0)
    }

    @Test fun aBreakIsNotAHill() {
        val m = ClimbMeter()
        m.road(30) { 200.0 }
        m.breakTrack()
        m.road(30) { 500.0 }
        assertEquals(0.0, m.climbM!!, 0.0)
    }

    @Test fun goesOnWithTheSameHill() {
        val whole = ClimbMeter()
        var first = ClimbMeter()
        val heights = mutableListOf<Double>()
        repeat(200) { val h = 200 + it * .5; whole.at(h); first.at(h)?.let(heights::add) }
        first = ClimbMeter.goOn(first.climbM, first.descentM, heights)
        repeat(200) { val h = 300 - it * .5; whole.at(h); first.at(h) }
        assertEquals(whole.climbM!!, first.climbM!!, 1.0)
        assertEquals(whole.descentM!!, first.descentM!!, 3.0)
    }

    /** GPS errors last for minutes. On a flat road they add 4 m an hour at 2 m of error, and 39 m at 4 m. */
    @Test fun errorOfGps() {
        for (sigma in listOf(2.0, 3.0, 4.0)) for (road in listOf(0.0, 30.0)) {
            val r = Random(7)
            val m = ClimbMeter()
            var e = 0.0
            val keep = exp(-1 / 200.0)
            val hours = 50
            m.road(3600 * hours) { e = e * keep + r.nextGaussian() * sigma * sqrt(1 - keep * keep); 200 + road * sin(2 * PI * it / 240) + e + r.nextGaussian() }
            val real = 2 * road * 15 * hours
            if (road > 0) assertEquals(1.0, m.climbM!! / real, 0.1)
            if (road == 0.0) assertTrue(m.climbM!! / hours < if (sigma == 2.0) 15 else 60)
        }
    }
}
