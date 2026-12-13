package com.zysher.ztv

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults.flingBehavior
import androidx.compose.foundation.pager.PagerDefaults.pageNestedScrollConnection
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.zysher.ztv.ui.CategoryScreen
import com.zysher.ztv.ui.HomeScreen
import com.zysher.ztv.ui.RankScreen
import com.zysher.ztv.ui.SearchScreen
import com.zysher.ztv.ui.SettingsScreen
import com.zysher.ztv.ui.component.bottombar.BottomBar
import com.zysher.ztv.ui.component.bottombar.MainPagerState
import com.zysher.ztv.ui.component.bottombar.NavigationBadgeState
import com.zysher.ztv.ui.component.bottombar.rememberMainPagerState
import com.zysher.ztv.ui.navigation.LocalNavigator
import com.zysher.ztv.ui.navigation.Navigator
import com.zysher.ztv.ui.navigation.Route
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.theme.LocalEnableFloatingBottomBar
import com.zysher.ztv.ui.theme.LocalEnableFloatingBottomBarBlur
import com.zysher.ztv.ui.util.LocalImmersiveStatusHeight
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import com.zysher.ztv.ui.util.rememberContentReady
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride

/** 全局界面状态 */
sealed interface AppState {
    data object Splash : AppState
    data object Main : AppState
}

val LocalMainPagerState = staticCompositionLocalOf<MainPagerState> { error("LocalMainPagerState not provided") }

// v5.4.2 教训: 曾加 LocalContentBackdrop 把 MainApp 的 blurBackdrop 下发给各屏
// 顶栏玻璃取样——但顶栏自己就在这个 backdrop 的 layerBackdrop 内容层里,
// RenderEffect 自引用 → hwui RenderThread 递归爆栈启动闪退。已全部回退为
// 每屏自建 backdrop + 本页内容 layerBackdrop 喂给自己(顶栏在取样范围外)。
// 不要再引入全局 backdrop 下发!

/**
 * 主屏（prelook MainScreen / KernelSU 同款结构）：
 * blurBackdrop + Scaffold(bottomBar = BottomBar) + HorizontalPager(pagerGestureOverride)
 * + 渐进预组合 + 预测返回（非首页按返回动画回第 0 页）。
 */
@Composable
fun MainScreen(
    vm: AppViewModel,
    onOpenVideo: (com.zysher.ztv.data.VideoItem) -> Unit,
    initialPage: Int = 0,
    pagerInterceptionMode: Int = PagerInterceptionMode.CrossAxisInterceptor.ordinal,
    onPageChanged: (Int) -> Unit = {},
) {
    val navigator = LocalNavigator.current
    val enableBlur = LocalEnableBlur.current
    val enableFloatingBottomBar = LocalEnableFloatingBottomBar.current
    val enableFloatingBottomBarBlur = LocalEnableFloatingBottomBarBlur.current
    val pagerState = rememberPagerState(initialPage = initialPage) { 5 }
    val mainPagerState = rememberMainPagerState(
        pagerState = pagerState,
        animatePageChanges = true,
    )
    val pagerMode = PagerInterceptionMode.entries.getOrElse(pagerInterceptionMode) {
        PagerInterceptionMode.Native
    }
    val interceptPagerGestures = pagerMode == PagerInterceptionMode.CrossAxisInterceptor
    val userScrollEnabled by remember { mutableStateOf(true) }

    val navigationBadge = NavigationBadgeState()

    val surfaceColor = MiuixTheme.colorScheme.surface
    val blurBackdrop = rememberBlurBackdrop(enableBlur)

    val backdrop = rememberLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val settledPage = pagerState.settledPage
    LaunchedEffect(settledPage) {
        onPageChanged(settledPage)
        // v5.0.3: 滑离搜索页(第 2 页)时收起输入法——搜索框常驻组合焦点不释放,
        // 不主动收起的话切到别的页/后台回来 IME 会莫名弹出
        if (settledPage != 2) {
            com.zysher.ztv.ui.util.ImeUtil.hide(context)
        }
    }

    val currentPage = pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }

    // v5.4.8: 滑动切页落位——齿轮清脆震感（与 tab 点击同款 tick）;
    // 首帧不震(冷启动); 700ms 内的页变化视为 tab 点击驱动(BottomBar 已震), 不重复
    var lastSettledPage by remember { mutableIntStateOf(currentPage) }
    LaunchedEffect(currentPage) {
        if (currentPage != lastSettledPage) {
            lastSettledPage = currentPage
            if (android.os.SystemClock.uptimeMillis() - mainPagerState.lastClickAtMs > 700) {
                com.zysher.ztv.ui.util.Haptics.tick()
            }
        }
    }

    MainScreenBackHandler(mainPagerState, navigator)

    CompositionLocalProvider(
        LocalMainPagerState provides mainPagerState,
    ) {
        val contentReady = rememberContentReady()

        // 渐进预组合（v5.4.4 性能收窄 4→1）：beyondViewportPageCount=4 会让
        // 五页全部常驻组合——五份 backdrop/渐变动画/LaunchedEffect 同时活，
        // 1.5G 低端机内存+GPU 常驻负担大。降为 1（相邻页预组合）：相邻切换
        // 依然无缝，隔页切换现组合（一次性开销）。
        var precomposeCount by remember { mutableIntStateOf(0) }
        // v5.4.17: 首用预热(用户实测: 首次切页一点就卡, 用过一两次才顺——
        // 冷 JIT/首组合/RenderEffect 着色器编译/图片首次解码全撞首次切换;
        // 数据 VM init 已错峰预取与此无关)。contentReady 后五页逐页预组合
        // (每步 450ms 摊开, 单页首组合不产长帧), 全页热身保持 3s(各页图片
        // 请求落地进 Coil 内存缓存), 再回落 1(v5.4.4 内存纪律: 五页常驻
        // = 五份 backdrop/动画, 低端机吃不消)。预热过的页再访问: JIT/类/
        // 着色器/图片全热, 重组瞬时=「用过一两次」的顺畅。进程级一次,
        // 从播放页返回 MainScreen 重组不重跑。
        LaunchedEffect(contentReady) {
            if (!contentReady) return@LaunchedEffect
            precomposeCount = 1
            if (!pagerWarmedUp) {
                pagerWarmedUp = true
                kotlinx.coroutines.delay(600) // 等启动遮罩淡出完, 不与首帧争资源
                for (step in 2..4) {
                    precomposeCount = step
                    kotlinx.coroutines.delay(450)
                }
                kotlinx.coroutines.delay(3000)
                precomposeCount = 1
            }
        }

        val bottomBar = @Composable {
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                BottomBar(
                    blurBackdrop = blurBackdrop,
                    backdrop = backdrop,
                    navigationBadge = navigationBadge,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        // v5.4.7: iOS 式顶部渐变模糊带——由上至下高斯模糊, 顶部最重、往下渐无。
        // 取样 blurBackdrop(内容=pager 五页, 本带在 layerBackdrop 内容层之外,
        // 无 RenderEffect 自引用); 五页内容滚到顶部被渐进虚化。
        val statusH = LocalImmersiveStatusHeight.current
        Box(Modifier.fillMaxSize()) {
        Scaffold(bottomBar = bottomBar) { innerPadding ->
            val bottomInnerPadding = innerPadding.calculateBottomPadding()
            Box(modifier = if (blurBackdrop != null) Modifier.layerBackdrop(blurBackdrop) else Modifier) {
                HorizontalPager(
                    modifier = Modifier
                        .pagerGestureOverride(
                            pagerState = pagerState,
                            mode = pagerMode,
                            enabled = userScrollEnabled,
                        )
                        .then(
                            if (enableFloatingBottomBar && enableFloatingBottomBarBlur) {
                                Modifier.layerBackdrop(backdrop)
                            } else Modifier
                        ),
                    state = pagerState,
                    beyondViewportPageCount = precomposeCount,
                    overscrollEffect = null,
                    userScrollEnabled = userScrollEnabled && !interceptPagerGestures,
                    pageNestedScrollConnection = if (interceptPagerGestures) {
                        PagerGestureNestedScrollConnection
                    } else {
                        pageNestedScrollConnection(
                            state = pagerState,
                            orientation = Orientation.Horizontal,
                        )
                    },
                    flingBehavior = flingBehavior(
                        state = pagerState,
                        snapAnimationSpec = PagerNavigationSpringSpec,
                    ),
                ) { page ->
                    val isCurrentPage = page == settledPage
                    if (contentReady || isCurrentPage) {
                        when (page) {
                            0 -> HomeScreen(vm, onOpenVideo, bottomInnerPadding)
                            1 -> CategoryScreen(vm, onOpenVideo, bottomInnerPadding)
                            2 -> SearchScreen(vm, onOpenVideo, bottomInnerPadding)
                            3 -> RankScreen(vm, onOpenVideo, bottomInnerPadding)
                            else -> SettingsScreen(vm, bottomInnerPadding)
                        }
                    }
                }
            }
        }
            // 顶部渐变模糊带（纯绘制层, 无点击消费, 触摸穿透到下面内容）
            // v5.4.11: 高度收到 statusH(只盖状态栏)——榜单/分类悬浮面板从
            // statusH 开始, 此前面板顶部 TopFadeExtra 一段被本带压住 =
            // 用户所见"面板受到模糊干扰"; 渐变在带底缘归零, 无接缝。
            // (v5.4.10 各页自加的带子与本品叠加 = 双层模糊+色罩 = 严重
            //  颜色断层, 已全部移除; 状态栏可读性由本品独立保障)
            if (blurBackdrop != null && top.yukonga.miuix.kmp.shader.isRenderEffectSupported()) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(statusH)
                        .progressiveTextureBlur(
                            backdrop = blurBackdrop,
                            shape = androidx.compose.ui.graphics.RectangleShape,
                            blurRadius = 32f,
                            gradient = ProgressiveBlur.Top,
                            // v5.4.8: 渐变遮罩默认带 0.0045 噪声颗粒(苹果式 dither),
                            // 内容滚动时颗粒闪烁=用户所见"衔接处闪动"; 置 0 得
                            // 纯净渐变遮罩, 模糊↔清晰过渡平滑无闪
                            noiseCoefficient = 0f,
                            colors = BlurColors(
                                blendColors = listOf(
                                    BlendColorEntry(color = surfaceColor.copy(alpha = 0.30f)),
                                ),
                            ),
                        ),
                )
            } else {
                // 无 blur 支持: 顶部雾化渐变兜底(滚动内容在状态栏区域不可读)
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(statusH)
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(
                                    surfaceColor.copy(alpha = 0.90f),
                                    surfaceColor.copy(alpha = 0.50f),
                                    androidx.compose.ui.graphics.Color.Transparent,
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

/** prelook MainScreenBackHandler 同款：主屏非首页时，预测返回动画回第 0 页 */
@Composable
private fun MainScreenBackHandler(
    mainState: MainPagerState,
    navController: Navigator,
) {
    val isPagerBackHandlerEnabled by remember {
        derivedStateOf {
            navController.current() is Route.Main && navController.backStackSize() == 1 && mainState.selectedPage != 0
        }
    }

    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)

    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = isPagerBackHandlerEnabled,
        onBackCompleted = {
            mainState.animateToPage(0)
        }
    )
}

/** v5.4.17: 首用五页预热进程级守卫——每次冷启动只预热一轮 */
private var pagerWarmedUp = false
