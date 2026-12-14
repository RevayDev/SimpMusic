package com.maxrave.simpmusic.dj

internal actual suspend fun djMascotCover(sprites: ByteArray, column: Int): ByteArray = error("DJ not supported on iOS")

internal actual suspend fun storeDjFile(name: String, bytes: ByteArray): String = error("DJ not supported on iOS")

internal actual suspend fun synthesizeDjSpeech(text: String, voice: DjVoice): ByteArray =
    error("Local DJ voice is currently available on Android and desktop")

internal actual suspend fun playDjAudio(bytes: ByteArray, volume: Float) {
    throw UnsupportedOperationException("DJ voice is available on Android and Desktop")
}
