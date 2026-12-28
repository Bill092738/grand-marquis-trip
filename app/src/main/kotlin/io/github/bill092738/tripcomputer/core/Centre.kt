package io.github.bill092738.tripcomputer.core

/**
 * By how many dots a number has to move to the right to look centred. Each digit stands at the left of
 * its cell, with a gap after it; only the 1 has two empty dots before it.
 *
 * The gap differs from digit to digit, from 1 to 3 dots. The middle is taken for all, as otherwise the
 * whole number would twitch with its last digit. That leaves it at most a dot off.
 */
fun centreShift(number: String): Float {
    if (number.isEmpty()) return 0f
    val before = if (number.first() == '1') 2f else 0f
    val after = if (number.last().isDigit()) 1.75f else 1f
    return (after - before) / 2
}
