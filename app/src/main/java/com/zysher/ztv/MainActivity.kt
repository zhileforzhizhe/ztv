package com.zysher.ztv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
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
    ZtvTheme(theme) {
        ZtvApp(vm)
    }
}

private data class Tab(val label: String, val icon: @Composable () -> Unit)

/** 预测性返回手势进度驱动的右滑 + 微缩修饰 */
private fun Modifier.predictiveSlide(backProgress: Float): Modifier = graphicsLayer {
    translationX = backProgress * size.width * 0.65f
    val s = 1f - 0.06f * backProgress
    scaleX = s
    scaleY = s
}

@Composable
fun ZtvApp(vm: AppViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }

    // 预测性返回手势进度 (0..1)
    var backProgress by remember { mutableStateOf(0f) }

    // 保留退出动画期间的最后一个会话, 避免收尾动画黑屏
    var lastSession by remember { mutableStateOf<AppViewModel.Session?>(null) }
    LaunchedEffect(session) { if (session != null) lastSession = session }

    // 液态玻璃状态
    val hazeState = remember { HazeState() }

    val tabs = listOf(
        Tab("首页") { Icon(Icons.Filled.Home, contentDescription = null) },
        Tab("分类") { Icon(Icons.Filled.List, contentDescription = null) },
        Tab("搜索") { Icon(Icons.Filled.Search, contentDescription = null) },
        Tab("榜单") { Icon(Icons.Filled.Star, contentDescription = null) },
    )

    // 点开视频 → 直接播放 (线路/集数在播放器内切换)
    val openVod: (VideoItem) -> Unit = { v -> vm.playDirect(v.id) }

    // ---- 预测性返回: 页面随手势向右滑出 (先注册低优先级) ----

    PredictiveBackHandler(enabled = showSettings && !showAppearance && session == null) { flow ->
        try {
            flow.collect { p -> backProgress = p.progress }
            showSettings = false
            backProgress = 0f
        } catch (e: CancellationException) {
            backProgress = 0f
        }
    }

    PredictiveBackHandler(enabled = showAppearance) { flow ->
        try {
            flow.collect { p -> backProgress = p.progress }
            showAppearance = false
            backProgress = 0f
        } catch (e: CancellationException) {
            backProgress = 0f
        }
    }

    PredictiveBackHandler(enabled = session != null) { flow ->
        try {
            flow.collect { p -> backProgress = p.progress }
            vm.closeSession()
            backProgress = 0f
        } catch (e: CancellationException) {
            backProgress = 0f
        }
    }

    val overlaysOpen = session != null || showSettings || showAppearance

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // ---- 主内容 (玻璃模糊源, 全屏延伸到底栏之下) ----
        Box(
            Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
        ) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(280)) { dir * it / 8 } + fadeIn(tween(280)))
                        .togetherWith(
                            slideOutHorizontally(tween(200)) { -dir * it / 8 } + fadeOut(tween(200)),
                        )
                },
                label = "tabs",
            ) { t ->
                Box(Modifier.fillMaxSize()) {
                    when (t) {
                        0 -> HomeScreen(vm, openVod, onOpenSettings = { showSettings = true })
                        1 -> CategoryScreen(vm, openVod)
                        2 -> SearchScreen(vm, openVod)
                        else -> RankScreen(vm, openVod)
                    }
                }
            }
        }

        // ---- 液态玻璃底部导航 (悬浮在内容之上, 模糊透出) ----
        AnimatedVisibility(
            visible = !overlaysOpen,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(280)) { it } + fadeIn(tween(280)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220)),
        ) {
            NavigationBar(
                containerColor = Color.Transparent,
                tonalElevation = 0.dp,
                modifier = Modifier.hazeEffect(hazeState),
            ) {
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

        // ---- 设置 (右滑入, 预测性返回右滑出) ----
        AnimatedVisibility(
            visible = showSettings && session == null,
            enter = slideInHorizontally(tween(320)) { it } + fadeIn(tween(320)),
            exit = slideOutHorizontally(tween(260)) { it } + fadeOut(tween(260)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .predictiveSlide(backProgress),
            ) {
                SettingsScreen(
                    vm,
                    onBack = { showSettings = false },
                    onOpenAppearance = { showAppearance = true },
                )
            }
        }

        // ---- 外观 (右滑入, 盖在设置上) ----
        AnimatedVisibility(
            visible = showAppearance,
            enter = slideInHorizontally(tween(320)) { it } + fadeIn(tween(320)),
            exit = slideOutHorizontally(tween(260)) { it } + fadeOut(tween(260)),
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
            exit = slideOutHorizontally(tween(260)) { it } + fadeOut(tween(260)),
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
