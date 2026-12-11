package com.zysher.ztv

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.withFrameNanos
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
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import com.zysher.ztv.ui.util.rememberContentReady
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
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

/**
 * v5.4.2: 主 tab 层的真实内容层 backdrop（封面流）——主 App 内容包在
 * layerBackdrop(blurBackdrop) 里（本来只供底栏取样），经此 Local 下发给
 * 各屏顶栏/玻璃 chips/筛选器，全部取样真实封面流（此前各屏自造的
 * rememberBlurBackdrop 没有内容层喂数据，"玻璃"只是模糊纯色 = 死色块，
 * 顶栏发深、玻璃感全无的根因）。null = 设备不支持 blur。
 */
val LocalContentBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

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

    MainScreenBackHandler(mainPagerState, navigator)

    CompositionLocalProvider(
        LocalMainPagerState provides mainPagerState,
        LocalContentBackdrop provides blurBackdrop,
    ) {
        val contentReady = rememberContentReady()

        // 渐进预组合：逐帧扩 0→1→2→3→4，把五页首组合开销摊到多帧，
        // 保证首次滑到任何一页都无需滑动中途组合。
        var precomposeCount by remember { mutableIntStateOf(0) }
        LaunchedEffect(contentReady) {
            if (contentReady) {
                precomposeCount = 1
                withFrameNanos { }
                precomposeCount = 2
                withFrameNanos { }
                precomposeCount = 3
                withFrameNanos { }
                precomposeCount = 4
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
