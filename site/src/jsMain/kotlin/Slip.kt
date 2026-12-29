import io.github.bill092738.tripcomputer.core.CarInfo
import io.github.bill092738.tripcomputer.core.Row
import io.github.bill092738.tripcomputer.core.SITE
import io.github.bill092738.tripcomputer.core.SITE_QR
import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.core.clock
import io.github.bill092738.tripcomputer.core.receipt
import io.github.bill092738.tripcomputer.core.shownAltitude
import kotlin.js.Date
import kotlin.math.roundToInt
import kotlinx.browser.document
import org.w3c.dom.Element

private const val SVG = "http://www.w3.org/2000/svg"

/** The slip of a [drive]: its rows and its QR code are those of the app. */
fun printSlip(drive: Drive, at: Date, language: String, t: Said) {
    val average = drive.miles / (drive.ms / 3_600_000.0)
    fun feet(m: Double) = "${shownAltitude(m, Units.MILES)} ft"
    val day = at.asDynamic().toLocaleString(language, js("({ dateStyle: 'medium', timeStyle: 'short' })")) as String
    val rows = receipt(
        title = t.receipt,
        date = day,
        car = CarInfo("2001", "Mercury", "Grand Marquis", engine = "4.6L V8"),
        facts = t.facts.zip(listOf(
            "${drive.miles.fixed(1)} mi", clock(drive.ms), "${average.roundToInt()} mph", "${drive.topMph.roundToInt()} mph",
            feet(drive.climbM), feet(drive.descentM), "${SAMPLE_MPG.fixed(1)} mpg", dollars(drive.miles * SAMPLE_PER_MILE),
        )),
        note = "", track = false, end = t.thanks,
    )
    val slip = id("slip")
    slip.textContent = ""
    rows.mapNotNull(::printed).forEach(slip::appendChild)
}

private fun part(kind: String, vararg inside: Any): Element = document.createElement("div").apply {
    className = "slip-$kind"
    append(*inside)
}

private fun text(of: String): Element = document.createElement("span").apply { textContent = of }

private fun printed(row: Row): Element? = when (row) {
    is Row.Title -> part("title", row.text)
    is Row.Middle -> part("middle", row.text)
    is Row.Fact -> part("fact", text(row.name), text(row.value))
    Row.Rule -> part("rule")
    Row.Track -> null
    Row.About -> {
        val (host, path) = SITE.removePrefix("https://").removeSuffix("/").split("/", limit = 2)
        part("about", code(), part("address", text("Grand Marquis Trip"), text(host), text("/$path")))
    }
}

private fun code(): Element = document.createElementNS(SVG, "svg").apply {
    setAttribute("viewBox", "0 0 ${SITE_QR.size} ${SITE_QR.size}")
    setAttribute("role", "img")
    setAttribute("aria-label", "QR: $SITE")
    val squares = SITE_QR.withIndex().joinToString("") { (y, line) -> line.withIndex().filter { it.value == '#' }.joinToString("") { (x, _) -> "M$x,${y}h1v1h-1z" } }
    append(document.createElementNS(SVG, "path").apply { setAttribute("d", squares) })
}
