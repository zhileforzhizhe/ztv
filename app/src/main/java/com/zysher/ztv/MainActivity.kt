package com.zysher.ztv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.ui.AppearanceScreen
import com.zysher.ztv.ui.CategoryScreen
import com.zysher.ztv.ui.FlDock
import com.zysher.ztv.ui.FlDockItem
import com.zysher.ztv.ui.HomeScreen
import com.zysher.ztv.ui.PlayerScreen
import com.zysher.ztv.ui.RankScreen
import com.zysher.ztv.ui.SearchScreen
import com.zysher.ztv.ui.SettingsScreen
import com.zysher.ztv.ui.captureGlassBlur
import com.zysher.ztv.ui.theme.ZtvTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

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

@Composable
fun ZtvApp(vm: AppViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()
    val theme by vm.themePrefs.collectAsStateWithLifecycle()
    val rootView = LocalView.current
    val density = LocalDensity.current

    var tab by rememberSaveable { mutableStateOf(0) }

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

    var dockBlur by remember { mutableStateOf<ImageBitmap?>(null) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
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

        val tabs = listOf(
            FlDockItem("首页", Icons.Filled.Home),
            FlDockItem("分类", Icons.Filled.List),
            FlDockItem("搜索", Icons.Filled.Search),
            FlDockItem("榜单", Icons.Filled.Star),
            FlDockItem("设置", Icons.Filled.Settings),
        )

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

        // ---- keep-alive 页面栈: 到过的 tab 常驻组合 (FlClash IndexedStack 同款),
        //      切换零重组/零加载, 隐藏页 alpha=0 并移出屏幕(不参与绘制与命中测试),
        //      首次进入淡入, 滚动位置全程保留 ----
        var visited by remember { mutableStateOf(setOf(0)) }
        LaunchedEffect(tab) { visited = visited + tab }

        visited.sorted().forEach { t ->
            val selected = t == tab
            // Animatable 保证首次组合也从 0 淡入
            val pageAlpha = remember(t) { Animatable(0f) }
            LaunchedEffect(selected) {
                pageAlpha.animateTo(
                    if (selected) 1f else 0f,
                    animationSpec = tween(150, easing = FastOutSlowInEasing),
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = pageAlpha.value
                        // 隐藏页移出屏幕: 彻底排除命中测试
                        translationY = if (selected) 0f else size.height * 4f
                    },
            ) {
                when (t) {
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
        }

        // ---- 液态玻璃模糊快照: 周期截取 Dock 背后内容 (CPU, 无 RenderEffect 崩溃路径) ----
        LaunchedEffect(Unit) {
            delay(450)
            while (true) {
                if (theme.floatingDock && !appearanceOn && !playerOn) {
                    dockBlur = captureGlassBlur(rootView, density.density)
                }
                delay(700)
            }
        }

        // ---- 底部导航: 液态玻璃悬浮 Dock / 标准底栏, 设置内可切换 ----
        if (theme.floatingDock) {
            AnimatedVisibility(
                visible = !appearanceOn && !playerOn,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(260)) { it } + fadeIn(tween(260)),
                exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200)),
            ) {
                FlDock(
                    items = tabs,
                    selected = tab,
                    onSelect = { tab = it },
                    blur = dockBlur,
                )
            }
        } else {
            AnimatedVisibility(
                visible = !appearanceOn && !playerOn,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(260)) { it } + fadeIn(tween(260)),
                exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200)),
            ) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp,
                ) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        }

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
