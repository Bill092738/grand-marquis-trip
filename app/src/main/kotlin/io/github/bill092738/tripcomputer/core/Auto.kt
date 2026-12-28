package io.github.bill092738.tripcomputer.core

/**
 * Recording that follows the car's Bluetooth. [byCar]: the car started the trip that is going on, so
 * the car may end it. A trip started by hand is only ended by hand. [leftAt]: when the car went away.
 */
data class Auto(val byCar: Boolean = false, val leftAt: Long? = null) {
    enum class Do { NOTHING, START, END }

    /** The car is there. [recording] is whether there is a trip already, by whomever. */
    fun connected(recording: Boolean): Pair<Auto, Do> =
        if (recording) copy(leftAt = null) to Do.NOTHING else Auto(byCar = true) to Do.START

    fun disconnected(recording: Boolean, now: Long): Auto = if (recording && byCar) copy(leftAt = leftAt ?: now) else this

    /** Asked now and then after the car went away. A radio that drops out on the road ends nothing. */
    fun check(recording: Boolean, driving: Boolean, now: Long, graceMs: Long = GRACE_MS): Pair<Auto, Do> {
        val left = leftAt ?: return this to Do.NOTHING
        return when {
            !recording -> Auto() to Do.NOTHING
            // Still on the road: the trip goes on at least until here.
            driving -> copy(leftAt = now) to Do.NOTHING
            now - left < graceMs -> this to Do.NOTHING
            else -> Auto() to Do.END
        }
    }

    companion object {
        /** Long enough to start the engine again after it stalled, or for a radio to restart. */
        const val GRACE_MS = 2 * 60_000L
    }
}
