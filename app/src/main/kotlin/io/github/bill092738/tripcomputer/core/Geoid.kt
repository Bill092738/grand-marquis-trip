package io.github.bill092738.tripcomputer.core

import kotlin.math.floor

/**
 * How far the sea, continued under the land, lies above the ellipsoid GPS measures heights from: EGM96 in
 * whole metres at every whole degree, the south pole and 180° W first (tools/geoid.py). In between it is off
 * by 0.4 m in the lower 48 states and 0.5 m in the world (rms), 3.6 m and 14 m at the worst.
 */
class Geoid(private val grid: ByteArray) {
    init {
        require(grid.size == ROWS * COLUMNS) { "${grid.size} bytes" }
    }

    /** In metres; below zero where the sea is under the ellipsoid, as in all of the lower 48 states. */
    fun height(lat: Double, lon: Double): Double {
        val y = (lat + 90).coerceIn(0.0, 180.0)
        val x = (lon + 180).mod(360.0)
        val row = y.toInt().coerceAtMost(ROWS - 2)
        val column = floor(x).toInt()
        fun at(r: Int, c: Int) = grid[r * COLUMNS + c % COLUMNS].toDouble()
        fun along(r: Int) = at(r, column) + (at(r, column + 1) - at(r, column)) * (x - column)
        return along(row) + (along(row + 1) - along(row)) * (y - row)
    }

    /** The height above the sea of a place this high above the ellipsoid. */
    fun aboveSea(ellipsoidM: Double, lat: Double, lon: Double) = ellipsoidM - height(lat, lon)

    private companion object {
        const val ROWS = 181
        const val COLUMNS = 360
    }
}
