package io.github.bill092738.tripcomputer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MilestonesTest {
    private val marks = Milestones()

    @Test fun everyMarkOnce() {
        val passed = (0..1000).mapNotNull { marks.passed(it / 10.0, 20) }
        assertEquals(listOf(20, 40, 60, 80, 100), passed)
    }

    @Test fun aRestartSaysNothingTwice() {
        assertNull(marks.passed(40.3, 20))
        assertNull(marks.passed(59.9, 20))
        assertEquals(60, marks.passed(60.0, 20))
        assertNull(marks.passed(60.0, 20))
    }

    @Test fun aClearedJourneyStartsOver() {
        marks.passed(39.0, 20)
        assertNull(marks.passed(0.0, 20))
        assertNull(marks.passed(19.9, 20))
        assertEquals(20, marks.passed(20.1, 20))
    }

    @Test fun afterALongTunnelOnlyTheLastMark() {
        marks.passed(19.0, 20)
        assertEquals(40, marks.passed(41.0, 20))
    }

    @Test fun theFactsTakeTurns() {
        assertEquals(MileFact.entries + MileFact.DISTANCE, (20..100 step 20).map { factAt(it, 20) })
        assertEquals(MileFact.TIME, factAt(60, 30))
    }
}
