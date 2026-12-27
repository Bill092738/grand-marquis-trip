package io.github.bill092738.tripcomputer.core

import android.os.SystemClock

/**
 * The time, epoch milliseconds, but running evenly: when the phone corrects its clock on the road,
 * neither a trip's duration nor the age of a fix may jump with it.
 */
object Clock {
    private val boot = System.currentTimeMillis() - SystemClock.elapsedRealtime()
    fun now(): Long = at(SystemClock.elapsedRealtime())
    fun at(elapsedRealtimeMs: Long): Long = boot + elapsedRealtimeMs
}
