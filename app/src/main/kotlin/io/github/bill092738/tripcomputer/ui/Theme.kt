package io.github.bill092738.tripcomputer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// The blue-green of the fluorescent displays Ford put in these cars, on black.
private val Dark = darkColorScheme(
    primary = Color(0xFF7DE3CF),
    onPrimary = Color(0xFF00201A),
    secondaryContainer = Color(0xFF1F4A42),
    onSecondaryContainer = Color(0xFFD9E3E0),
    background = Color.Black,
    onBackground = Color(0xFFD9E3E0),
    surface = Color.Black,
    onSurface = Color(0xFFD9E3E0),
    surfaceVariant = Color(0xFF15201E),
    onSurfaceVariant = Color(0xFF93A5A1),
    surfaceContainerHigh = Color(0xFF15201E),
    outline = Color(0xFF3B4A47),
    error = Color(0xFFFFB4A0),
    onError = Color(0xFF4A1204),
)

private val Light = lightColorScheme(
    primary = Color(0xFF00594B),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFBFE5DB),
    onSecondaryContainer = Color(0xFF0B1513),
    background = Color.White,
    onBackground = Color(0xFF0B1513),
    surface = Color.White,
    onSurface = Color(0xFF0B1513),
    surfaceVariant = Color(0xFFE6EFEC),
    onSurfaceVariant = Color(0xFF43534F),
    surfaceContainerHigh = Color(0xFFE6EFEC),
    outline = Color(0xFF9CADA9),
    error = Color(0xFFA32A0B),
)

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
