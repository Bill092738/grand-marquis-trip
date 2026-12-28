package io.github.bill092738.tripcomputer.data

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import io.github.bill092738.tripcomputer.core.CarInfo
import io.github.bill092738.tripcomputer.core.Fill
import io.github.bill092738.tripcomputer.core.Fix
import io.github.bill092738.tripcomputer.core.Job
import io.github.bill092738.tripcomputer.core.Place
import io.github.bill092738.tripcomputer.core.TripMeter
import io.github.bill092738.tripcomputer.core.metersToMiles
import io.github.bill092738.tripcomputer.core.mphToMps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

const val DEFAULT_VEHICLE = 1L

@Entity
data class Vehicle(
    @PrimaryKey val id: Long,
    val name: String,
    val tankCapacityGal: Double,
    val odometerOffset: Double = 0.0,
    // For the receipt. Blank is not printed.
    @ColumnInfo(defaultValue = "") val year: String = "",
    @ColumnInfo(defaultValue = "") val make: String = "",
    @ColumnInfo(defaultValue = "") val model: String = "",
    @ColumnInfo(defaultValue = "") val trim: String = "",
    @ColumnInfo(defaultValue = "") val engine: String = "",
) {
    val info get() = CarInfo(year, make, model, trim, engine)
}

/** 19.0 gallons from 2001 on (docs/SPEC.md 3.3). Can be changed in the settings. */
val DEFAULT_CAR = Vehicle(DEFAULT_VEHICLE, "Grand Marquis", 19.0)

enum class Purpose { PERSONAL, TASK }

/**
 * One trip. While it is being recorded [endTime] is null and the row is written with every fix, so
 * a trip survives the process being killed. Times are epoch milliseconds.
 */
@Entity(
    foreignKeys = [ForeignKey(Vehicle::class, ["id"], ["vehicleId"])],
    indices = [Index("vehicleId"), Index("startTime")],
)
data class Trip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long = DEFAULT_VEHICLE,
    val startTime: Long,
    val endTime: Long? = null,
    val distanceMi: Double = 0.0,
    val maxSpeedMph: Double = 0.0,
    /** Including stops, without pauses. Written when the trip ends. */
    val avgSpeedMph: Double = 0.0,
    val note: String = "",
    val purpose: Purpose = Purpose.PERSONAL,
    val startLat: Double? = null,
    val startLon: Double? = null,
    val endLat: Double? = null,
    val endLon: Double? = null,
    val movingMs: Long = 0,
    val pausedMs: Long = 0,
    /** Set while paused. */
    val pausedAt: Long? = null,
    /** Grows with every pause, so that no line is drawn across one. */
    val segment: Int = 0,
    /** Distance from adding up speed, to check [distanceMi] against. */
    val speedDistanceMi: Double = 0.0,
    /** Null if no height was known, as in trips from before it was kept. */
    val climbM: Double? = null,
    val descentM: Double? = null,
) {
    /** Without pauses. */
    fun durationMs(now: Long): Long =
        ((endTime ?: pausedAt ?: now) - startTime - pausedMs).coerceAtLeast(0)
}

@Entity(
    foreignKeys = [ForeignKey(Trip::class, ["id"], ["tripId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("tripId")],
)
data class TrackPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    override val segment: Int,
    override val timestamp: Long,
    override val lat: Double,
    override val lon: Double,
    val speedMph: Double?,
    val bearing: Float?,
    val accuracyM: Float,
    /** Above the sea, smoothed. Null where it was not known well enough. */
    override val altitudeM: Double? = null,
) : Place

@Entity(
    foreignKeys = [ForeignKey(Vehicle::class, ["id"], ["vehicleId"])],
    indices = [Index("vehicleId")],
)
data class FuelRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long = DEFAULT_VEHICLE,
    override val timestamp: Long,
    override val gallons: Double,
    /** 0 if not noted. */
    override val totalCost: Double,
    override val odometerMi: Double,
    override val isFullTank: Boolean = true,
    val stationNote: String = "",
) : Fill

@Entity(
    foreignKeys = [ForeignKey(Vehicle::class, ["id"], ["vehicleId"])],
    indices = [Index("vehicleId")],
)
data class MaintenanceItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long = DEFAULT_VEHICLE,
    val name: String,
    override val intervalMi: Double?,
    override val intervalMonths: Int?,
    override val lastDoneOdometerMi: Double?,
    override val lastDoneDate: Long?,
) : Job

/**
 * One of the two memories of the trip computer. It adds up trips, and can be cleared at any time
 * without touching them.
 */
@Entity
data class Memory(
    @PrimaryKey val id: Int,
    val distanceMi: Double = 0.0,
    /** Without pauses and without the time between trips. */
    val durationMs: Long = 0,
    val movingMs: Long = 0,
    val maxSpeedMph: Double = 0.0,
    /** When something was last added, epoch milliseconds. */
    val updatedAt: Long = 0,
    /** The trip added last, and how much of it is in here or was cleared. */
    val tripId: Long? = null,
    val countedMi: Double = 0.0,
    val countedMs: Long = 0,
    val countedMovingMs: Long = 0,
    @ColumnInfo(defaultValue = "0") val climbM: Double = 0.0,
    @ColumnInfo(defaultValue = "0") val descentM: Double = 0.0,
    @ColumnInfo(defaultValue = "0") val countedClimbM: Double = 0.0,
    @ColumnInfo(defaultValue = "0") val countedDescentM: Double = 0.0,
) {
    /** With what [trip] has gained since it was last added. */
    fun plus(trip: Trip, now: Long, topMph: Double = 0.0): Memory {
        val same = trip.id == tripId
        val duration = trip.durationMs(now)
        val climb = trip.climbM ?: 0.0
        val descent = trip.descentM ?: 0.0
        return copy(
            // A trip can also lose its last bit, when it turns out to have been over earlier.
            distanceMi = (distanceMi + trip.distanceMi - if (same) countedMi else 0.0).coerceAtLeast(0.0),
            durationMs = (durationMs + duration - if (same) countedMs else 0).coerceAtLeast(0),
            movingMs = (movingMs + trip.movingMs - if (same) countedMovingMs else 0).coerceAtLeast(0),
            maxSpeedMph = maxOf(maxSpeedMph, topMph),
            updatedAt = now,
            tripId = trip.id,
            countedMi = trip.distanceMi,
            countedMs = duration,
            countedMovingMs = trip.movingMs,
            climbM = (climbM + climb - if (same) countedClimbM else 0.0).coerceAtLeast(0.0),
            descentM = (descentM + descent - if (same) countedDescentM else 0.0).coerceAtLeast(0.0),
            countedClimbM = climb,
            countedDescentM = descent,
        )
    }

    /** Empty, and from here on only adding what [trip] gains after [now]. */
    fun cleared(trip: Trip?, now: Long): Memory {
        val empty = Memory(id, updatedAt = now)
        return if (trip == null) empty else empty.copy(
            tripId = trip.id, countedMi = trip.distanceMi, countedMs = trip.durationMs(now), countedMovingMs = trip.movingMs,
            countedClimbM = trip.climbM ?: 0.0, countedDescentM = trip.descentM ?: 0.0,
        )
    }

    companion object {
        /** The journey: clears itself after a break of more than [BREAK_MS]. */
        const val JOURNEY = 1
        /** Only cleared by hand. */
        const val TOTAL = 2
        const val BREAK_MS = 2 * 3_600_000L
    }
}

@Dao
interface TripDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addVehicle(vehicle: Vehicle)

    @Insert suspend fun insert(trip: Trip): Long
    @Insert suspend fun insert(point: TrackPoint)
    @Update suspend fun update(trip: Trip)

    @Transaction
    suspend fun record(point: TrackPoint, trip: Trip, now: Long, topMph: Double) {
        insert(point)
        change(trip, now, topMph)
    }

    /** Writes [trip] and adds what it gained to the memories. */
    @Transaction
    suspend fun change(trip: Trip, now: Long, topMph: Double = 0.0) {
        update(trip)
        for (m in listOf(memory(Memory.JOURNEY), memory(Memory.TOTAL))) save(m.plus(trip, now, topMph))
    }

    suspend fun memory(id: Int): Memory = findMemory(id) ?: Memory(id)

    @Query("SELECT * FROM Memory WHERE id = :id")
    suspend fun findMemory(id: Int): Memory?

    @Query("SELECT * FROM Memory")
    fun memories(): Flow<List<Memory>>

    @Upsert suspend fun save(memory: Memory)

    @Query("SELECT * FROM Trip WHERE endTime IS NULL ORDER BY id DESC LIMIT 1")
    suspend fun active(): Trip?

    @Query("SELECT * FROM TrackPoint WHERE tripId = :tripId ORDER BY id DESC LIMIT 1")
    suspend fun lastPoint(tripId: Long): TrackPoint?

    @Query("SELECT * FROM TrackPoint WHERE tripId = :tripId ORDER BY id")
    suspend fun points(tripId: Long): List<TrackPoint>

    /** Heights from driving, since the last pause. */
    @Query("SELECT altitudeM FROM TrackPoint WHERE tripId = :tripId AND segment = :segment AND altitudeM IS NOT NULL AND (speedMph IS NULL OR speedMph >= 1) ORDER BY id")
    suspend fun heights(tripId: Long, segment: Int): List<Double>

    @Query("DELETE FROM TrackPoint WHERE tripId = :tripId AND timestamp > :after")
    suspend fun deletePointsAfter(tripId: Long, after: Long)

    @Query("SELECT COUNT(*) FROM TrackPoint WHERE tripId = :tripId")
    suspend fun pointCount(tripId: Long): Int

    @Query("SELECT * FROM Trip WHERE endTime IS NOT NULL ORDER BY startTime DESC")
    fun finished(): Flow<List<Trip>>

    /** The one finished last. */
    @Query("SELECT * FROM Trip WHERE endTime IS NOT NULL ORDER BY startTime DESC LIMIT 1")
    fun last(): Flow<Trip?>

    @Query("UPDATE Trip SET note = :note, purpose = :purpose WHERE id = :id")
    suspend fun describe(id: Long, note: String, purpose: Purpose)

    @Query("DELETE FROM Trip WHERE id = :id AND endTime IS NOT NULL")
    suspend fun delete(id: Long)
}

@Dao
interface FuelDao {
    @Query("SELECT * FROM FuelRecord ORDER BY timestamp, id")
    fun all(): Flow<List<FuelRecord>>

    /** A fill-up can be noted before any trip was recorded, when there is no vehicle yet. */
    @Transaction
    suspend fun save(record: FuelRecord) {
        addVehicle(DEFAULT_CAR)
        upsert(record)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addVehicle(vehicle: Vehicle)
    @Upsert suspend fun upsert(record: FuelRecord)

    @Query("DELETE FROM FuelRecord WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM Vehicle WHERE id = :id")
    fun vehicle(id: Long): Flow<Vehicle?>

    @Transaction
    suspend fun setTank(gallons: Double) {
        addVehicle(DEFAULT_CAR)
        updateTank(DEFAULT_VEHICLE, gallons)
    }

    @Query("UPDATE Vehicle SET tankCapacityGal = :gallons WHERE id = :id")
    suspend fun updateTank(id: Long, gallons: Double)

    @Transaction
    suspend fun setCar(info: CarInfo) {
        addVehicle(DEFAULT_CAR)
        updateCar(DEFAULT_VEHICLE, info.year, info.make, info.model, info.trim, info.engine)
    }

    @Query("UPDATE Vehicle SET year = :year, make = :make, model = :model, trim = :trim, engine = :engine WHERE id = :id")
    suspend fun updateCar(id: Long, year: String, make: String, model: String, trim: String, engine: String)

    /** Miles recorded after [since], going up while driving. The car may have been filled up in the middle of a trip. */
    fun milesSince(since: Long): Flow<Double> = flow {
        val meter = TripMeter()
        var segment: Pair<Long, Int>? = null
        for (p in pointsBefore(since)) {
            if (segment != p.tripId to p.segment) meter.breakTrack()
            segment = p.tripId to p.segment
            meter.add(Fix(p.timestamp, p.lat, p.lon, p.accuracyM, p.speedMph?.let(::mphToMps)))
        }
        val before = metersToMiles(meter.distanceM)
        emitAll(milesEndingAfter(since).map { (it - before).coerceAtLeast(0.0) })
    }

    @Query("SELECT COALESCE(SUM(distanceMi), 0) FROM Trip WHERE endTime IS NULL OR endTime > :since")
    fun milesEndingAfter(since: Long): Flow<Double>

    /** Of the trip that was going on at [since], if any. */
    @Query("SELECT * FROM TrackPoint WHERE timestamp <= :since AND tripId IN (SELECT id FROM Trip WHERE startTime <= :since AND (endTime IS NULL OR endTime > :since)) ORDER BY id")
    suspend fun pointsBefore(since: Long): List<TrackPoint>
}

@Dao
interface UpkeepDao {
    @Query("SELECT * FROM MaintenanceItem ORDER BY id")
    fun all(): Flow<List<MaintenanceItem>>

    /** Like a fill-up, it can be noted before there is a vehicle. */
    @Transaction
    suspend fun save(item: MaintenanceItem) {
        addVehicle(DEFAULT_CAR)
        upsert(item)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addVehicle(vehicle: Vehicle)
    @Upsert suspend fun upsert(item: MaintenanceItem)

    @Query("DELETE FROM MaintenanceItem WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(
    version = 4,
    autoMigrations = [AutoMigration(1, 2), AutoMigration(2, 3), AutoMigration(3, 4)],
    entities = [Vehicle::class, Trip::class, TrackPoint::class, FuelRecord::class, MaintenanceItem::class, Memory::class],
)
abstract class Db : RoomDatabase() {
    abstract fun trips(): TripDao
    abstract fun fuel(): FuelDao
    abstract fun upkeep(): UpkeepDao
}
