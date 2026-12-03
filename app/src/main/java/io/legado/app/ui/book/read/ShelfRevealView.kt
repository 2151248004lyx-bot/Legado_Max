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
 * 只做一件事：很短的一次溶解，把书架那一屏换成正文。
 * 不切、不擦、不分割、也不缩放——动得越多，两层画面越容易被看出来。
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
        // 不缩放、不位移：任何缩放都会让"书架在动、字没动"两层错开，看着就散。
        // 只做一次很快的溶解，短到眼睛当成一次硬切。
        paint.alpha = ((1f - p) * 255).toInt().coerceIn(0, 255)
        canvas.drawBitmap(bmp, null, src, paint)
    }

    fun setBitmap(bmp: Bitmap, left: Int, top: Int, w: Int, h: Int) {
        bitmap = bmp
        imageRect = Rect(left, top, left + w, top + h)
        invalidate()
    }
}
