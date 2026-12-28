package io.github.bill092738.tripcomputer.ui

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.Bitmap
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.bill092738.tripcomputer.App
import io.github.bill092738.tripcomputer.core.CarInfo
import io.github.bill092738.tripcomputer.core.EPA_MPG
import io.github.bill092738.tripcomputer.core.Milestones
import io.github.bill092738.tripcomputer.core.TripRow
import io.github.bill092738.tripcomputer.core.averageMpg
import io.github.bill092738.tripcomputer.core.due
import io.github.bill092738.tripcomputer.core.gallonsLeft
import io.github.bill092738.tripcomputer.core.writeCsv
import io.github.bill092738.tripcomputer.core.writeGpx
import io.github.bill092738.tripcomputer.data.DEFAULT_CAR
import io.github.bill092738.tripcomputer.data.DEFAULT_VEHICLE
import io.github.bill092738.tripcomputer.data.FuelRecord
import io.github.bill092738.tripcomputer.data.MaintenanceItem
import io.github.bill092738.tripcomputer.data.Memory
import io.github.bill092738.tripcomputer.data.Purpose
import io.github.bill092738.tripcomputer.data.Settings
import io.github.bill092738.tripcomputer.data.TrackPoint
import io.github.bill092738.tripcomputer.data.Trip
import io.github.bill092738.tripcomputer.track.TripService
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What recording needs from the phone, as far as an app can see. */
data class Setup(
    val location: Boolean = false,
    val notifications: Boolean = false,
    val background: Boolean = false,
    val battery: Boolean = false,
) {
    val complete get() = location && notifications && background && battery
}

/** An estimate. [assumed]: by the EPA's figure, as there is no average yet. */
data class Range(val miles: Double, val assumed: Boolean)

sealed interface Screen {
    data object Dashboard : Screen
    data object History : Screen
    data class Detail(val id: Long) : Screen
    data object Settings : Screen
    data object Fuel : Screen
    /** [id] 0 is a new one. */
    data class FuelEntry(val id: Long) : Screen
    data object SetupList : Screen
    data object Months : Screen
    data object Backup : Screen
    data object Fun : Screen
    data object Receipt : Screen
    data object Sprint : Screen
    data object Upkeep : Screen
    /** [id] 0 is a new one, made from [preset] if there is one. */
    data class UpkeepEntry(val id: Long, val preset: Preset?) : Screen
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    val tracker = app.tracker
    val live = tracker.live
    val tooFast = app.coPilot.tooFast
    val settings = app.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    /** Null while loading. */
    val trips = app.db.trips().finished().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val memories = app.db.trips().memories().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    /** Null while loading. */
    val fuel = app.db.fuel().all().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val car = app.db.fuel().vehicle(DEFAULT_VEHICLE).map { it ?: DEFAULT_CAR }.stateIn(viewModelScope, SharingStarted.Eagerly, DEFAULT_CAR)

    /** Null before the first full tank. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val range = fuel.flatMapLatest { fills ->
        val last = fills?.lastOrNull() ?: return@flatMapLatest flowOf(null)
        val average = averageMpg(fills)
        val mpg = average ?: EPA_MPG
        combine(app.db.fuel().milesSince(last.timestamp), car) { miles, car ->
            gallonsLeft(fills, miles, car.tankCapacityGal, mpg)?.let { Range(it * mpg, average == null) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Where the odometer should be by now. Null before the first fill-up. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val odometer = fuel.flatMapLatest { fills ->
        val last = fills?.lastOrNull() ?: return@flatMapLatest flowOf(null)
        app.db.fuel().milesSince(last.timestamp).map { last.odometerMi + it }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** What is to be done to the car, the most urgent first. Null while loading. */
    val upkeep = combine(app.db.upkeep().all(), odometer) { items, odometer ->
        val zone = ZoneId.systemDefault()
        items.map { it to due(it, odometer, LocalDate.now(zone), zone) }.sortedBy { it.second.urgency }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun saveUpkeep(item: MaintenanceItem) { viewModelScope.launch { app.db.upkeep().save(item) } }
    fun deleteUpkeep(id: Long) { viewModelScope.launch { app.db.upkeep().delete(id) } }
    val setup = MutableStateFlow(readSetup())
    val screen = MutableStateFlow<Screen>(if (setup.value.location) Screen.Dashboard else Screen.SetupList)

    fun open(to: Screen) { screen.value = to }

    fun back() {
        screen.value = when (screen.value) {
            is Screen.Detail -> Screen.History
            is Screen.FuelEntry, Screen.Months -> Screen.Fuel
            Screen.Backup, Screen.Fun -> Screen.Settings
            is Screen.UpkeepEntry -> Screen.Upkeep
            Screen.Receipt, Screen.Sprint -> Screen.Fun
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
    fun saveFuel(r: FuelRecord) { viewModelScope.launch { app.db.fuel().save(r) } }
    fun deleteFuel(id: Long) { viewModelScope.launch { app.db.fuel().delete(id) } }

    /** Where the odometer should be by now, going by the last fill-up before [time] and the trips since. */
    suspend fun expectedOdometer(time: Long): Double? {
        val last = app.db.fuel().all().first().lastOrNull { it.timestamp < time } ?: return null
        return last.odometerMi + app.db.fuel().milesSince(last.timestamp).first()
    }

    fun setTank(gallons: Double) { viewModelScope.launch { app.db.fuel().setTank(gallons) } }
    fun save(s: Settings) { viewModelScope.launch { app.settings.save(s) } }
    fun describe(id: Long, note: String, purpose: Purpose) { viewModelScope.launch { app.db.trips().describe(id, note, purpose) } }
    fun delete(id: Long) { viewModelScope.launch { app.db.trips().delete(id) } }

    suspend fun points(tripId: Long): List<TrackPoint> = app.db.trips().points(tripId)

    /** The track of [trip] to other apps. */
    fun shareGpx(context: Context, trip: Trip) = share(context, "trip-${fileTime(trip.startTime)}.gpx", "application/gpx+xml") {
        writeGpx(trip.note.ifBlank { fileTime(trip.startTime) }, points(trip.id), it)
    }

    /** A table of all trips to other apps. */
    fun shareCsv(context: Context) = share(context, "trips-${fileTime(System.currentTimeMillis())}.csv", "text/csv") {
        val rows = app.db.trips().finished().first().map { t ->
            TripRow(t.startTime, t.endTime ?: t.startTime, t.distanceMi, t.durationMs(0), t.movingMs, t.avgSpeedMph, t.maxSpeedMph, t.purpose.name, t.note)
        }
        writeCsv(rows, settings.value.units, ZoneId.systemDefault(), it)
    }

    fun setCar(info: CarInfo) { viewModelScope.launch { app.db.fuel().setCar(info) } }

    fun sharePicture(context: Context, picture: Bitmap, trip: Trip) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    File(outbox(context), "receipt-${fileTime(trip.startTime)}.png").also { f -> f.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                }
                context.share(file, "image/png")
            } catch (e: IOException) {
                Log.e("Share", "receipt not written", e)
            }
        }
    }

    /** As at the second mark, with the journey as it is. */
    fun listenToMile() {
        viewModelScope.launch {
            val journey = memories.value.find { it.id == Memory.JOURNEY } ?: Memory(Memory.JOURNEY)
            val mark = 2 * Milestones.every(settings.value.units)
            app.mileVoice.tell(mark, journey.copy(durationMs = 38 * 60_000L))
        }
    }

    private fun fileTime(ms: Long) = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(ms))

    private fun share(context: Context, name: String, type: String, write: suspend (Appendable) -> Unit) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) { File(outbox(context), name).also { f -> f.bufferedWriter().use { write(it) } } }
                context.share(file, type)
            } catch (e: IOException) {
                Log.e("Share", "$name not written", e)
            }
        }
    }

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
