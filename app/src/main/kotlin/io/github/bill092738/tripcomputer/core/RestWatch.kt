package io.github.bill092738.tripcomputer.core

/** Says once when it is time for a break, after [afterMs] of driving without one. */
class RestWatch(private val afterMs: Long = AFTER_MS) {
    private var since: Long? = null
    private var lastDriving = 0L
    private var told = false

    /** True at most once until the next real break. Meant to be called with every fix. */
    fun on(driving: Boolean, now: Long): Boolean {
        // Lights, tolls and tunnels are no break.
        if (since != null && now - lastDriving >= BREAK_MS) {
            since = null
            told = false
        }
        if (!driving) return false
        lastDriving = now
        val from = since ?: now.also { since = it }
        if (told || now - from < afterMs) return false
        told = true
        return true
    }

    companion object {
        const val AFTER_MS = 2 * 3_600_000L
        const val BREAK_MS = 10 * 60_000L
    }
}
