package com.zysher.ztv.ui.util

/**
 * 音效实时应用桥（v5.3.0）：AudioFxPanel（设置页/播放器弹层）与
 * PlayerScreen 挂载的 Equalizer 实例之间的实时通道——拖动 EQ 滑条时
 * 免落盘即时听感（applyEqBand 由 PlayerScreen 注册，无播放器时为空操作）。
 */
object AudioFx {
    /** EQ 段电平实时应用（band, level[mB]）；播放器挂载 EQ 后注册，销毁时置空 */
    @Volatile
    var applyEqBand: ((Int, Int) -> Unit)? = null
}
