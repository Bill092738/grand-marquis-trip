package io.github.bill092738.tripcomputer.core

import io.github.bill092738.tripcomputer.core.SpeedWatch.Say.REMIND
import io.github.bill092738.tripcomputer.core.SpeedWatch.Say.WARN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedWatchTest {
    private val watch = SpeedWatch()
    private var second = 0

    /** One fix a second; what was said, with the index of the fix. */
    private fun drive(vararg mph: Double?) = mph.toList().mapIndexedNotNull { i, v -> watch.on(v, second++ * 1000L, 70.0, 80.0)?.let { i to it } }
    private fun steady(mph: Double, seconds: Int) = drive(*Array(seconds) { mph })

    @Test fun remindsOnceAboveTheFirstLimit() {
        assertEquals(emptyList<Any>(), drive(60.0, 69.0, 70.0, 70.0))
        assertEquals(listOf(1 to REMIND), drive(71.0, 72.0, 73.0))
        assertEquals(emptyList<Any>(), steady(75.0, 3600))
        assertFalse(watch.tooFast)
    }

    @Test fun rollingHillsDoNotRepeatIt() {
        steady(72.0, 5)
        assertEquals(emptyList<Any>(), drive(69.0, 68.0, 71.0, 72.0, 67.5, 72.0, 72.0))
        assertEquals(listOf(3 to REMIND), drive(66.0, 65.0, 72.0, 72.0))
    }

    @Test fun warnsAgainAndAgainAboveTheSecond() {
        steady(75.0, 5)
        assertEquals(listOf(1 to WARN, 11 to WARN, 21 to WARN), steady(85.0, 25))
        assertTrue(watch.tooFast)
        assertEquals(emptyList<Any>(), drive(80.0))
        assertFalse(watch.tooFast)
    }

    @Test fun aroundTheSecondLimitItKeepsItsDistance() {
        assertEquals(1, drive(81.0, 81.0, 79.0, 81.0, 81.0, 79.0, 81.0, 81.0).size)
        // Clearly slower, and fast again: that is news.
        assertEquals(listOf(2 to WARN), drive(76.0, 82.0, 82.0))
    }

    @Test fun slowingDownFromAWarningIsNotAReminder() {
        assertEquals(listOf(1 to WARN), drive(82.0, 82.0, 78.0, 75.0, 72.0))
        assertEquals(listOf(2 to REMIND), drive(60.0, 72.0, 72.0))
    }

    @Test fun oneWrongFixSaysNothing() {
        assertEquals(emptyList<Any>(), drive(60.0, 120.0, 60.0, null, 90.0, 60.0))
        assertFalse(watch.tooFast)
    }

    @Test fun withoutGpsItIsNotTooFast() {
        steady(90.0, 3)
        assertTrue(watch.tooFast)
        drive(null)
        assertFalse(watch.tooFast)
        steady(90.0, 3)
        watch.reset()
        assertFalse(watch.tooFast)
    }
}
