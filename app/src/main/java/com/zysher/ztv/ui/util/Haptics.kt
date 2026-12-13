package com.zysher.ztv.ui.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator

/**
 * 全局触感反馈。
 *
 * v5.4.10 定案（用户实测两轮后指定）：**所有震感统一为设置里 miuix 开关
 * （如「线路中文名」）拨动时的那种系统档位震**——即 miuix Switch 组件
 * 自带的 HapticFeedbackType.ToggleOn/Off（字节码实锤：SwitchKt 内部调
 * performHapticFeedback(ToggleOn/ToggleOff)），安卓 15 上映射系统
 * HapticFeedbackConstants.TOGGLE_ON/OFF，线性马达专属清脆档位感。
 *
 * 本机 Redmi rubens（安卓 15 + 线性马达）直接走 TOGGLE_ON；
 * 老系统/不支持时回退振幅短脉冲（v5.4.2 转子马达方案）。
 *
 * 主开关 [enabled]：设置「震动反馈」控制，默认开；关 = 所有震感静音。
 */
object Haptics {
    private var vibrator: Vibrator? = null

    /** Activity decorView——performHapticFeedback 的宿主（init 传入 Activity） */
    private var view: android.view.View? = null

    /** 主开关：设置「震动反馈」（默认开） */
    @Volatile
    var enabled = true

    /** 节流：快速连点/拖动连发会变嗡嗡声，45ms 内只震一次 */
    private var lastTickAt = 0L

    fun init(context: Context) {
        vibrator = context.getSystemService(Vibrator::class.java)
        view = (context as? android.app.Activity)?.window?.decorView
    }

    /** 系统开关档位震（miuix Switch 同款）；不支持时回退短脉冲 */
    private fun notch() {
        if (!enabled) return
        val v = view
        if (v != null && Build.VERSION.SDK_INT >= 35) {
            // TOGGLE_ON = 系统「开关打开」档位震效（线性马达清脆档位感）
            if (v.performHapticFeedback(android.view.HapticFeedbackConstants.TOGGLE_ON)) return
        }
        pulse(24, 255)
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

    /** 常规点按：与开关拨动同款档位震（用户指定统一） */
    fun tap() = tick()

    /** 拨动/档位确认（45ms 节流） */
    fun tick() {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastTickAt < 45L) return
        lastTickAt = now
        notch()
    }

    /** 重一档：与统一档位震同款 */
    fun heavy() = tick()

    /** 成功反馈：与统一档位震同款 */
    fun success() = tick()

    /**
     * v5.4.17: 冷启动遮罩「发动机轰鸣」震感（设计规格）——
     * 逼真发动机启动三段式: 起动机哒哒(快速轻脉冲) → 气缸点火突突
     * (脉冲渐强渐长) → 起速轰鸣(持续渐弱收尾)。走 Vibrator 波形 API
     * （performHapticFeedback 没有连续波形能力）；不支持振幅控制的
     * 设备回退固定振幅波形（节奏保留）。
     */
    fun rumble() {
        if (!enabled) return
        val v = vibrator ?: return
        runCatching {
            //      起动机哒哒     点火突突          起速轰鸣→收尾
            val timings = longArrayOf(
                20, 18, 20, 18, 20, 16, 22, 16, 24, 14,
                40, 30, 50, 25, 60, 20,
                150, 100, 100,
            )
            val amplitudes = intArrayOf(
                60, 0, 70, 0, 80, 0, 95, 0, 110, 0,
                130, 0, 160, 0, 200, 0,
                255, 190, 140,
            )
            v.vibrate(
                if (v.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(timings, amplitudes, -1)
                } else {
                    // 无振幅控制: 同节奏固定振幅(层次感丢失, 时长感保留)
                    VibrationEffect.createWaveform(timings, -1)
                },
            )
        }
    }
}
