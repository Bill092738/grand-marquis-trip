package io.github.bill092738.tripcomputer.core

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GeoidTest {
    private val geoid = Geoid(File("src/main/assets/geoid.bin").readBytes())

    /** Against EGM96 at its full quarter of a degree. */
    @Test fun knownPlaces() {
        assertEquals(-32.7, geoid.height(40.75, -74.0), 1.5) // New York
        assertEquals(-28.7, geoid.height(42.25, -71.0), 1.5) // Boston
        assertEquals(-17.0, geoid.height(39.75, -105.0), 1.5) // Denver
        assertEquals(-9.6, geoid.height(40.0, 116.5), 1.5) // Beijing
        assertEquals(-106.6, geoid.height(5.0, 79.0), 1.5) // south of India, the lowest
        assertEquals(67.2, geoid.height(64.5, -19.0), 1.5) // Iceland
    }

    @Test fun aRoadSignInNewYork() {
        // GPS says 20 m under the ellipsoid; the road is 13 m above the sea.
        assertEquals(12.7, geoid.aboveSea(-20.0, 40.75, -74.0), 1.5)
    }

    @Test fun noStepAtTheEdges() {
        assertEquals(geoid.height(10.0, 179.9999), geoid.height(10.0, -179.9999), 0.01)
        assertEquals(geoid.height(10.0, 180.0), geoid.height(10.0, -180.0), 0.0)
        assertEquals(13.6, geoid.height(90.0, 0.0), 1.0)
        assertEquals(-29.5, geoid.height(-90.0, 0.0), 1.0)
        assertEquals(geoid.height(41.0, -90.0), geoid.height(40.9999, -90.0001), 0.01)
    }

    @Test fun onlyAWholeGrid() {
        assertThrows(IllegalArgumentException::class.java) { Geoid(ByteArray(100)) }
    }
}
