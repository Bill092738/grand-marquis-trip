package io.github.bill092738.tripcomputer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptTest {
    private fun slip(car: CarInfo = CarInfo(), note: String = "", track: Boolean = false) =
        receipt("T", "D", car, listOf("Distance" to "1 mi"), note, track, "E")

    @Test fun theCarIsNamedByWhatIsKnown() {
        assertEquals(listOf("2001 Mercury Grand Marquis GS", "4.6L V8"), CarInfo("2001", "Mercury", "Grand Marquis", "GS", "4.6L V8").lines())
        assertEquals(listOf("Mercury GS"), CarInfo(make = " Mercury ", trim = "GS").lines())
        assertEquals(listOf("4.6L V8"), CarInfo(engine = "4.6L V8").lines())
        assertTrue(CarInfo(" ", "", " ").blank)
    }

    @Test fun whatIsBlankIsNotPrinted() {
        val bare = slip()
        assertEquals(listOf(Row.Title("T"), Row.Middle("D"), Row.Rule, Row.Fact("Distance", "1 mi"), Row.Rule, Row.Middle("E"), Row.Rule, Row.About), bare)
        assertEquals(bare, slip(CarInfo(" "), "  "))
        assertFalse(Row.Track in bare)
    }

    @Test fun everythingIsPrintedOnce() {
        val full = slip(CarInfo(make = "Mercury"), "Luggage", true)
        for (row in listOf(Row.Middle("Mercury"), Row.Middle("Luggage"), Row.Track, Row.About)) assertEquals("$row", 1, full.count { it == row })
        // No two rules in a row.
        assertTrue(full.zipWithNext().none { (a, b) -> a == Row.Rule && b == Row.Rule })
    }

    @Test fun longTextIsBrokenIntoLines() {
        fun wrap(t: String) = wrap(t, 5f) { it.length.toFloat() }
        assertEquals(listOf("to be", "or"), wrap("to be or"))
        assertEquals(listOf("a", "longw", "ord b"), wrap("a longword b"))
        assertEquals(listOf("一二三四五", "六"), wrap("一二三四五六"))
        assertEquals(emptyList<String>(), wrap(" "))
    }
}
