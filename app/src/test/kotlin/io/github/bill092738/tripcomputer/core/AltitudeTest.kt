package io.github.bill092738.tripcomputer.core

import java.util.Random
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AltitudeTest {
    @Test fun noiseIsSmoothedAndAHillIsFollowed() {
        val r = Random(3)
        var a: Altitude? = null
        for (s in 0..60) a = smooth(a, 100 + r.nextGaussian() * 4, true, s * 1000L)
        assertEquals(100.0, a!!.meters, 3.0)
        // Six percent at 25 m/s: 1.5 m every second.
        for (s in 1..60) a = smooth(a, 100 + s * 1.5, true, (60 + s) * 1000L)
        assertTrue(abs(190 - a!!.meters) < 10)
    }

    @Test fun startsOverWhenItHasTo() {
        val a = Altitude(100.0, true, 1000)
        assertEquals(130.0, smooth(a, 130.0, false, 2000).meters, 0.0)
        assertEquals(150.0, smooth(a, 150.0, true, 60_000).meters, 0.0)
        assertEquals(500.0, smooth(a, 500.0, true, 2000).meters, 0.0)
        assertEquals(101.0, smooth(null, 101.0, true, 0).meters, 0.0)
    }

    @Test fun roundedToWhatIsKnown() {
        assertEquals(330, shownAltitude(100.0, Units.MILES))
        assertEquals(100, shownAltitude(101.9, Units.KILOMETERS))
        assertEquals(-280, shownAltitude(-86.0, Units.MILES))
        assertEquals(0, shownAltitude(-1.0, Units.KILOMETERS))
    }
}
