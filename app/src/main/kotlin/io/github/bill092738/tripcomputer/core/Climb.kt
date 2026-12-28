package io.github.bill092738.tripcomputer.core

/**
 * Adds up what the road climbs and descends. A hill goes on until the height turns back by [TURN_M]; it
 * then counts from its foot to its top. Anything smaller is as likely GPS as road and is not counted.
 */
class ClimbMeter(climbM: Double? = null, descentM: Double? = null) {
    /** Null until a height was known. */
    var climbM = climbM; private set
    var descentM = descentM; private set

    private var steady: Altitude? = null
    private var low: Double? = null
    private var high = 0.0
    /** 1 going up, -1 going down, 0 not known yet. */
    private var way = 0

    /** What happens until the next height is not part of the trip. */
    fun breakTrack() {
        steady = null
        low = null
        way = 0
    }

    /** The height of [fix], smoothed; null if it is not known well enough. Standing it wanders, so only [moving] counts. */
    fun add(fix: Fix, moving: Boolean): Double? {
        val raw = fix.altitudeM ?: return null
        if ((fix.altitudeAccuracyM ?: 0f) > TURN_M) return null
        val now = smooth(steady, raw, fix.altitudeEstimated, fix.timeMs)
        steady = now
        if (climbM == null || descentM == null) { climbM = 0.0; descentM = 0.0 }
        if (moving) count(now.meters)
        return now.meters
    }

    private fun count(h: Double) {
        val bottom = low
        if (bottom == null) { low = h; high = h; return }
        when (way) {
            1 -> if (h > high) { up(h - high); high = h } else if (high - h >= TURN_M) { down(high - h); low = h; way = -1 }
            -1 -> if (h < bottom) { down(bottom - h); low = h } else if (h - bottom >= TURN_M) { up(h - bottom); high = h; way = 1 }
            else -> {
                if (h - bottom >= TURN_M) { up(h - bottom); high = h; way = 1 }
                else if (high - h >= TURN_M) { down(high - h); low = h; way = -1 }
                else { low = minOf(bottom, h); high = maxOf(high, h) }
            }
        }
    }

    private fun up(m: Double) { climbM = (climbM ?: 0.0) + m }
    private fun down(m: Double) { descentM = (descentM ?: 0.0) + m }

    companion object {
        const val TURN_M = 10.0

        /** Goes on with the sums of a trip and with the hill it is on, from the [heights] of its last stretch. */
        fun goOn(climbM: Double?, descentM: Double?, heights: List<Double>) = ClimbMeter(0.0, 0.0).apply {
            heights.forEach(::count)
            this.climbM = climbM
            this.descentM = descentM
        }
    }
}
