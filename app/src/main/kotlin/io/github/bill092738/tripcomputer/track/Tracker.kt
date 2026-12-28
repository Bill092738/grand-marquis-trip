package io.github.bill092738.tripcomputer.track

import android.database.sqlite.SQLiteException
import android.util.Log
import io.github.bill092738.tripcomputer.core.Altitude
import io.github.bill092738.tripcomputer.core.ClimbMeter
import io.github.bill092738.tripcomputer.core.Clock
import io.github.bill092738.tripcomputer.core.Fix
import io.github.bill092738.tripcomputer.core.TripMeter
import io.github.bill092738.tripcomputer.core.heading
import io.github.bill092738.tripcomputer.core.metersToMiles
import io.github.bill092738.tripcomputer.core.milesToMeters
import io.github.bill092738.tripcomputer.core.mphToMps
import io.github.bill092738.tripcomputer.core.mpsToMph
import io.github.bill092738.tripcomputer.core.smooth
import io.github.bill092738.tripcomputer.data.DEFAULT_CAR
import io.github.bill092738.tripcomputer.data.Memory
import io.github.bill092738.tripcomputer.data.TrackPoint
import io.github.bill092738.tripcomputer.data.Trip
import io.github.bill092738.tripcomputer.data.TripDao
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Live(
    /** Null until there is a usable fix. */
    val speedMph: Double? = null,
    val accuracyM: Float? = null,
    /** When the last usable fix came, epoch milliseconds. */
    val fixAt: Long? = null,
    /** The trip being recorded by the service, if any. */
    val trip: Trip? = null,
    /** Degrees from north, from when the car last moved. */
    val heading: Float? = null,
    val altitude: Altitude? = null,
)

/** Turns fixes into a trip in the database. The service drives it; the screen only watches [live]. */
class Tracker(private val dao: TripDao, private val now: () -> Long = Clock::now) {
    private val _live = MutableStateFlow(Live())
    val live: StateFlow<Live> = _live.asStateFlow()

    private val lock = Mutex()
    private var meter = TripMeter()
    private var climb = ClimbMeter()

    /** Goes on with the trip a killed process left behind, or starts a new one. */
    suspend fun start() = lock.withLock {
        if (_live.value.trip != null) return@withLock
        val left = unfinished()
        if (left != null) {
            val last = dao.lastPoint(left.id)?.takeIf { left.pausedAt == null && it.segment == left.segment }
            meter = TripMeter(
                milesToMeters(left.distanceMi), left.movingMs, mphToMps(left.maxSpeedMph), milesToMeters(left.speedDistanceMi),
                last?.let { Fix(it.timestamp, it.lat, it.lon, it.accuracyM, it.speedMph?.let(::mphToMps), it.bearing) },
            )
            climb = ClimbMeter.goOn(left.climbM, left.descentM, if (last == null) emptyList() else dao.heights(left.id, left.segment))
            show(left)
        } else {
            dao.addVehicle(DEFAULT_CAR)
            meter = TripMeter()
            climb = ClimbMeter()
            val trip = Trip(startTime = now()).let { it.copy(id = dao.insert(it)) }
            clearJourneyAfterBreak(trip)
            show(trip)
        }
    }

    /** Whether a trip is waiting to be gone on with. Ends one that was left too long ago. */
    suspend fun hasUnfinished(): Boolean = lock.withLock { _live.value.trip == null && unfinished() != null }

    suspend fun onFix(fix: Fix) = lock.withLock {
        val step = meter.add(fix)
        if (step !is TripMeter.Step.Kept) {
            _live.update { it.copy(accuracyM = fix.accuracyM) }
            return@withLock
        }
        val speed = mpsToMph(step.speedMps)
        val old = _live.value.trip
        val trip = if (old == null || old.pausedAt != null) old else {
            val height = climb.add(fix, step.speedMps > 0)
            val t = old.copy(
                distanceMi = metersToMiles(meter.distanceM),
                movingMs = meter.movingMs,
                maxSpeedMph = mpsToMph(meter.maxSpeedMps),
                speedDistanceMi = metersToMiles(meter.speedDistanceM),
                startLat = old.startLat ?: fix.lat,
                startLon = old.startLon ?: fix.lon,
                endLat = fix.lat,
                endLon = fix.lon,
                climbM = climb.climbM,
                descentM = climb.descentM,
            )
            val point = TrackPoint(0, t.id, t.segment, fix.timeMs, fix.lat, fix.lon, fix.speedMps?.let(::mpsToMph), fix.bearing, fix.accuracyM, height)
            try {
                dao.record(point, t, now(), mpsToMph(step.steadyMps))
            } catch (e: SQLiteException) {
                // A full disk, say. The trip goes on in memory, and the next write that works has it all.
                Log.e("Tracker", "fix not saved", e)
            }
            t
        }
        val before = _live.value
        val altitude = fix.altitudeM?.let { smooth(before.altitude, it, fix.altitudeEstimated, fix.timeMs) }
        _live.value = Live(speed, fix.accuracyM, fix.timeMs, trip, heading(before.heading, fix.bearing, speed), altitude)
    }

    suspend fun pause() = change { trip ->
        if (trip.pausedAt != null) return@change trip
        paused = meter
        meter = TripMeter()
        trip.copy(pausedAt = now())
    }

    suspend fun resume() = change { trip ->
        val since = trip.pausedAt ?: return@change trip
        clearJourneyAfterBreak(trip)
        meter = paused ?: TripMeter(
            milesToMeters(trip.distanceMi), trip.movingMs, mphToMps(trip.maxSpeedMph), milesToMeters(trip.speedDistanceMi),
        )
        paused = null
        meter.breakTrack()
        climb.breakTrack()
        trip.copy(pausedAt = null, pausedMs = trip.pausedMs + (now() - since).coerceAtLeast(0), segment = trip.segment + 1)
    }

    /** The trip was over [at] some time ago, or is just now. */
    suspend fun finish(at: Long? = null) = lock.withLock {
        val trip = _live.value.trip ?: unfinished() ?: return@withLock
        if (at == null || trip.pausedAt != null) close(trip, trip.pausedAt ?: now())
        else {
            // Walking away from the car is not part of the trip.
            dao.deletePointsAfter(trip.id, at)
            val last = dao.lastPoint(trip.id)
            val until = marked?.takeIf { it.id == trip.id } ?: trip
            close(until.copy(endLat = last?.lat ?: until.endLat, endLon = last?.lon ?: until.endLon), at.coerceIn(trip.startTime, now()))
        }
        marked = null
        meter = TripMeter()
        _live.update { it.copy(trip = null) }
    }

    /** The trip may be over here; [finish] with a time then goes back to this. */
    suspend fun mark() = lock.withLock { marked = _live.value.trip }

    private var marked: Trip? = null

    /** Empties one of the memories. The trips themselves stay. */
    suspend fun clearMemory(id: Int) = lock.withLock {
        dao.save(Memory(id).cleared(_live.value.trip ?: dao.active(), now()))
    }

    private suspend fun clearJourneyAfterBreak(trip: Trip) {
        val journey = dao.memory(Memory.JOURNEY)
        if (now() - journey.updatedAt > Memory.BREAK_MS) dao.save(journey.cleared(trip, now()))
    }

    /** The trip's own meter while paused; meanwhile [meter] only serves the speed on the screen. */
    private var paused: TripMeter? = null

    private suspend fun change(block: suspend (Trip) -> Trip) = lock.withLock {
        val trip = block(_live.value.trip ?: return@withLock)
        dao.change(trip, now())
        show(trip)
    }

    private fun show(trip: Trip) = _live.update { it.copy(trip = trip) }

    private suspend fun unfinished(): Trip? {
        val trip = dao.active() ?: return null
        val seen = maxOf(trip.startTime, trip.pausedAt ?: 0, dao.lastPoint(trip.id)?.timestamp ?: 0)
        if (now() - seen <= GIVE_UP_MS) return trip
        close(trip, trip.pausedAt ?: seen)
        return null
    }

    private suspend fun close(trip: Trip, end: Long) {
        val done = trip.copy(endTime = end, pausedAt = null).let { it.copy(movingMs = minOf(it.movingMs, it.durationMs(end))) }
        val hours = done.durationMs(end) / 3_600_000.0
        dao.change(done.copy(avgSpeedMph = if (hours > 0) done.distanceMi / hours else 0.0), end)
        if (abs(done.distanceMi - done.speedDistanceMi) > maxOf(0.1, done.distanceMi * 0.03)) {
            Log.w("Tracker", "trip ${done.id}: ${done.distanceMi} mi by position, ${done.speedDistanceMi} mi by speed")
        }
    }

    companion object {
        /** A trip silent for longer than this is over, not interrupted. */
        const val GIVE_UP_MS = 30 * 60_000L
    }
}
