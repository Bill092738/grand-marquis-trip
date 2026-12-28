package io.github.bill092738.tripcomputer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.core.Beep
import io.github.bill092738.tripcomputer.core.Clock
import io.github.bill092738.tripcomputer.core.Doubt
import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.core.averageMpg
import io.github.bill092738.tripcomputer.core.costPerMile
import io.github.bill092738.tripcomputer.core.doubts
import io.github.bill092738.tripcomputer.core.months
import io.github.bill092738.tripcomputer.core.mpgOfEach
import io.github.bill092738.tripcomputer.core.stations
import io.github.bill092738.tripcomputer.core.typed
import io.github.bill092738.tripcomputer.data.FuelRecord
import java.text.DateFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

/** The long form of Chinese does not fit beside a number. */
fun day(ms: Long): String =
    DateFormat.getDateInstance(if (Locale.getDefault().language == "zh") DateFormat.SHORT else DateFormat.MEDIUM).format(Date(ms))
private fun fixed(v: Double, decimals: Int): String = String.format(Locale.US, "%.${decimals}f", v)
private fun fuelUnit(u: Units) = if (u == Units.MILES) "gal" else "L"

@Composable
fun FuelPage(vm: MainViewModel) = Page(stringResource(R.string.fuel), vm) {
    val fills by vm.fuel.collectAsStateWithLifecycle()
    val units = vm.settings.collectAsStateWithLifecycle().value.units
    val list = fills ?: return@Page
    val each = remember(list) { mpgOfEach(list) }
    val range by vm.range.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text(stringResource(R.string.average_economy), color = Quiet, fontSize = 24.dots)
            Row {
                Text(economyText(units, averageMpg(list)), Modifier.alignByBaseline(), style = Digits, fontSize = 72.dots)
                Text(economyUnit(units), Modifier.alignByBaseline().padding(start = 10.dp), fontSize = 32.dots)
            }
            Fact(R.string.range, "${rangeText(units, range)} ${distanceUnit(units)}")
            Fact(R.string.cost, (costPerMile(list)?.let { "$" + fixed(it / units.distance(1.0), 2) } ?: "---") + " / ${distanceUnit(units)}")
            Row(Modifier.padding(vertical = 12.dp), Arrangement.spacedBy(Sizes.GAP)) {
                Key(stringResource(R.string.fuel_add), weight = 1.5f, lit = true) { vm.open(Screen.FuelEntry(0)) }
                Key(stringResource(R.string.monthly)) { vm.open(Screen.Months) }
            }
            if (list.isNotEmpty()) Press(stringResource(R.string.stations), Modifier.padding(bottom = 12.dp)) { vm.open(Screen.Stations) }
            if (list.isEmpty()) Text(stringResource(R.string.fuel_none), color = Quiet, fontSize = 24.dots)
        }
        items(list.indices.reversed().toList(), key = { list[it].id }) { i ->
            val fill = list[i]
            Row(
                Modifier.fillMaxWidth().clickable { vm.open(Screen.FuelEntry(fill.id)) }.padding(vertical = 12.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(day(fill.timestamp), fontSize = 24.dots)
                    if (fill.totalCost > 0) Text("$" + fixed(fill.totalCost, 2), color = Quiet, fontSize = 24.dots)
                    Text("${fixed(units.fuel(fill.gallons), 2)} ${fuelUnit(units)}", color = Quiet, fontSize = 24.dots)
                    price(units, fill)?.let { Text(it, color = Quiet, fontSize = 24.dots) }
                    if (fill.stationNote.isNotBlank()) Text(fill.stationNote, color = Quiet, fontSize = 24.dots, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (fill.isFullTank) Text(economyText(units, each[i]), style = Digits, fontSize = 40.dots)
                else Text(stringResource(R.string.fuel_partial), color = Quiet, fontSize = 24.dots)
            }
            HorizontalDivider(thickness = 2.dp)
        }
    }
}

private fun price(units: Units, fill: FuelRecord) =
    if (fill.totalCost > 0 && fill.gallons > 0) "$${fixed(fill.totalCost / units.fuel(fill.gallons), 3)} / ${fuelUnit(units)}" else null

@Composable
fun MonthsPage(vm: MainViewModel) = Page(stringResource(R.string.monthly), vm) {
    val fills by vm.fuel.collectAsStateWithLifecycle()
    val units = vm.settings.collectAsStateWithLifecycle().value.units
    val list = fills ?: return@Page
    val months = remember(list) { months(list, ZoneId.systemDefault()) }
    val locale = LocalConfiguration.current.locales[0]
    if (months.isEmpty()) Text(stringResource(R.string.fuel_none), color = Quiet, fontSize = 24.dots)
    LazyColumn(Modifier.fillMaxSize()) {
        items(months, key = { it.month.toString() }) { m ->
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(m.month.format(DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMM"), locale)), fontSize = 24.dots)
                    Text("${fixed(units.fuel(m.gallons), 1)} ${fuelUnit(units)}", color = Quiet, fontSize = 24.dots)
                    if (m.unpriced > 0) Text(pluralStringResource(R.plurals.unpriced, m.unpriced, m.unpriced), color = Quiet, fontSize = 24.dots)
                }
                Text(if (m.cost > 0) "$" + fixed(m.cost, 2) else "---", style = Digits, fontSize = 40.dots)
            }
            HorizontalDivider(thickness = 2.dp)
        }
    }
}

@Composable
fun StationsPage(vm: MainViewModel) = Page(stringResource(R.string.stations), vm) {
    val fills by vm.fuel.collectAsStateWithLifecycle()
    val units = vm.settings.collectAsStateWithLifecycle().value.units
    val list = fills ?: return@Page
    val stations = remember(list) { stations(list.map { it.stationNote to it }, Clock.now()) }
    Text(stringResource(if (stations.isEmpty()) R.string.stations_none else R.string.stations_about), color = Quiet, fontSize = 24.dots)
    LazyColumn(Modifier.fillMaxSize()) {
        items(stations, key = { it.name.lowercase() }) { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.name, fontSize = 24.dots, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(day(s.at), color = Quiet, fontSize = 24.dots)
                    // What it would save or cost to go there instead of to the cheapest.
                    val more = (s.price - stations.first().price) / units.fuel(1.0)
                    if (more >= 0.0005) Text("+$" + fixed(more, 3), color = Quiet, fontSize = 24.dots)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("$" + fixed(s.price / units.fuel(1.0), 3), style = Digits, fontSize = 40.dots)
                    Text("/ ${fuelUnit(units)}", color = Quiet, fontSize = 24.dots)
                }
            }
            HorizontalDivider(thickness = 2.dp)
        }
    }
}

/** From the outside of the keypad's frame to its keys. */
private val FRAME = 11.dp

private enum class Field(val label: Int, val whole: Int, val decimals: Int) {
    ODOMETER(R.string.odometer, 6, 1), FUEL(R.string.fuel_amount, 3, 3), TOTAL(R.string.fuel_total, 4, 2),
}

@Composable
fun FuelEntryPage(vm: MainViewModel, id: Long) {
    val fills by vm.fuel.collectAsStateWithLifecycle()
    val list = fills ?: return
    val old = remember(id) { list.find { it.id == id } }
    val units = vm.settings.collectAsStateWithLifecycle().value.units
    val live by vm.live.collectAsStateWithLifecycle()
    val driving = live.driving(rememberNow())

    fun shown(v: Double, decimals: Int) = fixed(v, decimals).let { if ('.' in it) it.trimEnd('0').trimEnd('.') else it }
    var odometer by rememberSaveable(id) { mutableStateOf(old?.let { shown(units.distance(it.odometerMi), 1) } ?: "") }
    var fuel by rememberSaveable(id) { mutableStateOf(old?.let { shown(units.fuel(it.gallons), 3) } ?: "") }
    var total by rememberSaveable(id) { mutableStateOf(old?.totalCost?.takeIf { it > 0 }?.let { fixed(it, 2) } ?: "") }
    var full by rememberSaveable(id) { mutableStateOf(old?.isFullTank ?: true) }
    var time by rememberSaveable(id) { mutableLongStateOf(old?.timestamp ?: Clock.now()) }
    var station by rememberSaveable(id) { mutableStateOf(old?.stationNote ?: "") }
    var naming by remember { mutableStateOf(false) }
    val car by vm.car.collectAsStateWithLifecycle()
    var field by rememberSaveable(id) { mutableStateOf(Field.ODOMETER) }
    var asking by remember { mutableStateOf<Set<Doubt>>(emptySet()) }
    var deleting by remember { mutableStateOf(false) }
    val expected by produceState<Double?>(null, time) { value = vm.expectedOdometer(time) }

    fun text(f: Field) = when (f) { Field.ODOMETER -> odometer; Field.FUEL -> fuel; Field.TOTAL -> total }
    fun write(f: Field, t: String) = when (f) { Field.ODOMETER -> odometer = t; Field.FUEL -> fuel = t; Field.TOTAL -> total = t }

    val miles = odometer.toDoubleOrNull()?.let { it / units.distance(1.0) } ?: 0.0
    val gallons = fuel.toDoubleOrNull()?.let { it / units.fuel(1.0) } ?: 0.0
    val record = FuelRecord(id, timestamp = time, gallons = gallons, totalCost = total.toDoubleOrNull() ?: 0.0, odometerMi = miles, isFullTank = full, stationNote = station.trim())
    val ready = miles > 0 && gallons > 0
    // As the list would be with this one saved.
    val after = (list.filter { it.id != id } + record).sortedWith(compareBy({ it.timestamp }, { if (it === record && id == 0L) Long.MAX_VALUE else it.id }))
    val at = after.indexOfFirst { it === record }
    var saved by remember { mutableStateOf(false) }
    val beep = LocalBeep.current
    fun save() {
        if (saved) return
        saved = true
        beep(Beep.CONFIRM)
        vm.saveFuel(record)
        vm.back()
    }

    val fields = @Composable { modifier: Modifier ->
        Column(modifier.verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.fuel_new), Modifier.weight(1f), fontSize = 32.dots, maxLines = 1)
                if (old != null) TextKey({ deleting = true }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error, fontSize = 24.dots) }
                TextKey(vm::back) { Text(stringResource(R.string.cancel), fontSize = 24.dots) }
            }
            for (f in Field.entries) {
                val hint = if (f == Field.ODOMETER) expected?.let { stringResource(R.string.expected, fixed(units.distance(it), 0)) } else null
                val unit = when (f) { Field.ODOMETER -> distanceUnit(units); Field.FUEL -> fuelUnit(units); Field.TOTAL -> "$" }
                Line(f, text(f), hint, unit, f == field) { field = f }
            }
            Text(price(units, record) ?: "", Modifier.fillMaxWidth().padding(horizontal = 8.dp), color = Quiet, fontSize = 24.dots, textAlign = TextAlign.End)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(12.dp)) {
                Key(stringResource(if (full) R.string.fuel_full else R.string.fuel_partial), lit = full, height = 60.dp) { full = !full }
                val context = LocalContext.current
                Key(DateFormat.getDateInstance(DateFormat.SHORT).format(Date(time)), stringResource(R.string.date), weight = 1.4f, height = 60.dp) {
                    pickDate(context, time) { time = it }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Key(station.ifBlank { stringResource(R.string.station) }, stringResource(R.string.station), height = 60.dp, enabled = !driving) { naming = true }
            }
        }
    }
    // One frame around all keys, which are too close together for shadows.
    val keypad = @Composable { outer: Modifier ->
        val modifier = outer.border(LINE, Ink).padding(FRAME)
        if (driving) Box(modifier, contentAlignment = Alignment.Center) { Text(stringResource(R.string.fuel_locked), fontSize = 32.dots, lineHeight = 36.sp) }
        else Row(modifier, Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(3f), Arrangement.spacedBy(8.dp)) {
                for (row in listOf("123", "456", "789", ".0<")) Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                    for (k in row) {
                        if (k == '<') Key("←", stringResource(R.string.backspace), height = null, raised = false) { write(field, text(field).dropLast(1)) }
                        else Key(k.toString(), height = null, raised = false) { write(field, typed(text(field), k, field.whole, field.decimals)) }
                    }
                }
            }
            Column(Modifier.weight(1.25f), Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f)) {
                    Key(stringResource(R.string.next_field), height = null, raised = false) { field = Field.entries[(field.ordinal + 1) % Field.entries.size] }
                }
                Row(Modifier.weight(1f)) {
                    Key(stringResource(R.string.save), lit = true, enabled = ready, height = null, raised = false) {
                        val d = doubts(after, at, record.totalCost, car.tankCapacityGal)
                        if (d.isEmpty()) save() else asking = d
                    }
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp, vertical = 6.dp)) {
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize(), Arrangement.spacedBy(16.dp)) {
            fields(Modifier.weight(1f).fillMaxHeight())
            keypad(Modifier.weight(1f).fillMaxHeight())
        } else Column(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp)) {
            fields(Modifier.weight(1f).fillMaxWidth())
            keypad(Modifier.fillMaxWidth().height(Sizes.KEY * 4 + 24.dp + FRAME * 2))
        }
    }

    if (naming && !driving) Ask(
        onDismissRequest = { naming = false },
        title = { Text(stringResource(R.string.station), fontSize = 32.dots) },
        text = { OutlinedTextField(station, { station = it }, Modifier.fillMaxWidth(), textStyle = LocalTextStyle.current.copy(fontSize = 24.dots), singleLine = true, shape = RectangleShape) },
        confirmButton = { TextKey({ naming = false }) { Text(stringResource(R.string.save), fontSize = 24.dots) } },
    )
    if (asking.isNotEmpty()) Ask(
        onDismissRequest = { asking = emptySet() },
        title = { Text(stringResource(R.string.check), fontSize = 32.dots) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
                for (d in asking) Text(
                    when (d) {
                        Doubt.ODOMETER -> stringResource(R.string.doubt_odometer)
                        Doubt.GALLONS -> stringResource(R.string.doubt_gallons)
                        Doubt.PRICE -> stringResource(R.string.doubt_price)
                        Doubt.MPG -> stringResource(R.string.doubt_mpg, mpgOfEach(after)[at]?.let(::oneDecimal) ?: "?")
                    },
                    fontSize = 24.dots,
                )
            }
        },
        confirmButton = { TextKey({ asking = emptySet(); save() }) { Text(stringResource(R.string.save_anyway), fontSize = 24.dots) } },
        dismissButton = { TextKey({ asking = emptySet() }) { Text(stringResource(R.string.fix), fontSize = 24.dots) } },
    )
    if (deleting) Ask(
        onDismissRequest = { deleting = false },
        title = { Text(stringResource(R.string.fuel_delete_question), fontSize = 32.dots) },
        text = { Text(stringResource(R.string.fuel_delete_explain), fontSize = 24.dots) },
        confirmButton = {
            TextKey({ deleting = false; vm.deleteFuel(id); vm.back() }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error, fontSize = 24.dots) }
        },
        dismissButton = { TextKey({ deleting = false }) { Text(stringResource(R.string.cancel), fontSize = 24.dots) } },
    )
}

@Composable
private fun Line(field: Field, text: String, hint: String?, unit: String, chosen: Boolean, choose: () -> Unit) {
    val ink = if (chosen) Paper else Ink
    Row(
        Modifier.fillMaxWidth().background(if (chosen) Ink else Paper).clickable(onClick = choose).height(52.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(field.label), Modifier.weight(1f), ink, fontSize = 24.dots, maxLines = 1)
        if (text.isEmpty() && hint != null) Text(hint, color = ink, fontSize = 24.dots, maxLines = 1)
        else Text(text.ifEmpty { "–" }, color = ink, style = Digits, fontSize = 38.dots, maxLines = 1)
        Text(unit, Modifier.padding(start = 8.dp), ink, fontSize = 24.dots)
    }
}
