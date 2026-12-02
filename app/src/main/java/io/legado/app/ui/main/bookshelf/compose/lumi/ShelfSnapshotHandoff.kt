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
