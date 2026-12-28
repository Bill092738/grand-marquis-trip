package io.github.bill092738.tripcomputer.core

/** What the owner says about the car. Everything can be left out. */
data class CarInfo(val year: String = "", val make: String = "", val model: String = "", val trim: String = "", val engine: String = "") {
    val blank get() = lines().isEmpty()

    /** As printed: the name of the car, and its engine below. What is blank takes no room. */
    fun lines(): List<String> =
        listOf(listOf(year, make, model, trim).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" "), engine.trim()).filter { it.isNotEmpty() }
}

/** One row of a printed slip. */
sealed interface Row {
    data class Title(val text: String) : Row
    data class Middle(val text: String) : Row
    data class Fact(val name: String, val value: String) : Row
    data object Rule : Row
    data object Track : Row
    /** The small print: the app and where to get it. */
    data object About : Row
}

fun receipt(title: String, date: String, car: CarInfo, facts: List<Pair<String, String>>, note: String, track: Boolean, end: String): List<Row> = buildList {
    add(Row.Title(title))
    add(Row.Middle(date))
    add(Row.Rule)
    if (!car.blank) {
        car.lines().forEach { add(Row.Middle(it)) }
        add(Row.Rule)
    }
    facts.forEach { (name, value) -> add(Row.Fact(name, value)) }
    add(Row.Rule)
    if (track) {
        add(Row.Track)
        add(Row.Rule)
    }
    if (note.isNotBlank()) {
        add(Row.Middle(note.trim()))
        add(Row.Rule)
    }
    add(Row.Middle(end))
    add(Row.Rule)
    add(Row.About)
}

/** [text] in lines no wider than [width], broken between words where possible. */
fun wrap(text: String, width: Float, measure: (String) -> Float): List<String> {
    val lines = mutableListOf<String>()
    var line = ""
    for (word in text.split(' ', '\n').filter { it.isNotEmpty() }) {
        val longer = if (line.isEmpty()) word else "$line $word"
        if (measure(longer) <= width) { line = longer; continue }
        if (line.isNotEmpty()) lines += line
        line = ""
        // A word too long for any line, or Chinese, which has no spaces.
        for (c in word) {
            if (line.isNotEmpty() && measure(line + c) > width) { lines += line; line = "" }
            line += c
        }
    }
    if (line.isNotEmpty()) lines += line
    return lines
}
