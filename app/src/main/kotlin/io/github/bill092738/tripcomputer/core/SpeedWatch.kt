package io.github.bill092738.tripcomputer.core

/**
 * Two plain limits. Over the first: one reminder, and no other until the car has clearly been slower
 * again. Over the second: a warning, repeated for as long as it lasts.
 */
class SpeedWatch {
    enum class Say { REMIND, WARN }

    /** Over the second limit right now. */
    var tooFast = false; private set

    private var last: Double? = null
    private var reminded = false
    private var warnedAt: Long? = null

    /** What to say at [mph], if anything. Null is no GPS. Meant to be called with every fix. */
    fun on(mph: Double?, timeMs: Long, remindMph: Double, warnMph: Double): Say? {
        // Two fixes have to agree, as for the top speed.
        val steady = if (mph == null) null else minOf(mph, last ?: 0.0)
        last = mph
        if (steady == null || mph == null) {
            tooFast = false
            return null
        }
        if (mph < remindMph - SLACK_MPH) reminded = false
        if (mph < warnMph - SLACK_MPH) warnedAt = null
        tooFast = steady > warnMph
        if (tooFast) {
            // Slowing down from here needs no reminder on top.
            reminded = true
            if (warnedAt.let { it != null && timeMs - it < REPEAT_MS }) return null
            warnedAt = timeMs
            return Say.WARN
        }
        if (steady > remindMph && !reminded) {
            reminded = true
            return Say.REMIND
        }
        return null
    }

    fun reset() {
        tooFast = false
        last = null
        reminded = false
        warnedAt = null
    }

    companion object {
        /** On rolling hills the speed goes up and down by this much. */
        const val SLACK_MPH = 3.0
        const val REPEAT_MS = 10_000L
    }
}
