package io.github.bill092738.tripcomputer.core

/**
 * Times a start from standing to [goalMph]. GPS gives one speed a second, so both ends are worked out
 * between two fixes: good for a laugh, not for a record.
 */
class Sprint(private val goalMph: Double) {
    sealed interface State {
        /** The car has to stand first. */
        data object Stop : State
        data object Ready : State
        data class Running(val since: Long) : State
        data class Done(val ms: Long) : State
    }

    var state: State = State.Stop; private set
    private var last: Pair<Long, Double>? = null
    /** The first fix on the move, until the second one shows how fast the car is picking up speed. */
    private var first: Pair<Long, Double>? = null
    private var stoodAt = 0L
    private var top = 0.0

    /** Meant to be called with every fix. Null is no GPS. */
    fun on(mph: Double?, timeMs: Long): State {
        val before = last
        last = mph?.let { timeMs to it }
        val now = state
        if (mph == null || (before != null && timeMs - before.first > LONGEST_GAP_MS)) {
            // A hole in the middle: nothing can be said about this one.
            if (now !is State.Done) state = State.Stop
            return state
        }
        if (mph < STANDING_MPH) {
            // A result stays until the next start.
            if (now !is State.Done) state = State.Ready
            stoodAt = timeMs
            first = null
            top = 0.0
            return state
        }
        if (before != null && before.second < STANDING_MPH) {
            first = timeMs to mph
            state = State.Running(before.first)
        }
        val running = state as? State.Running ?: return state
        top = maxOf(top, mph)
        val f = first
        if (f != null && f.first != timeMs && f.second < mph) {
            // Back along the line through both to where it was zero, but not to before the car last stood.
            state = State.Running((f.first - f.second * (timeMs - f.first) / (mph - f.second)).toLong().coerceIn(stoodAt, f.first))
            first = null
        }
        val since = (state as State.Running).since
        when {
            mph >= goalMph -> {
                val from = before ?: (since to 0.0)
                val share = if (mph > from.second) (goalMph - from.second) / (mph - from.second) else 1.0
                state = State.Done((from.first + (timeMs - from.first) * share).toLong() - since)
            }
            // Traffic, or no sprint at all.
            mph < top - 5 || timeMs - since > LONGEST_MS -> state = State.Stop
        }
        return state
    }

    private companion object {
        const val STANDING_MPH = 1.0
        const val LONGEST_GAP_MS = 2500L
        const val LONGEST_MS = 60_000L
    }
}
