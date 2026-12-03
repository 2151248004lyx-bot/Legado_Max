package io.legado.app.ui.main.bookshelf.compose.lumi

import android.graphics.Bitmap

/**
 * 点书那一下把书架整屏截一张图，交给阅读页当第一帧。
 * 阅读页第一帧画的就是这张图（和书架最后一帧一模一样），再在这张图上做过场，
 * 所以不存在"两个窗口对不上"的跳变——过场想做成什么样都不会露馅。
 */
internal object ShelfSnapshotHandoff {
    var bitmap: Bitmap? = null
    var left = 0
    var top = 0
    var width = 0
    var height = 0

    fun take(): Bitmap? {
        val b = bitmap
        bitmap = null
        return b
    }

    fun clear() {
        bitmap = null
    }
}

/** 点书瞬间把当前书架整屏抓成半分辨率位图，作为阅读页首帧；过场只需一眼，不需要全分辨率 */
internal fun captureShelfSnapshot(view: android.view.View) {
    runCatching {
        val w = view.width
        val h = view.height
        if (w <= 0 || h <= 0) return
        val scale = 0.5f
        val bmp = android.graphics.Bitmap.createBitmap(
            (w * scale).toInt(),
            (h * scale).toInt(),
            android.graphics.Bitmap.Config.ARGB_8888,
        )
        val canvas = android.graphics.Canvas(bmp)
        canvas.scale(scale, scale)
        view.draw(canvas)
        ShelfSnapshotHandoff.bitmap = bmp
        ShelfSnapshotHandoff.width = w
        ShelfSnapshotHandoff.height = h
        val loc = IntArray(2)
        view.getLocationInWindow(loc)
        ShelfSnapshotHandoff.left = loc[0]
        ShelfSnapshotHandoff.top = loc[1]
    }
}
