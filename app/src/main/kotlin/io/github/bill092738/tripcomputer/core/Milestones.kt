package io.github.bill092738.tripcomputer.core

/** Notices when the journey passes another mark. */
class Milestones {
    private var last: Double? = null

    /**
     * The mark passed since the last call, in units of [distance], or null. The first call only takes
     * note of where the journey is, so that a restart of the app announces nothing twice.
     */
    fun passed(distance: Double, every: Int): Int? {
        val before = last
        last = distance
        if (before == null || distance < before) return null
        val mark = (distance / every).toInt()
        return if (mark > (before / every).toInt()) mark * every else null
    }

    companion object {
        /** About twenty minutes on the highway. */
        fun every(units: Units) = if (units == Units.MILES) 20 else 30
    }
}

/** What is told besides the distance. It changes from mark to mark, so that one goes on listening. */
enum class MileFact { DISTANCE, TIME, AVERAGE, FUEL }

fun factAt(mark: Int, every: Int): MileFact = MileFact.entries[(mark / every - 1).mod(MileFact.entries.size)]
