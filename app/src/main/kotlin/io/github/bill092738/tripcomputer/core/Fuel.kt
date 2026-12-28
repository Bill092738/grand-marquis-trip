package io.github.bill092738.tripcomputer.core

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

/** What the arithmetic needs of a fill-up. Lists of them are in the order of time. */
interface Fill {
    val gallons: Double
    val odometerMi: Double
    val isFullTank: Boolean
    /** 0 if not noted. */
    val totalCost: Double get() = 0.0
    val timestamp: Long get() = 0
}

const val LITERS_PER_GALLON = 3.785411784

/** What the EPA gives a 2001 Grand Marquis, city and highway together. Used until there is an average. */
const val EPA_MPG = 18.0

/**
 * Miles per gallon up to each full tank, null where there is none (docs/SPEC.md 4.2). Only between
 * two full tanks is it known what was burned; fill-ups in between count towards the next full one.
 */
fun mpgOfEach(fills: List<Fill>): List<Double?> {
    var from: Fill? = null
    var gallons = 0.0
    return fills.map { fill ->
        gallons += fill.gallons
        if (!fill.isFullTank) return@map null
        val mpg = from?.let { perGallon(fill.odometerMi - it.odometerMi, gallons) }
        from = fill
        gallons = 0.0
        mpg
    }
}

/** Miles per gallon from the first full tank to the last. */
fun averageMpg(fills: List<Fill>): Double? {
    val first = fills.indexOfFirst { it.isFullTank }
    val last = fills.indexOfLast { it.isFullTank }
    if (first == last) return null
    return perGallon(fills[last].odometerMi - fills[first].odometerMi, fills.subList(first + 1, last + 1).sumOf { it.gallons })
}

private fun perGallon(miles: Double, gallons: Double) = if (miles > 0 && gallons > 0) miles / gallons else null

/**
 * An estimate of what is left in the tank, null before the first full one. [milesSince] is what was
 * driven since the last fill-up. Driving without recording makes it too high.
 */
fun gallonsLeft(fills: List<Fill>, milesSince: Double, tankGal: Double, mpg: Double): Double? {
    val full = fills.indexOfLast { it.isFullTank }
    if (full < 0) return null
    var left = tankGal
    for (i in full + 1..fills.lastIndex) {
        val burned = (fills[i].odometerMi - fills[i - 1].odometerMi).coerceAtLeast(0.0) / mpg
        left = ((left - burned).coerceAtLeast(0.0) + fills[i].gallons).coerceAtMost(tankGal)
    }
    return (left - milesSince / mpg).coerceAtLeast(0.0)
}

/** Dollars per mile between full tanks, leaving out the tanks where a price is missing. */
fun costPerMile(fills: List<Fill>): Double? {
    var from: Fill? = null
    var cost = 0.0
    var known = true
    var allCost = 0.0
    var allMiles = 0.0
    for (fill in fills) {
        cost += fill.totalCost
        known = known && fill.totalCost > 0
        if (!fill.isFullTank) continue
        val miles = from?.let { fill.odometerMi - it.odometerMi } ?: 0.0
        if (known && miles > 0) {
            allCost += cost
            allMiles += miles
        }
        from = fill
        cost = 0.0
        known = true
    }
    return if (allMiles > 0) allCost / allMiles else null
}

/** What [miles] cost in fuel, null without a price to go by, see [costPerMile]. */
fun tripCost(miles: Double, perMile: Double?): Double? = perMile?.let { it * miles.coerceAtLeast(0.0) }

/** Dollars and cents, and without the cents from a thousand on, where there is no room for them. */
fun dollars(amount: Double): String = String.format(Locale.US, if (amount < 999.995) "$%.2f" else "$%.0f", amount)

/** [unpriced] of the [fills] have no price, so [cost] is too low by them. */
data class Month(val month: YearMonth, val fills: Int, val gallons: Double, val cost: Double, val unpriced: Int)

/** The newest first. */
fun months(fills: List<Fill>, zone: ZoneId): List<Month> =
    fills.groupBy { YearMonth.from(Instant.ofEpochMilli(it.timestamp).atZone(zone)) }
        .map { (month, of) -> Month(month, of.size, of.sumOf { it.gallons }, of.sumOf { it.totalCost }, of.count { it.totalCost <= 0 }) }
        .sortedByDescending { it.month }

enum class Doubt { ODOMETER, GALLONS, PRICE, MPG }

/** What looks like a slip in fill-up [at] of [fills]. It can still be right, so it can still be saved. */
fun doubts(fills: List<Fill>, at: Int, totalCost: Double, tankGal: Double): Set<Doubt> = buildSet {
    val fill = fills[at]
    if (fills.take(at).any { it.odometerMi >= fill.odometerMi } || fills.drop(at + 1).any { it.odometerMi <= fill.odometerMi }) add(Doubt.ODOMETER)
    if (fill.gallons > tankGal * 1.1) add(Doubt.GALLONS)
    if (totalCost > 0 && totalCost / fill.gallons !in 1.0..12.0) add(Doubt.PRICE)
    if (Doubt.ODOMETER !in this && mpgOfEach(fills)[at]?.let { it !in 5.0..60.0 } == true) add(Doubt.MPG)
}

/** [text] after pressing [key], a digit or a point, on the keypad. What does not fit is ignored. */
fun typed(text: String, key: Char, whole: Int, decimals: Int): String {
    val point = text.indexOf('.')
    return when {
        key == '.' -> if (point >= 0 || decimals == 0) text else text.ifEmpty { "0" } + key
        point >= 0 -> if (text.length - point - 1 < decimals) text + key else text
        text == "0" -> key.toString()
        else -> if (text.length < whole) text + key else text
    }
}
