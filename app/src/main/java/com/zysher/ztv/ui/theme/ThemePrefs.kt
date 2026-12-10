package com.zysher.ztv.ui.theme

/** 外观模式 (FlClash 同款) */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** 色彩风格 (FlClash ColorStyle 简化) */
enum class ColorStyle { VIVID, SOFT }

/**
 * 主题偏好 — 参照 FlClash ThemeProps:
 * mode 外观模式 / pureBlack 纯黑 / primaryColor 主题色(null=动态取色) /
 * colorStyle 色彩风格 / fontScale 文字缩放
 */
data class ThemePrefs(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    val primaryColor: Long? = DEFAULT_PRIMARY_COLOR,
    val colorStyle: ColorStyle = ColorStyle.VIVID,
    val fontScale: Float = 1.0f,
    /** 液态玻璃悬浮 Dock (FlClash floatingNavigationBar); false = 标准底栏 */
    val floatingDock: Boolean = true,
) {
    companion object {
        /** FlClash 默认主色 (iOS 蓝) */
        const val DEFAULT_PRIMARY_COLOR = 0xFF007AFFL

        /** FlClash defaultPrimaryColors — iOS 27 系统色, macOS 强调色顺序 */
        val PALETTE = listOf(
            0xFF007AFFL, // blue
            0xFFCB30E0L, // purple
            0xFFFF2D55L, // pink
            0xFFFF383CL, // red
            0xFFFF8D28L, // orange
            0xFFFFCC00L, // yellow
            0xFF34C759L, // green
            0xFF8E8E93L, // gray
        )

        val FONT_SCALES = listOf(0.85f to "小", 1.0f to "标准", 1.15f to "大", 1.3f to "特大")
    }
}
