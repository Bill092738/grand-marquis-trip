package io.github.bill092738.tripcomputer.core

/** What the arithmetic needs of a fill-up. Lists of them are in the order of time. */
interface Fill {
    val gallons: Double
    val odometerMi: Double
    val isFullTank: Boolean
}

const val LITERS_PER_GALLON = 3.785411784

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
