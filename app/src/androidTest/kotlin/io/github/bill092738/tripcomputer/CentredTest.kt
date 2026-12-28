package io.github.bill092738.tripcomputer

import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.drawToBitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.bill092738.tripcomputer.ui.AppTheme
import io.github.bill092738.tripcomputer.ui.BigNumber
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Looks at the picture itself: the lit part of the large number has to be in the middle at every number of digits. */
@RunWith(AndroidJUnit4::class)
class CentredTest {
    private fun Bitmap.lit(): IntRange? {
        val row = IntArray(width)
        var first = width
        var last = -1
        for (y in 0 until height step 4) {
            getPixels(row, 0, width, 0, y, width, 1)
            for (x in row.indices) if (Color.luminance(row[x]) > 0.5f) { first = minOf(first, x); last = maxOf(last, x) }
        }
        return if (last < 0) null else first..last
    }

    @Test fun everyNumberIsInTheMiddle() {
        val shown = mutableStateOf(Triple("", "", false))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { AppTheme(true) { Surface(Modifier.fillMaxSize()) { Box(Modifier.fillMaxSize(), Alignment.Center) {
                val (value, unit, wide) = shown.value
                BigNumber(value, unit, wide, if (wide) Modifier.requiredSize(400.dp, 140.dp) else Modifier.requiredSize(380.dp, 330.dp))
            } } } } }
            for (wide in listOf(false, true)) for (value in listOf("0", "7", "42", "71", "128", "235", "1145", "20480", "0.0", "7.5", "12.3", "128.4", "999.9", "1284.5", "11.1", "0:07", "1:42", "103:51", "---", "$0.17", "$13.31", "$128.40", "$1285")) {
                fun picture(unit: String): Bitmap {
                    scenario.onActivity { shown.value = Triple(value, unit, wide) }
                    Thread.sleep(60)
                    var b: Bitmap? = null
                    scenario.onActivity { b = it.window.decorView.drawToBitmap() }
                    return b!!
                }
                val b = picture("")
                val lit = b.lit() ?: throw AssertionError("$value is not there")
                val off = (lit.first + lit.last + 1) / 2f - b.width / 2f
                // No number has fewer than three dots to its width, nor is any dot wider than a 24th of the display.
                assertTrue("$value, wide $wide: $off px off", abs(off) <= b.width / 24f + 1)
                if (wide) for (unit in listOf("mph", "mi", "L/100km")) {
                    val all = picture(unit).lit()!!
                    assertTrue("$value $unit is cut off", all.last < b.width / 2 + 200 * b.width / 411)
                }
            }
        }
    }
}
