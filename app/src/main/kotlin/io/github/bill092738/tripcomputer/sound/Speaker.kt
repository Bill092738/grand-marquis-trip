package io.github.bill092738.tripcomputer.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private val SPEECH: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
    .build()

/** Reads a line aloud with the phone's own voice. */
class Speaker(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)

    /** False if the phone has no voice for [locale] that works without the internet. */
    suspend fun say(text: String, locale: Locale): Boolean {
        val ready = CompletableDeferred<Boolean>()
        val voice = TextToSpeech(context) { ready.complete(it == TextToSpeech.SUCCESS) }
        try {
            if (withTimeoutOrNull(START_MS) { ready.await() } != true) return false
            if (voice.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) return false
            // Some voices send the text to a server. This app sends nothing anywhere.
            if (voice.voice?.isNetworkConnectionRequired != false) {
                val local = voice.voices.orEmpty().filter {
                    it.locale.language == locale.language && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features
                }.maxByOrNull { it.quality } ?: return false
                voice.voice = local
            }
            voice.setAudioAttributes(SPEECH)
            speak(voice, text)
            return true
        } catch (e: RuntimeException) {
            // The voice is another app, and may be in any state.
            Log.w("Speaker", "not spoken", e)
            return false
        } finally {
            voice.shutdown()
        }
    }

    private suspend fun speak(voice: TextToSpeech, text: String) {
        // Directions first; after that the line is still news.
        withTimeoutOrNull(WAIT_MS) { while (audio.navigationSpeaks()) delay(500) } ?: return
        if (audio.mode != AudioManager.MODE_NORMAL) return // A phone call.
        val done = CompletableDeferred<Unit>()
        voice.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { done.complete(Unit) }
            override fun onStop(id: String?, interrupted: Boolean) { done.complete(Unit) }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { done.complete(Unit) }
        })
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(SPEECH)
            // Somebody else has something to say: stop talking.
            .setOnAudioFocusChangeListener { if (it < 0) voice.stop() }
            .build()
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        try {
            voice.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "line")
            withTimeoutOrNull(LONGEST_MS) { done.await() }
        } finally {
            audio.abandonAudioFocusRequest(focus)
        }
    }

    private companion object {
        const val START_MS = 5_000L
        const val WAIT_MS = 20_000L
        const val LONGEST_MS = 15_000L
    }
}
