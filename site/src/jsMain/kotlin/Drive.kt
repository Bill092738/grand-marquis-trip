import io.github.bill092738.tripcomputer.core.ClimbMeter
import io.github.bill092738.tripcomputer.core.Fix
import io.github.bill092738.tripcomputer.core.TripMeter
import io.github.bill092738.tripcomputer.core.metersToMiles
import io.github.bill092738.tripcomputer.core.mphToMps
import io.github.bill092738.tripcomputer.core.mpsToMph
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** For so many [seconds] towards [heading], getting to [mph] and keeping it. */
private class Leg(val seconds: Int, val mph: Double, val heading: Float)

/** Out of town, along a highway and into the next town, over and over. */
private val ROAD = listOf(
    Leg(45, 28.0, 90f), Leg(20, 0.0, 90f), Leg(60, 41.0, 45f), Leg(240, 64.0, 40f), Leg(420, 68.0, 20f),
    Leg(150, 55.0, 350f), Leg(60, 34.0, 300f), Leg(25, 0.0, 300f),
)

/** An invented drive, second by second. It only makes up what GPS would say; the rest is worked out by the app's own code. */
class Drive {
    private val meter = TripMeter()
    private val climb = ClimbMeter()
    private var second = 0
    private var lat = 40.0
    private var lon = -100.0
    private var roadM = 0.0

    var speedMph = 0.0; private set
    var heading = ROAD.first().heading; private set
    var altitudeM = 300.0; private set
    val miles get() = metersToMiles(meter.distanceM)
    val topMph get() = mpsToMph(meter.maxSpeedMps)
    val climbM get() = climb.climbM ?: 0.0
    val descentM get() = climb.descentM ?: 0.0
    val ms get() = second * 1000L

    init { report() }

    fun step() {
        second++
        var at = second % ROAD.sumOf { it.seconds }
        val leg = ROAD.first { at -= it.seconds; at < 0 }
        speedMph = if (speedMph < leg.mph) minOf(leg.mph, speedMph + 2.5) else maxOf(leg.mph, speedMph - 4)
        if (speedMph > 4) heading = leg.heading
        val m = mphToMps(speedMph)
        roadM += m
        lat += m * cos(heading * PI / 180) / 111_035
        lon += m * sin(heading * PI / 180) / (111_320 * cos(lat * PI / 180))
        altitudeM = 300 + 45 * sin(roadM / 3500)
        report()
    }

    private fun report() {
        val fix = Fix(ms, lat, lon, 5f, mphToMps(speedMph), heading, altitudeM)
        meter.add(fix)
        climb.add(fix, speedMph > 1)
    }
}
