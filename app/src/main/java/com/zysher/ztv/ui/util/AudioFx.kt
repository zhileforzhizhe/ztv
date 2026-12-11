package com.zysher.ztv.ui.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 音效实时应用桥（v5.3.0）：AudioFxPanel（设置页/播放器弹层）与
 * PlayerScreen 挂载的 Equalizer 实例之间的实时通道。
 *
 * - [eqMeta]（v5.4.1 改 StateFlow）：播放器挂载 EQ 后发布的实时元数据
 *   （段数/电平范围/中心频率/系统预设名）。**必须响应式**——v5.4.0 用
 *   @Volatile var + 面板 remember 一次性快照，面板打开时 EQ 未挂载就
 *   永远显示「不支持」，不跟挂载刷新（用户设备实测踩坑）；
 * - [applyEqBand]：拖动 EQ 滑条免落盘即时听感（无播放器时为空操作）。
 */
object AudioFx {

    /** 均衡器元数据（bandLevelRange 为设备标度 mB×100，freqs 为 milliHz） */
    data class EqMeta(
        val bands: Int,
        val minLevel: Int,
        val maxLevel: Int,
        val freqs: List<Int>,
        /** 设备系统预设名（Normal/Classical/Dance/Flat/Folk/Heavy Metal/Hip Hop/Jazz/Pop/Rock） */
        val presetNames: List<String>,
    )

    private val _eqMeta = MutableStateFlow<EqMeta?>(null)

    /** 播放器挂载 EQ 时发布，释放时置空；面板 collectAsState 响应式跟随 */
    val eqMeta: StateFlow<EqMeta?> = _eqMeta.asStateFlow()

    fun publishEqMeta(meta: EqMeta?) {
        _eqMeta.value = meta
    }

    /** EQ 段电平实时应用（band, level[mB]）；播放器挂载 EQ 后注册，销毁时置空 */
    @Volatile
    var applyEqBand: ((Int, Int) -> Unit)? = null
}
