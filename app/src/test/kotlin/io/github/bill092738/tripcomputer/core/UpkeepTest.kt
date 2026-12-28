package io.github.bill092738.tripcomputer.core

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpkeepTest {
    private data class J(
        override val intervalMi: Double? = null, override val intervalMonths: Int? = null,
        override val lastDoneOdometerMi: Double? = null, override val lastDoneDate: Long? = null,
    ) : Job

    private val zone = ZoneId.of("America/New_York")
    private fun ms(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
    private fun due(j: Job, odometer: Double?, y: Int, m: Int, d: Int) = due(j, odometer, LocalDate.of(y, m, d), zone)

    private val oil = J(5000.0, 6, 120_000.0, ms(2026, 8, 31))

    @Test fun whicheverComesFirst() {
        assertEquals(Due(4000.0, 181), due(oil, 121_000.0, 2026, 8, 31))
        assertEquals(DueState.FINE, due(oil, 121_000.0, 2026, 9, 1).state)
        assertEquals(DueState.SOON, due(oil, 124_800.0, 2026, 9, 1).state)
        assertEquals(DueState.DUE, due(oil, 125_000.0, 2026, 9, 1).state)
        // The end of August and six months: February has no 31st.
        assertEquals(0L, due(oil, 121_000.0, 2027, 2, 28).days)
        assertEquals(DueState.DUE, due(oil, 121_000.0, 2027, 2, 28).state)
        assertEquals(-1L, due(oil, 121_000.0, 2027, 3, 1).days)
    }

    @Test fun byMonthsAlone() {
        val inspection = J(intervalMonths = 12, lastDoneDate = ms(2026, 3, 10))
        assertEquals(Due(null, 365), due(inspection, 125_000.0, 2026, 3, 10))
        assertEquals(DueState.SOON, due(inspection, null, 2027, 3, 1).state)
        assertEquals(DueState.DUE, due(inspection, null, 2027, 3, 10).state)
    }

    @Test fun nothingToGoBy() {
        assertEquals(DueState.UNKNOWN, due(J(), 1.0, 2026, 1, 1).state)
        assertEquals(DueState.UNKNOWN, due(J(5000.0), 1.0, 2026, 1, 1).state)
        // Without a fill-up nobody knows the odometer, but the calendar still counts.
        assertEquals(Due(null, 181), due(oil, null, 2026, 8, 31))
    }

    @Test fun theMostUrgentFirst() {
        assertTrue(Due(100.0, null).urgency < Due(null, 10).urgency)
        assertTrue(Due(-5.0, 100).urgency < Due(null, 1).urgency)
        assertTrue(Due(null, 400).urgency < Due(null, null).urgency)
    }
}
