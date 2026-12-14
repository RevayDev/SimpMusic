package com.maxrave.simpmusic.dj

import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.FloatControl
import javax.sound.sampled.LineEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.log10

internal actual suspend fun playDjAudio(bytes: ByteArray, volume: Float) = withContext(Dispatchers.IO) {
    AudioSystem.getAudioInputStream(ByteArrayInputStream(bytes)).use { input ->
        val clip = AudioSystem.getClip()
        try {
            clip.open(input)
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                val gain = clip.getControl(FloatControl.Type.MASTER_GAIN) as FloatControl
                gain.value = (20f * log10(volume.coerceIn(0.0001f, 1f))).coerceIn(gain.minimum, gain.maximum)
            }
            suspendCancellableCoroutine<Unit> { continuation ->
                val completed = AtomicBoolean(false)
                clip.addLineListener { event ->
                    if (event.type == LineEvent.Type.STOP && completed.compareAndSet(false, true) && continuation.isActive) {
                        continuation.resume(Unit)
                    }
                }
                continuation.invokeOnCancellation { completed.set(true); clip.stop(); clip.close() }
                if (continuation.isActive) clip.start()
            }
        } finally { clip.close() }
    }
}
