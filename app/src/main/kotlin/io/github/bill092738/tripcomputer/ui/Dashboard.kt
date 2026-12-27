package io.github.bill092738.tripcomputer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.core.TripMeter
import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.core.clock
import io.github.bill092738.tripcomputer.data.Average
import io.github.bill092738.tripcomputer.data.Settings
import io.github.bill092738.tripcomputer.data.Trip
import io.github.bill092738.tripcomputer.track.Live
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Digits of one width, so that nothing moves as they change. */
val Digits = TextStyle(fontFeatureSettings = "tnum", fontWeight = FontWeight.Medium)

/** Without a fix for this long, the speed is no longer true. */
private const val STALE_MS = 4000

@Composable
fun Dashboard(vm: MainViewModel) {
    val live by vm.live.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val setup by vm.setup.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000 - now % 1000)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
        val wide = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            Status(live, setup, now, vm)
            if (wide) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Speed(live, settings, now, Modifier.weight(1.1f).fillMaxHeight())
                    TripNumbers(live.trip, settings, now, Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Speed(live, settings, now, Modifier.weight(1f).fillMaxWidth())
                TripNumbers(live.trip, settings, now, Modifier.weight(0.8f).fillMaxWidth())
            }
            Buttons(live.trip, vm)
        }
    }
}

@Composable
private fun Status(live: Live, setup: Setup, now: Long, vm: MainViewModel) {
    val accuracy = live.accuracyM
    val stale = live.fixAt == null || now - live.fixAt > STALE_MS
    val poor = accuracy != null && accuracy > TripMeter.MAX_ACCURACY_M && accuracy < 10_000
    val gps = when {
        !setup.location -> stringResource(R.string.gps_no_permission)
        poor -> stringResource(R.string.gps_poor, accuracy.roundToInt())
        live.fixAt == null -> stringResource(R.string.gps_waiting)
        stale || accuracy == null -> stringResource(R.string.gps_lost)
        else -> stringResource(R.string.gps_ok, accuracy.roundToInt())
    }
    val trip = live.trip
    val state = stringResource(
        when {
            trip == null -> R.string.state_idle
            trip.pausedAt != null -> R.string.state_paused
            else -> R.string.state_recording
        },
    )
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(state, color = if (trip != null && trip.pausedAt == null) colors.primary else colors.onSurfaceVariant, fontSize = 17.sp)
            Text(gps, color = if (stale || poor) colors.error else colors.onSurfaceVariant, fontSize = 17.sp)
            if (!setup.complete) Text(
                stringResource(R.string.setup_needed),
                Modifier.clickable { vm.open(Screen.SetupList) },
                color = colors.error,
                fontSize = 17.sp,
            )
        }
        TextButton({ vm.open(Screen.History) }) { Text(stringResource(R.string.history), fontSize = 17.sp) }
        TextButton({ vm.open(Screen.Settings) }) { Text(stringResource(R.string.settings), fontSize = 17.sp) }
    }
}

@Composable
private fun Speed(live: Live, settings: Settings, now: Long, modifier: Modifier) {
    val fresh = live.fixAt != null && now - live.fixAt <= STALE_MS
    val text = live.speedMph?.takeIf { fresh }?.let { settings.units.speed(it).roundToInt().toString() } ?: "–"
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // Sized for three digits, whatever the font size in the phone's settings.
        val size = with(LocalDensity.current) { min(maxHeight * 0.66f, maxWidth / 1.8f).toSp() }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, style = Digits, fontSize = size, lineHeight = size * 0.95f, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            Text(speedUnit(settings.units), fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TripNumbers(trip: Trip?, settings: Settings, now: Long, modifier: Modifier) {
    val moving = settings.average == Average.MOVING
    val duration = trip?.durationMs(now) ?: 0
    val over = if (moving) trip?.movingMs ?: 0 else duration
    val average = if (trip != null && over >= 10_000) trip.distanceMi / (over / 3_600_000.0) else null
    val units = settings.units
    Column(modifier, verticalArrangement = Arrangement.SpaceEvenly) {
        Row(Modifier.fillMaxWidth()) {
            Number(stringResource(R.string.distance), oneDecimal(units.distance(trip?.distanceMi ?: 0.0)), distanceUnit(units), Modifier.weight(1f))
            Number(stringResource(R.string.time), clock(duration), "", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Number(
                stringResource(if (moving) R.string.average_moving else R.string.average),
                average?.let { units.speed(it).roundToInt().toString() } ?: "–", speedUnit(units), Modifier.weight(1f),
            )
            Number(
                stringResource(R.string.max_speed),
                trip?.let { units.speed(it.maxSpeedMph).roundToInt().toString() } ?: "–", speedUnit(units), Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Number(label: String, value: String, unit: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row {
            Text(value, Modifier.alignByBaseline(), style = Digits, fontSize = 38.sp, maxLines = 1)
            if (unit.isNotEmpty()) Text(
                unit, Modifier.alignByBaseline().padding(start = 6.dp), fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
            )
        }
    }
}

@Composable
private fun Buttons(trip: Trip?, vm: MainViewModel) {
    val big = Modifier.heightIn(min = 64.dp)
    val padding = PaddingValues(horizontal = 16.dp)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (trip == null) {
            Button(vm::start, big.weight(1f), contentPadding = padding) { Text(stringResource(R.string.start_trip), fontSize = 22.sp) }
        } else {
            val paused = trip.pausedAt != null
            OutlinedButton({ if (paused) vm.resume() else vm.pause() }, big.weight(1f), contentPadding = padding) {
                Text(stringResource(if (paused) R.string.resume else R.string.pause), fontSize = 22.sp)
            }
            Button(vm::stop, big.weight(2f), contentPadding = padding) { Text(stringResource(R.string.end_trip), fontSize = 22.sp) }
        }
    }
}

fun oneDecimal(v: Double): String = String.format(Locale.getDefault(), "%.1f", v)
fun speedUnit(u: Units) = if (u == Units.MILES) "mph" else "km/h"
fun distanceUnit(u: Units) = if (u == Units.MILES) "mi" else "km"
