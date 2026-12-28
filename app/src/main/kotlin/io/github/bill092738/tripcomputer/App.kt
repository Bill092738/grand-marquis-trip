package io.github.bill092738.tripcomputer

import android.annotation.SuppressLint
import android.app.Application
import android.app.LocaleManager
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import android.util.Log
import androidx.core.content.edit
import io.github.bill092738.tripcomputer.core.Fix
import io.github.bill092738.tripcomputer.data.Backup
import io.github.bill092738.tripcomputer.data.Settings
import io.github.bill092738.tripcomputer.data.SettingsStore
import io.github.bill092738.tripcomputer.sound.Buzzer
import io.github.bill092738.tripcomputer.track.CarLink
import io.github.bill092738.tripcomputer.track.CoPilot
import io.github.bill092738.tripcomputer.track.MileVoice
import io.github.bill092738.tripcomputer.track.Tracker
import io.github.bill092738.tripcomputer.track.TripService
import io.github.bill092738.tripcomputer.track.locations
import io.github.bill092738.tripcomputer.widget.TripWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything that lives as long as the process, wired by hand. */
class App : Application() {
    val db by lazy { Backup.open(this) }
    val tracker by lazy { Tracker(db.trips()) }
    val settings by lazy { SettingsStore(this) }
    val buzzer by lazy { Buzzer(this) }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val now by lazy { settings.settings.stateIn(scope, SharingStarted.Eagerly, Settings()) }
    val coPilot by lazy { CoPilot(tracker.live, now, buzzer::play) }
    val carLink by lazy { CarLink(this) }
    val mileVoice by lazy { MileVoice(this, db, now, buzzer::play) }

    /**
     * One subscription for the screen and the service together. GPS stays on while one hands over to
     * the other, and through a page being rebuilt. If Play services fail, it asks again.
     */
    val fixes: Flow<Fix> by lazy {
        @SuppressLint("MissingPermission") // Collected only once it is granted.
        val all = locations(this).retryWhen { e, _ ->
            Log.e("App", "no location", e)
            delay(5000)
            true
        }
        all.shareIn(scope, SharingStarted.WhileSubscribed(5000))
    }

    override fun onCreate() {
        super.onCreate()
        TripService.createChannel(this)
        scope.launch { settings.settings.collect { buzzer.muted = !it.sounds } }
        // In its own time: the database is opened here, and must not hold up the start.
        scope.launch { coPilot.run() }
        scope.launch { mileVoice.run() }
        scope.launch { TripWidget.keepUpToDate(this@App) }
    }

    /** The channel's name is shown in the phone's settings, in the language it was made in. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        TripService.createChannel(this)
        scope.launch { TripWidget.update(this@App) }
    }

    /**
     * English whatever the phone speaks, until another language is chosen. Android 12 and older follow
     * the phone. For an activity to call: before there is one, the change does not reach the screen.
     */
    fun startInEnglish() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val done = getSharedPreferences("language", MODE_PRIVATE)
        if (done.getBoolean("set", false)) return
        done.edit { putBoolean("set", true) }
        getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags("en")
    }
}
