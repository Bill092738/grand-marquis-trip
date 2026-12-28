package io.github.bill092738.tripcomputer.core

import kotlin.math.roundToInt

enum class Point { N, NE, E, SE, S, SW, W, NW }

/** The nearest of the eight points. */
fun pointOf(degrees: Float): Point = Point.entries[(degrees / 45).roundToInt().mod(8)]

/** Whole degrees from 0 to 359. */
fun wholeDegrees(degrees: Float): Int = degrees.roundToInt().mod(360)

/**
 * Where the car is heading. GPS only knows it from moving: below walking pace it turns in circles, so
 * the last good heading stays.
 */
fun heading(before: Float?, bearing: Float?, speedMph: Double): Float? = if (bearing != null && speedMph >= HEADING_FROM_MPH) bearing else before

const val HEADING_FROM_MPH = 4.0
