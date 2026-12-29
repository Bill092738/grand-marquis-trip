import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.core.centreShift
import io.github.bill092738.tripcomputer.core.hoursMinutes
import io.github.bill092738.tripcomputer.core.pointOf
import io.github.bill092738.tripcomputer.core.shownAltitude
import kotlin.js.Date
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.browser.window
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.KeyboardEvent

/** In the order of the rocker, as in the app. */
private enum class Item(val inMemory: Boolean = true) { TIME, ECONOMY(false), RANGE(false), DISTANCE, AVERAGE, TOP, SPEED(false), COMPASS(false), ALTITUDE, COST }

private class Memory(var miles: Double = 0.0, var ms: Double = 0.0, var top: Double = 0.0, var climb: Double = 0.0, var descent: Double = 0.0) {
    /** Says nothing yet for less than about 100 m, as in the app. */
    val average get() = if (miles >= 0.06 && ms > 0) miles / (ms / 3_600_000) else null
}

/** What earlier fill-ups would have told. */
const val SAMPLE_MPG = 18.0
const val SAMPLE_PER_MILE = 0.17
private const val SAMPLE_RANGE = 243.0

/** So that something happens while one looks. */
private const val TIMES = 10
private const val FRAME_MS = 500
private const val CLEAR_HOLD_MS = 2000
private const val DASHES = "---"

fun Double.fixed(decimals: Int): String = asDynamic().toFixed(decimals) as String
fun dollars(v: Double) = "$" + v.fixed(2)

/** The app's display and its keys, with a [Drive] instead of GPS. [ended] gets every drive that was brought to an end. */
class Display(private val said: () -> Said, private val ended: (Drive) -> Unit) {
    private var item = Item.AVERAGE
    private var drive: Drive? = null
    private var paused = false
    private var journey = Memory()
    private var total = Memory(1284.6, 1284.6 / 36 * 3_600_000, 74.0, 2140.0, 2095.0)
    private var inTotal = true
    private var driven = 0.0
    private var timer = 0

    init {
        id("key-up").onclick = { step(-1) }
        id("key-down").onclick = { step(1) }
        id("key-start").onclick = { start() }
        id("key-pause").onclick = { paused = !paused; show() }
        id("key-end").onclick = { end() }
        val ok = id("key-ok")
        holding(ok, { inTotal = !inTotal; show() }) {
            if (item.inMemory) { if (inTotal) total = Memory() else journey = Memory() }
            show()
        }
        window.setInterval({ clock() }, 1000)
        window.addEventListener("resize", { show() })
        show()
    }

    private fun step(by: Int) {
        item = Item.entries[(item.ordinal + by).mod(Item.entries.size)]
        show()
    }

    private fun start() {
        drive = Drive()
        paused = false
        inTotal = false
        journey = Memory()
        item = Item.SPEED
        timer = window.setInterval({ if (!paused) { repeat(TIMES * FRAME_MS / 1000) { drive() }; show() } }, FRAME_MS)
        show()
        id("key-pause").focus()
    }

    private fun drive() {
        val d = drive ?: return
        val miles = d.miles; val climb = d.climbM; val descent = d.descentM
        d.step()
        driven += d.miles - miles
        for (m in listOf(journey, total)) {
            m.miles += d.miles - miles
            m.ms += 1000
            m.top = maxOf(m.top, d.speedMph)
            m.climb += d.climbM - climb
            m.descent += d.descentM - descent
        }
    }

    private fun end() {
        window.clearInterval(timer)
        val d = drive ?: return
        drive = null
        show()
        id("key-start").focus()
        if (d.miles > 0.05) ended(d)
    }

    private fun clock() {
        val now = Date()
        fun two(n: Int) = n.toString().padStart(2, '0')
        id("lcd-clock").textContent = "${two(now.getHours())}:${two(now.getMinutes())}:${two(now.getSeconds())}"
    }

    fun show() {
        val t = said()
        val d = drive
        val memory = if (inTotal) total else journey
        clock()
        id("lcd-state").textContent = if (d == null) t.standby else if (paused) t.paused else "● ${t.recording}"
        id("lcd-gps").textContent = if (d == null) t.searching else "GPS ±16 ft"
        id("key-start").hidden = d != null
        id("key-pause").hidden = d == null
        id("key-end").hidden = d == null
        id("key-pause").textContent = if (paused) t.resume else t.pause
        id("key-pause").classList.toggle("key--lit", paused)

        val speed = d?.speedMph?.roundToInt()?.toString() ?: DASHES
        val average = memory.average?.roundToInt()?.toString() ?: DASHES
        val distance = memory.miles.fixed(1)
        val range = ((SAMPLE_RANGE - driven).coerceAtLeast(0.0) / 5).toInt() * 5
        var why = ""
        val (value, unit) = when (item) {
            Item.TIME -> hoursMinutes(memory.ms.toLong()) to "h"
            Item.ECONOMY -> SAMPLE_MPG.fixed(1) to "mpg"
            Item.RANGE -> "$range" to "mi"
            Item.DISTANCE -> distance to "mi"
            Item.AVERAGE -> average to "mph"
            Item.TOP -> (if (memory.top > 0) "${memory.top.roundToInt()}" else DASHES) to "mph"
            Item.SPEED -> speed to "mph"
            Item.COMPASS -> if (d == null) DASHES to "" else t.points[pointOf(d.heading).ordinal] to "${d.heading.roundToInt()}°"
            Item.ALTITUDE -> {
                fun feet(m: Double) = shownAltitude(m, Units.MILES)
                why = "▲${feet(memory.climb)}  ▼${feet(memory.descent)} ft"
                (if (d == null) DASHES else "${feet(d.altitudeM)}") to "ft"
            }
            Item.COST -> dollars(memory.miles * SAMPLE_PER_MILE) to "${dollars(SAMPLE_PER_MILE)}/mi"
        }
        id("lcd-label").textContent = t.items[item.ordinal]
        id("lcd-memory").hidden = !item.inMemory
        id("lcd-memory-name").textContent = if (inTotal) t.total else t.journey
        id("lcd-memory-number").textContent = if (inTotal) "2" else "1"
        big(value)
        id("lcd-unit").textContent = unit
        id("lcd-why").textContent = why

        val below = listOf(
            Item.SPEED to ("mph" to speed), Item.AVERAGE to ("${t.averageShort} mph" to average),
            Item.DISTANCE to ("${if (inTotal) t.totalShort else t.tripShort} mi" to distance), Item.RANGE to (t.rangeShort to "$range"),
        ).filter { it.first != item }.take(3)
        for ((i, column) in below.withIndex()) {
            id("lcd-name-$i").textContent = column.second.first
            id("lcd-value-$i").textContent = column.second.second
        }
    }

    /** As large as it fits in whole pixels to the dot, and as if there were always three digits, so that it does not jump. */
    private fun big(value: String) {
        val number = id("lcd-number")
        val room = id("lcd-big")
        val dots = value.sumOf { c -> when { c == '.' || c == ':' -> 3; c == 'W' -> 11; c >= '\u3000' -> 13; else -> 8 }.toInt() }
        var px = floor(minOf(room.clientWidth.toDouble() / maxOf(dots, 24), room.clientHeight / 14.0)).coerceAtLeast(2.0)
        // Chinese has halves of dots.
        if (value.any { it >= '\u3000' }) px -= px % 2
        number.style.fontSize = "${px * 12}px"
        number.style.transform = "translateX(${centreShift(value) * px}px)"
        number.textContent = value
    }

    /** [tap] for a press, [hold] for one of two seconds, with a finger, a mouse or the space bar. */
    private fun holding(key: HTMLElement, tap: () -> Unit, hold: () -> Unit) {
        var waiting = 0
        var held = false
        fun down() {
            window.clearTimeout(waiting)
            held = false
            waiting = window.setTimeout({ held = true; hold() }, CLEAR_HOLD_MS)
        }
        fun up() = window.clearTimeout(waiting)
        key.addEventListener("pointerdown", { down() })
        for (e in listOf("pointerup", "pointerleave", "pointercancel", "blur", "keyup")) key.addEventListener(e, { up() })
        key.addEventListener("keydown", { e -> if ((e as KeyboardEvent).key == " " && !e.repeat) down() })
        key.addEventListener("contextmenu", { it.preventDefault() })
        key.addEventListener("click", { if (!held) tap(); held = false })
    }
}
