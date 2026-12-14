package com.maxrave.simpmusic.dj

import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.ExperimentalResourceApi
import simpmusic.composeapp.generated.resources.Res
import kotlin.test.*

@OptIn(ExperimentalResourceApi::class)
class DjMascotCoverTest {
    @Test fun exportsEachMascotAsATransparentSquareFromTheRealSheet() = runBlocking {
        val sprites = Res.readBytes("files/dj/mascots-sprites.png")
        val source = ImageIO.read(ByteArrayInputStream(sprites))
        val covers = DjMascot.entries.map { mascot ->
            val bytes = djMascotCover(sprites, mascot.column)
            val image = ImageIO.read(ByteArrayInputStream(bytes))
            assertEquals(source.width / 4, image.width)
            assertEquals(source.height / 2, image.height)
            assertEquals(image.width, image.height)
            assertTrue(image.colorModel.hasAlpha())
            assertEquals(0, image.getRGB(0, 0) ushr 24)
            bytes.contentHashCode()
        }
        assertEquals(4, covers.toSet().size)
    }
    @Test fun rejectsInvalidSpriteColumns() = runBlocking<Unit> {
        assertFailsWith<IllegalArgumentException> { djMascotCover(byteArrayOf(), -1) }
        assertFailsWith<IllegalArgumentException> { djMascotCover(byteArrayOf(), 4) }
    }
}
