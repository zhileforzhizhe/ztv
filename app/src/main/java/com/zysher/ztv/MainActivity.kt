package com.zysher.ztv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.ui.AppearanceScreen
import com.zysher.ztv.ui.CategoryScreen
import com.zysher.ztv.ui.HomeScreen
import com.zysher.ztv.ui.PlayerScreen
import com.zysher.ztv.ui.RankScreen
import com.zysher.ztv.ui.SearchScreen
import com.zysher.ztv.ui.SettingsScreen
import com.zysher.ztv.ui.theme.ZtvTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(this)
        enableEdgeToEdge()
        setContent {
            AppRoot()
        }
    }
}

@Composable
fun AppRoot() {
    val vm: AppViewModel = viewModel()
    val theme by vm.themePrefs.collectAsStateWithLifecycle()
    // 首帧渲染完成 → 诊断标记 (区分组合阶段卡死与渲染后卡死)
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        CrashReporter.markUiReady()
    }
    ZtvTheme(theme) {
        ZtvApp(vm)
    }
}

/** 底栏目的地 (KSU BottomBarDestination 同款结构) */
private data class Destination(val label: String, val icon: ImageVector)

private val destinations = listOf(
    Destination("首页", Icons.Filled.Home),
    Destination("分类", Icons.Filled.List),
    Destination("搜索", Icons.Filled.Search),
    Destination("榜单", Icons.Filled.Star),
    Destination("设置", Icons.Filled.Settings),
)

@Composable
fun ZtvApp(vm: AppViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()
    val density = LocalDensity.current

    // ---- 主页 Pager: 横滑切页 (KSU MainPager 同款交互), 5 页常驻组合 = keep-alive ----
    var tab by rememberSaveable { mutableStateOf(0) }
    val pagerState = rememberPagerState(initialPage = tab) { destinations.size }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pagerState.currentPage, pagerState.targetPage) {
        if (!pagerState.isScrollInProgress && pagerState.currentPage != tab) {
            tab = pagerState.currentPage
        }
    }

    // ---- 外观覆盖层: 手动 Animatable 位移 (不用 AnimatedVisibility — 预测性返回全程确定性, 无闪帧) ----
    var showAppearance by remember { mutableStateOf(false) } // 逻辑开关
    var appearanceOn by remember { mutableStateOf(false) } // 已开(含手势期)
    var appearanceShown by remember { mutableStateOf(false) } // 组合中
    val appearanceX = remember { Animatable(0f) }
    var appearanceSpring by remember { mutableStateOf(0) }

    // ---- 播放器覆盖层 ----
    var playerOn by remember { mutableStateOf(false) }
    var playerShown by remember { mutableStateOf(false) }
    val playerX = remember { Animatable(0f) }
    var playerSpring by remember { mutableStateOf(0) }
    var lastSession by remember { mutableStateOf<AppViewModel.Session?>(null) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.background),
    ) {
        val wPx = with(density) { maxWidth.toPx() }

        // ---- 外观开合: 打开右滑入; 关闭永远从当前位置续接滑出 (手势提交时无跳变) ----
        LaunchedEffect(showAppearance) {
            if (showAppearance) {
                if (!appearanceOn) {
                    appearanceOn = true
                    appearanceShown = true
                    appearanceX.snapTo(wPx)
                    appearanceX.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
                }
            } else if (appearanceOn) {
                appearanceOn = false
                appearanceX.animateTo(wPx, tween(220, easing = FastOutSlowInEasing))
                appearanceShown = false
            }
        }

        // ---- 播放器开合 (换集不重播动画) ----
        LaunchedEffect(session) {
            if (session != null) {
                lastSession = session
                if (!playerOn) {
                    playerOn = true
                    playerShown = true
                    playerX.snapTo(wPx)
                    playerX.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
                }
            } else if (playerOn) {
                playerOn = false
                playerX.animateTo(wPx, tween(220, easing = FastOutSlowInEasing))
                playerShown = false
            }
        }

        // 点开视频 → 直接播放 (线路/集数在播放器内切换)
        val openVod: (VideoItem) -> Unit = { v -> vm.playDirect(v.id) }

        // ---- 预测性返回 (外观): 手势进度实时驱动, 提交续接滑出, 取消弹回 ----
        PredictiveBackHandler(enabled = appearanceOn) { flow ->
            try {
                flow.collect { p -> appearanceX.snapTo(p.progress * wPx) }
                showAppearance = false
            } catch (e: CancellationException) {
                appearanceSpring++
            }
        }
        LaunchedEffect(appearanceSpring) {
            if (appearanceSpring > 0 && appearanceOn) {
                appearanceX.animateTo(
                    0f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 700f),
                )
            }
        }

        // ---- 预测性返回 (播放器) ----
        PredictiveBackHandler(enabled = playerOn) { flow ->
            try {
                flow.collect { p -> playerX.snapTo(p.progress * wPx) }
                vm.closeSession()
            } catch (e: CancellationException) {
                playerSpring++
            }
        }
        LaunchedEffect(playerSpring) {
            if (playerSpring > 0 && playerOn) {
                playerX.animateTo(
                    0f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 700f),
                )
            }
        }

        // ---- 页面: HorizontalPager, 5 页常驻 (beyondViewportPageCount=4), 滚动位置保留 ----
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = destinations.size - 1,
        ) { page ->
            when (page) {
                0 -> HomeScreen(vm, openVod)
                1 -> CategoryScreen(vm, openVod)
                2 -> SearchScreen(vm, openVod)
                3 -> RankScreen(vm, openVod)
                else -> SettingsScreen(
                    vm,
                    onOpenAppearance = { showAppearance = true },
                )
            }
        }

        // ---- 底部玻璃导航栏 (KSU GlassNavigationBar; backdrop=null 避开 RenderEffect 崩溃路径,
        //      自带显示/隐藏缩放动画) ----
        GlassNavigationBar(
            items = destinations.map { GlassNavigationItem(icon = it.icon, label = it.label) },
            selectedIndex = pagerState.currentPage,
            onSelect = { scope.launch { pagerState.animateScrollToPage(it) } },
            backdrop = null,
            visible = !appearanceOn && !playerOn,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        // ---- 外观覆盖层 ----
        if (appearanceShown) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = appearanceX.value },
            ) {
                AppearanceScreen(vm, onBack = { showAppearance = false })
            }
        }

        // ---- 播放器覆盖层 ----
        if (playerShown) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = playerX.value },
            ) {
                PlayerScreen(vm, lastSession, onClose = { vm.closeSession() })
            }
        }
    }
}
