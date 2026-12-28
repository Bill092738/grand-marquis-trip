package io.github.bill092738.tripcomputer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.widget.RemoteViews
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import io.github.bill092738.tripcomputer.App
import io.github.bill092738.tripcomputer.MainActivity
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.core.hoursMinutes
import io.github.bill092738.tripcomputer.data.Range
import io.github.bill092738.tripcomputer.data.Trip
import io.github.bill092738.tripcomputer.data.range
import io.github.bill092738.tripcomputer.ui.distanceUnit
import io.github.bill092738.tripcomputer.ui.oneDecimal
import io.github.bill092738.tripcomputer.ui.rangeText
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the widget shows, as text. */
data class WidgetText(val label: String, val range: String, val unit: String, val last: String, val day: String, val distance: String, val time: String)

fun widgetText(context: Context, units: Units, range: Range?, trip: Trip?): WidgetText {
    val locale = context.resources.configuration.locales[0]
    val day = SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "Md"), locale)
    return WidgetText(
        context.getString(R.string.range), rangeText(units, range), distanceUnit(units), context.getString(R.string.widget_last),
        trip?.let { day.format(Date(it.startTime)) } ?: "",
        trip?.let { "${oneDecimal(units.distance(it.distanceMi))} ${distanceUnit(units)}" } ?: "---",
        trip?.let { hoursMinutes(it.durationMs(0)) } ?: "",
    )
}

private const val HIGH = 82
private const val MARGIN = 7

/** Range and last trip in white dots on black. A widget cannot use the app's font by itself, so it is a picture. */
fun drawWidget(context: Context, text: WidgetText, width: Int, height: Int): Bitmap {
    val font = ResourcesCompat.getFont(context, R.font.dots)
    fun ink(size: Int, dot: Int) = Paint().apply { typeface = font; textSize = 12f * size * dot; color = Color.WHITE; isAntiAlias = false }
    // Measured with one pixel per dot.
    fun wide(t: String, size: Int = 1) = ink(size, 1).measureText(t).roundToInt()
    val gap = 6
    val needed = 2 * MARGIN + maxOf(wide(text.label), wide(text.range, 3) + 3 + wide(text.unit), wide(text.last) + gap + wide(text.day), wide(text.distance) + gap + wide(text.time))
    var dot = minOf(width / needed, height / HIGH).coerceAtLeast(1)
    // Chinese has halves of dots.
    if (dot > 1 && dot % 2 == 1 && (text.label + text.last).any { it >= '\u3000' }) dot--

    val picture = createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1))
    val canvas = Canvas(picture)
    canvas.drawColor(Color.BLACK)
    val small = ink(1, dot)
    val large = ink(3, dot)
    val left = MARGIN * dot
    val right = width - MARGIN * dot
    val top = (height - HIGH * dot) / 2
    fun line(base: Int, a: String, b: String) {
        canvas.drawText(a, left.toFloat(), (top + base * dot).toFloat(), small)
        canvas.drawText(b, (right - (small.measureText(b) / dot).roundToInt() * dot).toFloat(), (top + base * dot).toFloat(), small)
    }
    line(13, text.label, "")
    canvas.drawText(text.range, left.toFloat(), (top + 45 * dot).toFloat(), large)
    canvas.drawText(text.unit, (left + (wide(text.range, 3) + 3) * dot).toFloat(), (top + 45 * dot).toFloat(), small)
    canvas.drawRect(left.toFloat(), (top + 49 * dot).toFloat(), right.toFloat(), (top + 50 * dot).toFloat(), small)
    line(62, text.last, text.day)
    line(76, text.distance, text.time)
    return picture
}

/** Range and the last trip on the home screen. */
class TripWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = later(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = later(context)

    private fun later(context: Context) {
        val pending = goAsync()
        val app = context.applicationContext as App
        app.scope.launch { try { update(app) } finally { pending.finish() } }
    }

    companion object {
        /** After every trip, fill-up and change of units, for as long as the process lives; nothing changes without it. */
        suspend fun keepUpToDate(app: App) {
            combine(app.db.trips().last(), app.db.fuel().all(), app.db.fuel().vehicle(1), app.settings.settings) { trip, fills, car, s ->
                listOf(trip, fills, car, s.units)
            }.distinctUntilChanged().collect { update(app) }
        }

        suspend fun update(app: App) {
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(app, TripWidget::class.java))
            if (ids.isEmpty()) return
            val text = widgetText(app, app.settings.settings.first().units, app.db.range().first(), app.db.trips().last().first())
            val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            val density = app.resources.displayMetrics.density
            for (id in ids) {
                val o = manager.getAppWidgetOptions(id)
                // Upright a widget is as wide as its least and as high as its greatest size.
                fun px(key: String, otherwise: Int) = ((o.getInt(key).takeIf { it > 0 } ?: otherwise) * density).toInt()
                val picture = drawWidget(app, text, px(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180), px(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110))
                val views = RemoteViews(app.packageName, R.layout.widget)
                views.setImageViewBitmap(R.id.picture, picture)
                views.setContentDescription(R.id.picture, text.run { "$label $range $unit. $last $day $distance $time" })
                views.setOnClickPendingIntent(R.id.picture, open)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
