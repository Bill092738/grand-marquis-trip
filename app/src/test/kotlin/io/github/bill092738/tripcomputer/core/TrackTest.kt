package io.github.bill092738.tripcomputer.core

import java.io.StringReader
import java.time.ZoneOffset
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.xml.sax.InputSource

class TrackTest {
    private data class P(override val lat: Double, override val lon: Double, override val segment: Int = 0, override val timestamp: Long = 0) : Place

    private fun DotPicture.text() = (0 until rows).map { y -> (0 until cols).joinToString("") { x -> if (on[y * cols + x]) "#" else "." } }

    @Test fun northIsUpAndEastIsRight() {
        val d = drawTrack(listOf(P(0.0, 0.0), P(0.1, 0.0), P(0.1, 0.1)), 5, 5)!!
        assertEquals(listOf("#####", "#....", "#....", "#....", "#...."), d.text())
        assertEquals(20, d.start)
        assertEquals(4, d.end)
    }

    @Test fun shapesKeepTheirProportionsFarNorth() {
        // At 60 degrees a degree of longitude is half as long.
        val d = drawTrack(listOf(P(60.0, 10.0), P(60.1, 10.2)), 101, 101)!!
        assertEquals(100 * 101, d.start)
        assertEquals(100, d.end)
    }

    @Test fun noLineAcrossAPause() {
        val d = drawTrack(listOf(P(0.0, 0.0), P(0.0, 0.02), P(0.0, 0.08, 1), P(0.0, 0.1, 1)), 11, 3)!!
        assertEquals("###.....###", d.text()[1])
    }

    @Test fun aLineHasNoHoles() {
        val d = drawTrack(listOf(P(0.0, 0.0), P(0.07, 0.1)), 40, 40)!!
        for (x in 0 until 40) assertTrue("$x", (0 until 40).any { d.on[it * 40 + x] })
    }

    @Test fun smallOrOddTracks() {
        assertNull(drawTrack(emptyList(), 10, 10))
        assertEquals(1, drawTrack(listOf(P(45.0, 7.0)), 11, 11)!!.on.count { it })
        // Ten metres stay small.
        assertTrue(drawTrack(listOf(P(0.0, 0.0), P(0.0001, 0.0)), 100, 100)!!.on.count { it } < 10)
        assertEquals(11, drawTrack(listOf(P(0.0, 179.9), P(0.0, -179.9)), 11, 11)!!.on.count { it })
    }

    @Test fun gpxIsWellFormedAndSplitAtPauses() {
        val out = StringBuilder()
        writeGpx("A <b> & \u0001\"c\"", listOf(P(40.5, -83.25, 0, 0), P(40.6, -83.0, 0, 1500), P(41.0, -83.0, 2, 3000)), out)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(InputSource(StringReader(out.toString())))
        assertEquals("A <b> & \"c\"", doc.getElementsByTagName("name").item(0).textContent)
        assertEquals(2, doc.getElementsByTagName("trkseg").length)
        val points = doc.getElementsByTagName("trkpt")
        assertEquals(3, points.length)
        assertEquals("-83.2500000", points.item(0).attributes.getNamedItem("lon").nodeValue)
        assertEquals("1970-01-01T00:00:01.500Z", points.item(1).textContent)
        val high = StringBuilder().also { writeGpx("", listOf(object : Place by P(1.0, 2.0) { override val altitudeM = 212.34 }), it) }
        assertTrue(high.contains("\"><ele>212.3</ele><time>"))
    }

    @Test fun csvQuotesWhatNeedsIt() {
        val out = StringBuilder()
        val row = TripRow(0, 3_600_000, 50.0, 3_600_000, 1_800_000, 50.0, 70.26, "TASK", "to \"NY\", luggage\nback")
        writeCsv(listOf(row, row.copy(note = "plain", climbM = 100.0, descentM = 10.0)), Units.MILES, ZoneOffset.UTC, out)
        val text = out.toString()
        assertTrue(text.startsWith("start,end,distance_mi,duration_min,moving_min,average_mph,top_mph,purpose,note,climb_ft,descent_ft\r\n"))
        assertTrue(text.contains("1970-01-01T00:00:00,1970-01-01T01:00:00,50.00,60.0,30.0,50.0,70.3,TASK,\"to \"\"NY\"\", luggage\nback\",,\r\n"))
        assertTrue(text.endsWith("TASK,plain,328,33\r\n"))
        val km = StringBuilder().also { writeCsv(listOf(row), Units.KILOMETERS, ZoneOffset.UTC, it) }.toString()
        assertTrue(km.contains("distance_km") && km.contains(",80.47,"))
        assertFalse(km.contains("mph"))
    }
}
