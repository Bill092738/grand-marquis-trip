package io.github.bill092738.tripcomputer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.core.Beep
import io.github.bill092738.tripcomputer.core.Clock
import io.github.bill092738.tripcomputer.core.Sprint
import io.github.bill092738.tripcomputer.core.Units
import java.util.Locale
import kotlinx.coroutines.delay

/** What is only for fun, and only for a parked car. It is kept out of the display and its rotation. */
private enum class Fun(val label: Int, val about: Int, val screen: Screen) {
    RECEIPT(R.string.receipt, R.string.receipt_about, Screen.Receipt),
    SPRINT(R.string.sprint, R.string.sprint_about, Screen.Sprint),
}

/** The way in, at the top of the settings but none of them: a window of its own lying on the page. */
@Composable
fun FunPanel(open: () -> Unit) = Column(
    Modifier.padding(end = DIALOG_SHADOW, bottom = DIALOG_SHADOW + 14.dp).fillMaxWidth().raised(DIALOG_SHADOW).background(Paper).border(LINE, Ink)
        .clickable(role = Role.Button, onClick = ticking(open)),
) {
    Box(Modifier.fillMaxWidth().background(Ink).padding(vertical = 4.dp), Alignment.Center) {
        Text(stringResource(R.string.entertainment), color = Paper, fontSize = 24.dots)
    }
    Text(stringResource(R.string.entertainment_about), Modifier.padding(horizontal = 14.dp, vertical = 10.dp), fontSize = 24.dots)
}

@Composable
fun FunPage(vm: MainViewModel) = Page(stringResource(R.string.entertainment), vm) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(Sizes.GAP)) {
        for (f in Fun.entries) Column(
            Modifier.padding(end = DIALOG_SHADOW).fillMaxWidth().square(lit = false).clickable(role = Role.Button, onClick = ticking { vm.open(f.screen) })
                .heightIn(min = Sizes.KEY).padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(stringResource(f.label), fontSize = 32.dots)
            Text(stringResource(f.about), color = Quiet, fontSize = 24.dots)
        }
    }
}

private fun seconds(ms: Long) = String.format(Locale.getDefault(), "%.1f", ms / 1000.0)

/** Follows the speed by itself: nothing on it has to be touched on the way. */
@Composable
fun SprintPage(vm: MainViewModel) = Page(stringResource(R.string.sprint), vm) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val miles = s.units == Units.MILES
    val best = if (miles) s.best60Ms else s.best100Ms
    fun keep(ms: Long?) = vm.save(if (miles) s.copy(best60Ms = ms) else s.copy(best100Ms = ms))
    val sprint = remember(miles) { Sprint(if (miles) 60.0 else 100 / s.units.speed(1.0)) }
    var state by remember(sprint) { mutableStateOf(sprint.state) }
    val beep = LocalBeep.current
    LaunchedEffect(live.fixAt) {
        val at = live.fixAt ?: return@LaunchedEffect
        val before = state
        val next = sprint.on(live.speedMph, at)
        state = next
        if (next is Sprint.State.Done && before !is Sprint.State.Done) {
            beep(Beep.ARPEGGIO)
            if (best == null || next.ms < best) keep(next.ms)
        }
    }
    // Between two fixes the clock runs on.
    val now by produceState(Clock.now(), state) { while (state is Sprint.State.Running) { value = Clock.now(); delay(100) } }
    val big = when (val st = state) {
        is Sprint.State.Running -> seconds((now - st.since).coerceAtLeast(0))
        is Sprint.State.Done -> seconds(st.ms)
        else -> "0.0"
    }
    val text = when (state) {
        Sprint.State.Stop -> R.string.sprint_stop
        Sprint.State.Ready -> R.string.sprint_ready
        is Sprint.State.Running -> R.string.sprint_running
        is Sprint.State.Done -> R.string.sprint_done
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
        Text(if (miles) "0–60 mph" else "0–100 km/h", color = Quiet, fontSize = 32.dots)
        Row {
            Text(big, Modifier.alignByBaseline(), style = Digits, fontSize = 120.dots, lineHeight = 130.sp)
            Text("s", Modifier.alignByBaseline().padding(start = 10.dp), fontSize = 40.dots)
        }
        Text(stringResource(text), fontSize = 32.dots, lineHeight = 36.sp)
        Fact(R.string.speed, "${speedText(s.units, live.speedNow(rememberNow()))} ${speedUnit(s.units)}")
        Fact(R.string.sprint_best, best?.let { "${seconds(it)} s" } ?: "---")
        Text(stringResource(R.string.sprint_note), Modifier.padding(top = 8.dp), color = Quiet, fontSize = 24.dots)
        if (best != null) TextKey({ keep(null) }) { Text(stringResource(R.string.sprint_clear), color = MaterialTheme.colorScheme.error, fontSize = 24.dots) }
    }
}
