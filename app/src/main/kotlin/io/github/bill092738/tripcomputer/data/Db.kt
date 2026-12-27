package io.github.bill092738.tripcomputer.data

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
import kotlinx.coroutines.flow.Flow

const val DEFAULT_VEHICLE = 1L

@Entity
data class Vehicle(
    @PrimaryKey val id: Long,
    val name: String,
    val tankCapacityGal: Double,
    val odometerOffset: Double = 0.0,
)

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
    val segment: Int,
    val timestamp: Long,
    val lat: Double,
    val lon: Double,
    val speedMph: Double?,
    val bearing: Float?,
    val accuracyM: Float,
)

@Entity(
    foreignKeys = [ForeignKey(Vehicle::class, ["id"], ["vehicleId"])],
    indices = [Index("vehicleId")],
)
data class FuelRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long = DEFAULT_VEHICLE,
    val timestamp: Long,
    val gallons: Double,
    val totalCost: Double,
    val odometerMi: Double,
    val isFullTank: Boolean = true,
    val stationNote: String = "",
)

@Entity(
    foreignKeys = [ForeignKey(Vehicle::class, ["id"], ["vehicleId"])],
    indices = [Index("vehicleId")],
)
data class MaintenanceItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long = DEFAULT_VEHICLE,
    val name: String,
    val intervalMi: Double?,
    val intervalMonths: Int?,
    val lastDoneOdometerMi: Double?,
    val lastDoneDate: Long?,
)

@Dao
interface TripDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addVehicle(vehicle: Vehicle)

    @Insert suspend fun insert(trip: Trip): Long
    @Insert suspend fun insert(point: TrackPoint)
    @Update suspend fun update(trip: Trip)

    @Transaction
    suspend fun record(point: TrackPoint, trip: Trip) {
        insert(point)
        update(trip)
    }

    @Query("SELECT * FROM Trip WHERE endTime IS NULL ORDER BY id DESC LIMIT 1")
    suspend fun active(): Trip?

    @Query("SELECT * FROM TrackPoint WHERE tripId = :tripId ORDER BY id DESC LIMIT 1")
    suspend fun lastPoint(tripId: Long): TrackPoint?

    @Query("SELECT COUNT(*) FROM TrackPoint WHERE tripId = :tripId")
    suspend fun pointCount(tripId: Long): Int

    @Query("SELECT * FROM Trip WHERE endTime IS NOT NULL ORDER BY startTime DESC")
    fun finished(): Flow<List<Trip>>

    @Query("UPDATE Trip SET note = :note, purpose = :purpose WHERE id = :id")
    suspend fun describe(id: Long, note: String, purpose: Purpose)

    @Query("DELETE FROM Trip WHERE id = :id AND endTime IS NOT NULL")
    suspend fun delete(id: Long)
}

@Database(
    version = 1,
    entities = [Vehicle::class, Trip::class, TrackPoint::class, FuelRecord::class, MaintenanceItem::class],
)
abstract class Db : RoomDatabase() {
    abstract fun trips(): TripDao
}
