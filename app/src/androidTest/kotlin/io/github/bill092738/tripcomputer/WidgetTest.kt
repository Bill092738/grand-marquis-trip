package io.github.bill092738.tripcomputer

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.data.Range
import io.github.bill092738.tripcomputer.data.Trip
import io.github.bill092738.tripcomputer.widget.drawWidget
import io.github.bill092738.tripcomputer.widget.widgetText
import java.io.File
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WidgetTest {
    /** From the smallest to a large size, with long and with no numbers: something is there, and nothing is cut off. */
    @Test fun fitsAtEverySize() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        for (language in listOf("en", "zh")) {
            val context = target.createConfigurationContext(Configuration(target.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) })
            val trip = Trip(startTime = 1_798_000_000_000, endTime = 1_798_045_000_000, distanceMi = 1234.5)
            for ((name, text) in mapOf(
                "long" to widgetText(context, Units.KILOMETERS, Range(712.0, false), trip),
                "none" to widgetText(context, Units.MILES, null, null),
            )) for ((w, h) in listOf(300 to 240, 420 to 300, 560 to 330, 1000 to 520)) {
                val picture = drawWidget(context, text, w, h)
                File(target.cacheDir, "widget-$language-$name-$w.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
                fun lit(x: Int, y: Int) = picture.getPixel(x, y) != Color.BLACK
                assertTrue("$language $name $w: empty", (0 until h).any { y -> (0 until w).any { lit(it, y) } })
                assertTrue("$language $name $w: cut off", (0 until h).none { lit(0, it) || lit(w - 1, it) } && (0 until w).none { lit(it, 0) || lit(it, h - 1) })
            }
        }
    }
}
