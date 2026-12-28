package io.github.bill092738.tripcomputer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompassTest {
    @Test fun eightPoints() {
        assertEquals(Point.entries, (0 until 360 step 45).map { pointOf(it.toFloat()) })
        assertEquals(Point.N, pointOf(22.4f))
        assertEquals(Point.NE, pointOf(22.6f))
        assertEquals(Point.NW, pointOf(337.4f))
        assertEquals(Point.N, pointOf(337.6f))
        assertEquals(Point.N, pointOf(360f))
        assertEquals(Point.W, pointOf(-90f))
    }

    @Test fun degreesGoRound() {
        assertEquals(0, wholeDegrees(359.6f))
        assertEquals(359, wholeDegrees(359.4f))
        assertEquals(270, wholeDegrees(-90f))
    }

    @Test fun standingItHoldsTheLastHeading() {
        assertNull(heading(null, 90f, 0.0))
        val h = heading(null, 90f, 30.0)
        assertEquals(90f, h)
        assertEquals(90f, heading(h, 213f, 0.5))
        assertEquals(90f, heading(h, null, 30.0))
        assertEquals(100f, heading(h, 100f, 5.0))
    }
}
