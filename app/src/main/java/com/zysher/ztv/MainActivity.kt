package com.zysher.ztv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.ui.AppearanceScreen
import com.zysher.ztv.ui.CategoryScreen
import com.zysher.ztv.ui.DetailScreen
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
    ZtvTheme(theme) {
        ZtvApp(vm)
    }
}

private data class Tab(val label: String, val icon: @Composable () -> Unit)

@Composable
fun ZtvApp(vm: AppViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(0) }
    var openDetail by remember { mutableStateOf<VideoItem?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }

    // 预测性返回手势进度 (0..1), 驱动覆盖层缩小
    var backProgress by remember { mutableStateOf(0f) }

    // 保留退出动画期间的最后一个会话, 避免收尾动画黑屏
    var lastSession by remember { mutableStateOf<AppViewModel.Session?>(null) }
    LaunchedEffect(session) { if (session != null) lastSession = session }

    val tabs = listOf(
        Tab("首页") { Icon(Icons.Filled.Home, contentDescription = null) },
        Tab("分类") { Icon(Icons.Filled.List, contentDescription = null) },
        Tab("搜索") { Icon(Icons.Filled.Search, contentDescription = null) },
        Tab("榜单") { Icon(Icons.Filled.Star, contentDescription = null) },
    )

    val openVod: (VideoItem) -> Unit = { v ->
        vm.loadDetail(v.id)
        openDetail = v
    }

    // ---- 返回键 (先注册的低优先级, 后注册的高优先级) ----

    BackHandler(enabled = showSettings && !showAppearance && session == null && openDetail == null) {
        showSettings = false
    }
    BackHandler(enabled = showAppearance) {
        showAppearance = false
    }

    // 详情页: 预测性返回, 进度驱动缩放
    PredictiveBackHandler(enabled = openDetail != null && session == null) { progressFlow ->
        try {
            progressFlow.collect { p -> backProgress = p.progress }
            openDetail = null
            backProgress = 0f
        } catch (e: CancellationException) {
            backProgress = 0f
        }
    }

    // 播放器: 预测性返回, 进度驱动缩放
    PredictiveBackHandler(enabled = session != null) { progressFlow ->
        try {
            progressFlow.collect { p -> backProgress = p.progress }
            vm.closeSession()
            backProgress = 0f
        } catch (e: CancellationException) {
            backProgress = 0f
        }
    }

    val overlaysOpen = session != null || openDetail != null || showSettings || showAppearance

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                AnimatedVisibility(
                    visible = !overlaysOpen,
                    enter = slideInVertically(tween(260)) { it } + fadeIn(tween(260)),
                    exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200)),
                ) {
                    NavigationBar {
                        tabs.forEachIndexed { i, t ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = t.icon,
                                label = { Text(t.label) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(260)) { dir * it / 10 } + fadeIn(tween(260)))
                        .togetherWith(
                            slideOutHorizontally(tween(180)) { -dir * it / 10 } + fadeOut(tween(180)),
                        )
                },
                label = "tabs",
            ) { t ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    when (t) {
                        0 -> HomeScreen(vm, openVod, onOpenSettings = { showSettings = true })
                        1 -> CategoryScreen(vm, openVod)
                        2 -> SearchScreen(vm, openVod)
                        else -> RankScreen(vm, openVod)
                    }
                }
            }
        }

        // ---- 设置 (从右滑入) ----
        AnimatedVisibility(
            visible = showSettings && session == null && openDetail == null,
            enter = slideInHorizontally(tween(300)) { it } + fadeIn(tween(300)),
            exit = slideOutHorizontally(tween(240)) { it } + fadeOut(tween(240)),
        ) {
            SettingsScreen(
                vm,
                onBack = { showSettings = false },
                onOpenAppearance = { showAppearance = true },
            )
        }

        // ---- 外观 (从右滑入, 盖在设置上) ----
        AnimatedVisibility(
            visible = showAppearance,
            enter = slideInHorizontally(tween(300)) { it } + fadeIn(tween(300)),
            exit = slideOutHorizontally(tween(240)) { it } + fadeOut(tween(240)),
        ) {
            AppearanceScreen(vm, onBack = { showAppearance = false })
        }

        // ---- 详情 (从底部滑入, 预测性返回时缩小) ----
        AnimatedVisibility(
            visible = openDetail != null && session == null,
            enter = slideInVertically(tween(300)) { it } + fadeIn(tween(300)),
            exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(240)),
        ) {
            Box(
                Modifier.graphicsLayer {
                    val s = 1f - 0.08f * backProgress
                    scaleX = s
                    scaleY = s
                },
            ) {
                DetailScreen(vm, onBack = { openDetail = null })
            }
        }

        // ---- 播放器 (淡入放大, 预测性返回时缩小) ----
        AnimatedVisibility(
            visible = session != null,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)),
            exit = fadeOut(tween(180)),
        ) {
            Box(
                Modifier.graphicsLayer {
                    val s = 1f - 0.22f * backProgress
                    scaleX = s
                    scaleY = s
                },
            ) {
                PlayerScreen(vm, lastSession, onClose = vm::closeSession)
            }
        }
    }
}
