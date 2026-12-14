package com.maxrave.simpmusic.dj

import java.io.File
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal actual suspend fun djMascotCover(sprites: ByteArray, column: Int): ByteArray = withContext(Dispatchers.IO) {
    require(column in 0..3)
    val bitmap = ImageIO.read(ByteArrayInputStream(sprites))
    val width = bitmap.width / 4
    val frame = bitmap.getSubimage(column * width, 0, width, bitmap.height / 2)
    ByteArrayOutputStream().use { output -> ImageIO.write(frame, "png", output); output.toByteArray() }
}

internal actual suspend fun storeDjFile(name: String, bytes: ByteArray): String = withContext(Dispatchers.IO) {
    require(name.matches(Regex("[a-zA-Z0-9_.-]+")))
    val directory = File(System.getProperty("user.home"), ".simpmusic/dj-audio").apply { mkdirs() }
    val target = File(directory, name)
    val staging = File(directory, "$name.tmp")
    staging.writeBytes(bytes)
    Files.move(staging.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    target.toURI().toString()
}
