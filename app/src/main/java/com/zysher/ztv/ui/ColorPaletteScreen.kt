package com.zysher.ztv.ui

import android.annotation.SuppressLint
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CallToAction
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.zysher.ztv.ZtvPrefs
import com.zysher.ztv.ui.component.bottombar.useNavigationRail
import com.zysher.ztv.ui.component.miuix.ScaleDialog
import com.zysher.ztv.ui.theme.ColorMode
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.theme.keyColorOptions
import com.zysher.ztv.ui.util.TopImmersiveBar
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetBarSolid
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import com.zysher.ztv.ui.util.setEnableOnBackInvokedCallback
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import com.zysher.ztv.ui.util.GlassCard
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import com.zysher.ztv.ui.component.SegmentedControl
import androidx.compose.material3.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 主题设置页（KernelSU ColorPaletteScreenMiuix 1:1 移植）：
 * 预览卡 + 主题模式 + Monet + 主题色 15 色 + 调色板风格 + 颜色规范
 * + 模糊 / 悬浮底栏 / 液态玻璃 / 导航角标 + 预测返回 / 横移返回 / 手势模式 / 界面缩放
 */
@Composable
fun ColorPaletteScreen(
    onBack: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlurState = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlurState)
    val blurActive = backdrop != null
    // v5.0.3: 全页莫奈渐变背景 + 顶栏跟随背景着色
    val monetOn = monetActive()
    val barTint = monetBarTint()
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    // ── 偏好状态（KernelSU SettingsUiState 同款字段）──
    var themeMode by remember { mutableStateOf(0) }               // ColorMode 0-6
    var keyColor by remember { mutableStateOf(0) }
    var colorStyle by remember { mutableStateOf(PaletteStyle.TonalSpot.name) }
    var colorSpec by remember { mutableStateOf(ColorSpec.SpecVersion.SPEC_2025.name) }
    var enableBlur by remember { mutableStateOf(true) }
    var enableFloatingBottomBar by remember { mutableStateOf(false) }
    var enableFloatingBottomBarBlur by remember { mutableStateOf(false) }
    var enablePredictiveBack by remember { mutableStateOf(false) }
    var enableSwipeDismiss by remember { mutableStateOf(true) }
    var pagerInterceptionMode by remember { mutableStateOf(1) }
    var pageScale by remember { mutableStateOf(1.1f) }
    // v5.4.35: 粒子特效 / 莫奈背景渐变 / 飘动速度 从设置主页移入主题设置
    var particleFx by remember { mutableStateOf(true) }
    var monetBg by remember { mutableStateOf(true) }
    var flowSpeed by remember { mutableStateOf(1) }

    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.themeModeFlow.collect { themeMode = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.themeKeyColorFlow.collect { keyColor = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.themePaletteStyleFlow.collect { colorStyle = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.themeColorSpecFlow.collect { colorSpec = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.enableBlurFlow.collect { enableBlur = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.enableFloatingBottomBarFlow.collect { enableFloatingBottomBar = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.enableFloatingBottomBarBlurFlow.collect { enableFloatingBottomBarBlur = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.enablePredictiveBackFlow.collect { enablePredictiveBack = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.enableSwipeDismissFlow.collect { enableSwipeDismiss = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.pagerInterceptionModeFlow.collect { pagerInterceptionMode = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.pageScaleFlow.collect { pageScale = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.particleFxFlow.collect { particleFx = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.monetBgFlow.collect { monetBg = it } }
    androidx.compose.runtime.LaunchedEffect(Unit) { ZtvPrefs.monetFlowSpeedFlow.collect { flowSpeed = it } }

    val currentColorMode = ColorMode.fromValue(themeMode)
    val currentPaletteStyle = runCatching { PaletteStyle.valueOf(colorStyle) }.getOrDefault(PaletteStyle.TonalSpot)
    val currentColorSpec = runCatching { ColorSpec.SpecVersion.valueOf(colorSpec) }.getOrDefault(ColorSpec.SpecVersion.SPEC_2025)
    val isDark = currentColorMode.isDark || currentColorMode.isSystem && isSystemInDarkTheme()

    // v5.4.4 残影修复: 根容器补实底（containerColor=Transparent 后半透明渐变下无实底,
    // 推入页透出 MainApp 页面 = 用户看到的"上一页残影"）
    Box(
        Modifier
            .fillMaxSize()
            .background(colorScheme.background),
    ) {
        // v5.4.2: 渐变画在 Scaffold 后 + 顶栏纯透明（颜色统一）
        Box(Modifier.matchParentSize().monetGradient())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopImmersiveBar(backdrop, tint = if (monetOn) barTint else null) {
                    TopAppBar(
                        color = Color.Transparent,
                        title = "主题设置",
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    onBack()
                                },
                            ) {
                                val layoutDirection = LocalLayoutDirection.current
                                Icon(
                                    modifier = Modifier.graphicsLayer {
                                        if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                                    },
                                    imageVector = MiuixIcons.Back,
                                    contentDescription = null,
                                    tint = colorScheme.onBackground
                                )
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            popupHost = { },
            contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
        ) { innerPadding ->
            val showScaleDialog = rememberSaveable { mutableStateOf(false) }

            Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxHeight()
                        .scrollEndHaptic()
                        .overScrollVertical()
                        .nestedScroll(scrollBehavior.nestedScrollConnection)
                        .padding(horizontal = 12.dp),
                    contentPadding = innerPadding,
                    overscrollEffect = null,
                ) {
                item {
                    Spacer(modifier = Modifier.height(32.dp))
                    ThemePreviewCard(
                        keyColor = keyColor,
                        isDark = isDark,
                        miuixMonet = currentColorMode.isMonet,
                        enableFloatingBottomBar = enableFloatingBottomBar,
                        enableFloatingBottomBarBlur = enableFloatingBottomBarBlur,
                        paletteStyle = currentPaletteStyle,
                        colorSpec = currentColorSpec,
                    )
                    Spacer(modifier = Modifier.height(72.dp))

                    val themeItems = listOf(
                        "跟随系统",
                        "浅色",
                        "深色",
                    )
                    // v5.1.0: miuix TabRow 直角突兀 → iOS 风圆角胶囊分段控件
                    SegmentedControl(
                        items = themeItems,
                        selectedIndex = (if (themeMode >= 3) themeMode - 3 else themeMode).coerceIn(0, 2),
                        onSelect = { index ->
                            val newMode = if (currentColorMode.isMonet) index + 3 else index
                            themeMode = newMode
                            ZtvPrefs.setThemeMode(newMode)
                        },
                    )

                    GlassCard(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        SwitchPreference(
                            title = "启用 Monet 颜色",
                            startAction = {
                                Icon(
                                    Icons.Rounded.Wallpaper,
                                    modifier = Modifier.padding(end = 6.dp),
                                    contentDescription = "启用 Monet 颜色",
                                    tint = colorScheme.onBackground
                                )
                            },
                            checked = currentColorMode.isMonet,
                            onCheckedChange = { on ->
                                val newMode = if (on) {
                                    currentColorMode.toMonetMode()
                                } else {
                                    currentColorMode.toNonMonetMode()
                                }
                                themeMode = newMode
                                ZtvPrefs.setThemeMode(newMode)
                            }
                        )

                        AnimatedVisibility(
                            visible = currentColorMode.isMonet
                        ) {
                            Column {
                                val colorItems = listOf(
                                    "默认",
                                    "红色",
                                    "粉色",
                                    "紫色",
                                    "深紫",
                                    "靛青",
                                    "蓝色",
                                    "青色",
                                    "青绿",
                                    "绿色",
                                    "黄色",
                                    "琥珀",
                                    "橙色",
                                    "棕色",
                                    "蓝灰",
                                    "樱花",
                                )
                                val colorValues = listOf(0) + keyColorOptions
                                OverlayDropdownPreference(
                                    title = "强调色",
                                    items = colorItems,
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.Colorize,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = "强调色",
                                            tint = colorScheme.onBackground
                                        )
                                    },
                                    selectedIndex = colorValues.indexOf(keyColor).takeIf { it >= 0 } ?: 0,
                                    onSelectedIndexChange = { index ->
                                        keyColor = colorValues[index]
                                        ZtvPrefs.setThemeKeyColor(colorValues[index])
                                    }
                                )

                                AnimatedVisibility(
                                    visible = keyColor != 0
                                ) {
                                    Column {
                                        val styles = PaletteStyle.entries
                                        OverlayDropdownPreference(
                                            title = "色彩风格",
                                            startAction = {
                                                Icon(
                                                    Icons.Rounded.Style,
                                                    modifier = Modifier.padding(end = 6.dp),
                                                    contentDescription = "色彩风格",
                                                    tint = colorScheme.onBackground
                                                )
                                            },
                                            items = styles.map { it.name },
                                            selectedIndex = styles.indexOfFirst { it.name == colorStyle }.coerceAtLeast(0),
                                            onSelectedIndexChange = { index ->
                                                colorStyle = styles[index].name
                                                ZtvPrefs.setThemePaletteStyle(styles[index].name)
                                            }
                                        )

                                        val specs = ColorSpec.SpecVersion.entries
                                        OverlayDropdownPreference(
                                            title = "色彩标准",
                                            startAction = {
                                                Icon(
                                                    Icons.Rounded.DesignServices,
                                                    modifier = Modifier.padding(end = 6.dp),
                                                    contentDescription = "色彩标准",
                                                    tint = colorScheme.onBackground
                                                )
                                            },
                                            items = specs.map { it.name },
                                            selectedIndex = specs.indexOfFirst { it.name == colorSpec }.coerceAtLeast(0),
                                            onSelectedIndexChange = { index ->
                                                colorSpec = specs[index].name
                                                ZtvPrefs.setThemeColorSpec(specs[index].name)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ---- v5.4.35 特效与背景（原设置主页的外观细项，统一收进主题设置） ----
                    GlassCard(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        SwitchPreference(
                            title = "粒子特效",
                            summary = "全局粒子特效开关：榜单/分类/搜索框相变、播放器过渡与拖动特效；关闭后全部停用",
                            checked = particleFx,
                            onCheckedChange = {
                                com.zysher.ztv.ui.util.Haptics.tick()
                                particleFx = it
                                ZtvPrefs.setParticleFx(it)
                            },
                        )
                        SwitchPreference(
                            title = "莫奈背景渐变",
                            summary = "页面背景跟随封面取色渐变，换色 3.5s 无感过渡；关闭后回纯色背景（播放页不受影响）",
                            checked = monetBg,
                            onCheckedChange = {
                                com.zysher.ztv.ui.util.Haptics.tick()
                                monetBg = it
                                ZtvPrefs.setMonetBg(it)
                            },
                        )
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 6.dp, bottom = 10.dp),
                        ) {
                            Text(
                                text = "详情背景飘动速度",
                                style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            )
                            Text(
                                text = "莫奈取色背景的颜色流动快慢（背景取色常开）",
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                color = colorScheme.onBackgroundVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("低", "中", "高").forEachIndexed { i, label ->
                                    FilterChip(
                                        selected = flowSpeed == i,
                                        onClick = {
                                            com.zysher.ztv.ui.util.Haptics.tap()
                                            flowSpeed = i
                                            ZtvPrefs.setMonetFlowSpeed(i)
                                        },
                                        label = { Text(text = label) },
                                        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                            containerColor = colorScheme.surfaceContainerHigh,
                                            labelColor = colorScheme.onBackgroundVariant,
                                            selectedContainerColor = colorScheme.primary,
                                            selectedLabelColor = colorScheme.onPrimary,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    GlassCard(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            SwitchPreference(
                                title = "模糊",
                                summary = "启用顶栏和底栏的模糊效果",
                                startAction = {
                                    Icon(
                                        Icons.Rounded.BlurOn,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = "模糊",
                                        tint = colorScheme.onBackground
                                    )
                                },
                                checked = enableBlur,
                                onCheckedChange = {
                                    enableBlur = it
                                    ZtvPrefs.setEnableBlur(it)
                                }
                            )
                        }
                        SwitchPreference(
                            title = "悬浮底栏",
                            summary = "使用 Apple 风格的悬浮底栏",
                            startAction = {
                                Icon(
                                    Icons.Rounded.CallToAction,
                                    modifier = Modifier.padding(end = 6.dp),
                                    contentDescription = "悬浮底栏",
                                    tint = colorScheme.onBackground
                                )
                            },
                            checked = enableFloatingBottomBar,
                            onCheckedChange = {
                                enableFloatingBottomBar = it
                                ZtvPrefs.setEnableFloatingBottomBar(it)
                            }
                        )
                        AnimatedVisibility(visible = enableFloatingBottomBar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            SwitchPreference(
                                title = "液态玻璃",
                                summary = "启用悬浮底栏的液态玻璃效果",
                                startAction = {
                                    Icon(
                                        Icons.Rounded.WaterDrop,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = "液态玻璃",
                                        tint = colorScheme.onBackground
                                    )
                                },
                                checked = enableFloatingBottomBarBlur,
                                onCheckedChange = {
                                    enableFloatingBottomBarBlur = it
                                    ZtvPrefs.setEnableFloatingBottomBarBlur(it)
                                }
                            )
                        }
                        // 0.7.9：删除「导航栏角标」设置（本应用无授权/模块计数，恒为空壳，用户要求去掉）
                    }

                    GlassCard(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            SwitchPreference(
                                title = "预测性返回手势",
                                summary = "启用对预测性返回手势的支持",
                                startAction = {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.MenuOpen,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = "预测性返回手势",
                                        tint = colorScheme.onBackground
                                    )
                                },
                                checked = enablePredictiveBack,
                                onCheckedChange = {
                                    enablePredictiveBack = it
                                    val appInfo = context.applicationInfo
                                    val value = it
                                    // 顺序执行缺一不可：先持久化（否则 recreate 掐断协程、开关弹回旧值），
                                    // 再切运行时标志，最后 recreate 让新窗口属性生效
                                    scope.launch {
                                        ZtvPrefs.setEnablePredictiveBack(value)
                                        setEnableOnBackInvokedCallback(appInfo, value)
                                        (context as? android.app.Activity)?.recreate()
                                    }
                                }
                            )
                        }
                        SwitchPreference(
                            title = "横移返回手势",
                            summary = "从屏幕边缘横移返回上一页",
                            startAction = {
                                Icon(
                                    Icons.Rounded.Swipe,
                                    modifier = Modifier.padding(end = 6.dp),
                                    contentDescription = "横移返回手势",
                                    tint = colorScheme.onBackground,
                                )
                            },
                            checked = enableSwipeDismiss,
                            onCheckedChange = {
                                enableSwipeDismiss = it
                                ZtvPrefs.setEnableSwipeDismiss(it)
                            },
                        )
                        OverlayDropdownPreference(
                            title = "页面切换手势",
                            items = listOf(
                                "默认",
                                "跨轴拦截",
                                "iOS 风格",
                            ),
                            startAction = {
                                Icon(
                                    Icons.Rounded.ViewCarousel,
                                    modifier = Modifier.padding(end = 6.dp),
                                    contentDescription = "页面切换手势",
                                    tint = colorScheme.onBackground,
                                )
                            },
                            selectedIndex = pagerInterceptionMode.coerceIn(0, 2),
                            onSelectedIndexChange = {
                                pagerInterceptionMode = it
                                ZtvPrefs.setPagerInterceptionMode(it)
                            },
                        )

                        var sliderValue by remember(pageScale) { mutableFloatStateOf(pageScale) }
                        ArrowPreference(
                            title = "界面缩放",
                            summary = "调整全局显示比例",
                            startAction = {
                                Icon(
                                    Icons.Rounded.AspectRatio,
                                    modifier = Modifier.padding(end = 6.dp),
                                    contentDescription = "界面缩放",
                                    tint = colorScheme.onBackground
                                )
                            },
                            endActions = {
                                Text(
                                    text = "${(sliderValue * 100).toInt()}%",
                                    color = colorScheme.onSurfaceVariantActions,
                                )
                            },
                            onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                showScaleDialog.value = !showScaleDialog.value
                            },
                            holdDownState = showScaleDialog.value,
                            bottomAction = {
                                Slider(
                                    value = sliderValue,
                                    onValueChange = {
                                        sliderValue = it
                                    },
                                    onValueChangeFinished = {
                                        pageScale = sliderValue
                                        ZtvPrefs.setPageScale(sliderValue)
                                    },
                                    valueRange = 0.8f..1.2f,
                                    showKeyPoints = true,
                                    keyPoints = listOf(0.8f, 0.9f, 1f, 1.1f, 1.2f),
                                    magnetThreshold = 0.01f,
                                    hapticEffect = SliderDefaults.SliderHapticEffect.Step,
                                )
                            },
                        )
                        ScaleDialog(
                            show = showScaleDialog.value,
                            onDismissRequest = { showScaleDialog.value = false },
                            volumeState = { pageScale },
                            onVolumeChange = {
                                pageScale = it
                                ZtvPrefs.setPageScale(it)
                            }
                        )
                    }
                }
                item {
                    Spacer(
                        Modifier.height(
                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
                                    WindowInsets.captionBar.asPaddingValues().calculateBottomPadding() +
                                    12.dp
                        )
                    )
                }
            }
            }
        }
    }
    }


/** KernelSU ThemePreviewCardMiuix 同款：手机形状主题预览卡 */
@SuppressLint("ConfigurationScreenWidthHeight")
@Composable
private fun ThemePreviewCard(
    keyColor: Int,
    isDark: Boolean,
    miuixMonet: Boolean,
    enableFloatingBottomBar: Boolean = false,
    enableFloatingBottomBarBlur: Boolean = false,
    paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
    colorSpec: ColorSpec.SpecVersion = ColorSpec.SpecVersion.SPEC_2021,
) {
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.toFloat()
    val screenHeight = configuration.screenHeightDp.toFloat()
    val screenRatio = screenWidth / screenHeight
    val useRail = useNavigationRail(enableFloatingBottomBar)

    val seedColor = if (keyColor == 0) colorScheme.primary else Color(keyColor)
    val effectiveStyle = if (keyColor == 0) PaletteStyle.TonalSpot else paletteStyle
    val effectiveSpec = if (keyColor == 0) ColorSpec.SpecVersion.Default else colorSpec
    val dynamicCs = rememberDynamicColorScheme(
        seedColor = seedColor,
        isDark = isDark,
        style = effectiveStyle,
        specVersion = effectiveSpec,
    )

    val bgColor = if (miuixMonet) dynamicCs.background else colorScheme.surface
    val textColor = if (miuixMonet) dynamicCs.onSurface else colorScheme.onBackground
    val accentCardColor = when {
        miuixMonet -> dynamicCs.secondaryContainer
        isDark -> Color(0xFF1A3825)
        else -> Color(0xFFDFFAE4)
    }
    val cardColor = if (miuixMonet) dynamicCs.surfaceContainerHighest else colorScheme.surfaceVariant
    val navBarColor = if (miuixMonet) dynamicCs.surfaceContainer else colorScheme.surface
    val iconColor = if (miuixMonet) dynamicCs.primary else colorScheme.primary
    val navSelectedColor = colorScheme.onSurfaceContainer
    val navUnselectedColor = colorScheme.onSurfaceContainer.copy(alpha = 0.5f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.4f)
                .aspectRatio(screenRatio)
                .clip(RoundedCornerShape(20.dp))
                .background(bgColor)
                .border(1.dp, colorScheme.outline, RoundedCornerShape(20.dp))
        ) {
            val content = @Composable {
                Column {
                    Row(
                        modifier = Modifier
                            .height(if (useRail) 36.dp else 48.dp)
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = if (useRail) 12.dp else 24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ZTV",
                            fontSize = 12.sp,
                            color = textColor
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp)
                            .padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(accentCardColor)
                    )

                    BoxWithConstraints(modifier = Modifier.weight(1f)) {
                        val smallCardHeight = 12.dp
                        val smallCardCount = when {
                            maxHeight >= 96.dp -> 2
                            maxHeight >= 72.dp -> 1
                            else -> 0
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(cardColor)
                            )
                            repeat(smallCardCount) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(smallCardHeight)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(cardColor)
                                )
                            }
                        }
                    }
                }
            }

            if (useRail) {
                Row {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(30.dp)
                            .background(navBarColor),
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        repeat(4) {
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (it == 0) navSelectedColor else navUnselectedColor)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(0.5.dp)
                            .background(textColor.copy(alpha = 0.1f))
                    )
                    Box(modifier = Modifier.weight(1f)) { content() }
                }
            } else {
                content()
            }

            if (!useRail && enableFloatingBottomBar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (enableFloatingBottomBarBlur) navBarColor.copy(alpha = 0.5f)
                                else navBarColor
                            )
                            .border(0.5.dp, textColor.copy(alpha = 0.1f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(4) {
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (it == 0) iconColor else textColor)
                            )
                        }
                    }
                }
            } else if (!useRail) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(textColor.copy(alpha = 0.1f))
                    )
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .fillMaxWidth()
                            .background(navBarColor)
                            .padding(top = 2.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(4) {
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (it == 0) navSelectedColor else navUnselectedColor)
                            )
                        }
                    }
                }
            }
        }
    }
}
