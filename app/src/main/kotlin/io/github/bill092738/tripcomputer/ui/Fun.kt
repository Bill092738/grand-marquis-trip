package io.github.bill092738.tripcomputer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.bill092738.tripcomputer.R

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

@Composable
fun ReceiptPage(vm: MainViewModel) = Page(stringResource(R.string.receipt), vm) { NotYet() }

@Composable
fun SprintPage(vm: MainViewModel) = Page(stringResource(R.string.sprint), vm) { NotYet() }

@Composable
private fun NotYet() = Text(stringResource(R.string.not_yet), color = Quiet, fontSize = 24.dots)
