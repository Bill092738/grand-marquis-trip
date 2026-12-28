package io.github.bill092738.tripcomputer.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Something to be done again after so many miles or months, whichever comes first. */
interface Job {
    val intervalMi: Double?
    val intervalMonths: Int?
    val lastDoneOdometerMi: Double?
    val lastDoneDate: Long?
}

enum class DueState { UNKNOWN, FINE, SOON, DUE }

/** What is left; below zero it is overdue. Null where there is nothing to go by. */
data class Due(val miles: Double?, val days: Long?) {
    val state: DueState = when {
        miles == null && days == null -> DueState.UNKNOWN
        (miles ?: 1.0) <= 0 || (days ?: 1) <= 0 -> DueState.DUE
        (miles ?: Double.MAX_VALUE) <= SOON_MI || (days ?: Long.MAX_VALUE) <= SOON_DAYS -> DueState.SOON
        else -> DueState.FINE
    }

    /** For sorting: about how many days it is away, at 1,000 miles a month. */
    val urgency: Double get() = minOf(miles?.let { it * 30 / 1000 } ?: Double.MAX_VALUE, days?.toDouble() ?: Double.MAX_VALUE)

    companion object {
        const val SOON_MI = 300.0
        const val SOON_DAYS = 14L
    }
}

/** [odometerMi] is where the odometer should be by now, null if no fill-up was ever noted. */
fun due(job: Job, odometerMi: Double?, today: LocalDate, zone: ZoneId): Due {
    val every = job.intervalMi
    val from = job.lastDoneOdometerMi
    val months = job.intervalMonths
    val since = job.lastDoneDate
    return Due(
        miles = if (every != null && from != null && odometerMi != null) from + every - odometerMi else null,
        days = if (months != null && since != null) {
            ChronoUnit.DAYS.between(today, Instant.ofEpochMilli(since).atZone(zone).toLocalDate().plusMonths(months.toLong()))
        } else null,
    )
}
