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
            content = content,
        )
    }
}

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
            secondaryContainer = hsvColor(h, (s * 0.3f).coerceIn(0f, 1f), 0.88f),
            onSecondaryContainer = hsvColor(h, (s * 0.6f).coerceIn(0f, 1f), 0.16f),
            tertiary = hsvColor((h + 40f) % 360f, (s * 0.6f).coerceIn(0f, 1f), 0.55f),
            background = Color(0xFFF8F9FB),
            onBackground = Color(0xFF191C20),
            surface = Color(0xFFF8F9FB),
            onSurface = Color(0xFF191C20),
            surfaceVariant = Color(0xFFE7EAEF),
            onSurfaceVariant = Color(0xFF43474E),
            surfaceContainer = Color(0xFFF0F1F4),
            surfaceContainerLow = Color(0xFFF4F5F8),
            surfaceContainerHigh = Color(0xFFEAEBEE),
            surfaceContainerHighest = Color(0xFFE4E5E8),
            outline = Color(0xFF74777F),
            outlineVariant = Color(0xFFC4C6CF),
        )
    } else {
        val (bg, surf, sc, scl, sch, sct, sv, osv) = if (pureBlack) listOf(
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
            background = bg,
            onBackground = Color(0xFFE2E2E6),
            surface = surf,
            onSurface = Color(0xFFE2E2E6),
            surfaceVariant = sv,
            onSurfaceVariant = osv,
            surfaceContainer = sc,
            surfaceContainerLow = scl,
            surfaceContainerHigh = sch,
            surfaceContainerHighest = sct,
            outline = Color(0xFF8E9099),
            outlineVariant = Color(0xFF44474E),
        )
    }
}
