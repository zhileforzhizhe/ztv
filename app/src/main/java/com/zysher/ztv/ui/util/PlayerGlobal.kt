package com.zysher.ztv.ui.util

/**
 * 画中画（PiP）跨层状态：
 * - PipState：Activity 进出画中画时置位，播放器布局据此只渲染画面区
 * - PlayerGlobal：Activity 生命周期层读取播放状态（按 Home 决定是否进小窗；
 *   小窗被划掉时暂停），播放器页负责写入
 */
object PipState {
    val pip = androidx.compose.runtime.mutableStateOf(false)
}

object PlayerGlobal {
    /** 播放器页当前是否在播放（决定按 Home 是否进画中画） */
    val isPlaying = androidx.compose.runtime.mutableStateOf(false)

    /** 播放器引用（画中画窗口被划掉时暂停用；页面销毁时置空） */
    val playerRef = androidx.compose.runtime.mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null)

    /** 视频画面宽高比（画中画窗口比例，16:9 兜底） */
    @JvmField var videoW = 1920
    @JvmField var videoH = 1080

    fun aspectRatioFloat(): Float {
        val w = videoW
        val h = videoH
        if (w <= 0 || h <= 0) return 16f / 9f
        // 系统要求画中画窗口宽高比在 [0.41841, 2.39219] 内
        return (w.toFloat() / h).coerceIn(0.41841f, 2.39219f)
    }
}
