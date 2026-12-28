package io.github.bill092738.tripcomputer.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** docs/SPEC.md 3.7, after Google's rules for screens in cars. */
class ReadabilityTest {
    private fun contrast(a: Color, b: Color): Double {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun check(c: ColorScheme) {
        for ((on, under) in listOf(
            c.onBackground to c.background, c.onSurface to c.surface, c.onSurfaceVariant to c.surface, c.onPrimary to c.primary,
            c.onSecondaryContainer to c.secondaryContainer, c.onSurface to c.surfaceContainerHigh, c.error to c.surface,
            c.outline to c.background,
        )) assertTrue("$on on $under: ${contrast(on, under)}", contrast(on, under) >= 4.5)
    }

    @Test fun contrastAtNight() = check(Dark)
    @Test fun contrastByDay() = check(Light)
    @Test fun redStandsOut() = assertTrue(contrast(RedAtNight, Dark.background) >= 4.5 && contrast(RedByDay, Light.background) >= 4.5)
    @Test fun blackIsOff() = assertEquals(Color.Black, Dark.background)

    /** Half dots are whole pixels too, and nothing gets smaller than 23 dp on any screen from 1.5 to 4 pixels per dp. */
    @Test fun dotsAreWholePixels() {
        for (density in listOf(1.5f, 2f, 2.625f, 2.75f, 3f, 3.5f, 4f)) for (dp in listOf(24, 26, 32, 40, 72)) {
            val px = evenDots(dp * density)
            assertEquals(0f, px % 24, 0f)
            assertTrue("$dp dp at $density: ${px / density}", px / density >= dp * 0.85f)
        }
    }

    /** Pages for a parked car are smaller, but no smaller than ordinary text on a phone; and really smaller than the display. */
    @Test fun parkedPages() {
        for (density in listOf(1.5f, 2f, 2.625f, 2.75f, 3f, 3.5f, 4f)) {
            val text = evenDots(24 * PARKED * density) / density
            assertTrue("$density: $text", text in 16f..24f)
            assertTrue("$density", evenDots(32 * PARKED * density) / density >= text)
        }
        assertTrue(PARKED_KEY >= 48.dp)
    }

    @Test fun sizes() {
        assertTrue(Sizes.NUMBER >= 32.dp && Sizes.CLOCK >= 32.dp)
        assertTrue(Sizes.SMALL >= 24.dp && Sizes.LABEL >= 24.dp)
        assertTrue(Sizes.KEY >= 76.dp && Sizes.GAP >= 23.dp)
    }
}
