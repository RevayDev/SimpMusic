package com.maxrave.simpmusic.dj

import kotlin.math.*

/** Broadcast-level voice with a subtle metallic edge, a limiter and short fades. */
internal fun djVoiceSamples(samples: FloatArray, rate: Int): FloatArray {
    if (samples.isEmpty()) return samples
    val rms = sqrt(samples.fold(0.0) { sum, sample -> sum + sample * sample } / samples.size)
    val gain = (0.16 / rms.coerceAtLeast(0.001)).coerceIn(0.3, 8.0)
    return FloatArray(samples.size) { index ->
        val edge = 0.94 + 0.06 * sin(2.0 * PI * 70 * index / rate)
        val fade = minOf(1.0, index / (rate * .015), (samples.size - index - 1) / (rate * .025))
        (tanh(samples[index] * gain * edge) * .94 * fade).toFloat()
    }
}

/** PCM16 mono WAV shared by the platform speech engines. */
internal fun djWave(samples: FloatArray, rate: Int): ByteArray {
    val bytes = ByteArray(44 + samples.size * 2)
    fun text(at: Int, value: String) { value.forEachIndexed { i, c -> bytes[at + i] = c.code.toByte() } }
    fun number(at: Int, value: Int, size: Int) { repeat(size) { bytes[at + it] = (value ushr (it * 8)).toByte() } }
    text(0, "RIFF"); number(4, bytes.size - 8, 4); text(8, "WAVEfmt ")
    number(16, 16, 4); number(20, 1, 2); number(22, 1, 2); number(24, rate, 4)
    number(28, rate * 2, 4); number(32, 2, 2); number(34, 16, 2)
    text(36, "data"); number(40, samples.size * 2, 4)
    samples.forEachIndexed { i, sample -> number(44 + i * 2, (sample.coerceIn(-1f, 1f) * 32767).toInt(), 2) }
    return bytes
}
