package com.maxrave.simpmusic.dj

import android.content.Context
import com.k2fsa.sherpa.onnx.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.mp.KoinPlatform.getKoin

private val djSpeechLock = Mutex()
private var djEngine: OfflineTts? = null

internal actual suspend fun synthesizeDjSpeech(text: String, voice: DjVoice): ByteArray = withContext(Dispatchers.IO) {
    djSpeechLock.withLock {
        val coroutine = currentCoroutineContext()
        coroutine.ensureActive()
        val engine = djEngine ?: run {
            val context = getKoin().get<Context>()
            val model = File(context.filesDir, "dj-model-v1")
            fun copyAsset(path: String, destination: File) {
                val children = context.assets.list(path).orEmpty()
                if (children.isNotEmpty()) {
                    destination.mkdirs()
                    children.forEach { copyAsset("$path/$it", File(destination, it)) }
                } else context.assets.open(path).use { source -> destination.outputStream().use { source.copyTo(it) } }
            }
            if (!File(model, ".ready").isFile) {
                model.mkdirs()
                copyAsset("dj-model", model)
                File(model, ".ready").writeText("kokoro-multi-lang-v1_0")
            }
            val kokoro = OfflineTtsKokoroModelConfig(model = File(model,"model.onnx").absolutePath,
                voices = File(model,"voices.bin").absolutePath, tokens = File(model,"tokens.txt").absolutePath,
                dataDir = File(model,"espeak-ng-data").absolutePath, lang = "es")
            OfflineTts(config = OfflineTtsConfig(model = OfflineTtsModelConfig(kokoro = kokoro, numThreads = 2)))
                .also { djEngine = it }
        }
        val generated = engine.generateWithCallback(text, if (voice == DjVoice.DORA) 28 else 29, 1.0f) {
            if (coroutine.isActive) 1 else 0
        }
        coroutine.ensureActive()
        djWave(djVoiceSamples(generated.samples, generated.sampleRate), generated.sampleRate)
    }
}
