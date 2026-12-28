package io.github.bill092738.tripcomputer.track

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.altitude.AltitudeConverter
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import io.github.bill092738.tripcomputer.core.Clock
import io.github.bill092738.tripcomputer.core.Fix
import io.github.bill092738.tripcomputer.core.Geoid
import java.io.IOException
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

private const val TAG = "Locations"

/** A height from GPS this much older than the position is still where the car is. */
private const val HEIGHT_AGE_NS = 3_000_000_000L

/** What Google makes of all sensors, and the last from GPS alone if it is as new. */
private class Both(val fused: Location, val gps: Location?)

/**
 * A fix every second for as long as it is collected. The height is from GPS alone: the one in the fused
 * position can stand still for minutes while the road climbs.
 */
@RequiresPermission(ACCESS_FINE_LOCATION)
fun locations(context: Context): Flow<Fix> = callbackFlow<Both> {
    val client = LocationServices.getFusedLocationProviderClient(context)
    // All on the main thread.
    var gps: Location? = null
    val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (l in result.locations) trySend(Both(l, gps?.takeIf { abs(l.elapsedRealtimeNanos - it.elapsedRealtimeNanos) <= HEIGHT_AGE_NS }))
        }
    }
    // Before Android 11 these have no default, and leaving one out is a crash.
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) { gps = location }
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }
    val manager = context.getSystemService(LocationManager::class.java)
    if (LocationManager.GPS_PROVIDER in manager.allProviders) {
        manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0f, listener, Looper.getMainLooper())
    }
    val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000)
        .setMinUpdateIntervalMillis(1000)
        .setMaxUpdateDelayMillis(0)
        .build()
    client.requestLocationUpdates(request, callback, Looper.getMainLooper()).addOnFailureListener { close(it) }
    awaitClose {
        client.removeLocationUpdates(callback)
        manager.removeUpdates(listener)
    }
}.buffer(Channel.UNLIMITED).seaLevel(context).flowOn(Dispatchers.IO)

/** Where the height above the sea comes from. */
private enum class Source { FIX, ANDROID, GRID }

/** As a fix, with the height above the sea: Android's own if it has one, else worked out with our [Geoid]. Neither needs the internet. */
private fun Flow<Both>.seaLevel(context: Context): Flow<Fix> = flow {
    val android = if (Build.VERSION.SDK_INT >= 34) AndroidSeaLevel(context) else null
    val geoid by lazy { Geoid(context.assets.open("geoid.bin").use { it.readBytes() }) }
    var last: Source? = null
    collect { both ->
        val l = both.fused
        val high = both.gps?.takeIf { it.hasAltitude() }
        val own = if (Build.VERSION.SDK_INT >= 34) high?.let { android?.of(it) } else null
        val source = own?.second ?: if (high != null) Source.GRID else null
        if (source != null && source != last) {
            Log.i(TAG, "height above the sea: $source")
            last = source
        }
        emit(
            Fix(
                timeMs = Clock.at(l.elapsedRealtimeNanos / 1_000_000),
                lat = l.latitude,
                lon = l.longitude,
                accuracyM = if (l.hasAccuracy()) l.accuracy else Float.MAX_VALUE,
                speedMps = if (l.hasSpeed()) l.speed.toDouble() else null,
                bearing = if (l.hasBearing()) l.bearing else null,
                altitudeM = own?.first ?: high?.let { geoid.aboveSea(it.altitude, it.latitude, it.longitude) },
                altitudeEstimated = source == Source.GRID,
                altitudeAccuracyM = high?.takeIf { it.hasVerticalAccuracy() }?.verticalAccuracyMeters,
            ),
        )
    }
}

/** Many phones put the height above the sea into the fix; for the others Android 14 can add it. */
@RequiresApi(34)
private class AndroidSeaLevel(private val context: Context) {
    private val converter = AltitudeConverter()

    fun of(l: Location): Pair<Double, Source>? {
        if (l.hasMslAltitude()) return l.mslAltitudeMeters to Source.FIX
        if (!l.hasAltitude()) return null
        try {
            converter.addMslAltitudeToLocation(context, l)
        } catch (e: IOException) {
            Log.w(TAG, "no height above the sea", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "no height above the sea", e)
        }
        return if (l.hasMslAltitude()) l.mslAltitudeMeters to Source.ANDROID else null
    }
}
