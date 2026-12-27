package io.github.bill092738.tripcomputer

import android.app.Application
import androidx.room.Room
import io.github.bill092738.tripcomputer.data.Db
import io.github.bill092738.tripcomputer.data.SettingsStore
import io.github.bill092738.tripcomputer.track.Tracker
import io.github.bill092738.tripcomputer.track.TripService

/** Everything that lives as long as the process, wired by hand. */
class App : Application() {
    val db by lazy { Room.databaseBuilder(this, Db::class.java, "trips.db").build() }
    val tracker by lazy { Tracker(db.trips()) }
    val settings by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        TripService.createChannel(this)
    }
}
