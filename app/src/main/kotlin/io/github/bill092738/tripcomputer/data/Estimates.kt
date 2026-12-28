package io.github.bill092738.tripcomputer.data

import io.github.bill092738.tripcomputer.core.EPA_MPG
import io.github.bill092738.tripcomputer.core.averageMpg
import io.github.bill092738.tripcomputer.core.gallonsLeft
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** An estimate. [assumed]: by the EPA's figure, as there is no average yet. */
data class Range(val miles: Double, val assumed: Boolean)

/** Null before the first full tank. */
@OptIn(ExperimentalCoroutinesApi::class)
fun Db.range(): Flow<Range?> = fuel().all().flatMapLatest { fills ->
    val last = fills.lastOrNull() ?: return@flatMapLatest flowOf(null)
    val average = averageMpg(fills)
    val mpg = average ?: EPA_MPG
    combine(fuel().milesSince(last.timestamp), fuel().vehicle(DEFAULT_VEHICLE)) { miles, car ->
        gallonsLeft(fills, miles, (car ?: DEFAULT_CAR).tankCapacityGal, mpg)?.let { Range(it * mpg, average == null) }
    }
}

/** Where the odometer should be by now. Null before the first fill-up. */
@OptIn(ExperimentalCoroutinesApi::class)
fun Db.odometer(): Flow<Double?> = fuel().all().flatMapLatest { fills ->
    val last = fills.lastOrNull() ?: return@flatMapLatest flowOf(null)
    fuel().milesSince(last.timestamp).map { last.odometerMi + it }
}
