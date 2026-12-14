package com.maxrave.simpmusic.dj

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.mp.KoinPlatform.getKoin

internal actual suspend fun djMascotCover(sprites: ByteArray, column: Int): ByteArray = withContext(Dispatchers.IO) {
    require(column in 0..3)
    val bitmap = requireNotNull(BitmapFactory.decodeByteArray(sprites, 0, sprites.size))
    val width = bitmap.width / 4
    val frame = Bitmap.createBitmap(bitmap, column * width, 0, width, bitmap.height / 2)
    try {
        ByteArrayOutputStream().use { output -> frame.compress(Bitmap.CompressFormat.PNG, 100, output); output.toByteArray() }
    } finally { frame.recycle(); bitmap.recycle() }
}

internal actual suspend fun storeDjFile(name: String, bytes: ByteArray): String = withContext(Dispatchers.IO) {
    require(name.matches(Regex("[a-zA-Z0-9_.-]+")))
    val directory = File(getKoin().get<Context>().filesDir, "dj-audio").apply { mkdirs() }
    val target = File(directory, name)
    val staging = File(directory, "$name.tmp")
    staging.writeBytes(bytes)
    Files.move(staging.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    target.toURI().toString()
}
