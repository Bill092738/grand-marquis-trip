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
    @Test fun blackIsOff() = assertEquals(Color.Black, Dark.background)

    @Test fun sizes() {
        assertTrue(Sizes.NUMBER >= 32.dp && Sizes.CLOCK >= 32.dp)
        assertTrue(Sizes.SMALL >= 24.dp && Sizes.LABEL >= 24.dp)
        assertTrue(Sizes.KEY >= 76.dp && Sizes.GAP >= 23.dp)
    }
}
