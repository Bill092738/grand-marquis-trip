package io.github.bill092738.tripcomputer.core

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

const val SAMPLE_RATE = 44_100

/** What a piezo buzzer in a car of the 1980s can do. [duty] is how much of a period is high. */
enum class Wave(val duty: Double) { SQUARE(0.5), PULSE(0.125), SINE(0.0) }

/** One tone, or silence if [hz] is 0. [level] is 0 to 1. */
data class Tone(val hz: Double, val ms: Int, val wave: Wave = Wave.SQUARE, val level: Double = 0.3)

private fun rest(ms: Int) = Tone(0.0, ms)

/** Every sound of the app. All of them are made in code; there are no recordings. */
enum class Beep(val tones: List<Tone>) {
    /** A key was pressed. */
    TICK(listOf(Tone(2000.0, 12, level = 0.12))),
    /** Something was started or saved. */
    CONFIRM(listOf(Tone(1000.0, 70), Tone(1500.0, 110))),
    WARNING(List(3) { listOf(Tone(1800.0, 110), rest(80)) }.flatten()),
    /** A reminder that does not insist. */
    POLITE(listOf(Tone(880.0, 120, Wave.SINE, 0.5), rest(90), Tone(880.0, 120, Wave.SINE, 0.5))),
    /** Two low tones against each other. */
    HARSH(List(4) { listOf(Tone(330.0, 70, Wave.PULSE, 0.6), Tone(415.0, 70, Wave.PULSE, 0.6)) }.flatten()),
    /** C, E, G, C: miles well driven. */
    ARPEGGIO(listOf(523.25, 659.26, 783.99).map { Tone(it, 90) } + Tone(1046.50, 220));

    val ms get() = tones.sumOf { it.ms }
}

/** The wave at [phase], counted in periods; from -1 to 1. */
fun oscillator(wave: Wave, phase: Double): Double {
    val at = phase - kotlin.math.floor(phase)
    return if (wave == Wave.SINE) sin(2 * PI * at) else if (at < wave.duty) 1.0 else -1.0
}

/** Rises and falls over a few milliseconds, so that a tone does not start or end with a click. */
fun envelope(sample: Int, of: Int, ramp: Int): Double {
    val r = minOf(ramp, of / 2).coerceAtLeast(1)
    return minOf(sample, of - 1 - sample, r).coerceAtLeast(0) / r.toDouble()
}

private const val RAMP_MS = 3

/** [tones] one after another as 16 bit samples. */
fun render(tones: List<Tone>, rate: Int = SAMPLE_RATE): ShortArray {
    val lengths = tones.map { it.ms * rate / 1000 }
    val out = ShortArray(lengths.sum())
    var start = 0
    tones.forEachIndexed { t, tone ->
        val n = lengths[t]
        if (tone.hz > 0) for (i in 0 until n) {
            val v = oscillator(tone.wave, i * tone.hz / rate) * envelope(i, n, RAMP_MS * rate / 1000) * tone.level
            out[start + i] = (v * Short.MAX_VALUE).roundToInt().toShort()
        }
        start += n
    }
    return out
}
