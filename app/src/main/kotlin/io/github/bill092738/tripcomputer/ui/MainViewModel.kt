package io.github.bill092738.tripcomputer.ui

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Application
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.bill092738.tripcomputer.App
import io.github.bill092738.tripcomputer.data.Purpose
import io.github.bill092738.tripcomputer.data.Settings
import io.github.bill092738.tripcomputer.track.TripService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What recording needs from the phone, as far as an app can see. */
data class Setup(
    val location: Boolean = false,
    val notifications: Boolean = false,
    val background: Boolean = false,
    val battery: Boolean = false,
) {
    val complete get() = location && notifications && background && battery
}

sealed interface Screen {
    data object Dashboard : Screen
    data object History : Screen
    data class Detail(val id: Long) : Screen
    data object Settings : Screen
    data object SetupList : Screen
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    val tracker = app.tracker
    val live = tracker.live
    val settings = app.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    /** Null while loading. */
    val trips = app.db.trips().finished().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val memories = app.db.trips().memories().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val setup = MutableStateFlow(readSetup())
    val screen = MutableStateFlow<Screen>(if (setup.value.location) Screen.Dashboard else Screen.SetupList)

    fun open(to: Screen) { screen.value = to }

    fun back() {
        screen.value = when (screen.value) {
            is Screen.Detail -> Screen.History
            Screen.SetupList -> if (setup.value.complete) Screen.Settings else Screen.Dashboard
            else -> Screen.Dashboard
        }
    }

    fun checkSetup() { setup.value = readSetup() }

    /** Picks up a trip that was cut off. */
    fun goOn() {
        viewModelScope.launch { if (setup.value.location && tracker.hasUnfinished()) TripService.start(app) }
    }

    fun start() {
        if (setup.value.location) TripService.start(app) else open(Screen.SetupList)
    }

    fun pause() = send(TripService.PAUSE)
    fun resume() = send(TripService.RESUME)
    fun stop() = send(TripService.STOP)

    fun clearMemory(id: Int) { viewModelScope.launch { tracker.clearMemory(id) } }
    fun save(s: Settings) { viewModelScope.launch { app.settings.save(s) } }
    fun describe(id: Long, note: String, purpose: Purpose) { viewModelScope.launch { app.db.trips().describe(id, note, purpose) } }
    fun delete(id: Long) { viewModelScope.launch { app.db.trips().delete(id) } }

    private fun send(action: String) { app.startService(TripService.intent(app, action)) }

    private fun readSetup(): Setup {
        fun has(p: String) = ContextCompat.checkSelfPermission(app, p) == PERMISSION_GRANTED
        return Setup(
            location = has(ACCESS_FINE_LOCATION),
            notifications = NotificationManagerCompat.from(app).areNotificationsEnabled(),
            background = has(ACCESS_BACKGROUND_LOCATION),
            battery = app.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(app.packageName),
        )
    }
}
