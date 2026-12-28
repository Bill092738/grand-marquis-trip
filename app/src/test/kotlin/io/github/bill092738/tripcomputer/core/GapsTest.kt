package io.github.bill092738.tripcomputer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GapsTest {
    private data class P(override val timestamp: Long, override val segment: Int = 0, override val lat: Double = 0.0, override val lon: Double = 0.0) : Place

    @Test fun theLongestCounts() {
        assertEquals(Gap(2000, 60_000), longestGap(listOf(P(0), P(1000), P(2000), P(62_000), P(63_000), P(80_000))))
    }

    @Test fun aSteadyTrackHasNone() {
        assertNull(longestGap((0..3600).map { P(it * 1000L) }))
        assertNull(longestGap(listOf(P(0), P(10_000))))
        assertNull(longestGap(listOf(P(5))))
        assertNull(longestGap(emptyList()))
    }

    @Test fun aPauseIsNone() = assertNull(longestGap(listOf(P(0), P(1000), P(900_000, 1), P(901_000, 1))))
}
