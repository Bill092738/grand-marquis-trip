package io.github.bill092738.tripcomputer.core

import io.github.bill092738.tripcomputer.core.Auto.Do.END
import io.github.bill092738.tripcomputer.core.Auto.Do.NOTHING
import io.github.bill092738.tripcomputer.core.Auto.Do.START
import org.junit.Assert.assertEquals
import org.junit.Test

class AutoTest {
    private val grace = Auto.GRACE_MS

    @Test fun theCarStartsAndEndsATrip() {
        val (on, start) = Auto().connected(recording = false)
        assertEquals(START, start)
        val left = on.disconnected(recording = true, now = 1000)
        assertEquals(1000L, left.leftAt)
        assertEquals(left to NOTHING, left.check(recording = true, driving = false, now = 1000 + grace - 1))
        assertEquals(Auto() to END, left.check(recording = true, driving = false, now = 1000 + grace))
    }

    @Test fun aTripStartedByHandIsLeftAlone() {
        val (auto, act) = Auto().connected(recording = true)
        assertEquals(NOTHING, act)
        assertEquals(Auto(), auto.disconnected(recording = true, now = 5))
        assertEquals(NOTHING, auto.check(true, false, 10 * grace).second)
    }

    @Test fun endedByHandItDoesNotComeBack() {
        val (on, _) = Auto().connected(false)
        assertEquals(on, on.disconnected(recording = false, now = 5))
        val left = on.disconnected(true, 5)
        // Ended by hand while the car was already gone.
        assertEquals(Auto() to NOTHING, left.check(recording = false, driving = false, now = 5 + grace))
    }

    @Test fun aShortBreakGoesOn() {
        val (on, _) = Auto().connected(false)
        val back = on.disconnected(true, 1000).connected(recording = true)
        assertEquals(on to NOTHING, back)
        assertEquals(NOTHING, back.first.check(true, false, 1000 + 10 * grace).second)
    }

    @Test fun aRadioThatFailsOnTheRoadEndsNothing() {
        val left = Auto().connected(false).first.disconnected(true, 1000)
        // The first disconnection counts, however often it is reported.
        assertEquals(1000L, left.disconnected(true, 9000).leftAt)
        val later = 1000 + 5 * grace
        val (still, act) = left.check(recording = true, driving = true, now = later)
        assertEquals(NOTHING, act)
        // From then on it counts anew: the trip is over where the car was last seen driving, not where the radio failed.
        assertEquals(later, still.leftAt)
        assertEquals(NOTHING, still.check(true, false, later + grace - 1).second)
        assertEquals(END, still.check(true, false, later + grace).second)
    }
}
