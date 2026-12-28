package io.github.bill092738.tripcomputer.core

/** Seconds in which nothing was recorded, although nobody had paused. */
data class Gap(val from: Long, val ms: Long)

/** The longest time between two places, null if none is longer than [longerThan]. A pause does not count. */
fun longestGap(places: List<Place>, longerThan: Long = TripMeter.GAP_MS): Gap? =
    places.zipWithNext { a, b -> if (a.segment == b.segment) Gap(a.timestamp, b.timestamp - a.timestamp) else null }
        .filterNotNull().maxByOrNull { it.ms }?.takeIf { it.ms > longerThan }
