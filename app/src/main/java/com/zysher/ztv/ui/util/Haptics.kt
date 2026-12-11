package com.zysher.ztv.ui.util

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator

/**
 * 全局触感反馈（v5.4.2 重写：振幅短脉冲）。
 *
 * v5.1.0 曾用系统预定义震效（EFFECT_CLICK/TICK/HEAVY_CLICK...）——那是给
 * 高级线性马达（LRA）调的曲线，**廉价转子马达（ERM）上几乎无感**：用户
 * 实测"tab 切换没震动"，尽管代码确实调了。本版改为**振幅可控的短脉冲**，
 * 任何马达都清晰可感、依然干脆：
 *
 * - tap()     常规点按（14ms / 振幅 160）
 * - tick()    轻拨确认（9ms / 振幅 100）
 * - heavy()   重操作（30ms / 振幅 255）
 * - success() 成功双脉冲（18ms×2，间隔 60ms）
 *
 * 设备不支持振幅控制时自动退回 DEFAULT_AMPLITUDE。
 *
 * 主开关 [enabled]：设置「震动反馈」控制，默认开；关 = 所有震感静音。
 */
object Haptics {
    private var vibrator: Vibrator? = null

    /** 主开关：设置「震动反馈」（默认开） */
    @Volatile
    var enabled = true

    fun init(context: Context) {
        vibrator = context.getSystemService(Vibrator::class.java)
    }

    private fun pulse(durationMs: Long, amplitude: Int) {
        if (!enabled) return
        val v = vibrator ?: return
        runCatching {
            v.vibrate(
                if (v.hasAmplitudeControl()) {
                    VibrationEffect.createOneShot(durationMs, amplitude)
                } else {
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                },
            )
        }
    }

    /** 常规点按：短促清晰 */
    fun tap() = pulse(14, 160)

    /** 轻一档：开关拨动/次级确认 */
    fun tick() = pulse(9, 100)

    /** 重一档：长按/全屏切换/重要确认 */
    fun heavy() = pulse(30, 255)

    /** 成功反馈：双脉冲（操作完成确认） */
    fun success() {
        if (!enabled) return
        val v = vibrator ?: return
        runCatching {
            val timings = longArrayOf(0, 18, 60, 18)
            v.vibrate(
                if (v.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(timings, intArrayOf(0, 200, 0, 200), -1)
                } else {
                    VibrationEffect.createWaveform(timings, -1)
                },
            )
        }
    }
}
