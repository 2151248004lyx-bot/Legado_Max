package io.legado.app.ui.main.bookshelf.compose.lumi

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.legado.app.ui.main.bookshelf.compose.BookshelfBookItem

/**
 * 抽书之后的后半段，和抽书共用一条进度：
 * progress <= pullEnd 时不画（这 35% 由 3D 书自己抬起、转体）；
 * 之后封面**容器**从"抽出来那本书"的矩形长到整屏，图始终按 Crop 填满容器，
 * 看到的是整张封面被逐步放大，不会先蹦出一块裁切图。
 * 交接那一帧容器正好等于书的矩形、角度从 -14° 衰减到 0，看不出换人。
 */
@Composable
internal fun BookCoverLift(
    bookItem: BookshelfBookItem?,
    coverBitmap: Bitmap?,
    startRect: Rect?,
    progress: Float,
    pullEnd: Float,
    modifier: Modifier = Modifier,
) {
    val p2 = if (progress <= pullEnd) 0f else
        ((progress - pullEnd) / (1f - pullEnd)).coerceIn(0f, 1f)
    if (bookItem == null || coverBitmap == null || p2 <= 0f) {
        Box(modifier = modifier)
        return
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val startW = startRect?.width ?: (screenW * 0.30f)
        val startH = startRect?.height ?: (screenW * 0.30f * 1.4f)
        val startCx = startRect?.center?.x ?: (screenW / 2f)
        val startCy = startRect?.center?.y ?: (screenH / 2f)

        val w = startW + (screenW - startW) * p2
        val h = startH + (screenH - startH) * p2
        val cx = startCx + (screenW / 2f - startCx) * p2
        val cy = startCy + (screenH / 2f - startCy) * p2
        // 起手那 18% 把书的 -14° 转体收回正向，交接不生硬
        val tilt = -14f * (1f - (p2 / 0.18f).coerceIn(0f, 1f))

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = (0.40f * (p2 / 0.25f)).coerceAtMost(0.40f) }
                .background(Color.Black),
        )
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = cx - w / 2f
                    translationY = cy - h / 2f
                    rotationY = tilt
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                    cameraDistance = 10.dp.toPx()
                }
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
