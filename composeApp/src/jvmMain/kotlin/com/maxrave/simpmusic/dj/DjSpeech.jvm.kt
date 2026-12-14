package com.maxrave.simpmusic.dj

import com.k2fsa.sherpa.onnx.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val djSpeechLock = Mutex()
private var djEngine: OfflineTts? = null

internal actual suspend fun synthesizeDjSpeech(text: String, voice: DjVoice): ByteArray = withContext(Dispatchers.IO) {
    djSpeechLock.withLock {
        val context = currentCoroutineContext()
        context.ensureActive()
        val engine = djEngine ?: run {
            val resources = File(System.getProperty("compose.application.resources.dir", "mpv-natives"))
            val model = listOf(File(resources, "dj-runtime"), File(resources, "windows-x64/dj-runtime"),
                File("mpv-natives/windows-x64/dj-runtime")).firstOrNull { File(it, "model.onnx").isFile }
                ?: error("Falta el modelo local DJ. Ejecuta scripts/setup-dj-runtime.ps1 antes de empaquetar.")
            System.setProperty("sherpa_onnx.native.path", model.absolutePath)
            val kokoro = OfflineTtsKokoroModelConfig.builder().setModel(File(model,"model.onnx").absolutePath)
                .setVoices(File(model,"voices.bin").absolutePath).setTokens(File(model,"tokens.txt").absolutePath)
                .setDataDir(File(model,"espeak-ng-data").absolutePath).setLang("es").build()
            OfflineTts(OfflineTtsConfig.builder().setModel(OfflineTtsModelConfig.builder()
                .setKokoro(kokoro).setNumThreads(2).setDebug(false).build()).build()).also { djEngine = it }
        }
        val generated = engine.generateWithCallback(text, if (voice == DjVoice.DORA) 28 else 29, 1.0f,
            OfflineTtsCallback { if (context.isActive) 1 else 0 })
        context.ensureActive()
        djWave(djVoiceSamples(generated.samples, generated.sampleRate), generated.sampleRate)
    }
}
