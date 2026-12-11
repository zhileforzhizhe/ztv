package com.zysher.ztv.ui.util

/**
 * 音效实时应用桥（v5.3.0）：AudioFxPanel（设置页/播放器弹层）与
 * PlayerScreen 挂载的 Equalizer 实例之间的实时通道。
 *
 * v5.4.0 扩展：
 * - [eqMeta]：播放器挂载 EQ 后发布的实时元数据（段数/电平范围/中心
 *   频率/设备预设名）——设置页无播放器时面板用它兜底（v5.3.0 只会
 *   拿全局混音 session 0 临时实例，部分设备直接抛异常导致面板显示
 *   「当前设备不支持均衡器」）；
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

    /** 播放器挂载 EQ 时发布，释放时置空 */
    @Volatile
    var eqMeta: EqMeta? = null

    /** EQ 段电平实时应用（band, level[mB]）；播放器挂载 EQ 后注册，销毁时置空 */
    @Volatile
    var applyEqBand: ((Int, Int) -> Unit)? = null
}
