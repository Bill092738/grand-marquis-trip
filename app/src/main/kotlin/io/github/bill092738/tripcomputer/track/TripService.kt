package io.github.bill092738.tripcomputer.track

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import io.github.bill092738.tripcomputer.App
import io.github.bill092738.tripcomputer.MainActivity
import io.github.bill092738.tripcomputer.R
import io.github.bill092738.tripcomputer.core.Units
import io.github.bill092738.tripcomputer.data.Settings
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Records the trip. Runs in the foreground, so it goes on behind Google Maps and a locked screen. */
class TripService : LifecycleService() {
    private val app get() = application as App
    private val tracker get() = app.tracker
    private var recording: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            PAUSE -> lifecycleScope.launch { tracker.pause() }
            RESUME -> lifecycleScope.launch { tracker.resume() }
            STOP -> stop(intent.getLongExtra(AT, 0).takeIf { it > 0 })
            // No intent: the system killed the process and brought the service back.
            else -> if (!record(restarted = intent == null)) return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun record(restarted: Boolean): Boolean {
        try {
            ServiceCompat.startForeground(this, NOTIFICATION, notification(Live(), Settings()), FOREGROUND_SERVICE_TYPE_LOCATION)
        } catch (e: Exception) {
            // Not allowed from the background, or no permission. The trip is safe in the database,
            // and opening the app goes on with it.
            Log.e(TAG, "cannot run in the foreground", e)
            stopSelf()
            return false
        }
        if (recording != null) return true
        recording = lifecycleScope.launch {
            if (restarted && !tracker.hasUnfinished()) return@launch finish()
            tracker.start()
            // The car may have gone just before the process was killed.
            app.carLink.watch()
            launch {
                combine(tracker.live, app.settings.settings, ::notification).collect {
                    getSystemService(NotificationManager::class.java).notify(NOTIFICATION, it)
                }
            }
            app.fixes.collect(tracker::onFix)
        }
        return true
    }

    private fun stop(at: Long?) {
        lifecycleScope.launch {
            tracker.finish(at)
            finish()
        }
    }

    private fun finish() {
        recording?.cancel()
        recording = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notification(live: Live, settings: Settings): Notification {
        val trip = live.trip
        val paused = trip?.pausedAt != null
        val km = settings.units == Units.KILOMETERS
        val text = getString(
            if (km) R.string.notification_km else R.string.notification_mi,
            settings.units.distance(trip?.distanceMi ?: 0.0),
            settings.units.speed(live.speedMph ?: 0.0).roundToInt(),
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_gauge)
            .setContentTitle(getString(if (paused) R.string.state_paused else R.string.state_recording))
            .setContentText(text)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(0, getString(if (paused) R.string.resume else R.string.pause), action(if (paused) RESUME else PAUSE))
            .addAction(0, getString(R.string.end_trip), action(STOP))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun action(name: String) =
        PendingIntent.getService(this, 0, intent(this, name), PendingIntent.FLAG_IMMUTABLE)

    companion object {
        private const val TAG = "TripService"
        private const val NOTIFICATION = 1
        private const val CHANNEL = "trip"
        const val START = "start"
        const val PAUSE = "pause"
        const val RESUME = "resume"
        const val STOP = "stop"
        /** With [STOP]: when the trip was over, epoch milliseconds. */
        const val AT = "at"

        fun intent(context: Context, action: String) = Intent(context, TripService::class.java).setAction(action)

        fun start(context: Context) = ContextCompat.startForegroundService(context, intent(context, START))

        fun createChannel(context: Context) {
            val channel = NotificationChannel(CHANNEL, context.getString(R.string.channel_trip), NotificationManager.IMPORTANCE_LOW)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
