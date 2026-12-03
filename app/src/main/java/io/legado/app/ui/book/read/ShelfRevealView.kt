package io.legado.app.ui.book.read

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View

/**
 * 书架快照的过场层。
 *
 * 只做一件事：整张书架图轻微推近（1.0→1.05）同时淡出，露出下面已经画好的正文。
 * 不切、不擦、不分割——滑开会把书架拦腰截断，那才是"割裂感"的来源。
 */
class ShelfRevealView(context: Context) : View(context) {

    var bitmap: Bitmap? = null
    var imageRect: Rect = Rect()
    var progress = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val bmp = bitmap ?: return
        val src = imageRect
        if (src.width() <= 0 || src.height() <= 0) return
        val p = progress
        paint.alpha = ((1f - p) * 255).toInt().coerceIn(0, 255)
        val scale = 1f + 0.05f * p
        canvas.save()
        canvas.scale(scale, scale, width / 2f, height * 0.42f)
        canvas.drawBitmap(bmp, null, src, paint)
        canvas.restore()
    }

    fun setBitmap(bmp: Bitmap, left: Int, top: Int, w: Int, h: Int) {
        bitmap = bmp
        imageRect = Rect(left, top, left + w, top + h)
        invalidate()
    }
}
