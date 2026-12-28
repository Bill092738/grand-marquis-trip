package io.github.bill092738.tripcomputer.core

/** A place to buy fuel, as noted with the fill-ups. [price] is per gallon, the last time. */
data class Station(val name: String, val price: Double, val at: Long, val visits: Int)

/** A price older than this says little about today. */
const val STATION_RECENT_MS = 90 * 86_400_000L

/**
 * The stations by their last price, the cheapest first. [fills] are pairs of the note and the fill-up,
 * in the order of time. Without a note or a price there is nothing to compare.
 */
fun stations(fills: List<Pair<String, Fill>>, now: Long): List<Station> =
    fills.filter { (note, f) -> note.isNotBlank() && f.totalCost > 0 && f.gallons > 0 && now - f.timestamp <= STATION_RECENT_MS }
        // The same place is not always typed the same way.
        .groupBy { (note, _) -> note.trim().lowercase().replace(Regex("\\s+"), " ") }
        .values.map { of -> of.last().let { (note, f) -> Station(note.trim(), f.totalCost / f.gallons, f.timestamp, of.size) } }
        .sortedBy { it.price }
