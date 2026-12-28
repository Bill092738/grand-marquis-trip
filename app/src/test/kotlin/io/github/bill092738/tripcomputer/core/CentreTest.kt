package io.github.bill092738.tripcomputer.core

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CentreTest {
    /** Empty dots before and after each digit, as they are in dots.ttf. */
    private val gaps = mapOf('0' to (0 to 2), '1' to (2 to 3), '2' to (0 to 1), '3' to (0 to 1), '4' to (0 to 2), '5' to (0 to 2), '6' to (0 to 1), '7' to (0 to 2), '8' to (0 to 1), '9' to (0 to 1), '-' to (0 to 1))

    @Test fun neverMoreThanADotOff() {
        val numbers = (0..1999).map { it.toString() } + (0..19999 step 7).map { "${it / 10}.${it % 10}" } + "---" + "0:07" + "103:51"
        for (n in numbers) {
            val left = gaps.getValue(n.first()).first + centreShift(n)
            val right = gaps.getValue(n.last()).second - centreShift(n)
            assertTrue("$n: $left before, $right after", abs(left - right) / 2 <= 1f)
        }
    }

    @Test fun itDoesNotTwitchWithTheLastDigit() {
        assertEquals(1, (20..99).map { centreShift(it.toString()) }.toSet().size)
        assertEquals(0f, centreShift(""), 0f)
    }
}
