package io.github.bill092738.tripcomputer.core

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

const val METERS_PER_FOOT = 0.3048

/** A height above the sea in metres, as on a road sign. [estimated] if it is by our own [Geoid] and not by Android. */
data class Altitude(val meters: Double, val estimated: Boolean, val timeMs: Long)

/** GPS is worse at heights than at places, and jumps by some metres. A road does not. */
fun smooth(before: Altitude?, meters: Double, estimated: Boolean, timeMs: Long): Altitude {
    // A height from elsewhere, a long gap or a real jump: start over.
    if (before == null || before.estimated != estimated || timeMs - before.timeMs !in 0..30_000 || abs(meters - before.meters) > 100) return Altitude(meters, estimated, timeMs)
    val share = 1 - exp(-(timeMs - before.timeMs) / 5000.0)
    return Altitude(before.meters + (meters - before.meters) * share, estimated, timeMs)
}

/** In tens of feet, or fives of metres: finer than that it is not known. */
fun shownAltitude(meters: Double, units: Units): Int =
    (units.height(meters) / if (units == Units.MILES) 10 else 5).roundToInt() * if (units == Units.MILES) 10 else 5

/** In feet, or in metres. */
fun Units.height(meters: Double) = if (this == Units.MILES) meters / METERS_PER_FOOT else meters
