package com.maxrave.simpmusic.dj

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.koin.mp.KoinPlatform.getKoin
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal actual suspend fun playDjAudio(bytes: ByteArray, volume: Float) {
    val file = withContext(Dispatchers.IO) {
        File.createTempFile("dj-", ".wav", getKoin().get<Context>().cacheDir).apply { writeBytes(bytes) }
    }
    withContext(Dispatchers.Main.immediate) {
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            player.setVolume(volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f))
            player.setDataSource(file.absolutePath)
            suspendCancellableCoroutine<Unit> { continuation ->
                val finished = AtomicBoolean(false)
                player.setOnCompletionListener {
                    if (finished.compareAndSet(false, true) && continuation.isActive) continuation.resume(Unit)
                }
                player.setOnErrorListener { _, what, extra ->
                    if (finished.compareAndSet(false, true) && continuation.isActive) {
                        continuation.resumeWithException(IllegalStateException("DJ audio: $what/$extra"))
                    }
                    true
                }
                player.setOnPreparedListener { if (continuation.isActive) it.start() }
                continuation.invokeOnCancellation { finished.set(true); runCatching { player.release() } }
                if (continuation.isActive) player.prepareAsync()
            }
        } finally { runCatching { player.release() }; file.delete() }
    }
}
