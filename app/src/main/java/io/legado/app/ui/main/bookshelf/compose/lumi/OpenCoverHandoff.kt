package io.legado.app.ui.main.bookshelf.compose.lumi

import android.graphics.Bitmap

/**
 * 书架 → 阅读页的封面临时交接。
 *
 * 书架把封面放大到满屏后，把这张已经解码好的封面图放进这里（同进程内存，零拷贝、零等待）；
 * 阅读页启动后第一帧就画同一张封面，再把它翻开露出正文。
 * 这样切 Activity 时的冷启动停顿被"停在同一张封面"遮住，不会出现白闪或跳帧。
 */
internal object OpenCoverHandoff {
    var bitmap: Bitmap? = null

    fun take(): Bitmap? {
        val value = bitmap
        bitmap = null
        return value
    }
}
