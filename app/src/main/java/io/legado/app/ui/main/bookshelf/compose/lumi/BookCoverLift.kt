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
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import io.legado.app.ui.main.bookshelf.compose.BookshelfBookItem

/**
 * 抽书后的最后一程：封面**容器**从"书架上那本已经抽出来的书"的实际矩形长到整屏，
 * 图始终在容器里按 Crop 填满——所以看到的是整本封面被逐步放大、裁切，而不是
 * 先跳出一块"封面中心放大图"再变大（那是以前看起来卡一下的原因）。
 *
 * 长满后交给阅读页：阅读页第一帧就是这张满屏封面，由它在真实正文上把封面翻开。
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
        val density = LocalDensity.current
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val start = startRect
        val startW = start?.width ?: (screenW * startScale)
        val startH = start?.height ?: (screenW * startScale * 1.4f)
        val startCx = start?.center?.x ?: (screenW / 2f)
        val startCy = start?.center?.y ?: (screenH / 2f)

        val p = progress.value
        val push = 1f + 0.035f * drift.value
        val w = (startW + (screenW - startW) * p) * push
        val h = (startH + (screenH - startH) * p) * push
        val cx = startCx + (screenW / 2f - startCx) * p
        val cy = startCy + (screenH / 2f - startCy) * p

        // 书架在背后很快压暗，注意力收到封面上
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = (0.40f * (p / 0.25f)).coerceAtMost(0.40f) }
                .background(Color.Black),
        )
        Box(
            modifier = Modifier
                .offsetPx(cx - w / 2f, cy - h / 2f)
                .size(with(density) { w.toDp() }, with(density) { h.toDp() })
                .clipToBounds(),
        ) {
            Image(
                bitmap = coverBitmap.asImageBitmap(),
                contentDescription = bookItem.display.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** 按像素偏移，不经过 dp 换算的取整误差 */
private fun Modifier.offsetPx(x: Float, y: Float): Modifier = this.then(
    Modifier.graphicsLayer {
        translationX = x
        translationY = y
    },
)
