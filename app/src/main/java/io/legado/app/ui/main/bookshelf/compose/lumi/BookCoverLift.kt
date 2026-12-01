package io.legado.app.ui.main.bookshelf.compose.lumi

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import io.legado.app.ui.main.bookshelf.compose.BookshelfBookItem

/**
 * 抽书后的最后一程：封面从"书架上那本已经抽出来的书"的**实际位置和尺寸**继续长，
 * 长到铺满整屏后交给阅读页——阅读页第一帧就是这张满屏封面，由它在真实正文上把封面翻开。
 *
 * 这里不画翻开、不画假纸页：一旦在这里翻，阅读页还没启动，必然要停在一张假页上。
 * [startRect] 是那本书在书架上的窗口坐标，没有它就只能从屏幕中心长起（会跳一下）。
 */
@Composable
internal fun BookCoverLift(
    bookItem: BookshelfBookItem?,
    coverBitmap: Bitmap?,
    startScale: Float,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    startRect: Rect? = null,
) {
    if (bookItem == null) {
        Box(modifier = modifier)
        return
    }
    // 没拿到位图（HTML 封面/默认封面）：不硬等，直接进阅读页，由阅读页自己淡入
    if (coverBitmap == null) {
        LaunchedEffect(bookItem.key) { onFinished() }
        Box(modifier = modifier)
        return
    }
    val progress = remember { Animatable(0f) }
    // 长满之后再极慢地继续推近一点点：阅读页冷启动那一小段不是死停，画面还在动
    val drift = remember { Animatable(0f) }
    LaunchedEffect(bookItem.key) {
        progress.snapTo(0f)
        drift.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 340, easing = FastOutSlowInEasing))
        onFinished()
        drift.animateTo(1f, tween(durationMillis = 700, easing = LinearEasing))
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val start = startRect
        val s0 = if (start != null) (start.width / screenW).coerceIn(0.1f, 1f) else startScale
        val dx0 = if (start != null) start.center.x - screenW / 2f else 0f
        val dy0 = if (start != null) start.center.y - screenH / 2f else 0f
        // 书架在背后压暗，注意力收到封面上
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.34f * progress.value }
                .background(Color.Black),
        )
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Image(
                bitmap = coverBitmap.asImageBitmap(),
                contentDescription = bookItem.display.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = progress.value
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                        val s = (s0 + (1f - s0) * p) * (1f + 0.035f * drift.value)
                        scaleX = s
                        scaleY = s
                        translationX = dx0 * (1f - p)
                        translationY = dy0 * (1f - p)
                        rotationY = -6f * p
                    },
            )
        }
    }
}
