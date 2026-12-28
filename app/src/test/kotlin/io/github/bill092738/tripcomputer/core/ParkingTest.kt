package io.github.bill092738.tripcomputer.core

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ParkingTest {
    @Test fun theLinksAreTheSameInEveryLanguage() {
        val before = Locale.getDefault()
        try {
            for (l in listOf(Locale.US, Locale.CHINA, Locale.GERMANY)) {
                Locale.setDefault(l)
                assertEquals("google.navigation:q=40.712800,-74.006000&mode=w", walkTo(40.7128, -74.006))
                assertEquals("geo:0,0?q=40.712800,-74.006000(My+car)", showOnMap(40.7128, -74.006, "My car"))
            }
        } finally {
            Locale.setDefault(before)
        }
    }
}
