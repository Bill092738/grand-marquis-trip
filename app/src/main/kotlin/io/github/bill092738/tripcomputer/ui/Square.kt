package io.github.bill092738.tripcomputer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import io.github.bill092738.tripcomputer.core.Beep

// Everything that is pressed has square corners and thick lines, like the dots of the text.

val LINE = 3.dp

/** What sounds for a key. Silent unless the app provides it. */
val LocalBeep = staticCompositionLocalOf<(Beep) -> Unit> { {} }

/** [press], with the tick of a key. */
@Composable
fun ticking(press: () -> Unit): () -> Unit {
    val beep = LocalBeep.current
    return { beep(Beep.TICK); press() }
}

private val KEY_SHADOW = 5.dp
private val DIALOG_SHADOW = 10.dp

/** A hard shadow to the lower right, as in an old BIOS: this lies on top. It is drawn outside, and needs that much room there. */
@Composable
private fun Modifier.raised(by: Dp): Modifier {
    val color = MaterialTheme.colorScheme.outline
    return drawBehind {
        val d = by.roundToPx().toFloat()
        drawRect(color, Offset(size.width, d), Size(d, size.height))
        drawRect(color, Offset(d, size.height), Size(size.width - d, d))
    }
}

/** Filled when [lit], otherwise only outlined: on an OLED black is off. What cannot be pressed has no shadow. */
@Composable
fun Modifier.square(lit: Boolean, enabled: Boolean = true, raised: Boolean = true): Modifier {
    val color = if (enabled) Ink else MaterialTheme.colorScheme.outline
    val base = if (enabled && raised) raised(KEY_SHADOW) else this
    return if (lit) base.background(color) else base.border(LINE, color)
}

/** A key as wide as its text. */
@Composable
fun Press(text: String, modifier: Modifier = Modifier, lit: Boolean = false, enabled: Boolean = true, role: Role = Role.Button, press: () -> Unit) = Box(
    modifier.heightIn(min = 60.dp).square(lit, enabled).clickable(enabled, role = role, onClick = ticking(press))
        .semantics { if (role == Role.RadioButton) selected = lit }.padding(horizontal = 16.dp),
    contentAlignment = Alignment.Center,
) { Text(text, color = if (lit) Paper else if (enabled) Ink else MaterialTheme.colorScheme.outline, fontSize = 24.dots) }

@Composable
fun SquareSwitch(on: Boolean, explain: String, change: (Boolean) -> Unit) {
    val beep = LocalBeep.current
    Box(
        Modifier.size(76.dp, 44.dp).border(LINE, Ink).toggleable(on, role = Role.Switch) { beep(Beep.TICK); change(it) }
            .semantics { contentDescription = explain }.padding(8.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.width(28.dp).fillMaxHeight().then(if (on) Modifier.background(Ink) else Modifier.border(LINE, Ink))) }
}

@Composable
fun TextKey(press: () -> Unit, content: @Composable RowScope.() -> Unit) = TextButton(ticking(press), shape = RectangleShape, content = content)

@Composable
fun Ask(
    onDismissRequest: () -> Unit, title: @Composable () -> Unit, text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit, dismissButton: @Composable (() -> Unit)? = null,
) = AlertDialog(
    onDismissRequest, confirmButton, Modifier.padding(end = DIALOG_SHADOW, bottom = DIALOG_SHADOW).raised(DIALOG_SHADOW).border(LINE, Ink), dismissButton,
    title = {
        // The outline and the shadow set it apart; the page behind need not go dark.
        val view = LocalView.current
        SideEffect { (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0f) }
        title()
    },
    text = text,
    shape = RectangleShape, containerColor = Paper, textContentColor = Ink,
)
