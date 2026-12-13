package com.zysher.ztv.ui.util

/**
 * 播放器全局跨层状态（v5.1.0: 画中画模式已整体移除，PipState 删除）：
 * Activity 生命周期层读取播放状态（退后台时暂停），播放器页负责写入。
 */
object PlayerGlobal {
    /** 播放器页当前是否在播放 */
    val isPlaying = androidx.compose.runtime.mutableStateOf(false)

    /** 播放器引用（退后台时暂停用；页面销毁时置空） */
    val playerRef = androidx.compose.runtime.mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null)

    /** 视频画面宽高比（投屏/断点等用途，16:9 兜底） */
    @JvmField var videoW = 1920
    @JvmField var videoH = 1080

    fun aspectRatioFloat(): Float {
        val w = videoW
        val h = videoH
        if (w <= 0 || h <= 0) return 16f / 9f
        return (w.toFloat() / h).coerceIn(0.41841f, 2.39219f)
    }
}
