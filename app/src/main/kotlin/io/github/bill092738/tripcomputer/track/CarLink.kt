package io.github.bill092738.tripcomputer.track

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.IntentCompat
import androidx.core.content.edit
import io.github.bill092738.tripcomputer.App
import io.github.bill092738.tripcomputer.core.Auto
import io.github.bill092738.tripcomputer.core.Clock
import io.github.bill092738.tripcomputer.ui.driving
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Starts and ends trips with the car's Bluetooth. What it knows survives a killed process. */
class CarLink(private val app: App, private val graceMs: Long = Auto.GRACE_MS) {
    private val store = app.getSharedPreferences("auto", Context.MODE_PRIVATE)
    private val lock = Mutex()
    private var watching: Job? = null

    private var auto: Auto
        get() = Auto(store.getBoolean("byCar", false), store.getLong("leftAt", 0).takeIf { it > 0 })
        set(a) = store.edit { putBoolean("byCar", a.byCar); putLong("leftAt", a.leftAt ?: 0) }

    /** Someone pressed Start: this trip is theirs. */
    fun startedByHand() { auto = Auto() }

    private suspend fun recording() = app.tracker.live.value.trip != null || app.tracker.hasUnfinished()

    suspend fun connected() = lock.withLock {
        val (next, act) = auto.connected(recording())
        auto = next
        // One left by a killed process is only taken up again.
        if (act == Auto.Do.START || app.tracker.live.value.trip == null) TripService.start(app)
    }

    suspend fun disconnected() = lock.withLock {
        app.tracker.mark()
        auto = auto.disconnected(recording(), Clock.now())
        watch()
    }

    /** Waits for the car to come back, or else ends the trip. Does nothing if the car has not gone. */
    fun watch() {
        if (auto.leftAt == null || watching?.isActive == true) return
        watching = app.scope.launch {
            while (true) {
                delay(minOf(graceMs, 2_000))
                val go = lock.withLock {
                    val now = Clock.now()
                    val left = auto.leftAt
                    val (next, act) = auto.check(recording(), app.tracker.live.value.driving(now), now, graceMs)
                    if (next != auto) auto = next
                    if (next.leftAt != null && next.leftAt != left) app.tracker.mark()
                    // The trip was over when the car was switched off, not only now.
                    if (act == Auto.Do.END) app.startService(TripService.intent(app, TripService.STOP).putExtra(TripService.AT, left))
                    next.leftAt != null
                }
                if (!go) break
            }
        }
    }
}

/** Android reports every Bluetooth device that comes or goes; only the car chosen in the settings matters. */
class CarReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val there = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> true
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> false
            else -> return
        }
        // Some radios have a second, low energy link, which comes and goes by itself.
        if (Build.VERSION.SDK_INT >= 33 && intent.getIntExtra(BluetoothDevice.EXTRA_TRANSPORT, BluetoothDevice.TRANSPORT_AUTO) == BluetoothDevice.TRANSPORT_LE) return
        val address = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)?.address ?: return
        val app = context.applicationContext as App
        val pending = goAsync()
        app.scope.launch {
            try {
                val s = app.settings.settings.first()
                if (s.autoRecord && s.carAddress == address) if (there) app.carLink.connected() else app.carLink.disconnected()
            } catch (e: IllegalStateException) {
                // Android did not allow the service to start from the background.
                Log.e("CarReceiver", "cannot follow the car", e)
            } finally {
                pending.finish()
            }
        }
    }
}
