package io.github.bill092738.tripcomputer.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

/** A place the car was at. No line is drawn from one [segment] to the next. */
interface Place {
    val lat: Double
    val lon: Double
    val segment: Int
    val timestamp: Long
    /** Above the sea. */
    val altitudeM: Double? get() = null
}

/** A picture in dots, by rows. [start] and [end] are indices into [on]. */
class DotPicture(val cols: Int, val rows: Int, val on: BooleanArray, val start: Int, val end: Int)

/** A drive around the parking lot is not blown up to the size of a journey. */
private const val SMALLEST_M = 200.0

/** The track as large as it fits on [cols] by [rows] dots, north up. Null without a single place. */
fun drawTrack(places: List<Place>, cols: Int, rows: Int): DotPicture? {
    if (places.isEmpty() || cols < 1 || rows < 1) return null
    val south = places.minOf { it.lat }
    val north = places.maxOf { it.lat }
    val metersPerDegree = 111_195.0
    val shrink = cos((south + north) / 2 * PI / 180)
    val first = places.first().lon
    // Counted from the first place, so that it works across the 180th meridian.
    fun east(p: Place) = (p.lon - first).let { if (it > 180) it - 360 else if (it < -180) it + 360 else it } * metersPerDegree * shrink
    val west = places.minOf(::east)
    val width = places.maxOf(::east) - west
    val height = (north - south) * metersPerDegree
    val perDot = maxOf(width / max(cols - 1, 1), height / max(rows - 1, 1), SMALLEST_M / max(minOf(cols, rows) - 1, 1))
    val left = (cols - 1 - width / perDot) / 2
    val top = (rows - 1 - height / perDot) / 2
    fun col(p: Place) = (left + (east(p) - west) / perDot).roundToInt().coerceIn(0, cols - 1)
    fun row(p: Place) = (top + (north - p.lat) * metersPerDegree / perDot).roundToInt().coerceIn(0, rows - 1)

    val on = BooleanArray(cols * rows)
    var from: Place? = null
    for (p in places) {
        val a = from?.takeIf { it.segment == p.segment } ?: p
        line(col(a), row(a), col(p), row(p)) { x, y -> on[y * cols + x] = true }
        from = p
    }
    fun at(p: Place) = row(p) * cols + col(p)
    return DotPicture(cols, rows, on, at(places.first()), at(places.last()))
}

/** Every dot from one to the other, after Bresenham. */
private inline fun line(x0: Int, y0: Int, x1: Int, y1: Int, dot: (Int, Int) -> Unit) {
    val dx = abs(x1 - x0)
    val dy = -abs(y1 - y0)
    val sx = if (x0 < x1) 1 else -1
    val sy = if (y0 < y1) 1 else -1
    var x = x0
    var y = y0
    var error = dx + dy
    while (true) {
        dot(x, y)
        if (x == x1 && y == y1) return
        val twice = 2 * error
        if (twice >= dy) { error += dy; x += sx }
        if (twice <= dx) { error += dx; y += sy }
    }
}

private fun xml(text: String) = buildString {
    for (c in text) when {
        c == '&' -> append("&amp;")
        c == '<' -> append("&lt;")
        c == '>' -> append("&gt;")
        // XML has no way to write these at all.
        c < ' ' && c != '\n' && c != '\t' -> {}
        else -> append(c)
    }
}

/** GPX 1.1 with one track, and a segment for every stretch between pauses. */
fun writeGpx(name: String, places: List<Place>, out: Appendable) {
    out.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
    out.append("<gpx version=\"1.1\" creator=\"Grand Marquis Trip\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n<trk>\n<name>${xml(name)}</name>\n")
    var segment: Int? = null
    for (p in places) {
        if (p.segment != segment) {
            if (segment != null) out.append("</trkseg>\n")
            out.append("<trkseg>\n")
            segment = p.segment
        }
        val at = String.format(Locale.US, "lat=\"%.7f\" lon=\"%.7f\"", p.lat, p.lon)
        val height = p.altitudeM?.let { String.format(Locale.US, "<ele>%.1f</ele>", it) }.orEmpty()
        out.append("<trkpt $at>$height<time>${Instant.ofEpochMilli(p.timestamp)}</time></trkpt>\n")
    }
    if (segment != null) out.append("</trkseg>\n")
    out.append("</trk>\n</gpx>\n")
}

/** One line of the table of trips. */
data class TripRow(
    val start: Long, val end: Long, val miles: Double, val durationMs: Long, val movingMs: Long,
    val averageMph: Double, val topMph: Double, val purpose: String, val note: String,
    /** Blank if not known. */
    val climbM: Double? = null, val descentM: Double? = null,
)

private fun cell(text: String) = if (text.any { it in ",\"\r\n" }) "\"" + text.replace("\"", "\"\"") + "\"" else text

/** A table for a spreadsheet (RFC 4180). The names of the columns stay English, so that a sheet made once goes on working. */
fun writeCsv(rows: List<TripRow>, units: Units, zone: ZoneId, out: Appendable) {
    val distance = if (units == Units.MILES) "mi" else "km"
    val speed = if (units == Units.MILES) "mph" else "kmh"
    val height = if (units == Units.MILES) "ft" else "m"
    out.append("start,end,distance_$distance,duration_min,moving_min,average_$speed,top_$speed,purpose,note,climb_$height,descent_$height\r\n")
    fun time(ms: Long) = DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(Instant.ofEpochMilli(ms).atZone(zone).truncatedTo(ChronoUnit.SECONDS))
    fun number(v: Double, decimals: Int) = String.format(Locale.US, "%.${decimals}f", v)
    for (r in rows) out.append(
        listOf(
            time(r.start), time(r.end), number(units.distance(r.miles), 2), number(r.durationMs / 60_000.0, 1), number(r.movingMs / 60_000.0, 1),
            number(units.speed(r.averageMph), 1), number(units.speed(r.topMph), 1), r.purpose, r.note,
            r.climbM?.let { number(units.height(it), 0) }.orEmpty(), r.descentM?.let { number(units.height(it), 0) }.orEmpty(),
        ).joinToString(",", postfix = "\r\n", transform = ::cell),
    )
}
