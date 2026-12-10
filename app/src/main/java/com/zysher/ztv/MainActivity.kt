package com.zysher.ztv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitPointerEvent
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
import com.zysher.ztv.ui.theme.ZtvTheme
import kotlinx.coroutines.CancellationException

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

/** 预测性返回手势进度驱动的整页右滑 (FlClash/官方样例同款: 手势→动画续接) */
private fun Modifier.predictiveSlide(backProgress: Float): Modifier = graphicsLayer {
    translationX = backProgress * size.width
}

/** keep-alive 页面栈中隐藏页吞掉所有触摸, 防止透传到下层 */
private fun Modifier.blockGestures(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
            if (event.changes.none { it.pressed }) break
        }
    }
}

@Composable
fun ZtvApp(vm: AppViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()
    val theme by vm.themePrefs.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(0) }
    var showAppearance by remember { mutableStateOf(false) }

    // 预测性返回手势进度 (0..1)
    var backProgress by remember { mutableStateOf(0f) }
    // 手势取消后的弹回动画触发器
    var springBack by remember { mutableStateOf(0) }
    // 是否经手势提交关闭 (关闭瞬间不再重放退出动画, 避免跳变)
    var viaGestureAppearance by remember { mutableStateOf(false) }
    var viaGesturePlayer by remember { mutableStateOf(false) }

    // 保留退出动画期间的最后一个会话, 避免收尾动画黑屏
    var lastSession by remember { mutableStateOf<AppViewModel.Session?>(null) }
    LaunchedEffect(session) {
        if (session != null) {
            lastSession = session
            viaGesturePlayer = false
        }
    }

    // 手势取消 → 弹回原位 (独立协程, 手势处理器可能已终止)
    LaunchedEffect(springBack) {
        if (springBack > 0) {
            animate(
                backProgress, 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
            ) { v, _ -> backProgress = v }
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

    // ---- 预测性返回 (外观覆盖层): 手势进度驱动, 提交续接滑出, 取消弹回 ----
    PredictiveBackHandler(enabled = showAppearance) { flow ->
        try {
            flow.collect { p -> backProgress = p.progress }
            // 提交: 从当前进度续接滑出, 再移除 (无跳变)
            animate(
                backProgress, 1f,
                animationSpec = tween(180, easing = FastOutSlowInEasing),
            ) { v, _ -> backProgress = v }
            viaGestureAppearance = true
            showAppearance = false
            backProgress = 0f
        } catch (e: CancellationException) {
            springBack++
        }
    }

    // ---- 预测性返回 (播放器) ----
    PredictiveBackHandler(enabled = session != null) { flow ->
        try {
            flow.collect { p -> backProgress = p.progress }
            animate(
                backProgress, 1f,
                animationSpec = tween(180, easing = FastOutSlowInEasing),
            ) { v, _ -> backProgress = v }
            viaGesturePlayer = true
            vm.closeSession()
            backProgress = 0f
        } catch (e: CancellationException) {
            springBack++
        }
    }

    val overlaysOpen = session != null || showAppearance

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // ---- keep-alive 页面栈: 到过的 tab 常驻组合 (FlClash IndexedStack 同款),
        //      切换零重组/零加载, 新页盖在旧页上淡入, 滚动位置全程保留 ----
        var visited by remember { mutableStateOf(setOf(0)) }
        LaunchedEffect(tab) { visited = visited + tab }

        visited.sorted().forEach { t ->
            val selected = t == tab
            val enterAlpha by animateFloatAsState(
                targetValue = if (selected) 1f else 0f,
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                label = "tabFade",
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .zIndex(if (selected) 1f else 0f)
                    .graphicsLayer { alpha = if (selected) enterAlpha else 1f }
                    .then(if (!selected) Modifier.blockGestures() else Modifier),
            ) {
                when (t) {
                    0 -> HomeScreen(vm, openVod)
                    1 -> CategoryScreen(vm, openVod)
                    2 -> SearchScreen(vm, openVod)
                    3 -> RankScreen(vm, openVod)
                    else -> SettingsScreen(
                        vm,
                        onOpenAppearance = {
                            viaGestureAppearance = false
                            showAppearance = true
                        },
                    )
                }
            }
        }

        // ---- 底部导航: 液态玻璃悬浮 Dock (FlClash NavigationDock) / 标准底栏, 设置内可切换 ----
        if (theme.floatingDock) {
            AnimatedVisibility(
                visible = !overlaysOpen,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(280)) { it } + fadeIn(tween(280)),
                exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220)),
            ) {
                FlDock(
                    items = tabs,
                    selected = tab,
                    onSelect = { tab = it },
                )
            }
        } else {
            AnimatedVisibility(
                visible = !overlaysOpen,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(280)) { it } + fadeIn(tween(280)),
                exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220)),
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

        // ---- 外观 (右滑入, 预测性返回手势滑出) ----
        AnimatedVisibility(
            visible = showAppearance,
            enter = slideInHorizontally(tween(320)) { it } + fadeIn(tween(320)),
            exit = if (viaGestureAppearance) {
                ExitTransition.None
            } else {
                slideOutHorizontally(tween(260)) { it } + fadeOut(tween(260))
            },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .predictiveSlide(backProgress),
            ) {
                AppearanceScreen(vm, onBack = { showAppearance = false })
            }
        }

        // ---- 播放器 (点开即播, 右滑入) ----
        AnimatedVisibility(
            visible = session != null,
            enter = slideInHorizontally(tween(320)) { it } + fadeIn(tween(320)),
            exit = if (viaGesturePlayer) {
                ExitTransition.None
            } else {
                slideOutHorizontally(tween(260)) { it } + fadeOut(tween(260))
            },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .predictiveSlide(backProgress),
            ) {
                PlayerScreen(vm, lastSession, onClose = vm::closeSession)
            }
        }
    }
}
