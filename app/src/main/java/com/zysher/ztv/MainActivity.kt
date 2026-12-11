package com.zysher.ztv

import android.app.Activity
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import coil.ImageLoader
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.zysher.ztv.download.DownloadStore
import com.zysher.ztv.ui.AboutScreen
import com.zysher.ztv.ui.AudioSettingsScreen
import com.zysher.ztv.ui.ColorPaletteScreen
import com.zysher.ztv.ui.DownloadsScreen
import com.zysher.ztv.ui.HistoryScreen
import com.zysher.ztv.ui.PlayerScreen
import com.zysher.ztv.ui.SearchHistoryScreen
import com.zysher.ztv.ui.SplashScreen
import com.zysher.ztv.ui.fx.LocalWaveTransition
import com.zysher.ztv.ui.fx.WaveTransitionController
import com.zysher.ztv.ui.fx.WaveTransitionOverlay
import com.zysher.ztv.ui.navigation.LocalNavigator
import com.zysher.ztv.ui.navigation.Route
import com.zysher.ztv.ui.navigation.rememberNavigator
import com.zysher.ztv.ui.theme.AppSettings
import com.zysher.ztv.ui.theme.ColorMode
import com.zysher.ztv.ui.theme.KernelSUTheme
import com.zysher.ztv.ui.theme.LocalColorMode
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.theme.LocalEnableFloatingBottomBar
import com.zysher.ztv.ui.theme.LocalEnableFloatingBottomBarBlur
import com.zysher.ztv.ui.theme.LocalEnableNavigationBadge
import com.zysher.ztv.ui.util.ImeUtil
import com.zysher.ztv.ui.util.setEnableOnBackInvokedCallback
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 画中画进出回调(androidx.core 兼容层, 全 API 版本可用):
        // 播放器布局据此只渲染画面区(窗口即视频, 控制层全收)
        addOnPictureInPictureModeChangedListener { info ->
            com.zysher.ztv.ui.util.PipState.pip.value = info.isInPictureInPictureMode
        }
        // 小白条沉浸：关掉系统强制对比 scrim（API 29+ 默认开）
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        // UI 偏好同步加载（SharedPreferences，冷启动同步读快照：首帧主题即正确）
        ZtvPrefs.init(this)
        ZtvPrefs.loadAll()
        DownloadStore.init(this)
        com.zysher.ztv.history.WatchHistory.init(this)
        // 上次未完成的下载自动续传（进程被杀时 RUNNING 已在 init 中归位 QUEUED）
        // 全局震动反馈(按钮点按清脆触感)
        com.zysher.ztv.ui.util.Haptics.init(this)
        if (DownloadStore.hasQueued()) {
            com.zysher.ztv.download.DownloadService.start(this)
        }
        // 全局图片加载器：crossfade 消除海报加载完成时的瞬跳（感知卡顿），
        // RGB_565 让无透明通道的海报纹理内存减半（低端机转场/滚动更顺）
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .crossfade(true)
                .allowRgb565(true)
                // 图片磁盘缓存上限 64MB（缓存占用瘦身, 超限自动清最旧）
                .diskCache {
                    coil.disk.DiskCache.Builder()
                        .directory(cacheDir.resolve("image_cache"))
                        .maxSizeBytes(64L * 1024 * 1024)
                        .build()
                }
                .build(),
        )
        val snapshot = ZtvPrefs.snapshot()

        // 首帧 Compose 渲染前把窗口背景刷成与主题同基调，消除冷启动灰黑闪变
        val cm = ColorMode.fromValue(snapshot.themeMode)
        val sysDark = (resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        if (cm.isDark || (cm.isSystem && sysDark)) {
            window.setBackgroundDrawable(
                android.graphics.drawable.ColorDrawable(0xFF18181C.toInt()),
            )
        }
        setContent {
            App(snapshot)
        }
    }

    // ---- 画中画 (v5.0): 播放中按 Home 自动进小窗续播 ----

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // 播放中用户回桌面: 进画中画小窗 (API 26+ 免权限)
        if (Build.VERSION.SDK_INT >= 26 &&
            com.zysher.ztv.ui.util.PlayerGlobal.isPlaying.value
        ) {
            val w = com.zysher.ztv.ui.util.PlayerGlobal.videoW
            val h = com.zysher.ztv.ui.util.PlayerGlobal.videoH
            val r = if (h > 0) w.toFloat() / h else 16f / 9f
            val ratio = when {
                r > 2.39219f -> android.util.Rational(239219, 100000)
                r < 0.41841f -> android.util.Rational(41841, 100000)
                else -> android.util.Rational(w, h)
            }
            runCatching {
                enterPictureInPictureMode(
                    android.app.PictureInPictureParams.Builder()
                        .setAspectRatio(ratio)
                        .build(),
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // 正常按 Home 播放中会先进画中画不走到这; 走到这里=小窗被划掉/应用真退后台
        com.zysher.ztv.ui.util.PipState.pip.value = false
        com.zysher.ztv.ui.util.PlayerGlobal.playerRef.value?.pause()
    }
}

/**
 * 应用根（prelook App / KernelSU MainActivity.setContent 同款结构）：
 * 收集全部 KSU 同款设置 → CompositionLocalProvider → KernelSUTheme →
 * NavDisplay（miuix-nav 预测返回导航）。
 */
@Composable
private fun App(snapshot: ZtvPrefs.Snapshot) {
    val context = LocalContext.current
    val vm: AppViewModel = viewModel()

    // ── KernelSU 同款设置状态（初值=冷启动快照，后续由 Flow 持续回填） ──
    var colorModeInt by remember { mutableIntStateOf(snapshot.themeMode) }
    var keyColor by remember { mutableIntStateOf(snapshot.themeKeyColor) }
    var colorStyle by remember { mutableStateOf(snapshot.themePaletteStyle) }
    var colorSpecName by remember { mutableStateOf(snapshot.themeColorSpec) }
    var enableBlur by remember { mutableStateOf(snapshot.enableBlur) }
    var enableFloatingBottomBar by remember { mutableStateOf(snapshot.enableFloatingBottomBar) }
    var enableFloatingBottomBarBlur by remember { mutableStateOf(snapshot.enableFloatingBottomBarBlur) }
    var enableNavigationBadge by remember { mutableStateOf(snapshot.enableNavigationBadge) }
    var enablePredictiveBack by remember { mutableStateOf(snapshot.enablePredictiveBack) }
    var enableSwipeDismiss by remember { mutableStateOf(snapshot.enableSwipeDismiss) }
    var pagerInterceptionMode by remember { mutableIntStateOf(snapshot.pagerInterceptionMode) }
    var pageScale by remember { mutableFloatStateOf(snapshot.pageScale) }
    var selectedMainPage by remember { mutableIntStateOf(snapshot.selectedMainPage) }
    LaunchedEffect(Unit) { ZtvPrefs.themeModeFlow.collect { colorModeInt = it } }
    LaunchedEffect(Unit) { ZtvPrefs.themeKeyColorFlow.collect { keyColor = it } }
    LaunchedEffect(Unit) { ZtvPrefs.themePaletteStyleFlow.collect { colorStyle = it } }
    LaunchedEffect(Unit) { ZtvPrefs.themeColorSpecFlow.collect { colorSpecName = it } }
    LaunchedEffect(Unit) { ZtvPrefs.enableBlurFlow.collect { enableBlur = it } }
    LaunchedEffect(Unit) { ZtvPrefs.enableFloatingBottomBarFlow.collect { enableFloatingBottomBar = it } }
    LaunchedEffect(Unit) { ZtvPrefs.enableFloatingBottomBarBlurFlow.collect { enableFloatingBottomBarBlur = it } }
    LaunchedEffect(Unit) { ZtvPrefs.enableNavigationBadgeFlow.collect { enableNavigationBadge = it } }
    LaunchedEffect(Unit) { ZtvPrefs.enablePredictiveBackFlow.collect { enablePredictiveBack = it } }
    LaunchedEffect(Unit) { ZtvPrefs.enableSwipeDismissFlow.collect { enableSwipeDismiss = it } }
    LaunchedEffect(Unit) { ZtvPrefs.pagerInterceptionModeFlow.collect { pagerInterceptionMode = it } }
    LaunchedEffect(Unit) { ZtvPrefs.pageScaleFlow.collect { pageScale = it } }
    LaunchedEffect(Unit) { ZtvPrefs.selectedMainPageFlow.collect { selectedMainPage = it } }

    val appSettings = remember(colorModeInt, keyColor, colorStyle, colorSpecName) {
        AppSettings(
            colorMode = ColorMode.fromValue(colorModeInt),
            keyColor = keyColor,
            paletteStyle = runCatching { PaletteStyle.valueOf(colorStyle) }
                .getOrDefault(PaletteStyle.TonalSpot),
            colorSpec = runCatching { ColorSpec.SpecVersion.valueOf(colorSpecName) }
                .getOrDefault(ColorSpec.SpecVersion.SPEC_2021),
        )
    }
    val darkMode = appSettings.colorMode.isDark ||
            (appSettings.colorMode.isSystem && isSystemInDarkTheme())

    // KernelSU 同款：界面缩放覆盖全局 Density
    val systemDensity = LocalDensity.current
    val density = remember(systemDensity, pageScale) {
        Density(systemDensity.density * pageScale, systemDensity.fontScale)
    }

    val navigator = rememberNavigator(Route.Main)

    // v5.0.4: 修「预测返回与波转场同时出现」——应用信息页在栈顶时禁用系统
    // 预测返回手势（hidden API 运行时切换）：手势不再产生系统预测动画与波
    // 打架，返回键/手势走 AboutScreen 的 BackHandler → 干净的波退场；
    // pop 回设置页立即恢复，其他页面预测返回不受影响。
    val aboutOnTop by remember { derivedStateOf { navigator.backStack.lastOrNull() is Route.About } }
    LaunchedEffect(enablePredictiveBack, aboutOnTop) {
        setEnableOnBackInvokedCallback(context.applicationInfo, enablePredictiveBack && !aboutOnTop)
    }

    // v5.0.3: 扭曲波过渡控制器（设置 → 应用信息 进/出波浪过场, dsh-go 同款）
    val waveController = remember { WaveTransitionController() }

    // v5.0.3: 修「后台切回播放页/主页偶发弹输入法」——
    // 搜索框在主 pager 里常驻组合, 焦点不释放; Activity 退后台再回前台时
    // 窗口复焦, 系统为「仍聚焦的输入框」自动恢复软键盘(即使当前页面没有输入框)。
    // ON_STOP(退后台)收起输入法, 回前台不会再弹。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) ImeUtil.hide(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    CompositionLocalProvider(
        LocalDensity provides density,
        LocalColorMode provides appSettings.colorMode.value,
        LocalEnableBlur provides enableBlur,
        LocalEnableFloatingBottomBar provides enableFloatingBottomBar,
        LocalEnableFloatingBottomBarBlur provides enableFloatingBottomBarBlur,
        LocalEnableNavigationBadge provides enableNavigationBadge,
        LocalNavigator provides navigator,
        LocalWaveTransition provides waveController,
    ) {
        KernelSUTheme(appSettings = appSettings) {
            // 深浅色切换时同步系统栏图标颜色
            LaunchedEffect(darkMode) {
                val window = (context as? Activity)?.window ?: return@LaunchedEffect
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkMode
                    isAppearanceLightNavigationBars = !darkMode
                }
            }

            // Compose 接管后把窗口背景换成纯色遮罩底色——starting window 的
            // splash_window（背景+logo 矢量）一直垫在窗口背景里，遮罩淡出时会被
            // 底层矢量「补上」。换成纯色后 logo 只存在于 Compose 遮罩层，必然随
            // AnimatedVisibility 渐隐。等两帧确保遮罩首帧已上屏再换。
            LaunchedEffect(darkMode) {
                withFrameNanos { }
                withFrameNanos { }
                (context as? Activity)?.window?.setBackgroundDrawable(
                    android.graphics.drawable.ColorDrawable(
                        if (darkMode) 0xFF18181C.toInt() else 0xFFF2F2F6.toInt(),
                    ),
                )
            }

            // 启动遮罩: 首页数据加载完成(封面/文字就绪)即提前渐隐撤场;
            // 二次启动有磁盘缓存几乎秒出; 数据未就绪最长 2s 兜底退出(不干等网络);
            // 最短展示 400ms 防闪 + 给 ZTV 逐字动画留时间; 淡出 300ms 渐隐
            var state by remember { mutableStateOf<AppState>(AppState.Splash) }
            // 遮罩淡出与主内容出现两阶段分离: 先让首页在遮罩下完成首帧组合渲染,
            // 稳定后遮罩才开始淡出——修"退出遮罩时卡"(同帧既组合首页又淡出, 掉帧)
            var splashOut by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                val startAt = System.currentTimeMillis()
                withTimeoutOrNull(2000) {
                    snapshotFlow {
                        vm.home.value.sections.isNotEmpty() || vm.home.value.error != null
                    }.first { it }
                }
                // 数据就绪后再给首屏 100ms 渲染时间（封面/文字上屏）
                kotlinx.coroutines.delay(100)
                val elapsed = System.currentTimeMillis() - startAt
                if (elapsed < 400) kotlinx.coroutines.delay(400 - elapsed)
                // 阶段1: 主内容开始组合(遮罩仍全屏盖住, 吸收首帧组合开销)
                state = AppState.Main
                // 阶段2: 等首页首帧上屏稳定, 遮罩才淡出(只做 alpha 变化, 丝滑)
                withFrameNanos { }
                withFrameNanos { }
                kotlinx.coroutines.delay(120)
                splashOut = true
            }

            Box(Modifier.fillMaxSize()) {
                if (state == AppState.Main) {
                val swipeDismiss = if (enableSwipeDismiss) {
                    if (androidx.compose.ui.platform.LocalLayoutDirection.current ==
                        androidx.compose.ui.unit.LayoutDirection.Rtl
                    ) {
                        NavSwipeDirection.RightToLeft
                    } else {
                        NavSwipeDirection.LeftToRight
                    }
                } else {
                    NavSwipeDirection.None
                }
                // 根 miuix Scaffold 常驻整个 NavDisplay，
                // 其默认 popupHost（MiuixPopupHost）是所有子页弹窗的渲染宿主
                top.yukonga.miuix.kmp.basic.Scaffold {
                    NavDisplay(
                        backStack = navigator.backStack,
                        effects = NavDisplayEffects(cornerClipRadius = rememberNavSystemCornerRadius()),
                        onBack = { navigator.pop() },
                    ) {
                        entry<Route.Main>(swipeDismiss = swipeDismiss) {
                            MainScreen(
                                vm = vm,
                                onOpenVideo = { v ->
                                    // playDirect 统一由 Route.Player 的 PlayerRoute 调用
                                    // （这里再调会和它赛跑，恢复的续播集数被 startSession(0,0) 冲掉）
                                    navigator.push(Route.Player(v.id))
                                },
                                initialPage = selectedMainPage,
                                pagerInterceptionMode = pagerInterceptionMode,
                                onPageChanged = { page -> ZtvPrefs.setSelectedMainPage(page) },
                            )
                        }
                        entry<Route.ColorPalette>(swipeDismiss = swipeDismiss) {
                            ColorPaletteScreen(
                                onBack = { navigator.pop() },
                            )
                        }
                        // 播放页: 禁右滑退出(左右滑只做快进/快退手势) + 恒定深色(不随 App 深浅)
                        entry<Route.Player>(swipeDismiss = NavSwipeDirection.None) { key ->
                            KernelSUTheme(appSettings = appSettings, forceDark = true) {
                                PlayerRoute(vm, key.vodId, onClose = { navigator.pop() })
                            }
                        }
                        entry<Route.Downloads>(swipeDismiss = swipeDismiss) {
                            DownloadsScreen(onBack = { navigator.pop() })
                        }
                        entry<Route.Audio>(swipeDismiss = swipeDismiss) {
                            AudioSettingsScreen(onBack = { navigator.pop() })
                        }
                        entry<Route.History>(swipeDismiss = swipeDismiss) {
                            HistoryScreen(vm, onBack = { navigator.pop() })
                        }
                        // v5.0.3: 应用信息(扭曲波进/出, 返回键走波) —— 右滑预测返回关掉防绕过波
                        entry<Route.About>(swipeDismiss = NavSwipeDirection.None) {
                            AboutScreen(onBack = { navigator.pop() })
                        }
                        entry<Route.SearchHistory>(swipeDismiss = swipeDismiss) {
                            SearchHistoryScreen(vm, onBack = { navigator.pop() })
                        }
                    }
                }
                }
                // v5.0.3: 扭曲波过渡悬浮层（盖在整个 NavDisplay 之上, 播完自动摘除）
                WaveTransitionOverlay(waveController)
                // 启动遮罩覆盖层：state 离开 Splash 时以 300ms 渐隐淡出（反应快不拖沓）
                AnimatedVisibility(
                    visible = !splashOut,
                    exit = fadeOut(
                        animationSpec = tween(
                            durationMillis = 300,
                            easing = CubicBezierEasing(0.33f, 1f, 0.68f, 1f),
                        ),
                    ),
                ) {
                    SplashScreen(dark = darkMode)
                }
            }
        }
    }
}

/** 播放器路由适配：session 为空（进程重建）时按 vodId 重新拉起 */
@Composable
private fun PlayerRoute(vm: AppViewModel, vodId: Long, onClose: () -> Unit) {
    val session by vm.session.collectAsStateWithLifecycle()
    // 唯一的 playDirect 调用点：所有入口（首页/继续观看/历史页/详情）都只 push 路由，
    // 由这里统一加载。playDirect 内部自带播放历史续播（起播源/集 = 上次观看）。
    LaunchedEffect(vodId) {
        vm.playDirect(vodId)
    }
    // 退出播放器时清 session：下次进任何视频都从 loading 干净启动，
    // 不闪上一个视频的残影。（Compose dispose 子先父后，
    // PlayerScreen 的 saveProgress onDispose 先于此处执行，保存不受影响）
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { vm.closeSession() }
    }
    // 不转圈直接进页面: session 未就绪时 PlayerScreen 自渲染页面骨架
    // (黑画面区+返回), 会话就绪后无缝接管——入场动画天然遮住加载(用户设计理念)
    PlayerScreen(vm, session, onClose)
}
