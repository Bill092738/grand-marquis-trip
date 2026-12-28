package io.github.bill092738.tripcomputer.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import io.github.bill092738.tripcomputer.core.Beep
import io.github.bill092738.tripcomputer.core.SAMPLE_RATE
import io.github.bill092738.tripcomputer.core.render
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** Follows the volume of music, as the phone is heard through the car's radio. */
val SOUND: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

/** Music goes quieter while [this] is held. */
fun softerMusic(sound: AudioAttributes): AudioFocusRequest =
    AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(sound).build()

/** Whether a navigation app is giving directions right now. */
fun AudioManager.navigationSpeaks(): Boolean =
    activePlaybackConfigurations.any { it.audioAttributes.usage == AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE }

/** Plays the beeps, one after another. A phone that cannot play one stays silent; nothing else depends on it. */
class Buzzer(context: Context) {
    @Volatile var muted = false

    private val audio = context.getSystemService(AudioManager::class.java)
    private val thread = Executors.newSingleThreadExecutor { Thread(it, "buzzer").apply { isDaemon = true } }
    private val waiting = AtomicInteger()
    private val rendered = HashMap<Beep, ShortArray>()

    fun play(beep: Beep) {
        // A tick that comes late belongs to no key any more.
        if (muted || (beep == Beep.TICK && waiting.get() > 0)) return
        waiting.incrementAndGet()
        thread.execute {
            try {
                if (!muted) sound(beep)
            } catch (e: Exception) {
                Log.w("Buzzer", "$beep not played", e)
            } finally {
                waiting.decrementAndGet()
            }
        }
    }

    private fun sound(beep: Beep) {
        // The silence at the end keeps the last tone from being cut off.
        val pcm = rendered.getOrPut(beep) { render(beep.tones).let { it.copyOf(it.size + SAMPLE_RATE * TAIL_MS / 1000) } }
        val focus = if (beep == Beep.TICK) null else softerMusic(SOUND)
        val track = AudioTrack.Builder()
            .setAudioAttributes(SOUND)
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(SAMPLE_RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            if (audio.navigationSpeaks()) track.setVolume(UNDER_NAVIGATION)
            focus?.let(audio::requestAudioFocus)
            track.play()
            Thread.sleep(pcm.size * 1000L / SAMPLE_RATE)
        } finally {
            track.release()
            focus?.let(audio::abandonAudioFocusRequest)
        }
    }

    private companion object {
        const val TAIL_MS = 60
        const val UNDER_NAVIGATION = 0.3f
    }
}
