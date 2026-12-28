package io.github.bill092738.tripcomputer.ui

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.core.Beep
import io.github.bill092738.tripcomputer.core.Due
import io.github.bill092738.tripcomputer.core.DueState
import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.data.MaintenanceItem
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** A day up to today, at the time of day of [time]. */
fun pickDate(context: Context, time: Long, set: (Long) -> Unit) {
    val c = Calendar.getInstance().apply { timeInMillis = time }
    DatePickerDialog(context, { _, y, m, d -> set(c.apply { set(y, m, d) }.timeInMillis) }, c[Calendar.YEAR], c[Calendar.MONTH], c[Calendar.DAY_OF_MONTH])
        .apply { datePicker.maxDate = System.currentTimeMillis() }.show()
}

/** Offered to start with; every number can be changed. */
enum class Preset(val label: Int, val miles: Double?, val months: Int?) {
    OIL(R.string.job_oil, 5000.0, 6), TIRES(R.string.job_tires, 6000.0, null),
    INSPECTION(R.string.job_inspection, null, 12), REGISTRATION(R.string.job_registration, null, 24),
}

@Composable
private fun left(due: Due, units: Units): List<Pair<String, Boolean>> = buildList {
    due.miles?.let {
        val amount = "${units.distance(abs(it)).roundToInt()} ${distanceUnit(units)}"
        add(stringResource(if (it > 0) R.string.left else R.string.overdue, amount) to (it <= 0))
    }
    due.days?.let {
        val n = abs(it).toInt()
        add(stringResource(if (it > 0) R.string.left else R.string.overdue, pluralStringResource(R.plurals.days, n, n)) to (it <= 0))
    }
}

@Composable
fun UpkeepPage(vm: MainViewModel) = Page(stringResource(R.string.upkeep), vm) {
    val jobs = vm.upkeep.collectAsStateWithLifecycle().value ?: return@Page
    val units = vm.settings.collectAsStateWithLifecycle().value.units
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (jobs.isEmpty()) Text(stringResource(R.string.upkeep_none), color = Quiet, fontSize = 24.dots)
        for ((item, due) in jobs) {
            Column(Modifier.fillMaxWidth().clickable { vm.open(Screen.UpkeepEntry(item.id, null)) }.padding(vertical = 12.dp)) {
                Text(item.name, fontSize = 32.dots)
                val plain = if (due.state == DueState.SOON) Ink else Quiet
                for ((line, over) in left(due, units)) Text(line, color = if (over) MaterialTheme.colorScheme.error else plain, fontSize = 24.dots)
                if (item.intervalMi != null && due.miles == null) Text(stringResource(R.string.upkeep_needs), color = Quiet, fontSize = 24.dots)
            }
            HorizontalDivider(thickness = 2.dp)
        }
        Text(stringResource(R.string.upkeep_add), Modifier.padding(top = 16.dp, bottom = 8.dp), color = Quiet, fontSize = 24.dots)
        FlowRow(Modifier.padding(bottom = 16.dp), Arrangement.spacedBy(14.dp), Arrangement.spacedBy(14.dp)) {
            for (p in Preset.entries) {
                val name = stringResource(p.label)
                if (jobs.none { it.first.name == name }) Press(name) { vm.open(Screen.UpkeepEntry(0, p)) }
            }
            Press(stringResource(R.string.job_other)) { vm.open(Screen.UpkeepEntry(0, null)) }
        }
    }
}

private fun number(v: Double?) = v?.let { String.format(Locale.US, "%.0f", it) } ?: ""

@Composable
fun UpkeepEntryPage(vm: MainViewModel, id: Long, preset: Preset?) = Page(stringResource(R.string.upkeep), vm) {
    val jobs = vm.upkeep.collectAsStateWithLifecycle().value ?: return@Page
    val units = vm.settings.collectAsStateWithLifecycle().value.units
    val live by vm.live.collectAsStateWithLifecycle()
    val now = rememberNow()
    if (live.driving(now)) { Text(stringResource(R.string.fuel_locked), fontSize = 32.dots); return@Page }
    val old = remember(id) { jobs.find { it.first.id == id }?.first }
    val presetName = preset?.let { stringResource(it.label) } ?: ""
    var name by rememberSaveable { mutableStateOf(old?.name ?: presetName) }
    var miles by rememberSaveable { mutableStateOf(number((old?.intervalMi ?: preset?.miles)?.let(units::distance))) }
    var months by rememberSaveable { mutableStateOf((old?.intervalMonths ?: preset?.months)?.toString() ?: "") }
    var odometer by rememberSaveable { mutableStateOf(number(old?.lastDoneOdometerMi?.let(units::distance))) }
    var date by rememberSaveable { mutableStateOf(old?.lastDoneDate) }
    var deleting by remember { mutableStateOf(false) }
    val beep = LocalBeep.current
    val context = LocalContext.current
    val expected by vm.odometer.collectAsStateWithLifecycle()
    // New ones are taken as done today until something else is entered.
    LaunchedEffect(expected) {
        if (old != null) return@LaunchedEffect
        if (date == null) date = now
        if (odometer.isEmpty()) odometer = number(expected?.let(units::distance))
    }
    fun toMiles(text: String) = text.toDoubleOrNull()?.takeIf { it > 0 }?.let { it / units.distance(1.0) }
    val every = toMiles(miles)
    val after = months.toIntOrNull()?.takeIf { it in 1..600 }
    val ready = name.isNotBlank() && (every != null || after != null) && (after == null || date != null)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
        // Its label stands on the upper edge.
        Field(stringResource(R.string.job_name), name, modifier = Modifier.padding(top = 12.dp)) { name = it }
        Field(stringResource(R.string.job_every, distanceUnit(units)), miles, KeyboardType.Number) { miles = it }
        Field(stringResource(R.string.job_months), months, KeyboardType.Number) { months = it }
        Text(stringResource(R.string.job_last), color = Quiet, fontSize = 24.dots)
        Field("${stringResource(R.string.odometer)}, ${distanceUnit(units)}", odometer, KeyboardType.Decimal) { odometer = it }
        Press(date?.let(::day) ?: stringResource(R.string.date)) { pickDate(context, date ?: now) { date = it } }
        if (old != null) Press(stringResource(R.string.job_done)) {
            date = now
            expected?.let { odometer = number(units.distance(it)) }
        }
        Row(Modifier.fillMaxWidth().padding(end = 6.dp, bottom = 8.dp, top = 8.dp)) {
            Key(stringResource(R.string.save), lit = true, enabled = ready, beep = Beep.CONFIRM) {
                vm.saveUpkeep(MaintenanceItem(id, name = name.trim(), intervalMi = every, intervalMonths = after, lastDoneOdometerMi = toMiles(odometer), lastDoneDate = date))
                vm.back()
            }
        }
        if (old != null) TextKey({ deleting = true }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error, fontSize = 24.dots) }
    }
    if (deleting) Ask(
        onDismissRequest = { deleting = false },
        title = { Text(stringResource(R.string.job_delete_question), fontSize = 32.dots) },
        text = { Text(name, fontSize = 24.dots) },
        confirmButton = { TextKey({ deleting = false; vm.deleteUpkeep(id); vm.back() }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error, fontSize = 24.dots) } },
        dismissButton = { TextKey({ deleting = false }) { Text(stringResource(R.string.cancel), fontSize = 24.dots) } },
    )
}

@Composable
fun Field(label: String, text: String, keys: KeyboardType = KeyboardType.Text, modifier: Modifier = Modifier, change: (String) -> Unit) = OutlinedTextField(
    text, change, modifier.fillMaxWidth(), textStyle = LocalTextStyle.current.copy(fontSize = 24.dots),
    label = { Text(label, fontSize = 24.dots) }, singleLine = true, shape = RectangleShape, keyboardOptions = KeyboardOptions(keyboardType = keys),
)
