package io.github.bill092738.tripcomputer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DimmerTest {
    private val dimmer = Dimmer()
    private var now = 0L
    private fun hold(lux: Float, seconds: Double): Float {
        var last = 0f
        repeat((seconds * 5).toInt()) { now += 200; last = dimmer.on(lux, now) }
        return last
    }

    @Test fun moreLightIsNeverDarker() {
        val levels = listOf(0f, 1f, 5f, 20f, 100f, 500f, 2000f, 5000f, 100_000f).map(::brightnessFor)
        assertEquals(levels, levels.sorted())
        assertEquals(0.08f, levels.first(), 0f)
        assertEquals(1f, levels.last(), 0f)
        assertTrue(brightnessFor(100f) in 0.4f..0.7f)
    }

    @Test fun startsWhereItBelongs() = assertEquals(brightnessFor(50f), dimmer.on(50f, 1000), 0f)

    @Test fun aStreetLampPassesUnnoticed() {
        val dark = hold(2f, 1.0)
        assertTrue(hold(60f, 0.4) - dark < 0.13f)
    }

    @Test fun aTunnelDimsAndTheSunComesBackFaster() {
        hold(10_000f, 1.0)
        assertTrue(hold(5f, 1.0) > 0.7f)
        assertEquals(brightnessFor(5f), hold(5f, 25.0), 0.001f)
        assertTrue(hold(10_000f, 3.0) > 0.9f)
        assertEquals(1f, hold(10_000f, 10.0), 0f)
    }

    @Test fun aClockThatStandsStillChangesNothing() {
        dimmer.on(5000f, 1000)
        assertEquals(1f, dimmer.on(1f, 1000), 0f)
    }
}
