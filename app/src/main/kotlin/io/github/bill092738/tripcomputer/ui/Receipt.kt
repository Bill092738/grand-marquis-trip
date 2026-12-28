package io.github.bill092738.tripcomputer.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.core.CarInfo
import io.github.bill092738.tripcomputer.core.Place
import io.github.bill092738.tripcomputer.core.Row as Slip
import io.github.bill092738.tripcomputer.core.SITE
import io.github.bill092738.tripcomputer.core.SITE_QR
import io.github.bill092738.tripcomputer.core.averageMpg
import io.github.bill092738.tripcomputer.core.clock
import io.github.bill092738.tripcomputer.core.costPerMile
import io.github.bill092738.tripcomputer.core.dollars
import io.github.bill092738.tripcomputer.core.drawTrack
import io.github.bill092738.tripcomputer.core.receipt
import io.github.bill092738.tripcomputer.core.tripCost
import io.github.bill092738.tripcomputer.core.wrap
import io.github.bill092738.tripcomputer.data.FuelRecord
import io.github.bill092738.tripcomputer.data.Settings
import io.github.bill092738.tripcomputer.data.Trip
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Of the picture that is sent. Even, for the half dots of Chinese. */
private const val DOT_PX = 4
private const val PAPER_DOTS = 216
private const val EDGE_DOTS = 10
/** Of a square of the QR code. With one, a phone would have trouble reading it off another. */
private const val QR_DOTS = 2
/** Around the paper in the picture that is sent. */
private const val FRAME_DOTS = 14

/** Prints [rows] on a strip of paper, dot by dot. Around the torn edges it is transparent. */
fun printReceipt(context: Context, rows: List<Slip>, places: List<Place>): Bitmap {
    val font = ResourcesCompat.getFont(context, R.font.dots)
    fun ink(dots: Int) = Paint().apply { typeface = font; textSize = 12f * dots * DOT_PX; color = Color.BLACK; isAntiAlias = false }
    val small = ink(1)
    val large = ink(2)
    // Three quarters of the size and still whole pixels; only for Latin, which has no half dots.
    val tiny = ink(1).apply { textSize = 12f * 3 }
    val width = PAPER_DOTS * DOT_PX
    val room = (width - 2 * EDGE_DOTS * DOT_PX).toFloat()
    val left = (EDGE_DOTS * DOT_PX).toFloat()
    val line = 16 * DOT_PX

    /** Draws, or with no canvas only measures; the height is known afterwards. */
    fun lay(canvas: Canvas?): Int {
        var y = 12 * DOT_PX
        // To whole dots, or the strokes come out uneven.
        fun x(v: Float) = (v / DOT_PX).roundToInt() * DOT_PX.toFloat()
        fun middle(text: String, paint: Paint, high: Int) {
            for (part in wrap(text, room, paint::measureText)) {
                canvas?.drawText(part, x((width - paint.measureText(part)) / 2), (y + high * 3 / 4).toFloat(), paint)
                y += high
            }
        }
        for (row in rows) when (row) {
            is Slip.Title -> middle(row.text, large, line * 2)
            is Slip.Middle -> middle(row.text, small, line)
            is Slip.Fact -> {
                canvas?.drawText(row.name, left, (y + line * 3 / 4).toFloat(), small)
                canvas?.drawText(row.value, x(width - left - small.measureText(row.value)), (y + line * 3 / 4).toFloat(), small)
                y += line
            }
            Slip.Rule -> {
                if (canvas != null) for (d in EDGE_DOTS until PAPER_DOTS - EDGE_DOTS step 4) {
                    canvas.drawRect((d * DOT_PX).toFloat(), (y + 5 * DOT_PX).toFloat(), ((d + 2) * DOT_PX).toFloat(), (y + 6 * DOT_PX).toFloat(), small)
                }
                y += 11 * DOT_PX
            }
            Slip.Track -> {
                val high = 90
                if (canvas != null) drawTrack(places, PAPER_DOTS - 2 * EDGE_DOTS - 4, high)?.let { p ->
                    fun square(at: Int, reach: Int) {
                        val cx = left + (at % p.cols + 2) * DOT_PX
                        val cy = (y + at / p.cols * DOT_PX).toFloat()
                        canvas.drawRect(cx - reach * DOT_PX, cy - reach * DOT_PX, cx + (reach + 1) * DOT_PX, cy + (reach + 1) * DOT_PX, small)
                    }
                    for (i in p.on.indices) if (p.on[i]) square(i, 0)
                    square(p.start, 1)
                    square(p.end, 2)
                }
                y += high * DOT_PX
            }
            Slip.About -> {
                val side = SITE_QR.size * QR_DOTS * DOT_PX
                y += 4 * DOT_PX
                if (canvas != null) for ((r, squares) in SITE_QR.withIndex()) for ((c, square) in squares.withIndex()) if (square == '#') {
                    val dot = QR_DOTS * DOT_PX.toFloat()
                    canvas.drawRect(left + c * dot, y + r * dot, left + (c + 1) * dot, y + (r + 1) * dot, small)
                }
                val lines = listOf(context.getString(R.string.app_name)) + SITE.removePrefix("https://").removeSuffix("/").split("/", limit = 2).let { (host, path) -> listOf(host, "/$path") }
                val high = 13 * DOT_PX
                val top = y + (side - lines.size * high) / 2
                for ((i, text) in lines.withIndex()) canvas?.drawText(text, left + side + 9 * DOT_PX, (top + i * high + high * 3 / 4).toFloat(), tiny)
                y += side
            }
        }
        return y + 12 * DOT_PX
    }

    val picture = createBitmap(width, lay(null))
    val canvas = Canvas(picture)
    canvas.drawColor(Color.WHITE)
    lay(canvas)
    // Torn off above and below: teeth as wide as they are far apart.
    val gone = Paint().apply { blendMode = BlendMode.CLEAR }
    for (d in 0 until PAPER_DOTS step 6) for ((from, high) in listOf(0 to 1, 1 to 2)) {
        for (top in listOf(0, picture.height - high * DOT_PX)) {
            canvas.drawRect(((d + from) * DOT_PX).toFloat(), top.toFloat(), ((d + 4 - from) * DOT_PX).toFloat(), (top + high * DOT_PX).toFloat(), gone)
        }
    }
    return picture
}

/** The [paper] lying on [ground], so that it is seen as a slip wherever it is sent. */
fun framed(paper: Bitmap, ground: Int): Bitmap {
    val frame = FRAME_DOTS * DOT_PX
    return createBitmap(paper.width + 2 * frame, paper.height + 2 * frame).also {
        Canvas(it).run { drawColor(ground); drawBitmap(paper, frame.toFloat(), frame.toFloat(), null) }
    }
}

private fun rows(context: Context, trip: Trip, settings: Settings, fills: List<FuelRecord>, car: CarInfo, track: Boolean): List<Slip> {
    val units = settings.units
    fun speed(mph: Double) = "${units.speed(mph).roundToInt()} ${speedUnit(units)}"
    val cost = tripCost(trip.distanceMi, costPerMile(fills))?.let(::dollars) ?: "---"
    val start = Date(trip.startTime)
    return receipt(
        title = context.getString(R.string.receipt),
        date = "${day(trip.startTime)}  ${DateFormat.getTimeInstance(DateFormat.SHORT).format(start)}",
        car = car,
        facts = listOfNotNull(
            R.string.distance to "${oneDecimal(units.distance(trip.distanceMi))} ${distanceUnit(units)}",
            R.string.time to clock(trip.durationMs(0)),
            R.string.average to speed(trip.avgSpeedMph),
            R.string.max_speed to speed(trip.maxSpeedMph),
            trip.climbM?.let { R.string.climb to heightText(units, it) },
            trip.descentM?.let { R.string.descent to heightText(units, it) },
            R.string.average_economy to "${economyText(units, averageMpg(fills))} ${economyUnit(units)}",
            R.string.receipt_cost to cost,
        ).map { (name, value) -> context.getString(name) to value },
        note = trip.note,
        track = track,
        end = context.getString(R.string.receipt_end),
    )
}

private val CarSaver = listSaver<CarInfo?, String>({ c -> c?.run { listOf(year, make, model, trim, engine) } ?: emptyList() }, { if (it.isEmpty()) null else CarInfo(it[0], it[1], it[2], it[3], it[4]) })

@Composable
fun ReceiptPage(vm: MainViewModel) = Page(stringResource(R.string.receipt), vm) {
    val trips by vm.trips.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val fills by vm.fuel.collectAsStateWithLifecycle()
    val saved by vm.car.collectAsStateWithLifecycle()
    val list = trips ?: return@Page
    if (list.isEmpty()) { Text(stringResource(R.string.no_trips), color = Quiet, fontSize = 24.dots); return@Page }
    var at by rememberSaveable { mutableIntStateOf(0) }
    val trip = list[at.coerceIn(list.indices)]
    /** Only for the slip on this page. */
    var own by rememberSaveable(stateSaver = CarSaver) { mutableStateOf(null) }
    val car = own ?: saved.info
    var track by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val picture by produceState<Bitmap?>(null, trip, settings, fills, car, track, context) {
        val places = if (track) vm.points(trip.id) else emptyList()
        value = withContext(Dispatchers.Default) { printReceipt(context, rows(context, trip, settings, fills.orEmpty(), car, track && places.isNotEmpty()), places) }
    }
    // By day darker than the page, or white paper would hardly show.
    val ground = MaterialTheme.colorScheme.run { if (background == Dark.background) background else secondaryContainer }.toArgb()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(end = 6.dp), Arrangement.spacedBy(Sizes.GAP), Alignment.CenterVertically) {
            Key("▼", stringResource(R.string.older), height = 60.dp, enabled = at < list.lastIndex) { at++ }
            Text(DateFormat.getDateInstance(DateFormat.SHORT).format(Date(trip.startTime)), Modifier.weight(2.4f), fontSize = 24.dots, textAlign = TextAlign.Center)
            Key("▲", stringResource(R.string.newer), height = 60.dp, enabled = at > 0) { at-- }
        }
        picture?.let { Image(it.asImageBitmap(), stringResource(R.string.receipt), Modifier.widthIn(max = 420.dp).fillMaxWidth(), contentScale = ContentScale.FillWidth) }
        Toggle(R.string.receipt_track, track) { track = it }
        Press(stringResource(R.string.car_info)) { editing = true }
        if (car.blank) Text(stringResource(R.string.car_info_why), color = Quiet, fontSize = 24.dots)
        Press(stringResource(R.string.receipt_send), Modifier.padding(bottom = 16.dp), lit = true, enabled = picture != null) { picture?.let { vm.sharePicture(context, framed(it, ground), trip) } }
    }
    if (editing) CarDialog(car, { editing = false }) { new, keep ->
        if (keep) { vm.setCar(new); own = null } else own = new
        editing = false
    }
}

/** [done] is told whether to keep it for the car, or only for this slip. */
@Composable
private fun CarDialog(car: CarInfo, close: () -> Unit, done: (CarInfo, Boolean) -> Unit) {
    var new by rememberSaveable(stateSaver = CarSaver) { mutableStateOf(car) }
    val c = new ?: CarInfo()
    Ask(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.car_info), fontSize = 24.dots) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                Field(stringResource(R.string.car_year), c.year) { new = c.copy(year = it) }
                Field(stringResource(R.string.car_make), c.make) { new = c.copy(make = it) }
                Field(stringResource(R.string.car_model), c.model) { new = c.copy(model = it) }
                Field(stringResource(R.string.car_trim), c.trim) { new = c.copy(trim = it) }
                Field(stringResource(R.string.car_engine), c.engine) { new = c.copy(engine = it) }
            }
        },
        confirmButton = { TextKey({ done(c, true) }) { Text(stringResource(R.string.save), fontSize = 24.dots) } },
        dismissButton = { TextKey({ done(c, false) }) { Text(stringResource(R.string.car_once), fontSize = 24.dots) } },
    )
}
