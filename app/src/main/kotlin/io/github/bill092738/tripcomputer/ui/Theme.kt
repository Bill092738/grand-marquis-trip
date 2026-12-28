package io.github.bill092738.tripcomputer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import io.github.bill092738.tripcomputer.R
import kotlin.math.roundToInt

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

/** The border of the display above the second speed limit. */
internal val RedAtNight = Color(0xFFFF3B30)
internal val RedByDay = Color(0xFFB3150B)
val Red @Composable get() = if (MaterialTheme.colorScheme.background == Dark.background) RedAtNight else RedByDay

/**
 * The app's own, drawn dot by dot on a grid of 12 to the em (tools/dots.py). The font chosen for the
 * phone may have thin strokes, or be too wide for the layout.
 */
val DotFont = FontFamily(Font(R.font.dots))

/**
 * About this size, but so that every dot is a whole and even number of pixels. Otherwise strokes come
 * out uneven, and half a dot, by which Chinese is bolder, blurred.
 */
val Int.dots: TextUnit
    @Composable get() {
        val size = if (LocalParked.current) this * PARKED else toFloat()
        return with(LocalDensity.current) { evenDots(size.sp.toPx()).toSp() }
    }

/** Pages that are only read standing, the phone perhaps in the hand: smaller type, more of it, and air between the lines. */
val LocalParked = staticCompositionLocalOf { false }
internal const val PARKED = 0.75f

/** The type of a page for a parked car. The display and what is used on the way or at the pump keep theirs. */
@Composable
fun Parked(content: @Composable () -> Unit) = CompositionLocalProvider(LocalParked provides true) {
    MaterialTheme(MaterialTheme.colorScheme, typography = Dense, content = content)
}

internal fun evenDots(px: Float): Float = (px / 24).roundToInt().coerceAtLeast(1) * 24f

private val Dense = Typography(fontFamily = DotFont).run {
    copy(
        headlineSmall = headlineSmall.copy(lineHeight = 32.sp),
        bodyLarge = bodyLarge.copy(lineHeight = 24.sp),
        bodyMedium = bodyMedium.copy(lineHeight = 24.sp),
        labelLarge = labelLarge.copy(lineHeight = 24.sp),
    )
}

/** Lines further apart, as text is larger here than Material expects. */
private val Roomy = Typography(fontFamily = DotFont).run {
    copy(
        headlineSmall = headlineSmall.copy(lineHeight = 40.sp),
        bodyLarge = bodyLarge.copy(lineHeight = 32.sp),
        bodyMedium = bodyMedium.copy(lineHeight = 32.sp),
        labelLarge = labelLarge.copy(lineHeight = 32.sp),
    )
}

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) = MaterialTheme(if (dark) Dark else Light, typography = Roomy) {
    // A small font chosen for the phone in the hand is not for the phone on the dashboard.
    val phone = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(phone.density, phone.fontScale.coerceIn(1f, 1.3f)), content)
}
