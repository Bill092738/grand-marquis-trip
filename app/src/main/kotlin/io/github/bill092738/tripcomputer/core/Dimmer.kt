package io.github.bill092738.tripcomputer.core

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10

/** How bright the screen should be, 0 to 1, for the light around it. The eye judges light by its logarithm. */
fun brightnessFor(lux: Float): Float = (DARKEST + (1 - DARKEST) * log10(maxOf(lux, 1f)) / log10(FULL_LUX)).coerceIn(DARKEST, 1f)

/** At night in a dark car, still to be read. */
private const val DARKEST = 0.08f

/** Daylight through the windows. From here on only full brightness helps. */
private const val FULL_LUX = 5000f

/** Goes after the light without jumping: a street lamp or a bridge passes unnoticed, a tunnel does not. */
class Dimmer {
    var level: Float? = null; private set
    private var at = 0L

    /** Meant to be called several times a second. */
    fun on(lux: Float, timeMs: Long): Float {
        val goal = brightnessFor(lux)
        val from = level
        val next = if (from == null) goal else {
            // Out of a tunnel into the sun one has to see again quickly.
            val slow = if (goal > from) BRIGHTER_MS else DARKER_MS
            val moved = from + (goal - from) * (1 - exp(-(timeMs - at).coerceAtLeast(0) / slow))
            if (abs(goal - moved) < 0.005f) goal else moved.coerceIn(minOf(from, goal), maxOf(from, goal))
        }
        level = next
        at = timeMs
        return next
    }

    private companion object {
        const val BRIGHTER_MS = 1200f
        const val DARKER_MS = 4000f
    }
}
