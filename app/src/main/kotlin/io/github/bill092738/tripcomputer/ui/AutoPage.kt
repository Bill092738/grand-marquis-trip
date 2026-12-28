package io.github.bill092738.tripcomputer.ui

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bill092738.tripcomputer.R

private data class Paired(val address: String, val name: String)

fun mayUseBluetooth(context: Context) =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || ContextCompat.checkSelfPermission(context, BLUETOOTH_CONNECT) == PERMISSION_GRANTED

/** Null if Bluetooth is off, or there is none. */
@SuppressLint("MissingPermission") // Only called with it.
private fun paired(context: Context): List<Paired>? {
    val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter?.takeIf { it.isEnabled } ?: return null
    return adapter.bondedDevices.orEmpty().map { Paired(it.address, it.alias() ?: it.address) }.sortedBy { it.name }
}

@SuppressLint("MissingPermission")
private fun android.bluetooth.BluetoothDevice.alias(): String? = if (Build.VERSION.SDK_INT >= 30) alias ?: name else name

/** Which Bluetooth device is the car. */
@Composable
fun AutoPage(vm: MainViewModel) = Page(stringResource(R.string.auto), vm) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val setup by vm.setup.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    var allowed by remember { mutableStateOf(mayUseBluetooth(context)) }
    var devices by remember { mutableStateOf(if (allowed) paired(context) else null) }
    fun look() { allowed = mayUseBluetooth(context); devices = if (allowed) paired(context) else null }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { look() }
    val launcher = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        look()
        if (!granted && activity?.shouldShowRequestPermissionRationale(BLUETOOTH_CONNECT) == false) context.openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.auto_about), color = Quiet, fontSize = 24.dots)
        Toggle(R.string.auto_on, s.autoRecord) { vm.save(s.copy(autoRecord = it)) }
        if (!s.autoRecord) return@Column
        if (!allowed) {
            Text(stringResource(R.string.auto_permission), fontSize = 24.dots)
            Press(stringResource(R.string.allow), lit = true) { launcher.launch(BLUETOOTH_CONNECT) }
            return@Column
        }
        // A trip that starts by itself starts in the background, where only this lets it see the GPS.
        if (!setup.background) {
            Text(stringResource(R.string.auto_background), fontSize = 24.dots)
            Press(stringResource(R.string.menu_status), lit = true) { vm.open(Screen.SetupList) }
        }
        val list = devices
        if (list.isNullOrEmpty()) {
            Text(stringResource(if (list == null) R.string.auto_bluetooth_off else R.string.auto_none), fontSize = 24.dots)
            Press(stringResource(R.string.auto_open)) { context.openPhone(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        } else {
            Text(stringResource(R.string.auto_which), color = Quiet, fontSize = 24.dots)
            for (d in list) Press(d.name, Modifier.padding(end = 6.dp), lit = d.address == s.carAddress, role = Role.RadioButton) { vm.save(s.copy(carAddress = d.address)) }
        }
    }
}
