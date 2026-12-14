package com.maxrave.simpmusic.dj

import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.*

class DjSpeechActivityTest {
    @Test fun mouthClosesBetweenPhrasesAndAtBothEnds() {
        for (rate in listOf(24000, 44100)) {
            val samples = FloatArray(rate * 2) { i ->
                val time = i.toDouble() / rate
                if (time in .2..<.6 || time in 1.0..<1.5)
                    (.2 * sin(2 * PI * 220 * time)).toFloat() else 0f
            }
            val activity = DjSpeechActivity.fromWave(djWave(samples, rate))
            for (ms in listOf(0L, 100L, 700L, 900L, 1600L, 1990L, 2000L, -1L))
                assertEquals(0f, activity.at(ms), "Silence at $ms ms, $rate Hz")
            for (ms in listOf(250L, 450L, 1100L, 1400L))
                assertTrue(activity.at(ms) > 0f, "Speech at $ms ms, $rate Hz")
            // Seeking backwards must immediately show the frame at the new audio position.
            assertTrue(activity.at(300) > 0f)
            assertEquals(0f, activity.at(100))
        }
    }

    @Test fun quietNoiseAndSilentFallbackDoNotAnimateTheMouth() {
        assertEquals(0f, DjSpeechActivity.fromWave(djWave(FloatArray(1200), 24000)).at(20))
        val noise = FloatArray(24000) { if (it % 2 == 0) .001f else -.001f }
        assertEquals(0f, DjSpeechActivity.fromWave(djWave(noise, 24000)).at(500))
        assertEquals(0f, DjSpeechActivity.fromWave(byteArrayOf()).at(0))
    }
}
