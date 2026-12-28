package io.github.bill092738.tripcomputer.track

import io.github.bill092738.tripcomputer.core.Beep
import io.github.bill092738.tripcomputer.core.SpeedWatch
import io.github.bill092738.tripcomputer.data.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy

/**
 * Speaks up on the way. It follows the fixes wherever they come from: the service while a trip is
 * recorded, also behind other apps, or the screen alone.
 */
class CoPilot(private val live: StateFlow<Live>, private val settings: StateFlow<Settings>, private val beep: (Beep) -> Unit) {
    private val _tooFast = MutableStateFlow(false)
    /** Over the second limit; the display gets a red border. */
    val tooFast: StateFlow<Boolean> = _tooFast.asStateFlow()

    private val watch = SpeedWatch()

    suspend fun run() {
        live.distinctUntilChangedBy { it.fixAt }.collectLatest {
            if (it.fixAt == null) return@collectLatest
            speed(it.speedMph, it.fixAt)
            // No fix after this one, as in a tunnel: nobody knows how fast the car is.
            delay(GPS_LOST_MS)
            speed(null, it.fixAt + GPS_LOST_MS)
        }
    }

    private fun speed(mph: Double?, at: Long) {
        val s = settings.value
        if (s.speedWarnings) when (watch.on(mph, at, s.remindMph, s.warnMph)) {
            SpeedWatch.Say.REMIND -> beep(Beep.POLITE)
            SpeedWatch.Say.WARN -> beep(Beep.HARSH)
            null -> {}
        } else watch.reset()
        _tooFast.value = watch.tooFast
    }

    private companion object {
        const val GPS_LOST_MS = 4000L
    }
}
