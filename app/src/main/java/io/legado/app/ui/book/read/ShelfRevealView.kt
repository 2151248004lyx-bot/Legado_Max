package io.legado.app.ui.book.read

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.view.View

/**
 * 书架快照的过场层：整张图放在阅读页最上层，按进度把它"擦开/分开"露出下面真正的正文。
 * 现在是中心分割（左右两半向两侧滑出，像舞台拉幕），也可以一键换成左右擦除。
 */
class ShelfRevealView(context: Context) : View(context) {

    var bitmap: Bitmap? = null
    var imageRect: Rect = Rect()
    /** 0..1 */
    var progress = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }
    /** true=左右两半分开；false=从左往右擦除 */
    var split = true

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val bmp = bitmap ?: return
        val src = imageRect
        if (src.width() <= 0 || src.height() <= 0) return

        if (split) {
            canvas.save()
            canvas.clipRect(0f, 0f, width / 2f, height.toFloat())
            canvas.translate(-progress * width * 0.62f, 0f)
            canvas.drawBitmap(bmp, null, src, paint)
            canvas.restore()

            canvas.save()
            canvas.clipRect(width / 2f, 0f, width.toFloat(), height.toFloat())
            canvas.translate(progress * width * 0.62f, 0f)
            canvas.drawBitmap(bmp, null, src, paint)
            canvas.restore()

            // 中缝一道扫光，看着像两片纸被拉开
            val seam = width / 2f
            val reach = width * 0.18f
            val fade = (1f - progress * 1.2f).coerceAtLeast(0f)
            if (fade > 0f) {
                edgePaint.shader = LinearGradient(
                    seam - reach, 0f, seam + reach, 0f,
                    intArrayOf(Color.TRANSPARENT, Color.argb((90 * fade).toInt(), 0, 0, 0), Color.TRANSPARENT),
                    null, Shader.TileMode.CLAMP,
                )
                canvas.drawRect(seam - reach, 0f, seam + reach, height.toFloat(), edgePaint)
                edgePaint.shader = null
            }
        } else {
            val edge = progress * (src.width() + src.height()) / 2f
            canvas.save()
            canvas.clipRect(src.left.toFloat(), src.top.toFloat(), src.left + edge * 1.4f, src.bottom.toFloat())
            canvas.drawBitmap(bmp, null, src, paint)
            canvas.restore()
        }
    }

    fun setBitmap(bmp: Bitmap, left: Int, top: Int, w: Int, h: Int) {
        bitmap = bmp
        imageRect = Rect(left, top, left + w, top + h)
        invalidate()
    }

    companion object {
        fun buildRect(l: Int, t: Int, w: Int, h: Int): RectF = RectF(l.toFloat(), t.toFloat(), (l + w).toFloat(), (t + h).toFloat())
    }
}
