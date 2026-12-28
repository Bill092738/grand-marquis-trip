package io.github.bill092738.tripcomputer.ui

import android.app.Activity
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
import io.github.bill092738.tripcomputer.core.Dimmer
import kotlin.math.abs
import kotlinx.coroutines.delay

fun hasLightSensor(activity: Activity) = activity.getSystemService(SensorManager::class.java).getDefaultSensor(Sensor.TYPE_LIGHT) != null

private fun Activity.brightness(level: Float) {
    window.attributes = window.attributes.apply { screenBrightness = level }
}

/** Sets the brightness of this app's window by the light sensor until cancelled, and then leaves it to the phone again. */
suspend fun dimByLight(activity: Activity) {
    val sensors = activity.getSystemService(SensorManager::class.java)
    val sensor = sensors.getDefaultSensor(Sensor.TYPE_LIGHT) ?: return
    var lux: Float? = null
    val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) { lux = event.values[0] }
        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {}
    }
    sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    try {
        val dimmer = Dimmer()
        var shown = -1f
        while (true) {
            // The sensor only speaks up when the light changes; the brightness still has to follow.
            lux?.let {
                val level = dimmer.on(it, SystemClock.elapsedRealtime())
                if (abs(level - shown) >= 0.01f) { activity.brightness(level); shown = level }
            }
            delay(200)
        }
    } finally {
        sensors.unregisterListener(listener)
        activity.brightness(BRIGHTNESS_OVERRIDE_NONE)
    }
}
