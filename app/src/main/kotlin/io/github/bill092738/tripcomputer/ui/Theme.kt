package io.github.bill092738.tripcomputer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import io.github.bill092738.tripcomputer.R

// Black and white, like the display.
private val White = Color.White
private val Black = Color.Black

internal val Dark = darkColorScheme(
    primary = White,
    onPrimary = Black,
    secondaryContainer = Color(0xFF4A5053),
    onSecondaryContainer = White,
    background = Color.Black,
    onBackground = White,
    surface = Color.Black,
    onSurface = White,
    surfaceVariant = Color(0xFF1C1F21),
    onSurfaceVariant = Color(0xFFB4BCC0),
    surfaceContainerHigh = Color(0xFF1C1F21),
    outline = Color(0xFF7C8589),
    outlineVariant = Color(0xFF2C3032),
    error = Color(0xFFFFB4A0),
    onError = Color(0xFF4A1204),
)

internal val Light = lightColorScheme(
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
    outline = Color(0xFF525A5C),
    outlineVariant = Color(0xFFB4BCBC),
    error = Color(0xFF9A2508),
)

/** The app's own: the font chosen for the phone may have thin strokes, or be too wide for the layout. */
val Sans = FontFamily(Font(R.font.roboto_regular), Font(R.font.roboto_medium, FontWeight.Medium))

/** Lines further apart, as text is larger here than Material expects. */
private val Roomy = Typography(fontFamily = Sans).run {
    copy(
        bodyLarge = bodyLarge.copy(lineHeight = 30.sp),
        bodyMedium = bodyMedium.copy(lineHeight = 30.sp),
        labelLarge = labelLarge.copy(lineHeight = 30.sp),
    )
}

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) = MaterialTheme(if (dark) Dark else Light, typography = Roomy) {
    // A small font chosen for the phone in the hand is not for the phone on the dashboard.
    val phone = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(phone.density, phone.fontScale.coerceIn(1f, 1.3f)), content)
}
