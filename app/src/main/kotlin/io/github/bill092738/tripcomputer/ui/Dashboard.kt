package io.github.bill092738.tripcomputer.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.core.Beep
import io.github.bill092738.tripcomputer.core.Clock
import io.github.bill092738.tripcomputer.core.DueState
import io.github.bill092738.tripcomputer.core.EPA_MPG
import io.github.bill092738.tripcomputer.core.Point
import io.github.bill092738.tripcomputer.core.TripMeter
import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.core.averageMpg
import io.github.bill092738.tripcomputer.core.centreShift
import io.github.bill092738.tripcomputer.core.costPerMile
import io.github.bill092738.tripcomputer.core.dollars
import io.github.bill092738.tripcomputer.core.hoursMinutes
import io.github.bill092738.tripcomputer.core.pointOf
import io.github.bill092738.tripcomputer.core.showOnMap
import io.github.bill092738.tripcomputer.core.shownAltitude
import io.github.bill092738.tripcomputer.core.tripCost
import io.github.bill092738.tripcomputer.core.walkTo
import io.github.bill092738.tripcomputer.core.wholeDegrees
import io.github.bill092738.tripcomputer.data.Average
import io.github.bill092738.tripcomputer.data.Item
import io.github.bill092738.tripcomputer.data.Memory
import io.github.bill092738.tripcomputer.data.Range
import io.github.bill092738.tripcomputer.data.Settings
import io.github.bill092738.tripcomputer.track.Live
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Its digits are of one width, so that nothing moves as they change. */
val Digits = TextStyle(fontFamily = DotFont)

/** Without a fix for this long, the speed is no longer true. */
private const val STALE_MS = 4000

/** An average over less than this, about 100 m, says nothing yet. */
private const val AVERAGE_FROM_MI = 0.06

private const val CLEAR_HOLD_MS = 2000L
private const val MENU_CLOSES_MS = 10_000L
/** Typing is locked from here on. Not from 0: under a filling station's roof GPS makes up a mile or two per hour. */
private const val DRIVING_MPH = 5.0

private const val DASHES = "---"

/**
 * Text sizes for reading at arm's length and at a glance. Google's rules for cars ask for 32 dp for
 * what matters, 24 dp for the rest and keys of 76 dp, 23 dp apart (docs/SPEC.md 3.7).
 */
object Sizes {
    val CLOCK = 56.dp
    val NUMBER = 44.dp
    val LABEL = 32.dp
    val SMALL = 24.dp
    val KEY = 76.dp
    val GAP = 23.dp
}

/** An OLED burns in what stands still, so every minute everything moves by this much along a small circle. */
private val DRIFT = listOf(0 to 0, 2 to 0, 2 to 2, 0 to 2, -2 to 2, -2 to 0, -2 to -2, 0 to -2)

private enum class Entry(val label: Int, val moving: Boolean = true) {
    DISPLAY(R.string.menu_display), TRIPS(R.string.history), FUEL(R.string.fuel, moving = false),
    UPKEEP(R.string.upkeep, moving = false),
    STATUS(R.string.menu_status), SETTINGS(R.string.settings, moving = false),
}

/** The time, every second, together with the clock on the wall: everything on the display changes at once. */
@Composable
fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(Clock.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Clock.now()
            // A little late rather than early, or a second would be shown twice.
            delay(1005 - System.currentTimeMillis() % 1000)
        }
    }
    return now
}

/** Null when there is no fix to go by. */
fun Live.speedNow(now: Long): Double? = speedMph?.takeIf { now - (fixAt ?: 0) <= STALE_MS }

fun Live.driving(now: Long): Boolean = (speedNow(now) ?: 0.0) >= DRIVING_MPH

/**
 * Works like the small display between the gauges of a Volkswagen: one value at a time, a rocker to
 * step through them, OK to change the memory, OK held to clear it (docs/SPEC.md 3.1).
 */
@Composable
fun Dashboard(vm: MainViewModel) {
    val live by vm.live.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val setup by vm.setup.collectAsStateWithLifecycle()
    val memories by vm.memories.collectAsStateWithLifecycle()
    val fuel by vm.fuel.collectAsStateWithLifecycle()
    val average = remember(fuel) { averageMpg(fuel.orEmpty()) }
    val perMile = remember(fuel) { costPerMile(fuel.orEmpty()) }
    val range by vm.range.collectAsStateWithLifecycle()
    val upkeep by vm.upkeep.collectAsStateWithLifecycle()
    val due = upkeep?.any { it.second.state == DueState.DUE } == true
    val parked by vm.parked.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val now = rememberNow()
    val stored = memories.find { it.id == settings.memory } ?: Memory(settings.memory)
    val memory = live.trip?.let { stored.plus(it, now) } ?: stored
    var menu by rememberSaveable { mutableStateOf<Entry?>(null) }
    LaunchedEffect(menu) {
        delay(MENU_CLOSES_MS)
        menu = null
    }
    BackHandler(menu != null) { menu = null }

    val speed = live.speedNow(now)
    val standing = !live.driving(now)
    fun step(by: Int) {
        val at = menu
        if (at != null) menu = Entry.entries[(at.ordinal + by).coerceIn(Entry.entries.indices)]
        else vm.save(settings.copy(item = Item.entries[(settings.item.ordinal + by).mod(Item.entries.size)]))
    }
    fun enter(entry: Entry) {
        if (!standing && !entry.moving) return
        when (entry) {
            Entry.DISPLAY -> {}
            Entry.TRIPS -> vm.open(Screen.History)
            Entry.STATUS -> vm.open(Screen.SetupList)
            Entry.FUEL -> vm.open(Screen.Fuel)
            Entry.UPKEEP -> vm.open(Screen.Upkeep)
            Entry.SETTINGS -> vm.open(Screen.Settings)
        }
        menu = null
    }
    fun ok() {
        val at = menu
        if (at != null) enter(at)
        else vm.save(settings.copy(memory = if (settings.memory == Memory.JOURNEY) Memory.TOTAL else Memory.JOURNEY))
    }
    val clear: (() -> Unit)? = if (menu == null && settings.item.inMemory) ({ vm.clearMemory(settings.memory) }) else null

    val display = @Composable { modifier: Modifier, wide: Boolean ->
        val shown = menu
        Lcd(modifier, ::step, ::ok, clear) { height ->
            Column {
                Header(live, setup, settings.units, now, wide, due)
                Line()
                if (!setup.complete) Inverse(stringResource(R.string.setup_needed)) { vm.open(Screen.SetupList) }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (shown != null) Menu(shown, standing, height, ::enter)
                else Value(settings, memory, speed, average, range, live, perMile, wide)
            }
            if (shown == null || !wide) {
                Column {
                    Line()
                    Footer(settings, memory, speed, range)
                }
            }
        }
    }
    val keys = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(Sizes.GAP, Alignment.Bottom)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Sizes.GAP)) {
                Key("▲", stringResource(R.string.previous)) { step(-1) }
                Key("OK", stringResource(R.string.ok_explain), small = "RESET", hold = clear) { ok() }
                Key("▼", stringResource(R.string.next)) { step(1) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Sizes.GAP)) {
                val trip = live.trip
                Key(stringResource(R.string.menu)) { menu = if (menu == null) Entry.DISPLAY else null }
                val spot = parked
                if (trip == null && spot != null) Key("P", stringResource(R.string.parking), weight = 0.6f) { context.walkToCar(spot.first, spot.second) }
                if (trip == null) Key(stringResource(R.string.start_trip), weight = if (spot == null) 2.3f else 1.7f, lit = true, beep = Beep.CONFIRM, press = vm::start)
                else {
                    val paused = trip.pausedAt != null
                    Key(stringResource(if (paused) R.string.resume else R.string.pause), lit = paused) { if (paused) vm.resume() else vm.pause() }
                    Key(stringResource(R.string.end), press = vm::stop)
                }
            }
        }
    }

    val (x, y) = DRIFT[(now / 60_000 % DRIFT.size).toInt()]
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().offset(x.dp, y.dp).padding(horizontal = 12.dp, vertical = 6.dp)) {
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Sizes.GAP)) {
            display(Modifier.weight(1.4f).fillMaxHeight(), true)
            keys(Modifier.weight(1f).fillMaxHeight())
        } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            display(Modifier.weight(1f).fillMaxWidth(), false)
            keys(Modifier.fillMaxWidth())
        }
    }
}

/** Hands the place over to Google Maps, or to whatever map there is. */
private fun Context.walkToCar(lat: Double, lon: Double) {
    for (link in listOf(walkTo(lat, lon), showOnMap(lat, lon, getString(R.string.parking)))) {
        try {
            return startActivity(Intent(Intent.ACTION_VIEW, link.toUri()))
        } catch (_: ActivityNotFoundException) {
            // The next one.
        }
    }
    Toast.makeText(this, R.string.parking_no_map, Toast.LENGTH_LONG).show()
}

val Ink @Composable get() = MaterialTheme.colorScheme.onBackground
val Paper @Composable get() = MaterialTheme.colorScheme.background

/** The display itself also works as the rocker (swipe) and OK (tap, hold). */
@Composable
private fun Lcd(
    modifier: Modifier, step: (Int) -> Unit, ok: () -> Unit, hold: (() -> Unit)?,
    content: @Composable ColumnScope.(Dp) -> Unit,
) = SlowHold {
    var dragged by remember { mutableFloatStateOf(0f) }
    val far = with(LocalDensity.current) { 40.dp.toPx() }
    BoxWithConstraints(
        modifier
            .draggable(
                rememberDraggableState { dragged += it }, Orientation.Vertical,
                onDragStarted = { dragged = 0f },
                onDragStopped = { if (abs(dragged) > far) step(if (dragged < 0) 1 else -1) },
            )
            .combinedClickable(interactionSource = null, indication = null, onLongClick = hold, onClick = ok)
            .background(Paper),
    ) {
        val height = maxHeight
        Column(Modifier.fillMaxSize().padding(horizontal = 4.dp)) { content(height) }
    }
}

/** A key has to be held for as long as in the car, not for a phone's long press. */
@Composable
private fun SlowHold(holdMs: Long = CLEAR_HOLD_MS, content: @Composable () -> Unit) {
    val phone = LocalViewConfiguration.current
    val slow = remember(phone, holdMs) {
        object : ViewConfiguration by phone {
            override val longPressTimeoutMillis get() = holdMs
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides slow, content)
}

/** In dots: a line of text is this high, a digit this wide with its gap, and a point or colon this. */
private const val LINE_DOTS = 14
private const val DIGIT_DOTS = 8
private const val POINT_DOTS = 3

/** The width of a number in dots. */
private fun dotsOf(number: String) = number.sumOf { when { it == '.' || it == ':' -> POINT_DOTS; it == 'M' || it == 'W' -> 11; it >= '\u3000' -> 13; else -> DIGIT_DOTS } }

/** The largest size, in dots of whole pixels, at which [number] fits into [width] and [height]. */
@Composable
private fun fit(number: String, width: Dp, height: Dp): Dp = with(LocalDensity.current) {
    val dots = floor(minOf(width.toPx() / dotsOf(number), height.toPx() / LINE_DOTS)).coerceAtLeast(1f)
    // Chinese has halves of dots, which have to be whole pixels too.
    ((if (number.any { it >= '\u3000' }) (dots - dots % 2).coerceAtLeast(2f) else dots) * 12).toDp()
}

/** Text of the display and of keys. Its size does not follow the phone's font size: there is only so much room. */
@Composable
fun Dots(text: String, size: Dp, modifier: Modifier = Modifier, color: Color = Ink) = with(LocalDensity.current) {
    // Only Chinese has halves of dots.
    val px = if (text.any { it >= '\u3000' }) evenDots(size.toPx()) else (size.toPx() / 12).roundToInt() * 12f
    Text(text, modifier, color, style = Digits, fontSize = px.toSp(), lineHeight = (px * LINE_DOTS / 12).toSp(), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Line() = Spacer(Modifier.fillMaxWidth().height(LINE).background(Ink))

@Composable
private fun Inverse(text: String, press: () -> Unit) = Box(
    Modifier.padding(top = 8.dp).fillMaxWidth().background(Ink).clickable(onClick = press).heightIn(min = 48.dp),
    contentAlignment = Alignment.Center,
) { Dots(text, Sizes.SMALL, color = Paper) }

@Composable
private fun Header(live: Live, setup: Setup, units: Units, now: Long, wide: Boolean, due: Boolean) {
    val accuracy = live.accuracyM
    val within = accuracy?.let { if (units == Units.MILES) "±${(it / 0.3048).roundToInt()} ft" else "±${it.roundToInt()} m" }
    val gps = when {
        !setup.location -> stringResource(R.string.gps_no_permission)
        accuracy != null && accuracy > TripMeter.MAX_ACCURACY_M && accuracy < 10_000 -> stringResource(R.string.gps_poor)
        live.fixAt == null -> stringResource(R.string.gps_waiting)
        live.speedNow(now) == null || within == null -> stringResource(R.string.gps_lost)
        else -> "GPS $within"
    }
    val trip = live.trip
    val state = when {
        // Only before setting off: on the way nothing can be done about it.
        trip == null -> stringResource(if (due) R.string.upkeep_due else R.string.state_idle)
        trip.pausedAt != null -> stringResource(R.string.state_paused)
        else -> "● ${stringResource(R.string.state_recording)}"
    }
    // What the clock on the wall says, even right after a correction.
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val day = DateFormat.is24HourFormat(context)
    val clock = remember(locale, day) { SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, if (day) "Hms" else "hms"), locale) }
    val time = clock.format(Date())
    if (wide) Row(Modifier.fillMaxWidth().height(60.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Dots(time, Sizes.NUMBER)
        Column(horizontalAlignment = Alignment.End) {
            Dots(state, Sizes.SMALL)
            Dots(gps, Sizes.SMALL)
        }
    } else {
        // With AM or PM and two digits for the hour it may not fit at full size.
        BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.Center) { Dots(time, min(Sizes.CLOCK, fit(time, maxWidth, Sizes.CLOCK * 1.2f))) }
        Row(Modifier.fillMaxWidth().height(38.dp), Arrangement.SpaceBetween) {
            Dots(state, Sizes.SMALL, Modifier.paddingFromBaseline(top = 28.dp))
            Dots(gps, Sizes.SMALL, Modifier.paddingFromBaseline(top = 28.dp))
        }
    }
}

fun speedText(units: Units, mph: Double?) = mph?.let { units.speed(it).roundToInt().toString() } ?: DASHES
fun heightUnit(units: Units) = if (units == Units.MILES) "ft" else "m"
/** Of a climb or a descent, no finer than the altitude itself. */
fun heightText(units: Units, meters: Double) = "${shownAltitude(meters, units)} ${heightUnit(units)}"
fun economyText(units: Units, mpg: Double?) = mpg?.let { oneDecimal(units.economy(it)) } ?: DASHES

/** Rounded down to fives: it is an estimate. */
fun rangeText(units: Units, range: Range?) = range?.let { ((units.distance(it.miles) / 5).toInt() * 5).toString() } ?: DASHES

private fun averageMph(settings: Settings, memory: Memory): Double? {
    val hours = (if (settings.average == Average.MOVING) memory.movingMs else memory.durationMs) / 3_600_000.0
    return if (memory.distanceMi >= AVERAGE_FROM_MI && hours > 0) memory.distanceMi / hours else null
}

@Composable
private fun Value(settings: Settings, memory: Memory, speedMph: Double?, mpg: Double?, range: Range?, live: Live, perMile: Double?, wide: Boolean) {
    val units = settings.units
    val moving = settings.average == Average.MOVING
    // Like the speed it is no longer true without GPS.
    val altitude = live.altitude?.takeIf { speedMph != null }
    val label: Int
    val value: String
    val unit: String
    when (settings.item) {
        Item.TIME -> { label = R.string.driving_time; value = hoursMinutes(memory.durationMs); unit = "h" }
        Item.ECONOMY -> { label = R.string.average_economy; value = economyText(units, mpg); unit = economyUnit(units) }
        Item.RANGE -> { label = R.string.range; value = rangeText(units, range); unit = distanceUnit(units) }
        Item.DISTANCE -> { label = R.string.distance; value = oneDecimal(units.distance(memory.distanceMi)); unit = distanceUnit(units) }
        Item.AVERAGE -> {
            label = if (moving) R.string.average_moving else R.string.average
            value = speedText(units, averageMph(settings, memory))
            unit = speedUnit(units)
        }
        Item.TOP -> { label = R.string.max_speed; value = speedText(units, memory.maxSpeedMph.takeIf { it > 0 }); unit = speedUnit(units) }
        Item.SPEED -> { label = R.string.speed; value = speedText(units, speedMph); unit = speedUnit(units) }
        Item.COMPASS -> {
            label = R.string.compass
            val heading = live.heading
            value = if (heading == null) DASHES else stringResource(POINTS.getValue(pointOf(heading)))
            unit = if (heading == null) "" else "${wholeDegrees(heading)}°"
        }
        Item.ALTITUDE -> {
            label = R.string.altitude
            value = altitude?.let { shownAltitude(it.meters, units).toString() } ?: DASHES
            unit = heightUnit(units)
        }
        Item.COST -> {
            label = R.string.cost
            value = tripCost(memory.distanceMi, perMile)?.let(::dollars) ?: DASHES
            unit = if (perMile == null) "" else "${dollars(perMile / units.distance(1.0))}/${distanceUnit(units)}"
        }
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            Dots(stringResource(label), Sizes.LABEL, Modifier.weight(1f))
            if (settings.item.inMemory) {
                Dots(stringResource(if (memory.id == Memory.JOURNEY) R.string.memory_journey else R.string.memory_total), Sizes.SMALL, Modifier.padding(end = 8.dp))
                Box(Modifier.background(Ink).padding(horizontal = 10.dp)) { Dots(memory.id.toString(), Sizes.LABEL, color = Paper) }
            }
        }
        BigNumber(value, unit, wide, Modifier.weight(1f).fillMaxWidth())
        if (settings.item == Item.ALTITUDE) {
            val sums = "▲${shownAltitude(memory.climbM, units)}  ▼${heightText(units, memory.descentM)}"
            val said = "${stringResource(R.string.climb)} ${heightText(units, memory.climbM)}, ${stringResource(R.string.descent)} ${heightText(units, memory.descentM)}"
            Dots(sums, Sizes.LABEL, Modifier.padding(bottom = 4.dp).clearAndSetSemantics { contentDescription = said })
        }
        val why = when {
            settings.item == Item.ALTITUDE && altitude != null -> stringResource(if (altitude.estimated) R.string.altitude_estimated else R.string.altitude_sea)
            settings.item == Item.COST && perMile == null -> stringResource(R.string.cost_needs)
            settings.item == Item.COMPASS && live.heading == null -> stringResource(R.string.compass_needs)
            settings.item == Item.ECONOMY && mpg == null -> stringResource(R.string.economy_needs)
            settings.item == Item.RANGE && range == null -> stringResource(R.string.range_needs)
            settings.item == Item.RANGE && range?.assumed == true ->
                stringResource(R.string.range_assumed, "${units.economy(EPA_MPG).roundToInt()} ${economyUnit(units)}")
            else -> null
        }
        if (why != null) Dots(why, Sizes.SMALL, Modifier.padding(bottom = 8.dp))
    }
}

private val POINTS = mapOf(
    Point.N to R.string.north, Point.NE to R.string.northeast, Point.E to R.string.east, Point.SE to R.string.southeast,
    Point.S to R.string.south, Point.SW to R.string.southwest, Point.W to R.string.west, Point.NW to R.string.northwest,
)

/** A number that looks centred, whatever its digits. */
@Composable
private fun Centred(number: String, size: Dp, modifier: Modifier = Modifier) = Dots(number, size, modifier.offset(x = size / 12 * centreShift(number)))

/** [value] as large as it fits and in the middle, with its [unit] below, or beside it if the display is [wide]. */
@Composable
internal fun BigNumber(value: String, unit: String, wide: Boolean, modifier: Modifier = Modifier) = BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    // As if there were always three digits, so that the size does not jump with each of them.
    val widest = if (dotsOf(value) < 3 * DIGIT_DOTS) "000" else value
    if (!wide) {
        val size = fit(widest, maxWidth, maxHeight - Sizes.NUMBER * 1.3f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Centred(value, size)
            Dots(unit, Sizes.NUMBER)
        }
        return@BoxWithConstraints
    }
    // The number is in the middle, not the number and its unit together, so there has to be as much room on its left.
    val beside = if (unit.length > 3) Sizes.SMALL else Sizes.NUMBER
    val gap = 12.dp
    val size = fit(widest, maxWidth - (beside / 12 * unit.sumOf { if (it == 'm') 11 else DIGIT_DOTS } + gap) * 2, maxHeight)
    Layout({ Centred(value, size); Dots(unit, beside) }) { (number, word), room ->
        val loose = room.copy(minWidth = 0, minHeight = 0)
        val n = number.measure(loose)
        val w = word.measure(loose)
        layout(room.maxWidth, n.height) {
            val x = (room.maxWidth - n.width) / 2
            n.place(x, 0)
            w.place(x + n.width + gap.roundToPx(), n[FirstBaseline] - w[FirstBaseline])
        }
    }
}

@Composable
private fun Menu(at: Entry, standing: Boolean, height: Dp, enter: (Entry) -> Unit) = Column(Modifier.fillMaxWidth()) {
    val row = min(height * 0.7f / Entry.entries.size, 64.dp)
    for (entry in Entry.entries) {
        val chosen = entry == at
        val name = stringResource(entry.label)
        Box(
            Modifier.fillMaxWidth().height(row).background(if (chosen) Ink else Paper).clickable { enter(entry) }.padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val text = if (!entry.moving && !standing) stringResource(R.string.when_standing, name) else name
            Dots(text, min(row * 0.72f, 32.dp), color = if (chosen) Paper else Ink)
        }
    }
}

/** What stands small under the large value: the first three of these that are not it. */
private val BELOW = listOf(Item.SPEED, Item.AVERAGE, Item.DISTANCE, Item.RANGE)

/** Always there, like the odometer and the trip in the car: a small word over a large number. */
@Composable
private fun Footer(settings: Settings, memory: Memory, speedMph: Double?, range: Range?) {
    val units = settings.units
    val shown = BELOW.filter { it != settings.item }.take(3).map { item ->
        when (item) {
            Item.AVERAGE -> "${stringResource(R.string.average_short)} ${speedUnit(units)}" to speedText(units, averageMph(settings, memory))
            Item.DISTANCE -> {
                val which = if (memory.id == Memory.JOURNEY) R.string.trip_short else R.string.total_short
                "${stringResource(which)} ${distanceUnit(units)}" to oneDecimal(units.distance(memory.distanceMi))
            }
            Item.RANGE -> stringResource(R.string.range_short) to rangeText(units, range)
            else -> speedUnit(units) to speedText(units, speedMph)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val third = maxWidth / 3
        // All of one size, by the longest.
        val size = min(Sizes.NUMBER, fit(shown.map { it.second }.maxBy(::dotsOf), third - 6.dp, Sizes.NUMBER))
        Row(Modifier.fillMaxWidth()) {
            for ((label, value) in shown) {
                Column(Modifier.width(third), horizontalAlignment = Alignment.CenterHorizontally) {
                    // By the baseline, as Chinese stands higher than Latin and would push the number down.
                    Dots(label, Sizes.SMALL, Modifier.paddingFromBaseline(top = 28.dp))
                    Centred(value, size, Modifier.paddingFromBaseline(top = 42.dp))
                }
            }
        }
    }
}

/** Of a page for a parked car. Android asks for at least 48 dp for a finger. */
val PARKED_KEY = 52.dp

@Composable
fun RowScope.Key(
    text: String, explain: String? = null, weight: Float = 1f, small: String? = null, lit: Boolean = false,
    enabled: Boolean = true, height: Dp? = Sizes.KEY, raised: Boolean = true, hold: (() -> Unit)? = null, holdMs: Long = CLEAR_HOLD_MS,
    beep: Beep = Beep.TICK, press: () -> Unit,
) = SlowHold(holdMs) {
    val parked = LocalParked.current
    val tall = if (parked && height != null) min(height, PARKED_KEY) else height
    val play = LocalBeep.current
    val on = if (lit) Paper else if (enabled) Ink else MaterialTheme.colorScheme.outline
    Column(
        Modifier.weight(weight).then(if (tall != null) Modifier.height(tall) else Modifier.fillMaxHeight())
            .square(lit, enabled, raised)
            .combinedClickable(enabled, role = Role.Button, onLongClick = hold, onClick = { play(beep); press() })
            .semantics { if (explain != null) contentDescription = explain },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Dots(text, (if (text.length == 1) 32.dp else 26.dp) * if (parked) PARKED else 1f, color = on)
        if (small != null) Dots(small, Sizes.SMALL, color = on)
    }
}

fun oneDecimal(v: Double): String = String.format(Locale.getDefault(), "%.1f", v)
fun speedUnit(u: Units) = if (u == Units.MILES) "mph" else "km/h"
fun distanceUnit(u: Units) = if (u == Units.MILES) "mi" else "km"
fun economyUnit(u: Units) = if (u == Units.MILES) "mpg" else "L/100km"
