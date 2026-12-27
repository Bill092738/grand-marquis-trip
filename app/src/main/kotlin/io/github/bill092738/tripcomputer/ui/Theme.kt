package io.github.bill092738.tripcomputer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Black and white, like the display.
private val White = Color(0xFFEDF2F4)
private val Black = Color(0xFF0A0C0D)

private val Dark = darkColorScheme(
    primary = White,
    onPrimary = Black,
    secondaryContainer = Color(0xFF4A5053),
    onSecondaryContainer = White,
    background = Color.Black,
    onBackground = White,
    surface = Color.Black,
    onSurface = White,
    surfaceVariant = Color(0xFF1C1F21),
    onSurfaceVariant = Color(0xFF9DA5A9),
    surfaceContainerHigh = Color(0xFF1C1F21),
    outline = Color(0xFF4A5053),
    outlineVariant = Color(0xFF2C3032),
    error = Color(0xFFFFB4A0),
    onError = Color(0xFF4A1204),
)

private val Light = lightColorScheme(
    primary = Black,
    onPrimary = White,
    secondaryContainer = Color(0xFFB4BCBC),
    onSecondaryContainer = Black,
    background = Color(0xFFDDE2E0),
    onBackground = Black,
    surface = Color(0xFFDDE2E0),
    onSurface = Black,
    surfaceVariant = Color(0xFFC9D0CE),
    onSurfaceVariant = Color(0xFF474E50),
    surfaceContainerHigh = Color(0xFFC9D0CE),
    outline = Color(0xFF7E8788),
    outlineVariant = Color(0xFFB4BCBC),
    error = Color(0xFF9A2508),
)

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
