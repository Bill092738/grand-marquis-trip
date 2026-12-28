package io.github.bill092738.tripcomputer.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bill092738.tripcomputer.App
import io.github.bill092738.tripcomputer.MainActivity
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.data.Backup
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TYPE = "application/octet-stream"

private fun name() = "grand-marquis-${SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())}.db"

/** Emptied each time: a copy of all tracks is not to be left lying around. */
private fun folder(context: Context) = File(context.cacheDir, "backup").apply { deleteRecursively(); mkdirs() }

private const val RESET_HOLD_MS = 5000L

/** What replaces everything in the app. */
private sealed interface Change {
    data class Restore(val file: File, val contents: Backup.Contents) : Change
    data object Undo : Change
    data object Reset : Change
}

@Composable
fun BackupPage(vm: MainViewModel) = Page(stringResource(R.string.backup), vm) {
    val context = LocalContext.current
    val app = context.applicationContext as App
    val live by vm.live.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    /** What the dialog asks about. */
    var asking by remember { mutableStateOf<Change?>(null) }

    fun run(work: suspend () -> Int?) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            message = try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Backup", "failed", e)
                R.string.backup_failed
            } finally {
                busy = false
            }
        }
    }

    suspend fun copyOut(to: Uri) = withContext(Dispatchers.IO) {
        val file = File(folder(context), name())
        try {
            Backup.write(context, app.db, file)
            // "wt": a file that is there already is replaced, not only written over.
            val out = context.contentResolver.openOutputStream(to, "wt") ?: throw IOException("No file")
            out.use { o -> file.inputStream().use { it.copyTo(o) } }
        } finally {
            file.delete()
        }
    }

    suspend fun send() {
        val file = File(folder(context), name())
        Backup.write(context, app.db, file)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).setType(TYPE).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(intent, null))
    }

    suspend fun copyIn(from: Uri): Change.Restore? = withContext(Dispatchers.IO) {
        val file = File(folder(context), "restore.db")
        val input = context.contentResolver.openInputStream(from) ?: throw IOException("No file")
        input.use { i -> file.outputStream().use { i.copyTo(it) } }
        Backup.read(context, file)?.let { Change.Restore(file, it) }
    }

    fun restart() {
        context.startActivity(Intent.makeRestartActivityTask(android.content.ComponentName(context, MainActivity::class.java)))
        Runtime.getRuntime().exit(0)
    }

    val save = rememberLauncherForActivityResult(CreateDocument(TYPE)) { uri ->
        if (uri != null) run { copyOut(uri); R.string.backup_saved }
    }
    val pick = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) run {
            asking = copyIn(uri)
            if (asking == null) R.string.restore_bad else null
        }
    }
    fun ask(open: () -> Unit) {
        message = null
        try { open() } catch (_: ActivityNotFoundException) { message = R.string.backup_failed }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(Sizes.GAP)) {
        Text(stringResource(R.string.backup_why), color = Quiet, fontSize = 24.sp)
        Row(Modifier.fillMaxWidth()) { Key(stringResource(R.string.backup_save), lit = true, enabled = !busy) { ask { save.launch(name()) } } }
        Row(Modifier.fillMaxWidth()) { Key(stringResource(R.string.backup_share), enabled = !busy) { run { send(); null } } }
        val recording = live.trip != null
        Row(Modifier.fillMaxWidth()) { Key(stringResource(R.string.restore), enabled = !busy && !recording) { ask { pick.launch(arrayOf("*/*")) } } }
        if (Backup.canUndo(context)) Row(Modifier.fillMaxWidth()) {
            Key(stringResource(R.string.restore_undo), enabled = !busy && !recording) { asking = Change.Undo }
        }
        // Like the button in a car that takes a pin: at the very end, held long, and asked again.
        Row(Modifier.fillMaxWidth()) {
            Key(stringResource(R.string.reset), enabled = !busy && !recording, hold = { message = null; asking = Change.Reset }, holdMs = RESET_HOLD_MS) { message = R.string.reset_hold }
        }
        val text = message ?: if (recording) R.string.restore_recording else null
        if (text != null) Text(stringResource(text), fontSize = 24.sp)
    }

    val change = asking
    if (change != null) AlertDialog(
        onDismissRequest = { asking = null },
        title = {
            val title = when (change) { is Change.Restore -> R.string.restore_question; Change.Undo -> R.string.restore_undo; Change.Reset -> R.string.reset_question }
            Text(stringResource(title), fontSize = 28.sp)
        },
        text = {
            val text = when (change) {
                is Change.Restore -> stringResource(R.string.restore_explain, change.contents.trips, change.contents.fills)
                Change.Undo -> stringResource(R.string.undo_explain)
                Change.Reset -> stringResource(R.string.reset_explain)
            }
            Text(text, fontSize = 24.sp)
        },
        confirmButton = {
            TextButton({
                asking = null
                run {
                    if (vm.live.value.trip != null) return@run R.string.restore_recording
                    when (change) {
                        is Change.Restore -> Backup.stage(context, app.db, change.file)
                        Change.Undo -> Backup.stageUndo(context, app.db)
                        Change.Reset -> Backup.stageEmpty(context, app.db)
                    }
                    folder(context)
                    restart()
                    null
                }
            }) { Text(stringResource(if (change == Change.Reset) R.string.reset_do else R.string.restore_do), color = MaterialTheme.colorScheme.error, fontSize = 24.sp) }
        },
        dismissButton = { TextButton({ asking = null }) { Text(stringResource(R.string.cancel), fontSize = 24.sp) } },
    )
}
