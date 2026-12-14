package com.maxrave.simpmusic.dj

/** Plays a bundled, locally synthesized presentation; cancellation stops and releases playback. */
internal expect suspend fun playDjAudio(bytes: ByteArray, volume: Float)

/** Generate speech on-device; no listening history or narration text leaves the device. */
internal expect suspend fun synthesizeDjSpeech(text: String, voice: DjVoice): ByteArray

internal expect suspend fun storeDjFile(name: String, bytes: ByteArray): String

internal expect suspend fun djMascotCover(sprites: ByteArray, column: Int): ByteArray
