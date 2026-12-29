package io.github.bill092738.tripcomputer.core

const val METERS_PER_MILE = 1609.344
const val MPS_PER_MPH = 0.44704
const val LITERS_PER_GALLON = 3.785411784

fun metersToMiles(m: Double) = m / METERS_PER_MILE
fun milesToMeters(mi: Double) = mi * METERS_PER_MILE
fun mpsToMph(v: Double) = v / MPS_PER_MPH
fun mphToMps(v: Double) = v * MPS_PER_MPH

/** What is shown. Everything is stored in miles and mph. */
enum class Units(val perMile: Double) {
    MILES(1.0), KILOMETERS(METERS_PER_MILE / 1000);

    fun distance(miles: Double) = miles * perMile
    fun speed(mph: Double) = mph * perMile
    fun fuel(gallons: Double) = if (this == MILES) gallons else gallons * LITERS_PER_GALLON
    /** mpg, or liters per 100 km. */
    fun economy(mpg: Double) = if (this == MILES) mpg else 100 * LITERS_PER_GALLON / (mpg * perMile)
}

/** 0:42 or 103:05 */
fun hoursMinutes(ms: Long): String {
    val m = ms.coerceAtLeast(0) / 60_000
    return "${m / 60}:${(m % 60).toString().padStart(2, '0')}"
}

/** 1:05 or 12:03:09 */
fun clock(ms: Long): String {
    val s = ms.coerceAtLeast(0) / 1000
    val h = s / 3600
    val mm = s / 60 % 60
    val ss = (s % 60).toString().padStart(2, '0')
    return if (h > 0) "$h:${mm.toString().padStart(2, '0')}:$ss" else "$mm:$ss"
}
