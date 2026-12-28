package io.github.bill092738.tripcomputer.core

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SynthTest {
    private fun rises(pcm: ShortArray) = (1 until pcm.size).count { pcm[it - 1] <= 0 && pcm[it] > 0 }

    @Test fun aSquareIsHighForHalfOfItsPeriodAndAPulseForAnEighth() {
        fun high(w: Wave) = (0 until 1000).count { oscillator(w, it / 1000.0) > 0 }
        assertEquals(500, high(Wave.SQUARE))
        assertEquals(125, high(Wave.PULSE))
        assertEquals(oscillator(Wave.PULSE, 0.1), oscillator(Wave.PULSE, 7.1), 0.0)
    }

    @Test fun aSineSwingsBothWays() {
        assertEquals(0.0, oscillator(Wave.SINE, 0.0), 1e-9)
        assertEquals(1.0, oscillator(Wave.SINE, 0.25), 1e-9)
        assertEquals(-1.0, oscillator(Wave.SINE, 0.75), 1e-9)
    }

    @Test fun theEnvelopeStartsAndEndsAtNothing() {
        val e = (0 until 1000).map { envelope(it, 1000, 100) }
        assertEquals(0.0, e.first(), 0.0)
        assertEquals(0.0, e.last(), 0.0)
        assertEquals(0.5, e[50], 1e-9)
        assertEquals(1.0, e[500], 0.0)
        assertEquals(e, e.reversed())
        // Shorter than its own ramps.
        for (n in 1..5) for (i in 0 until n) assertTrue(envelope(i, n, 100) in 0.0..1.0)
    }

    @Test fun aToneHasItsPitchLengthAndLevel() {
        for (wave in Wave.entries) {
            val pcm = render(listOf(Tone(1000.0, 500, wave, 0.4)))
            assertEquals(SAMPLE_RATE / 2, pcm.size)
            assertEquals(500.0, rises(pcm).toDouble(), 2.0)
            assertEquals(0.4 * Short.MAX_VALUE, pcm.maxOf { abs(it.toInt()) }.toDouble(), 20.0)
        }
    }

    @Test fun aRestIsSilent() = assertTrue(render(listOf(Tone(0.0, 50))).all { it == 0.toShort() })

    @Test fun everyBeepIsShortCleanAndItsOwn() {
        for (beep in Beep.entries) {
            val pcm = render(beep.tones)
            assertTrue("$beep", beep.ms in 10..700 && pcm.any { it != 0.toShort() })
            assertEquals("$beep", 0, pcm.first().toInt())
            assertEquals("$beep", 0, pcm.last().toInt())
        }
        assertEquals(Beep.entries.size, Beep.entries.map { it.tones }.toSet().size)
        assertTrue(Beep.TICK.ms < 20)
        assertEquals(Beep.ARPEGGIO.tones.map { it.hz }, Beep.ARPEGGIO.tones.map { it.hz }.sorted())
    }
}
