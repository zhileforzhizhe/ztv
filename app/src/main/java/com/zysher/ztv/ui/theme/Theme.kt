package com.zysher.ztv.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/**
 * ZTV 主题引擎 — 参照 FlClash genColorScheme:
 * 动态取色(Android12+) 或 seed 色板生成; 纯黑模式; 色彩风格; 文字缩放。
 */
@Composable
fun ZtvTheme(
    prefs: ThemePrefs,
    content: @Composable () -> Unit,
) {
    val dark = when (prefs.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = buildColorScheme(prefs, dark)

    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * prefs.fontScale),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography(),
            shapes = ZtvShapes,
            content = content,
        )
    }
}

/**
 * FlClash (prism_ui) 圆角令牌:
 * 按钮/Chip → 12, 输入框 → 10, 对话框 → 28 (AppCorner 系列)
 */
val ZtvShapes = androidx.compose.material3.Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
)

@Composable
fun buildColorScheme(prefs: ThemePrefs, dark: Boolean): ColorScheme {
    val seed = prefs.primaryColor
    if (seed == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        val base = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        return if (prefs.pureBlack && dark) base.toPureBlack() else base
    }
    return seedScheme(seed ?: ThemePrefs.DEFAULT_PRIMARY_COLOR, dark, prefs.pureBlack, prefs.colorStyle)
}

/** 纯黑 (AMOLED): 深色模式背景全黑 */
private fun ColorScheme.toPureBlack(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceContainer = Color(0xFF0A0A0A),
    surfaceContainerLow = Color(0xFF070707),
    surfaceContainerHigh = Color(0xFF111111),
    surfaceContainerHighest = Color(0xFF161616),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceVariant = Color(0xFF1C1C1E),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF2C2C2E),
)

/** HSV 工具 */
private fun hsvOf(argb: Long): FloatArray {
    val out = FloatArray(3)
    android.graphics.Color.colorToHSV(argb.toInt(), out)
    return out
}

private fun hsvColor(h: Float, s: Float, v: Float): Color =
    Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))

/**
 * seed → Material 色板 (HSV 近似生成, FlClash seededColorScheme 的轻量实现)
 * VIVID 保持种子饱和度, SOFT 整体降饱和 (FlClash ColorStyle)
 */
fun seedScheme(seedArgb: Long, dark: Boolean, pureBlack: Boolean, style: ColorStyle): ColorScheme {
    val hsv = hsvOf(seedArgb)
    val h = hsv[0]
    val satMul = if (style == ColorStyle.SOFT) 0.55f else 1f
    val s = (hsv[1] * satMul).coerceIn(0f, 1f)
    val v = hsv[2]

    return if (!dark) {
        lightColorScheme(
            primary = hsvColor(h, s, v),
            onPrimary = Color.White,
            primaryContainer = hsvColor(h, (s * 0.85f).coerceIn(0f, 1f), 0.92f),
            onPrimaryContainer = hsvColor(h, s.coerceAtMost(0.9f), 0.12f),
            secondary = hsvColor(h, (s * 0.45f).coerceIn(0f, 1f), 0.55f),
            onSecondary = Color.White,
            secondaryContainer = hsvColor(h, (s * 0.25f).coerceIn(0f, 1f), 0.93f),
            onSecondaryContainer = hsvColor(h, (s * 0.6f).coerceIn(0f, 1f), 0.16f),
            tertiary = hsvColor((h + 40f) % 360f, (s * 0.6f).coerceIn(0f, 1f), 0.55f),
            // FlClash 白色调 (prism SurfaceLevel): page=surfaceContainer 淡灰 / 卡片=surfaceBright 近白
            background = hsvColor(h, 0.16f, 0.958f),
            onBackground = hsvColor(h, s.coerceAtMost(0.5f), 0.12f),
            surface = hsvColor(h, 0.05f, 0.995f),
            onSurface = hsvColor(h, s.coerceAtMost(0.5f), 0.12f),
            surfaceVariant = hsvColor(h, 0.10f, 0.905f),
            onSurfaceVariant = hsvColor(h, (s * 0.35f).coerceIn(0f, 1f), 0.40f),
            surfaceContainer = hsvColor(h, 0.05f, 0.995f),
            surfaceContainerLow = hsvColor(h, 0.09f, 0.985f),
            surfaceContainerHigh = hsvColor(h, 0.12f, 0.955f),
            surfaceContainerHighest = hsvColor(h, 0.14f, 0.935f),
            outline = hsvColor(h, (s * 0.3f).coerceIn(0f, 1f), 0.45f),
            outlineVariant = hsvColor(h, 0.10f, 0.885f),
        )
    } else {
        val dark = if (pureBlack) listOf(
            Color(0xFF000000), Color(0xFF000000), Color(0xFF0A0A0A), Color(0xFF060606),
            Color(0xFF111111), Color(0xFF161616), Color(0xFF1C1C1E), Color(0xFFC5C6C9),
        ) else listOf(
            Color(0xFF111318), Color(0xFF121419), Color(0xFF1B1E24), Color(0xFF171A1F),
            Color(0xFF20242B), Color(0xFF242932), Color(0xFF282C33), Color(0xFFC4C6CF),
        )
        darkColorScheme(
            primary = hsvColor(h, s, (v * 0.75f + 0.25f).coerceIn(0f, 1f)),
            onPrimary = Color(0xFF000000),
            primaryContainer = hsvColor(h, s, (v * 0.4f).coerceIn(0f, 1f)),
            onPrimaryContainer = hsvColor(h, s, (v * 0.95f).coerceIn(0f, 1f)),
            secondary = hsvColor(h, (s * 0.35f).coerceIn(0f, 1f), 0.72f),
            onSecondary = Color(0xFF000000),
            secondaryContainer = hsvColor(h, (s * 0.3f).coerceIn(0f, 1f), 0.26f),
            onSecondaryContainer = hsvColor(h, (s * 0.35f).coerceIn(0f, 1f), 0.86f),
            tertiary = hsvColor((h + 40f) % 360f, (s * 0.45f).coerceIn(0f, 1f), 0.74f),
            background = dark[0],
            onBackground = Color(0xFFE2E2E6),
            surface = dark[1],
            onSurface = Color(0xFFE2E2E6),
            surfaceVariant = dark[6],
            onSurfaceVariant = dark[7],
            surfaceContainer = dark[2],
            surfaceContainerLow = dark[3],
            surfaceContainerHigh = dark[4],
            surfaceContainerHighest = dark[5],
            outline = Color(0xFF8E9099),
            outlineVariant = Color(0xFF44474E),
        )
    }
}
