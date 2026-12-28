package io.github.bill092738.tripcomputer.track

import android.content.Context
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.core.Beep
import io.github.bill092738.tripcomputer.core.EPA_MPG
import io.github.bill092738.tripcomputer.core.MileFact
import io.github.bill092738.tripcomputer.core.Milestones
import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.core.averageMpg
import io.github.bill092738.tripcomputer.core.factAt
import io.github.bill092738.tripcomputer.data.Db
import io.github.bill092738.tripcomputer.data.Memory
import io.github.bill092738.tripcomputer.data.Mile
import io.github.bill092738.tripcomputer.data.Settings
import io.github.bill092738.tripcomputer.sound.Speaker
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull

/** Every twenty miles of a journey a line, or a few notes: for the distance covered, and to keep one awake. */
class MileVoice(private val context: Context, private val db: Db, private val settings: StateFlow<Settings>, private val beep: (Beep) -> Unit) {
    private val marks = Milestones()
    private val speaker = Speaker(context)

    suspend fun run() {
        // While a line is spoken the car drives on; only where it is afterwards matters.
        db.trips().memories().mapNotNull { all -> all.find { it.id == Memory.JOURNEY } }.conflate().collect { journey ->
            val units = settings.value.units
            val mark = marks.passed(units.distance(journey.distanceMi), Milestones.every(units)) ?: return@collect
            tell(mark, journey)
        }
    }

    suspend fun tell(mark: Int, journey: Memory) {
        val s = settings.value
        if (!s.sounds || s.mile == Mile.OFF) return
        val spoken = s.mile == Mile.VOICE && speaker.say(line(mark, journey, s.units), context.resources.configuration.locales[0])
        if (!spoken) beep(Beep.ARPEGGIO)
    }

    private suspend fun line(mark: Int, journey: Memory, units: Units): String {
        val r = context.resources
        val miles = units == Units.MILES
        val far = r.getString(if (miles) R.string.say_miles else R.string.say_km, mark)
        return when (factAt(mark, Milestones.every(units))) {
            MileFact.DISTANCE -> r.getString(R.string.say_distance, far)
            MileFact.TIME -> {
                val minutes = (journey.durationMs / 60_000).toInt()
                val rest = r.getQuantityString(R.plurals.say_minutes, minutes % 60, minutes % 60)
                val time = if (minutes < 60) rest else r.getQuantityString(R.plurals.say_hours, minutes / 60, minutes / 60) + " " + rest
                r.getString(R.string.say_time, far, time)
            }
            MileFact.AVERAGE -> {
                val hours = journey.durationMs / 3_600_000.0
                val speed = if (hours > 0) units.speed(journey.distanceMi / hours).roundToInt() else 0
                r.getString(if (miles) R.string.say_average_mph else R.string.say_average_kmh, far, speed)
            }
            MileFact.FUEL -> {
                val gallons = journey.distanceMi / (averageMpg(db.fuel().all().first()) ?: EPA_MPG)
                val amount = units.fuel(gallons).roundToInt().coerceAtLeast(1)
                r.getString(R.string.say_fuel, far, r.getQuantityString(if (miles) R.plurals.say_gallons else R.plurals.say_liters, amount, amount))
            }
        }
    }
}
