package com.maxrave.simpmusic.dj

import kotlin.math.sqrt

/** Small, seekable energy envelope of the PCM16 mono WAV produced by our speech engines. */
internal class DjSpeechActivity private constructor(private val levels: FloatArray) {
    fun at(positionMs: Long): Float =
        if (positionMs < 0 || positionMs / WINDOW_MS >= levels.size) 0f
        else levels[(positionMs / WINDOW_MS).toInt()]

    companion object {
        private const val WINDOW_MS = 20

        fun fromWave(bytes: ByteArray): DjSpeechActivity {
            fun number(offset: Int, count: Int): Int = (0 until count).fold(0) { value, i ->
                value or ((bytes[offset + i].toInt() and 255) shl (8 * i))
            }
            // Only accept our own fixed-header, uncompressed mono output. Failed generation stays idle.
            if (bytes.size < 44 || bytes.decodeToString(0, 4) != "RIFF" ||
                bytes.decodeToString(8, 16) != "WAVEfmt " || bytes.decodeToString(36, 40) != "data" ||
                number(20, 2) != 1 || number(22, 2) != 1 || number(34, 2) != 16
            ) return DjSpeechActivity(floatArrayOf())
            val rate = number(24, 4)
            if (rate < 1000) return DjSpeechActivity(floatArrayOf())
            val samples = minOf(number(40, 4).coerceAtLeast(0), bytes.size - 44) / 2
            val window = (rate * WINDOW_MS / 1000).coerceAtLeast(1)
            return DjSpeechActivity(FloatArray((samples + window - 1) / window) { frame ->
                val start = frame * window
                val end = minOf(start + window, samples)
                var energy = 0.0
                for (sample in start until end) {
                    val amplitude = number(44 + sample * 2, 2).toShort() / 32768.0
                    energy += amplitude * amplitude
                }
                val rms = sqrt(energy / (end - start))
                // Reject the quiet noise floor, while keeping soft syllables visible.
                if (rms < .008) 0f else (rms / .20).toFloat().coerceAtMost(1f)
            })
        }
    }
}
