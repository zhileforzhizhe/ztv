package com.zysher.ztv.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat
import com.materialkolor.dynamiccolor.ColorSpec
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

/**
 * miuix 色板 → M3 ColorScheme 桥接。
 * ZTV 大量存量 M3 组件（FilterChip/Button/Text 颜色等），不桥接会用 M3
 * baseline 紫且深色模式下文字变黑（M3 默认浅色方案）。
 */
@Composable
private fun miuixToM3(dark: Boolean): ColorScheme {
    val c = MiuixTheme.colorScheme
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.primary,
        onPrimary = c.onPrimary,
        primaryContainer = c.primaryContainer,
        onPrimaryContainer = c.onPrimaryContainer,
        secondary = c.secondary,
        onSecondary = c.onSecondary,
        secondaryContainer = c.secondaryContainer,
        onSecondaryContainer = c.onSecondaryContainer,
        tertiary = c.secondary,
        tertiaryContainer = c.tertiaryContainer,
        onTertiaryContainer = c.onTertiaryContainer,
        background = c.background,
        onBackground = c.onBackground,
        surface = c.surface,
        onSurface = c.onSurface,
        surfaceVariant = c.surfaceVariant,
        onSurfaceVariant = c.onBackgroundVariant,
        surfaceContainer = c.surfaceContainer,
        surfaceContainerHigh = c.surfaceContainerHigh,
        surfaceContainerHighest = c.surfaceContainerHighest,
        // onSurfaceContainer* 为 M3 派生属性（取 onSurface），桥接 onSurface 即可
        surfaceContainerLow = c.surfaceContainer,
        surfaceContainerLowest = c.surface,
        surfaceDim = c.surface,
        surfaceBright = c.surfaceContainerHigh,
        surfaceTint = c.primary,
        outline = c.outline,
        outlineVariant = c.dividerLine,
        error = c.error,
        onError = c.onError,
        errorContainer = c.errorContainer,
        onErrorContainer = c.onErrorContainer,
        scrim = c.windowDimming,
    )
}

/** KernelSU MiuixKernelSUTheme 同款（去掉 WebUI 的 MonetColorsProvider） */
@Composable
fun MiuixKernelSUTheme(
    appSettings: AppSettings,
    forceDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDarkTheme = isSystemInDarkTheme()
    // forceDark: 播放页恒定深色(不随 App 深浅), SYSTEM/LIGHT/DARK→DARK, Monet 系→MonetDark
    val darkTheme = forceDark || appSettings.colorMode.isDark ||
            (appSettings.colorMode.isSystem && systemDarkTheme)
    val colorStyle = appSettings.paletteStyle
    val colorSpec = appSettings.colorSpec

    val miuixPaletteStyle = try {
        ThemePaletteStyle.valueOf(colorStyle.name)
    } catch (_: Exception) {
        ThemePaletteStyle.TonalSpot
    }

    val miuixColorSpec = if (colorSpec.effectiveFor(colorStyle) == ColorSpec.SpecVersion.SPEC_2025) {
        ThemeColorSpec.Spec2025
    } else {
        ThemeColorSpec.Spec2021
    }

    val resolvedKeyColor: Color? = when {
        appSettings.keyColor != 0 -> Color(appSettings.keyColor)
        appSettings.colorMode.isMonet ->
            if (darkTheme) dynamicDarkColorScheme(context).primary
            else dynamicLightColorScheme(context).primary

        else -> null
    }

    // 熊猫配色: 非莫奈且未自选颜色时, 显式传入黑白灰 Colors。
    // miuix ThemeController 的 keyColor 只对 Monet 模式生效(源码: currentColors() 仅
    // Monet* 分支读 keyColor), System/Light/Dark 直接用 lightColors/darkColors 默认蓝板
    // (#3482FF) —— 这就是之前"改了 keyColor 按钮还是蓝色"的原因, 必须整板替换。
    val panda = !appSettings.colorMode.isMonet && appSettings.keyColor == 0
    // 全限定调用: miuix 与 M3 的 light/darkColorScheme 同名, import 会撞名
    val lightColors = if (panda) pandaLightColors()
    else top.yukonga.miuix.kmp.theme.lightColorScheme()
    val darkColors = if (panda) pandaDarkColors()
    else top.yukonga.miuix.kmp.theme.darkColorScheme()

    val effectiveMode = if (forceDark) {
        when (appSettings.colorMode) {
            ColorMode.SYSTEM, ColorMode.LIGHT, ColorMode.DARK -> ColorMode.DARK
            else -> ColorMode.MONET_DARK
        }
    } else appSettings.colorMode
    val controller = ThemeController(
        when (effectiveMode) {
            ColorMode.SYSTEM -> ColorSchemeMode.System
            ColorMode.LIGHT -> ColorSchemeMode.Light
            ColorMode.DARK -> ColorSchemeMode.Dark
            ColorMode.MONET_SYSTEM -> ColorSchemeMode.MonetSystem
            ColorMode.MONET_LIGHT -> ColorSchemeMode.MonetLight
            ColorMode.MONET_DARK, ColorMode.DARK_AMOLED -> ColorSchemeMode.MonetDark
        },
        lightColors = lightColors,
        darkColors = darkColors,
        keyColor = resolvedKeyColor,
        isDark = darkTheme,
        paletteStyle = miuixPaletteStyle,
        colorSpec = miuixColorSpec,
    )

    MiuixTheme(
        controller = controller,
        content = {
            LaunchedEffect(darkTheme) {
                val window = (context as? Activity)?.window ?: return@LaunchedEffect
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            if (forceDark) {
                // 播放页深色主题卸载时按全局设置恢复状态栏图标深浅(外层主题不会重跑)
                DisposableEffect(Unit) {
                    onDispose {
                        val window = (context as? Activity)?.window ?: return@onDispose
                        val restoreDark = appSettings.colorMode.isDark ||
                                (appSettings.colorMode.isSystem && systemDarkTheme)
                        WindowInsetsControllerCompat(window, window.decorView).apply {
                            isAppearanceLightStatusBars = !restoreDark
                            isAppearanceLightNavigationBars = !restoreDark
                        }
                    }
                }
            }
            CompositionLocalProvider(
                // forceDark(播放页恒定深色)时同步覆盖 LocalColorMode:
                // isInDarkTheme/monoSolid 黑白规范全部切深色版——浅色模式进播放页
                // 黑白关系错乱(深底黑字)的根因修复
                LocalColorMode provides if (forceDark) 2 else appSettings.colorMode.value,
                LocalContentColor provides MiuixTheme.colorScheme.onBackground,
                // M3 环境内容色同源提供：所有未显式指定颜色的 M3 Text/组件
                // 深色模式下不再落到默认黑（暗色片名黑的系统性根治）
                androidx.compose.material3.LocalContentColor provides MiuixTheme.colorScheme.onBackground,
            ) {
                // M3 桥接：所有存量 M3 组件跟随 miuix 主题色板（修紫色/深色文字黑）
                // + 全局排版加大一档(全软件字偏小的主诉点)
                MaterialTheme(
                    colorScheme = miuixToM3(darkTheme),
                    typography = ZtvTypography,
                ) {
                    content()
                }
            }
        }
    )
}

// ==================== 熊猫配色（纯黑白灰）====================
// 以 miuix light/darkColorScheme 默认板为底, 蓝色系(#3482FF 等)全部替换为黑/白/灰。

private fun pandaLightColors() = Colors(
    primary = Color(0xFF000000),
    onPrimary = Color(0xFFFFFFFF),
    primaryVariant = Color(0xFF000000),
    onPrimaryVariant = Color(0xFFFFFFFF),
    error = Color(0xFFE94634),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDF6F4),
    onErrorContainer = Color(0xFF410002),
    disabledPrimary = Color(0xFFBDBDBD),
    disabledOnPrimary = Color(0xFFF5F5F5),
    disabledPrimaryButton = Color(0xFFBDBDBD),
    disabledOnPrimaryButton = Color(0xFFFFFFFF),
    disabledPrimarySlider = Color(0xFFBDBDBD),
    primaryContainer = Color(0xFF2E2E2E),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFE6E6E6),
    onSecondary = Color(0xFFFFFFFF),
    secondaryVariant = Color(0xFFF0F0F0),
    onSecondaryVariant = Color(0xFF303030),
    disabledSecondary = Color(0xFFF0F0F0),
    disabledOnSecondary = Color(0xFFFCFCFC),
    disabledSecondaryVariant = Color(0xFFF2F2F2),
    disabledOnSecondaryVariant = Color(0xFFB2B2B2),
    secondaryContainer = Color(0xFFF0F0F0),
    onSecondaryContainer = Color(0xFFA9A9A9),
    secondaryContainerVariant = Color(0xFFF0F0F0),
    onSecondaryContainerVariant = Color(0xFFA8A8A8),
    tertiaryContainer = Color(0xFFF2F2F2),
    onTertiaryContainer = Color(0xFF000000),
    tertiaryContainerVariant = Color(0xFFF2F2F2),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    onBackgroundVariant = Color(0xFF8C8C8C),
    surface = Color(0xFFF7F7F7),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFFFFFFF),
    onSurfaceSecondary = Color(0xCC000000),
    onSurfaceVariantSummary = Color(0x99000000),
    onSurfaceVariantActions = Color(0x66000000),
    disabledOnSurface = Color(0xFFB2B2B2),
    surfaceContainer = Color(0xFFFFFFFF),
    onSurfaceContainer = Color(0xFF000000),
    onSurfaceContainerVariant = Color(0xFF959595),
    surfaceContainerHigh = Color(0xFFE8E8E8),
    onSurfaceContainerHigh = Color(0xFFA2A2A2),
    surfaceContainerHighest = Color(0xFFE8E8E8),
    onSurfaceContainerHighest = Color(0xFF000000),
    outline = Color(0xFFD9D9D9),
    dividerLine = Color(0xFFE0E0E0),
    windowDimming = Color(0x4D000000),
    sliderKeyPoint = Color(0x4D595959),
    sliderKeyPointForeground = Color(0xFF000000),
    sliderBackground = Color(0x0F000000),
)

private fun pandaDarkColors() = Colors(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryVariant = Color(0xFFF2F2F2),
    onPrimaryVariant = Color(0xFF1A1A1A),
    error = Color(0xFFF12522),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF2E0603),
    onErrorContainer = Color(0xFFFFDAD6),
    disabledPrimary = Color(0xFF4A4A4A),
    disabledOnPrimary = Color(0xFF8A8A8A),
    disabledPrimaryButton = Color(0xFF4A4A4A),
    disabledOnPrimaryButton = Color(0xFF8A8A8A),
    disabledPrimarySlider = Color(0xFF5A5A5A),
    primaryContainer = Color(0xFFE6E6E6),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF505050),
    onSecondary = Color(0xFFFFFFFF),
    secondaryVariant = Color(0xFF434343),
    onSecondaryVariant = Color(0xFFD9D9D9),
    disabledSecondary = Color(0xFF3F3F3F),
    disabledOnSecondary = Color(0xFF797979),
    disabledSecondaryVariant = Color(0xFF404040),
    disabledOnSecondaryVariant = Color(0xFF707170),
    secondaryContainer = Color(0xFF434343),
    onSecondaryContainer = Color(0xFF7C7C7C),
    secondaryContainerVariant = Color(0xFF4F4F4F),
    onSecondaryContainerVariant = Color(0xFF959595),
    tertiaryContainer = Color(0xFF333333),
    onTertiaryContainer = Color(0xFFFFFFFF),
    tertiaryContainerVariant = Color(0xFF505050),
    background = Color(0xFF242424),
    onBackground = Color(0xE6FFFFFF),
    onBackgroundVariant = Color(0xFF8A8A8A),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = Color(0xFF242424),
    onSurfaceSecondary = Color(0xCCFFFFFF),
    onSurfaceVariantSummary = Color(0x80FFFFFF),
    onSurfaceVariantActions = Color(0x66FFFFFF),
    disabledOnSurface = Color(0xFF666666),
    surfaceContainer = Color(0xFF242424),
    onSurfaceContainer = Color(0xE6FFFFFF),
    onSurfaceContainerVariant = Color(0xFF737373),
    surfaceContainerHigh = Color(0xFF242424),
    onSurfaceContainerHigh = Color(0xFF666666),
    surfaceContainerHighest = Color(0xFF2D2D2D),
    onSurfaceContainerHighest = Color(0xFFE9E9E9),
    outline = Color(0xFF404040),
    dividerLine = Color(0xFF393939),
    windowDimming = Color(0x99000000),
    sliderKeyPoint = Color(0x4D9E9E9E),
    sliderKeyPointForeground = Color(0xFFFFFFFF),
    sliderBackground = Color(0x26FFFFFF),
)


// ==================== 全局排版（字号加大档）====================
// M3 默认字号偏小, 全局加大一档: 片名/正文更易读; 标题统一加粗(奈飞式重标题)
private val ZtvTypography = androidx.compose.material3.Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 31.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
)
