package io.github.bill092738.tripcomputer.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.bill092738.tripcomputer.core.DotPicture
import io.github.bill092738.tripcomputer.core.Place
import io.github.bill092738.tripcomputer.core.drawTrack
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** For files on their way out. Emptied each time: a copy of all tracks is not to be left lying around. */
fun outbox(context: Context) = File(context.cacheDir, "backup").apply { deleteRecursively(); mkdirs() }

/** Offers [file], which lies in the [outbox], to other apps. */
fun Context.share(file: File, type: String) {
    val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
    val intent = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    intent.clipData = ClipData.newRawUri(null, uri)
    startActivity(Intent.createChooser(intent, null))
}

/** One dot of a drawn track; about that of the text beside it. */
private val TRACK_DOT = 3.dp

/** The way the car went, in dots: an empty square where it started, a full one where it stopped. */
@Composable
fun TrackBox(places: List<Place>) = Box(Modifier.fillMaxWidth().height(240.dp).border(LINE, Ink).padding(LINE * 5)) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dot = with(LocalDensity.current) { TRACK_DOT.toPx().roundToInt() }
        val cols = constraints.maxWidth / dot
        val rows = constraints.maxHeight / dot
        val picture by produceState<DotPicture?>(null, places, cols, rows) {
            value = withContext(Dispatchers.Default) { drawTrack(places, cols, rows) }
        }
        val ink = Ink
        val paper = Paper
        Canvas(Modifier.fillMaxSize()) { picture?.let { dots(it, dot.toFloat(), ink, paper) } }
    }
}

private fun DrawScope.dots(p: DotPicture, dot: Float, ink: Color, paper: Color) {
    fun square(at: Int, reach: Int, color: Color) =
        drawRect(color, Offset((at % p.cols - reach) * dot, (at / p.cols - reach) * dot), Size((2 * reach + 1) * dot, (2 * reach + 1) * dot))
    for (i in p.on.indices) if (p.on[i]) square(i, 0, ink)
    square(p.end, 2, ink)
    square(p.start, 2, ink)
    square(p.start, 1, paper)
}
