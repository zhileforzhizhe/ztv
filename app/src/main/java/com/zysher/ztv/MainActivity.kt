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
import androidx.compose.ui.unit.dp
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
import com.zysher.ztv.ui.DownloadDetailScreen
import com.zysher.ztv.ui.DownloadSettingsScreen
import com.zysher.ztv.ui.HistoryScreen
import com.zysher.ztv.ui.LineSettingsScreen
import com.zysher.ztv.ui.PlayerScreen
import com.zysher.ztv.ui.PlayerSettingsScreen
import com.zysher.ztv.ui.SearchHistoryScreen
import com.zysher.ztv.ui.SkipIntroOutroScreen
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
import com.zysher.ztv.ui.util.AppStatusBar
import com.zysher.ztv.ui.util.AppStatusBarState
import com.zysher.ztv.ui.util.LocalImmersiveStatusHeight
import com.zysher.ztv.ui.util.setEnableOnBackInvokedCallback
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 小白条沉浸：关掉系统强制对比 scrim（API 29+ 默认开）
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        // v5.4.7: 全局沉浸——隐藏系统状态栏（时间/电量由 AppStatusBar 自绘）。
        // 隐藏前捕获真实高度：隐藏后 WindowInsets.statusBars 归零，
        // 各页顶栏占位改读 LocalImmersiveStatusHeight（布局与隐藏前一致）。
        val immersiveStatusHeightDp = run {
            val id = resources.getIdentifier("status_bar_height", "dimen", "android")
            val px = if (id > 0) resources.getDimensionPixelSize(id) else 0
            if (px > 0) px / resources.displayMetrics.density else 30f
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
            systemBarsBehavior =
                androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        // UI 偏好同步加载（SharedPreferences，冷启动同步读快照：首帧主题即正确）
        ZtvPrefs.init(this)
        ZtvPrefs.loadAll()
        DownloadStore.init(this)
        com.zysher.ztv.history.WatchHistory.init(this)
        // 上次未完成的下载自动续传（进程被杀时 RUNNING 已在 init 中归位 QUEUED）
        // 全局震动反馈(按钮点按清脆触感)
        com.zysher.ztv.ui.util.Haptics.init(this)
        // v5.4.2: 震感主开关快照同步(设置「震动反馈」, 默认开)
        com.zysher.ztv.ui.util.Haptics.enabled = ZtvPrefs.hapticsEnabledFlow.value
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
            App(snapshot, immersiveStatusHeightDp)
        }
    }

    override fun onStop() {
        super.onStop()
        // v5.1.0: 画中画已移除——退后台直接暂停播放，不再小窗续播。
        // 顺带收输入法+清焦点（搜索页输入框焦点常驻，不清焦点回前台会自动弹 IME）
        com.zysher.ztv.ui.util.ImeUtil.hide(this)
        com.zysher.ztv.ui.util.PlayerGlobal.playerRef.value?.pause()
    }
}

/**
 * 应用根（prelook App / KernelSU MainActivity.setContent 同款结构）：
 * 收集全部 KSU 同款设置 → CompositionLocalProvider → KernelSUTheme →
 * NavDisplay（miuix-nav 预测返回导航）。
 */
@Composable
private fun App(snapshot: ZtvPrefs.Snapshot, immersiveStatusHeightDp: Float = 30f) {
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

    // 预测返回开关（设置项）：hidden API 运行时切换系统预测返回手势。
    // (v5.0.4 曾试过「About 在顶时禁用预测返回」——实测 hidden API 在
    // Activity.attach 后已读、运行时切换无效，已删；真正的穿帮修法是
    // Route.About 的 entry 转场设 NavTransitions.None，见 NavDisplay 区)
    LaunchedEffect(enablePredictiveBack) {
        setEnableOnBackInvokedCallback(context.applicationInfo, enablePredictiveBack)
    }

    // v5.0.3: 扭曲波过渡控制器（设置 → 应用信息 进/出波浪过场）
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
        LocalImmersiveStatusHeight provides immersiveStatusHeightDp.dp,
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

            // v5.4.17: 冷启动遮罩「发动机轰鸣」波形震动（设计规格）——
            // 遮罩展示期间轰鸣一声(弱→中→强爬升), 区别于所有档位震;
            // 进程级仅一次(温启动回前台/旋转重建不重轰)
            LaunchedEffect(Unit) {
                if (!coldRumbleFired) {
                    coldRumbleFired = true
                    kotlinx.coroutines.delay(250) // 遮罩落定后再轰(开机即轰显突兀)
                    com.zysher.ztv.ui.util.Haptics.rumble()
                }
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
                                PlayerRoute(
                                    vm = vm,
                                    key = key,
                                    onClose = { navigator.pop() },
                                )
                            }
                        }
                        entry<Route.Downloads>(swipeDismiss = swipeDismiss) {
                            DownloadsScreen(onBack = { navigator.pop() })
                        }
                        entry<Route.DownloadSettings>(swipeDismiss = swipeDismiss) {
                            DownloadSettingsScreen(onBack = { navigator.pop() })
                        }
                        entry<Route.DownloadDetail>(swipeDismiss = swipeDismiss) { key ->
                            DownloadDetailScreen(
                                vodId = key.vodId,
                                title = key.title,
                                onBack = { navigator.pop() },
                            )
                        }
                        entry<Route.Audio>(swipeDismiss = swipeDismiss) {
                            AudioSettingsScreen(onBack = { navigator.pop() })
                        }
                        entry<Route.History>(swipeDismiss = swipeDismiss) {
                            HistoryScreen(vm, onBack = { navigator.pop() })
                        }
                        // v5.1.0: 应用信息(扭曲波进/出) —— 转场改 NavTransitions.None
                        // 瞬时换页：波退场 pop 时 NavDisplay 不再播 MiuixDefault 出场
                        // 动画（About 向左视差滑走+淡出），根治「预测返回页面朝右滑
                        // 与波转场同屏穿帮」；进/出画面由波覆盖层独占。
                        // swipeDismiss 保持 None 防手势绕过波。
                        entry<Route.About>(
                            transition = top.yukonga.miuix.kmp.nav.transition.NavTransitions.None,
                            swipeDismiss = NavSwipeDirection.None,
                        ) {
                            AboutScreen(onBack = { navigator.pop() })
                        }
                        entry<Route.SearchHistory>(swipeDismiss = swipeDismiss) {
                            SearchHistoryScreen(vm, onBack = { navigator.pop() })
                        }
                        entry<Route.PlayerSettings>(swipeDismiss = swipeDismiss) {
                            PlayerSettingsScreen(onBack = { navigator.pop() })
                        }
                        entry<Route.SkipIntroOutro>(swipeDismiss = swipeDismiss) {
                            SkipIntroOutroScreen(onBack = { navigator.pop() })
                        }
                        entry<Route.LineSettings>(swipeDismiss = swipeDismiss) {
                            LineSettingsScreen(onBack = { navigator.pop() })
                        }
                    }
                }
                }
                // v5.0.3: 扭曲波过渡悬浮层（盖在整个 NavDisplay 之上, 播完自动摘除）
                WaveTransitionOverlay(waveController)
                // v5.4.7: 自绘沉浸状态栏（系统状态栏已全局隐藏）——盖在一切页面之上，
                // 播放器全屏沉浸时由 AppStatusBarState.visible 摘除
                if (state == AppState.Main && AppStatusBarState.visible) {
                    AppStatusBar()
                }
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
private fun PlayerRoute(vm: AppViewModel, key: Route.Player, onClose: () -> Unit) {
    val session by vm.session.collectAsStateWithLifecycle()
    // 首页/继续观看/历史页/详情：playDirect 内部自带播放历史续播。
    // 下载管理入口：复用同一播放详情页，但锁定下载源、不自动播放、离线可播本地文件。
    LaunchedEffect(
        key.vodId, key.downloadMode, key.lockedSourceIndex, key.lockedSourceCode, key.downloadTitle,
    ) {
        if (key.downloadMode) {
            vm.openDownloadSession(
                vodId = key.vodId,
                lockedSourceIndex = key.lockedSourceIndex,
                lockedSourceCode = key.lockedSourceCode,
                lockedSourceName = key.lockedSourceName,
                title = key.downloadTitle,
            )
        } else {
            vm.playDirect(key.vodId)
        }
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

/** v5.4.17: 冷启动轰鸣震动进程级守卫——仅进程首次冷启动触发一次 */
private var coldRumbleFired = false
