package io.github.bill092738.tripcomputer.track

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.RequiresPermission
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import io.github.bill092738.tripcomputer.core.Fix
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow

/** A fix every second for as long as it is collected. */
@RequiresPermission(ACCESS_FINE_LOCATION)
fun locations(context: Context): Flow<Fix> = callbackFlow {
    val client = LocationServices.getFusedLocationProviderClient(context)
    // Fixes carry the time since boot, which never jumps; one offset for all makes it a date.
    val boot = System.currentTimeMillis() - SystemClock.elapsedRealtime()
    val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (l in result.locations) trySend(
                Fix(
                    timeMs = boot + l.elapsedRealtimeNanos / 1_000_000,
                    lat = l.latitude,
                    lon = l.longitude,
                    accuracyM = if (l.hasAccuracy()) l.accuracy else Float.MAX_VALUE,
                    speedMps = if (l.hasSpeed()) l.speed.toDouble() else null,
                    bearing = if (l.hasBearing()) l.bearing else null,
                ),
            )
        }
    }
    val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000)
        .setMinUpdateIntervalMillis(1000)
        .setMaxUpdateDelayMillis(0)
        .build()
    client.requestLocationUpdates(request, callback, Looper.getMainLooper()).addOnFailureListener { close(it) }
    awaitClose { client.removeLocationUpdates(callback) }
}.buffer(Channel.UNLIMITED)
