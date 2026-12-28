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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

// Everything that is pressed has square corners and thick lines, like the dots of the text.

val LINE = 3.dp

/** Filled when [lit], otherwise only outlined: on an OLED black is off. */
@Composable
fun Modifier.square(lit: Boolean, enabled: Boolean = true): Modifier {
    val color = if (enabled) Ink else MaterialTheme.colorScheme.outline
    return if (lit) background(color) else border(LINE, color)
}

/** A key as wide as its text. */
@Composable
fun Press(text: String, modifier: Modifier = Modifier, lit: Boolean = false, enabled: Boolean = true, role: Role = Role.Button, press: () -> Unit) = Box(
    modifier.heightIn(min = 60.dp).square(lit, enabled).clickable(enabled, role = role, onClick = press)
        .semantics { if (role == Role.RadioButton) selected = lit }.padding(horizontal = 16.dp),
    contentAlignment = Alignment.Center,
) { Text(text, color = if (lit) Paper else if (enabled) Ink else MaterialTheme.colorScheme.outline, fontSize = 24.dots) }

@Composable
fun SquareSwitch(on: Boolean, explain: String, change: (Boolean) -> Unit) = Box(
    Modifier.size(76.dp, 44.dp).border(LINE, Ink).toggleable(on, role = Role.Switch, onValueChange = change).semantics { contentDescription = explain }.padding(8.dp),
    contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
) { Box(Modifier.width(28.dp).fillMaxHeight().square(lit = on)) }

@Composable
fun TextKey(press: () -> Unit, content: @Composable RowScope.() -> Unit) = TextButton(press, shape = RectangleShape, content = content)

@Composable
fun Ask(
    onDismissRequest: () -> Unit, title: @Composable () -> Unit, text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit, dismissButton: @Composable (() -> Unit)? = null,
) = AlertDialog(
    onDismissRequest, confirmButton, Modifier.border(LINE, Ink), dismissButton, title = title, text = text,
    shape = RectangleShape, containerColor = Paper, textContentColor = Ink,
)
