package io.github.bill092738.tripcomputer.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One position from the GPS. [timeMs] only has to grow steadily; differences are what counts. */
data class Fix(
    val timeMs: Long,
    val lat: Double,
    val lon: Double,
    val accuracyM: Float,
    val speedMps: Double? = null,
    val bearing: Float? = null,
    /** Above the sea, never above the ellipsoid. */
    val altitudeM: Double? = null,
    /** Whether [altitudeM] is by our own [Geoid] and not by Android. */
    val altitudeEstimated: Boolean = false,
    val altitudeAccuracyM: Float? = null,
)

/** Metres between two positions on the WGS84 ellipsoid; better than 0.1% at the distances between fixes. */
fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val rad = PI / 180
    val a = 6378137.0
    val e2 = 0.00669437999014
    val mid = (lat1 + lat2) / 2 * rad
    val w = 1 - e2 * sin(mid).pow(2)
    var dLon = lon2 - lon1
    if (dLon > 180) dLon -= 360 else if (dLon < -180) dLon += 360
    val north = a * (1 - e2) / w.pow(1.5) * (lat2 - lat1) * rad
    val east = a / sqrt(w) * cos(mid) * dLon * rad
    return hypot(north, east)
}

/**
 * Adds up a trip from GPS fixes (docs/SPEC.md 4.1).
 *
 * Distance is measured from an anchor, the last fix that counted. While the car stands, the anchor
 * stays where it is, so drift around it adds nothing, and what the car crept meanwhile is counted
 * once it drives on.
 */
class TripMeter(
    distanceM: Double = 0.0,
    movingMs: Long = 0,
    maxSpeedMps: Double = 0.0,
    speedDistanceM: Double = 0.0,
    private var anchor: Fix? = null,
) {
    enum class Drop { ACCURACY, TIME, JUMP }

    sealed interface Step {
        data class Dropped(val why: Drop) : Step
        /** [speedMps] is 0 when standing. [steadyMps] is what this fix and the one before agree on. */
        data class Kept(val speedMps: Double, val addedM: Double, val steadyMps: Double = 0.0) : Step
    }

    var distanceM = distanceM; private set
    var movingMs = movingMs; private set
    var maxSpeedMps = maxSpeedMps; private set

    /** Distance by adding up speed, only to check [distanceM] against. */
    var speedDistanceM = speedDistanceM; private set

    private var lastMs = anchor?.timeMs
    private var lastSpeed = anchor?.speedMps
    private var jumps = 0

    /** Forget where the car was: what happens until the next fix is not part of the trip. */
    fun breakTrack() {
        anchor = null
        lastMs = null
        lastSpeed = null
        jumps = 0
    }

    fun add(fix: Fix): Step {
        if (fix.accuracyM > MAX_ACCURACY_M) return Step.Dropped(Drop.ACCURACY)
        val from = anchor
        val last = lastMs
        if (from == null || last == null) return restart(fix)

        val dt = fix.timeMs - last
        if (dt <= 0) return Step.Dropped(Drop.TIME)
        val d = distanceM(from.lat, from.lon, fix.lat, fix.lon)
        val implied = d / (dt / 1000.0)
        if (implied > MAX_SPEED_MPS) {
            // Several in a row: the old position was the wrong one. Go on from here.
            return if (++jumps >= JUMPS_BEFORE_RESTART) restart(fix) else Step.Dropped(Drop.JUMP)
        }
        jumps = 0

        val speed = (fix.speedMps ?: implied).takeIf { it <= MAX_SPEED_MPS } ?: implied
        val gap = dt > GAP_MS
        // After a gap the car may stand far from where it was last seen.
        val near = if (gap) maxOf(from.accuracyM, fix.accuracyM, MIN_RADIUS_M) else STANDING_RADIUS_M
        lastMs = fix.timeMs
        if (speed < STANDING_MPS && d < near) {
            lastSpeed = 0.0
            return Step.Kept(0.0, 0.0)
        }

        // Across a gap (a tunnel) the straight line is the best there is, and better than nothing.
        distanceM += d
        if (!gap || implied >= STANDING_MPS) movingMs += dt
        speedDistanceM += if (gap) d else (speed + (lastSpeed ?: speed)) / 2 * dt / 1000
        // Two fixes have to agree: a single wrong one would stand as the top speed for good.
        val steady = minOf(speed, lastSpeed ?: 0.0)
        maxSpeedMps = maxOf(maxSpeedMps, steady)
        anchor = fix
        lastSpeed = speed
        return Step.Kept(speed, d, steady)
    }

    private fun restart(fix: Fix): Step {
        anchor = fix
        lastMs = fix.timeMs
        jumps = 0
        val speed = (fix.speedMps ?: 0.0).takeIf { it in STANDING_MPS..MAX_SPEED_MPS } ?: 0.0
        lastSpeed = speed
        return Step.Kept(speed, 0.0)
    }

    companion object {
        const val MAX_ACCURACY_M = 30f
        const val MIN_RADIUS_M = 10f
        const val STANDING_RADIUS_M = 50f
        const val MAX_SPEED_MPS = 200 * MPS_PER_MPH
        const val STANDING_MPS = 1 * MPS_PER_MPH
        const val GAP_MS = 10_000L
        const val JUMPS_BEFORE_RESTART = 5
    }
}
