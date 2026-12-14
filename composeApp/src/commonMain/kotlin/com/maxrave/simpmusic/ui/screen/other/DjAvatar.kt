package com.maxrave.simpmusic.ui.screen.other

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.maxrave.simpmusic.dj.DjMascot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import simpmusic.composeapp.generated.resources.Res

private val spriteLock = Mutex()
private var sharedSprites: ImageBitmap? = null

/** Shared eight-frame sheet: four mascots, idle above and speaking below. */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun DjAvatar(modifier: Modifier = Modifier, mascot: DjMascot = DjMascot.GHOST,
    playing: Boolean = false, speechLevel: Float = 0f) {
    val talking = playing && speechLevel > 0f
    val bitmap by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.Default) {
            spriteLock.withLock {
                sharedSprites ?: Res.readBytes("files/dj/mascots-sprites.png").decodeToImageBitmap()
                    .also { sharedSprites = it }
            }
        }
    }
    val bounce = if (playing) {
        val transition = rememberInfiniteTransition(label = "Mascot music")
        val phase by transition.animateFloat(-1f, 1f,
            infiniteRepeatable(tween(if (talking) 320 else 650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "Mascot movement")
        phase
    } else 0f
    Canvas(modifier.graphicsLayer {
        translationY = bounce * size.height * .025f
        rotationZ = bounce * 2.5f
        scaleX = 1f + kotlin.math.abs(bounce) * .02f
        scaleY = scaleX
    }) {
        bitmap?.let { sprites ->
            val width = sprites.width / 4
            val height = sprites.height / 2
            drawImage(sprites, srcOffset = IntOffset(mascot.column * width, if (talking) height else 0),
                srcSize = IntSize(width, height), dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                filterQuality = FilterQuality.High)
        }
    }
}
