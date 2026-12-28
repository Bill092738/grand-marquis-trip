package io.github.bill092738.tripcomputer.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Every cell takes the ink or the paper color, whichever its content is nearer to, with a gap of [gap] pixels to the next. */
private const val DOTS = """
uniform shader content;
uniform float cell;
uniform float gap;
layout(color) uniform half4 ink;
layout(color) uniform half4 paper;

half4 main(float2 p) {
    float2 corner = floor(p / cell) * cell;
    half4 sum = half4(0);
    for (int x = 0; x < 3; x++) {
        for (int y = 0; y < 3; y++) {
            sum += content.eval(corner + (float2(x, y) + 0.5) * cell / 3.0);
        }
    }
    // The last cells may reach past the edge, where there is nothing: that is paper too.
    half4 c = sum / 9.0;
    c += paper * (1.0 - c.a);
    if (distance(c.rgb, ink.rgb) * 0.7 > distance(c.rgb, paper.rgb)) return paper;
    float2 at = p - corner;
    return min(at.x, at.y) < gap ? paper : ink;
}
"""

/** Dots of the large value: coarse enough to be seen as dots. */
val COARSE = 4.dp
/** Dots of all other text. Any coarser and an i turns into an l, and strokes of Chinese run together. */
val FINE = 1.5.dp

/** Shows the content as a black-and-white dot matrix. Before Android 13 it is only black and white. */
@Composable
fun Modifier.lcd(size: Dp = FINE): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val ink = Ink
    val paper = Paper
    val cell = with(LocalDensity.current) { size.toPx().roundToInt().coerceAtLeast(2) }
    // Gaps between fine dots only look like frosted glass.
    val gap = if (size == FINE) 0 else (cell / 8).coerceAtLeast(1)
    val effect = remember(ink, paper, cell) { dots(ink, paper, cell, gap) }
    return graphicsLayer { renderEffect = effect; clip = true }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun dots(ink: Color, paper: Color, cell: Int, gap: Int): androidx.compose.ui.graphics.RenderEffect {
    val shader = RuntimeShader(DOTS)
    shader.setFloatUniform("cell", cell.toFloat())
    shader.setFloatUniform("gap", gap.toFloat())
    shader.setColorUniform("ink", ink.toArgb())
    shader.setColorUniform("paper", paper.toArgb())
    return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
}
