package io.github.bill092738.tripcomputer.ui

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.POST_NOTIFICATIONS
import android.annotation.SuppressLint
import android.app.LocaleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.LocaleList
import android.provider.Settings as Phone
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.core.Beep
import io.github.bill092738.tripcomputer.core.Clock
import io.github.bill092738.tripcomputer.core.Gap
import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.core.clock
import io.github.bill092738.tripcomputer.data.Average
import io.github.bill092738.tripcomputer.data.Mile
import io.github.bill092738.tripcomputer.data.Night
import io.github.bill092738.tripcomputer.data.Purpose
import io.github.bill092738.tripcomputer.data.TrackPoint
import io.github.bill092738.tripcomputer.data.Trip
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun MainScreen(vm: MainViewModel) {
    val screen by vm.screen.collectAsStateWithLifecycle()
    BackHandler(screen != Screen.Dashboard) { vm.back() }
    val tooFast by vm.tooFast.collectAsStateWithLifecycle()
    val red = Red
    Surface(Modifier.fillMaxSize().drawWithContent { drawContent(); if (tooFast) frame(red, 10.dp.toPx()) }, color = MaterialTheme.colorScheme.background) {
        BreakFlash(vm)
        val shown = screen
        if (shown.parked) Parked { Shown(vm, shown) } else Shown(vm, shown)
    }
}

/** Set in the smaller type: settings and what is only done standing. */
private val Screen.parked get() = when (this) {
    Screen.Settings, Screen.SetupList, Screen.Auto, Screen.Backup, Screen.Fun, Screen.Receipt, Screen.Upkeep, is Screen.UpkeepEntry -> true
    else -> false
}

@Composable
private fun Shown(vm: MainViewModel, screen: Screen) {
    when (val s = screen) {
        Screen.Dashboard -> Dashboard(vm)
        Screen.History -> History(vm)
        is Screen.Detail -> Detail(vm, s.id)
        Screen.Settings -> SettingsPage(vm)
        Screen.SetupList -> SetupPage(vm)
        Screen.Fuel -> FuelPage(vm)
        Screen.Months -> MonthsPage(vm)
        Screen.Stations -> StationsPage(vm)
        Screen.Backup -> BackupPage(vm)
        Screen.Fun -> FunPage(vm)
        Screen.Auto -> AutoPage(vm)
        Screen.Upkeep -> UpkeepPage(vm)
        is Screen.UpkeepEntry -> UpkeepEntryPage(vm, s.id, s.preset)
        Screen.Receipt -> ReceiptPage(vm)
        Screen.Sprint -> SprintPage(vm)
        is Screen.FuelEntry -> FuelEntryPage(vm, s.id)
    }
}

/** For how long the display says that it is time for a break. Longer ago than this it is no news any more. */
private const val BREAK_SHOWN_MS = 6000L

/** One flash over the whole display after two hours of driving, and that was it. */
@Composable
private fun BreakFlash(vm: MainViewModel) {
    val at by vm.breakAt.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(at) {
        val left = (at ?: return@LaunchedEffect) + BREAK_SHOWN_MS - Clock.now()
        shown = left > 0
        delay(left)
        shown = false
    }
    if (!shown) return
    // On top of everything, and gone at a touch.
    Popup(onDismissRequest = { shown = false }) {
        Column(Modifier.fillMaxSize().background(Paper).border(LINE * 4, Ink).clickable { shown = false }, Arrangement.Center, Alignment.CenterHorizontally) {
            Text(stringResource(R.string.rest_title), fontSize = 48.dots, lineHeight = 56.sp, textAlign = TextAlign.Center)
            Text(stringResource(R.string.rest_text), Modifier.padding(24.dp), fontSize = 32.dots, lineHeight = 40.sp, textAlign = TextAlign.Center)
        }
    }
}

private fun DrawScope.frame(color: Color, wide: Float) = drawRect(color, Offset(wide / 2, wide / 2), Size(size.width - wide, size.height - wide), style = Stroke(wide))

@Composable
fun Page(title: String, vm: MainViewModel, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            // A long one still has to fit beside the key.
            Text(title, Modifier.weight(1f), fontSize = if (title.length > 11) 24.dots else 32.dots, maxLines = if (title.length > 11) 2 else 1)
            TextKey(vm::back) { Text(stringResource(R.string.back), fontSize = 24.dots) }
        }
        content()
    }
}

val Quiet @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

private fun time(ms: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ms))

@Composable
private fun purposeName(p: Purpose) = stringResource(if (p == Purpose.PERSONAL) R.string.purpose_personal else R.string.purpose_task)

@Composable
private fun History(vm: MainViewModel) = Page(stringResource(R.string.history), vm) {
    val trips by vm.trips.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    if (trips?.isEmpty() == true) Text(stringResource(R.string.no_trips), color = Quiet, fontSize = 24.dots)
    val context = LocalContext.current
    LazyColumn(Modifier.fillMaxSize()) {
        if (!trips.isNullOrEmpty()) item {
            Press(stringResource(R.string.export_csv), Modifier.padding(top = 4.dp, bottom = 12.dp)) { vm.shareCsv(context) }
        }
        items(trips.orEmpty(), key = { it.id }) { trip ->
            Row(
                Modifier.fillMaxWidth().clickable { vm.open(Screen.Detail(trip.id)) }.padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(day(trip.startTime), fontSize = 24.dots)
                    Text("${time(trip.startTime)} · ${clock(trip.durationMs(0))}", style = Digits, fontSize = 24.dots)
                    val about = listOf(purposeName(trip.purpose), trip.note).filter { it.isNotBlank() }.joinToString(" · ")
                    Text(about, color = Quiet, fontSize = 24.dots, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Text("${oneDecimal(settings.units.distance(trip.distanceMi))} ${distanceUnit(settings.units)}", style = Digits, fontSize = 34.dots)
            }
            HorizontalDivider(thickness = 2.dp)
        }
    }
}

@Composable
private fun Detail(vm: MainViewModel, id: Long) = Page(stringResource(R.string.trip), vm) {
    val trips by vm.trips.collectAsStateWithLifecycle()
    trips?.find { it.id == id }?.let { DetailBody(vm, it) }
}

@Composable
private fun DetailBody(vm: MainViewModel, trip: Trip) {
    val units = vm.settings.collectAsStateWithLifecycle().value.units
    var note by rememberSaveable(trip.id) { mutableStateOf(trip.note) }
    var asking by remember { mutableStateOf(false) }
    val latest by rememberUpdatedState(Pair(trip, note))
    // Typing saves by itself, on leaving the page.
    DisposableEffect(trip.id) {
        onDispose { latest.let { (t, n) -> if (n != t.note) vm.describe(t.id, n.trim(), t.purpose) } }
    }
    fun speed(mph: Double) = "${units.speed(mph).roundToInt()} ${speedUnit(units)}"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val track by produceState<List<TrackPoint>?>(null, trip.id) { value = vm.points(trip.id) }
        track?.let { if (it.isEmpty()) Text(stringResource(R.string.no_track), color = Quiet, fontSize = 24.dots) else TrackBox(it) }
        Fact(R.string.distance, "${oneDecimal(units.distance(trip.distanceMi))} ${distanceUnit(units)}")
        Fact(R.string.date, day(trip.startTime))
        Fact(R.string.started, time(trip.startTime))
        Fact(R.string.ended, time(trip.endTime ?: trip.startTime))
        Fact(R.string.time, clock(trip.durationMs(0)))
        Fact(R.string.moving_time, clock(trip.movingMs))
        Fact(R.string.average, speed(trip.avgSpeedMph))
        Fact(R.string.average_moving, speed(if (trip.movingMs > 0) trip.distanceMi / (trip.movingMs / 3_600_000.0) else 0.0))
        Fact(R.string.max_speed, speed(trip.maxSpeedMph))
        trip.climbM?.let { Fact(R.string.climb, heightText(units, it)) }
        trip.descentM?.let { Fact(R.string.descent, heightText(units, it)) }
        Choice(Purpose.entries, trip.purpose, { purposeName(it) }) { vm.describe(trip.id, note.trim(), it) }
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), textStyle = LocalTextStyle.current.copy(fontSize = 24.dots), label = { Text(stringResource(R.string.note), fontSize = 24.dots) }, shape = RectangleShape)
        if (!track.isNullOrEmpty()) {
            val context = LocalContext.current
            Press(stringResource(R.string.export_gpx), Modifier.padding(top = 10.dp)) { vm.shareGpx(context, trip.copy(note = note.trim())) }
            Text(stringResource(R.string.export_gpx_why), color = Quiet, fontSize = 24.dots)
        }
        TextKey({ asking = true }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error, fontSize = 24.dots) }
    }
    if (asking) Ask(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.delete_question), fontSize = 32.dots) },
        text = { Text(stringResource(R.string.delete_explain), fontSize = 24.dots) },
        confirmButton = {
            TextKey({ asking = false; vm.delete(trip.id); vm.back() }) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error, fontSize = 24.dots)
            }
        },
        dismissButton = { TextKey({ asking = false }) { Text(stringResource(R.string.cancel), fontSize = 24.dots) } },
    )
}

@Composable
fun Fact(label: Int, value: String) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(stringResource(label), Modifier.weight(1f), fontSize = 24.dots, color = Quiet)
    Text(value, style = Digits, fontSize = 32.dots)
}

@Composable
private fun <T> Choice(options: List<T>, chosen: T, name: @Composable (T) -> String, choose: (T) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        for (o in options) Press(name(o), lit = o == chosen, role = Role.RadioButton) { choose(o) }
    }

@Composable
fun Toggle(label: Int, on: Boolean, change: (Boolean) -> Unit) {
    val beep = LocalBeep.current
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch) { beep(Beep.TICK); change(it) }.heightIn(min = if (LocalParked.current) 48.dp else 64.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
    ) {
        Text(stringResource(label), Modifier.weight(1f), fontSize = 24.dots)
        SquareSwitch(on)
    }
}

@Composable
private fun SettingsPage(vm: MainViewModel) = Page(stringResource(R.string.settings), vm) {
    val s by vm.settings.collectAsStateWithLifecycle()
    // It stays in place while the settings scroll below, unless the phone lies on its side and has no room for that.
    val pinned = LocalConfiguration.current.run { screenHeightDp > screenWidthDp }
    val panel = @Composable { FunPanel { vm.open(Screen.Fun) } }
    if (pinned) panel()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(SETTINGS_GAP)) {
        if (!pinned) panel()
        Section(R.string.section_display)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Language()
        Setting(R.string.units) {
            Choice(Units.entries, s.units, { stringResource(if (it == Units.MILES) R.string.units_mi else R.string.units_km) }) { vm.save(s.copy(units = it)) }
        }
        Setting(R.string.average_speed) {
            Choice(Average.entries, s.average, { stringResource(if (it == Average.MOVING) R.string.average_without_stops else R.string.average_with_stops) }) {
                vm.save(s.copy(average = it))
            }
        }
        Setting(R.string.night) {
            Choice(Night.entries, s.night, { stringResource(if (it == Night.ALWAYS) R.string.night_always else R.string.night_system) }) { vm.save(s.copy(night = it)) }
        }
        Toggle(R.string.keep_screen_on, s.keepScreenOn) { vm.save(s.copy(keepScreenOn = it)) }
        val activity = LocalActivity.current
        if (activity != null && remember { hasLightSensor(activity) }) Toggle(R.string.dim, s.dimByLight) { vm.save(s.copy(dimByLight = it)) }

        Section(R.string.section_sounds)
        Toggle(R.string.sounds, s.sounds) { vm.save(s.copy(sounds = it)) }
        Toggle(R.string.speed_warnings, s.speedWarnings) { vm.save(s.copy(speedWarnings = it)) }
        if (s.speedWarnings) {
            // In steps of five of what is shown, and never the wrong way round.
            fun moved(mph: Double, by: Int) = ((s.units.speed(mph) / 5).roundToInt() + by) * 5 / s.units.speed(1.0)
            val apart = 5 / s.units.speed(1.0)
            fun shown(mph: Double) = "${speedText(s.units, mph)} ${speedUnit(s.units)}"
            Stepper(R.string.speed_remind, shown(s.remindMph)) { vm.save(s.copy(remindMph = moved(s.remindMph, it).coerceIn(20.0, s.warnMph - apart))) }
            Stepper(R.string.speed_warn, shown(s.warnMph)) { vm.save(s.copy(warnMph = moved(s.warnMph, it).coerceIn(s.remindMph + apart, 120.0))) }
            val beep = LocalBeep.current
            Press(stringResource(R.string.speed_listen), enabled = s.sounds) { beep(Beep.POLITE); beep(Beep.HARSH) }
        }
        Toggle(R.string.rest_reminder, s.restReminder) { vm.save(s.copy(restReminder = it)) }
        Setting(if (s.units == Units.MILES) R.string.mile_mi else R.string.mile_km) {
            Choice(Mile.entries, s.mile, { stringResource(when (it) { Mile.VOICE -> R.string.mile_voice; Mile.NOTES -> R.string.mile_notes; Mile.OFF -> R.string.mile_off }) }) { vm.save(s.copy(mile = it)) }
        }
        if (s.mile != Mile.OFF) Press(stringResource(R.string.speed_listen), enabled = s.sounds, press = vm::listenToMile)

        Section(R.string.section_car)
        val car by vm.car.collectAsStateWithLifecycle()
        val tank = s.units.fuel(car.tankCapacityGal)
        val liters = s.units == Units.KILOMETERS
        fun step(by: Int) = vm.setTank(((tank + by * if (liters) 1.0 else 0.5).coerceIn(s.units.fuel(5.0), s.units.fuel(50.0))) / s.units.fuel(1.0))
        Stepper(R.string.tank, "${oneDecimal(tank)} ${if (liters) "L" else "gal"}", ::step)
        for ((label, to) in listOf(R.string.auto to Screen.Auto, R.string.backup to Screen.Backup, R.string.menu_status to Screen.SetupList)) {
            Row(Modifier.padding(end = 6.dp)) { Key(stringResource(label)) { vm.open(to) } }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Between one setting and the next. Twice as much as within one, so that what belongs together is seen at once. */
private val SETTINGS_GAP = 16.dp

@Composable
private fun Section(name: Int) = Column(Modifier.padding(top = 10.dp)) {
    Text(stringResource(name), fontSize = 32.dots, lineHeight = 32.sp)
    HorizontalDivider(Modifier.padding(top = 4.dp), thickness = 2.dp, color = Quiet)
}

@Composable
private fun Setting(label: Int, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(SETTINGS_GAP / 2)) {
    Text(stringResource(label), color = Quiet, fontSize = 24.dots)
    content()
}

/** A number that is changed in steps. */
@Composable
private fun Stepper(label: Int, value: String, step: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth().padding(end = 6.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(2.6f)) {
            Text(stringResource(label), color = Quiet, fontSize = 24.dots)
            Text(value, style = Digits, fontSize = 32.dots)
        }
        val name = stringResource(label)
        Key("–", stringResource(R.string.less, name)) { step(-1) }
        Key("+", stringResource(R.string.more, name)) { step(1) }
    }

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Language() {
    val manager = LocalContext.current.getSystemService(LocaleManager::class.java)
    val now = LocalConfiguration.current.locales[0].language
    Setting(R.string.language) {
        Choice(listOf("en", "zh"), if (now == "zh") now else "en", { if (it == "zh") "中文" else "English" }) {
            manager.applicationLocales = LocaleList.forLanguageTags(it)
        }
    }
}

fun Context.openSettings(action: String) {
    try {
        startActivity(Intent(action, Uri.fromParts("package", packageName, null)))
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Phone.ACTION_SETTINGS))
    }
}

fun Context.openPhone(intent: Intent) {
    try { startActivity(intent) } catch (_: ActivityNotFoundException) { startActivity(Intent(Phone.ACTION_SETTINGS)) }
}

/** The page for this app's use of power, where there is one; Flyme has its switches there. */
private fun Context.openPower() {
    try {
        startActivity(Intent("android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL", Uri.fromParts("package", packageName, null)))
    } catch (_: RuntimeException) {
        // Not there, or not for other apps to open.
        openSettings(Phone.ACTION_APPLICATION_DETAILS_SETTINGS)
    }
}

/** How well recording really went is the best check of all switches together. */
@Composable
private fun LastRecording(vm: MainViewModel) {
    val last by produceState<Pair<Trip, Gap?>?>(null) { value = vm.lastRecording() }
    val (trip, gap) = last ?: return Text(stringResource(R.string.gap_no_trip), color = Quiet, fontSize = 24.dots)
    Column {
        Text(stringResource(R.string.gap_title, day(trip.startTime)), fontSize = 24.dots)
        if (gap == null) Text(stringResource(R.string.gap_none), color = Quiet, fontSize = 24.dots)
        else Text(stringResource(R.string.gap_found, clock(gap.ms), time(gap.from)), color = MaterialTheme.colorScheme.error, fontSize = 24.dots)
    }
}

/** What Flyme's page should look like in the end. The names stand there in Chinese or English, after the phone's language. */
@Composable
private fun FlymeSwitches() = Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().border(LINE, Quiet).padding(LINE)) {
    Text(stringResource(R.string.flyme_page), Modifier.fillMaxWidth().background(Quiet).padding(horizontal = 12.dp, vertical = 4.dp), color = Paper, fontSize = 24.dots)
    for (name in listOf(R.string.flyme_manual, R.string.flyme_start, R.string.flyme_background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Text(stringResource(name), Modifier.weight(1f), fontSize = 24.dots)
            // Only a picture of a switch.
            Box(Modifier.size(56.dp, 32.dp).border(LINE, Quiet).padding(6.dp), Alignment.CenterEnd) { Box(Modifier.width(20.dp).fillMaxHeight().background(Quiet)) }
        }
    }
}

@SuppressLint("BatteryLife")
@Composable
private fun SetupPage(vm: MainViewModel) = Page(stringResource(R.string.setup), vm) {
    val setup by vm.setup.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    var asked by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(RequestMultiplePermissions()) {
        vm.checkSetup()
        val p = asked
        // Refused for good: Android no longer shows the question, only its settings help.
        if (p != null && it[p] == false && activity?.shouldShowRequestPermissionRationale(p) == false) {
            context.openSettings(Phone.ACTION_APPLICATION_DETAILS_SETTINGS)
        }
    }
    fun ask(vararg p: String) { asked = p[0]; launcher.launch(arrayOf(*p)) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.setup_intro), Modifier.widthIn(max = 640.dp), fontSize = 24.dots)
        Item(R.string.setup_location, R.string.setup_location_why, setup.location) { ask(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION) }
        Item(R.string.setup_notifications, R.string.setup_notifications_why, setup.notifications) {
            if (Build.VERSION.SDK_INT >= 33) ask(POST_NOTIFICATIONS) else context.openSettings(Phone.ACTION_APPLICATION_DETAILS_SETTINGS)
        }
        // Android only allows this one after the first.
        Item(R.string.setup_background, R.string.setup_background_why, setup.background, enabled = setup.location) { ask(ACCESS_BACKGROUND_LOCATION) }
        Item(R.string.setup_battery, R.string.setup_battery_why, setup.battery) {
            context.openSettings(Phone.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        }
        // Only there when something is wrong.
        if (!setup.gps) Item(R.string.setup_gps, R.string.setup_gps_why, false) { context.openPhone(Intent(Phone.ACTION_LOCATION_SOURCE_SETTINGS)) }
        if (setup.saving) Item(R.string.setup_saving, R.string.setup_saving_why, false) { context.openPhone(Intent(Phone.ACTION_BATTERY_SAVER_SETTINGS)) }
        HorizontalDivider(thickness = 2.dp)
        LastRecording(vm)
        HorizontalDivider(thickness = 2.dp)
        Text(stringResource(R.string.setup_flyme), fontSize = 24.dots)
        Text(stringResource(R.string.setup_flyme_steps), Modifier.widthIn(max = 640.dp), fontSize = 24.dots, color = Quiet)
        FlymeSwitches()
        Press(stringResource(R.string.open_power_settings)) { context.openPower() }
        Press(stringResource(R.string.open_app_settings), Modifier.padding(bottom = 16.dp)) { context.openSettings(Phone.ACTION_APPLICATION_DETAILS_SETTINGS) }
    }
}

@Composable
private fun Item(name: Int, why: Int, done: Boolean, enabled: Boolean = true, fix: () -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(name), fontSize = 24.dots)
            Text(stringResource(why), color = Quiet, fontSize = 24.dots)
        }
        if (done) Text(stringResource(R.string.done), color = MaterialTheme.colorScheme.primary, fontSize = 24.dots)
        else Press(stringResource(R.string.allow), lit = true, enabled = enabled, press = fix)
    }
