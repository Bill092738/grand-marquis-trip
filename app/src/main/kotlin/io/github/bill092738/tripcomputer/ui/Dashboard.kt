package io.github.bill092738.tripcomputer.ui

import android.text.format.DateFormat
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.core.TripMeter
import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.core.hoursMinutes
import io.github.bill092738.tripcomputer.data.Average
import io.github.bill092738.tripcomputer.data.Item
import io.github.bill092738.tripcomputer.data.Memory
import io.github.bill092738.tripcomputer.data.Settings
import io.github.bill092738.tripcomputer.data.Trip
import io.github.bill092738.tripcomputer.track.Live
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Digits of one width, so that nothing moves as they change. */
val Digits = TextStyle(fontFeatureSettings = "tnum", fontWeight = FontWeight.Medium)

/** Without a fix for this long, the speed is no longer true. */
private const val STALE_MS = 4000

/** An average over less than this, about 100 m, says nothing yet. */
private const val AVERAGE_FROM_MI = 0.06

private const val CLEAR_HOLD_MS = 2000L
private const val MENU_CLOSES_MS = 10_000L
private const val DASHES = "---"

/** The top and bottom bars, the same whether the text is Chinese or not. */
private val BAR = 40.dp
private val BASELINE = 28.dp

private enum class Entry(val label: Int) {
    DISPLAY(R.string.menu_display), TRIPS(R.string.history), STATUS(R.string.menu_status), SETTINGS(R.string.settings),
}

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
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000 - now % 1000)
        }
    }
    var menu by rememberSaveable { mutableStateOf<Entry?>(null) }
    LaunchedEffect(menu) {
        delay(MENU_CLOSES_MS)
        menu = null
    }
    BackHandler(menu != null) { menu = null }

    val speed = live.speedMph?.takeIf { now - (live.fixAt ?: 0) <= STALE_MS }
    val standing = (speed ?: 0.0) == 0.0
    fun step(by: Int) {
        val at = menu
        if (at != null) menu = Entry.entries[(at.ordinal + by).coerceIn(Entry.entries.indices)]
        else vm.save(settings.copy(item = Item.entries[(settings.item.ordinal + by).mod(Item.entries.size)]))
    }
    fun enter(entry: Entry) {
        when (entry) {
            Entry.DISPLAY -> {}
            Entry.TRIPS -> vm.open(Screen.History)
            Entry.STATUS -> vm.open(Screen.SetupList)
            Entry.SETTINGS -> if (standing) vm.open(Screen.Settings) else return
        }
        menu = null
    }
    fun ok() {
        val at = menu
        if (at != null) enter(at)
        else if (settings.item.inMemory) {
            vm.save(settings.copy(memory = if (settings.memory == Memory.JOURNEY) Memory.TOTAL else Memory.JOURNEY))
        }
    }
    val clear: (() -> Unit)? = if (menu == null && settings.item.inMemory) ({ vm.clearMemory(settings.memory) }) else null

    val display = @Composable { modifier: Modifier ->
        val shown = menu
        Lcd(modifier, ::step, ::ok, clear) { height ->
            Header(live, setup, settings.units, now)
            Line()
            if (!setup.complete) Inverse(stringResource(R.string.setup_needed)) { vm.open(Screen.SetupList) }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (shown != null) Menu(shown, standing, height, ::enter)
                else {
                    val memory = memories.find { it.id == settings.memory } ?: Memory(settings.memory)
                    Value(settings, live.trip?.let { memory.plus(it, now) } ?: memory, speed)
                }
            }
            Line()
            Footer(live.trip, settings, speed)
        }
    }
    val keys = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Key("▲", stringResource(R.string.previous)) { step(-1) }
                Key("OK", stringResource(R.string.ok_explain), small = "RESET", hold = clear) { ok() }
                Key("▼", stringResource(R.string.next)) { step(1) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val trip = live.trip
                Key(stringResource(R.string.menu)) { menu = if (menu == null) Entry.DISPLAY else null }
                if (trip == null) Key(stringResource(R.string.start_trip), weight = 2f, lit = true, press = vm::start)
                else {
                    val paused = trip.pausedAt != null
                    Key(stringResource(if (paused) R.string.resume else R.string.pause), lit = paused) { if (paused) vm.resume() else vm.pause() }
                    Key(stringResource(R.string.end), press = vm::stop)
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            display(Modifier.weight(1.5f).fillMaxHeight())
            keys(Modifier.weight(1f).fillMaxHeight())
        } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            display(Modifier.weight(1f).fillMaxWidth())
            keys(Modifier.fillMaxWidth())
        }
    }
}

private val Ink @Composable get() = MaterialTheme.colorScheme.onBackground
private val Paper @Composable get() = MaterialTheme.colorScheme.background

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
            .lcd(Ink, Paper)
            .background(Paper),
    ) {
        val height = maxHeight
        Column(Modifier.fillMaxSize().padding(horizontal = 6.dp)) { content(height) }
    }
}

/** A key has to be held for as long as in the car, not for a phone's long press. */
@Composable
private fun SlowHold(content: @Composable () -> Unit) {
    val phone = LocalViewConfiguration.current
    val slow = remember(phone) {
        object : ViewConfiguration by phone {
            override val longPressTimeoutMillis get() = CLEAR_HOLD_MS
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides slow, content)
}

/** Text of the display. Its size does not follow the phone's font size: the display has only so many dots. */
@Composable
private fun Dots(text: String, size: Dp, modifier: Modifier = Modifier, color: Color = Ink) {
    val sp = with(LocalDensity.current) { size.toSp() }
    Text(text, modifier, color, style = Digits, fontSize = sp, lineHeight = sp * 1.2f, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Line() = Spacer(Modifier.fillMaxWidth().height(2.dp).background(Ink))

@Composable
private fun Inverse(text: String, press: () -> Unit) = Box(
    Modifier.padding(top = 8.dp).fillMaxWidth().background(Ink).clickable(onClick = press).heightIn(min = 48.dp),
    contentAlignment = Alignment.Center,
) { Dots(text, 22.dp, color = Paper) }

@Composable
private fun Header(live: Live, setup: Setup, units: Units, now: Long) {
    val accuracy = live.accuracyM
    val stale = live.fixAt == null || now - live.fixAt > STALE_MS
    val within = accuracy?.let { if (units == Units.MILES) "±${(it / 0.3048).roundToInt()} ft" else "±${it.roundToInt()} m" }
    val gps = when {
        !setup.location -> stringResource(R.string.gps_no_permission)
        accuracy != null && accuracy > TripMeter.MAX_ACCURACY_M && accuracy < 10_000 -> stringResource(R.string.gps_poor, within!!)
        live.fixAt == null -> stringResource(R.string.gps_waiting)
        stale || within == null -> stringResource(R.string.gps_lost)
        else -> "GPS $within"
    }
    val time = DateFormat.getTimeFormat(LocalContext.current).format(Date(now))
    Row(Modifier.fillMaxWidth().height(BAR), horizontalArrangement = Arrangement.SpaceBetween) {
        Dots(time, 24.dp, Modifier.paddingFromBaseline(top = BASELINE))
        Dots(gps, 24.dp, Modifier.padding(start = 12.dp).paddingFromBaseline(top = BASELINE))
    }
}

@Composable
private fun Value(settings: Settings, memory: Memory, speedMph: Double?) {
    val units = settings.units
    val moving = settings.average == Average.MOVING
    val hours = (if (moving) memory.movingMs else memory.durationMs) / 3_600_000.0
    fun speed(mph: Double?) = mph?.let { units.speed(it).roundToInt().toString() } ?: DASHES
    val label: Int
    val value: String
    val unit: String
    when (settings.item) {
        Item.TIME -> { label = R.string.driving_time; value = hoursMinutes(memory.durationMs); unit = "h" }
        Item.DISTANCE -> { label = R.string.distance; value = oneDecimal(units.distance(memory.distanceMi)); unit = distanceUnit(units) }
        Item.AVERAGE -> {
            label = if (moving) R.string.average_moving else R.string.average
            value = speed(if (memory.distanceMi >= AVERAGE_FROM_MI && hours > 0) memory.distanceMi / hours else null)
            unit = speedUnit(units)
        }
        Item.TOP -> { label = R.string.max_speed; value = speed(memory.maxSpeedMph.takeIf { it > 0 }); unit = speedUnit(units) }
        Item.SPEED -> { label = R.string.speed; value = speed(speedMph); unit = speedUnit(units) }
    }
    Column(Modifier.fillMaxSize().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Dots(stringResource(label), 26.dp, Modifier.weight(1f))
            if (settings.item.inMemory) {
                Dots(stringResource(if (memory.id == Memory.JOURNEY) R.string.memory_journey else R.string.memory_total), 22.dp, Modifier.padding(end = 8.dp))
                Box(Modifier.background(Ink).padding(horizontal = 10.dp)) { Dots(memory.id.toString(), 24.dp, color = Paper) }
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            // As if there were always three digits, so that the size does not jump with each of them.
            val size = min(maxHeight * 0.6f, maxWidth / (0.6f * value.length.coerceAtLeast(3)))
            val small = min(maxHeight * 0.18f, 40.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Dots(value, size)
                Dots(unit, small)
            }
        }
    }
}

@Composable
private fun Menu(at: Entry, standing: Boolean, height: Dp, enter: (Entry) -> Unit) = Column(Modifier.fillMaxWidth()) {
    val row = min(height / 7, 64.dp)
    Dots(stringResource(R.string.main_menu), 22.dp, Modifier.padding(bottom = 6.dp))
    for (entry in Entry.entries) {
        val chosen = entry == at
        val name = stringResource(entry.label)
        Box(
            Modifier.fillMaxWidth().height(row).background(if (chosen) Ink else Paper).clickable { enter(entry) }.padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val text = if (entry == Entry.SETTINGS && !standing) stringResource(R.string.when_standing, name) else name
            Dots(text, min(row * 0.55f, 28.dp), color = if (chosen) Paper else Ink)
        }
    }
}

@Composable
private fun Footer(trip: Trip?, settings: Settings, speedMph: Double?) {
    val units = settings.units
    val distance = trip?.let { "${oneDecimal(units.distance(it.distanceMi))} ${distanceUnit(units)}" }
    val state = when {
        distance == null -> stringResource(R.string.state_idle)
        trip.pausedAt != null -> "${stringResource(R.string.state_paused)} $distance"
        else -> "${stringResource(R.string.state_recording)} $distance"
    }
    Row(Modifier.fillMaxWidth().height(BAR)) {
        Dots(state, 24.dp, Modifier.weight(1f).paddingFromBaseline(top = BASELINE))
        if (settings.item != Item.SPEED) Dots("${speedMph?.let { units.speed(it).roundToInt() } ?: DASHES} ${speedUnit(units)}", 24.dp, Modifier.paddingFromBaseline(top = BASELINE))
    }
}

@Composable
private fun RowScope.Key(
    text: String, explain: String? = null, weight: Float = 1f, small: String? = null, lit: Boolean = false,
    hold: (() -> Unit)? = null, press: () -> Unit,
) = SlowHold {
    val colors = MaterialTheme.colorScheme
    val on = if (lit) colors.onPrimary else colors.onSurface
    Column(
        Modifier.weight(weight).height(72.dp).clip(RoundedCornerShape(12.dp))
            .background(if (lit) colors.primary else colors.surfaceContainerHigh)
            .combinedClickable(role = Role.Button, onLongClick = hold, onClick = press)
            .semantics { if (explain != null) contentDescription = explain },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, color = on, fontSize = 22.sp, maxLines = 1)
        if (small != null) Text(small, color = on, fontSize = 13.sp, maxLines = 1)
    }
}

fun oneDecimal(v: Double): String = String.format(Locale.getDefault(), "%.1f", v)
fun speedUnit(u: Units) = if (u == Units.MILES) "mph" else "km/h"
fun distanceUnit(u: Units) = if (u == Units.MILES) "mi" else "km"
