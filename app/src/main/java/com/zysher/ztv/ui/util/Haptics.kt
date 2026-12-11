package com.zysher.ztv.ui.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator

/**
 * 全局触感反馈（v5.1.0 分级扩档）：全 App 按交互类型分配不同震感，
 * 统一走系统 predefined 效果（厂商马达曲线适配，清脆不拖泥带水）。
 *
 * 分级语义：
 * - tap()    常规按钮点按（EFFECT_CLICK，短促清脆）
 * - tick()   开关拨动/次级确认（EFFECT_TICK，比 tap 轻）
 * - heavy()  重操作确认（EFFECT_HEAVY_CLICK）：长按倍速起、全屏切换、确认对话框
 * - success()操作成功反馈（EFFECT_DOUBLE_CLICK）：收藏成功、换源成功等
 */
object Haptics {
    private var vibrator: Vibrator? = null

    fun init(context: Context) {
        vibrator = context.getSystemService(Vibrator::class.java)
    }

    private fun vibrate(predefined: Int, fallbackMs: Long) {
        val v = vibrator ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                v.vibrate(VibrationEffect.createPredefined(predefined))
            } else {
                v.vibrate(VibrationEffect.createOneShot(fallbackMs, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    /** 常规按钮点按: 短促清脆 */
    fun tap() = vibrate(VibrationEffect.EFFECT_CLICK, 10)

    /** 轻一档: 开关拨动/次级确认 */
    fun tick() = vibrate(VibrationEffect.EFFECT_TICK, 15)

    /** 重一档: 长按倍速/全屏切换/重要确认（清脆但更沉） */
    fun heavy() = vibrate(VibrationEffect.EFFECT_HEAVY_CLICK, 25)

    /** 成功反馈: 双击感（操作完成确认） */
    fun success() = vibrate(VibrationEffect.EFFECT_DOUBLE_CLICK, 30)
}
