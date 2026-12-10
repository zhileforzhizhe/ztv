package com.zysher.ztv.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.VideoItem
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.BlurredBar
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.TopAppBar

/** 首页 — KSU HomePagerMiuix 结构: Scaffold + GlassTopAppBar + LazyColumn */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: AppViewModel,
    onOpenDetail: (VideoItem) -> Unit,
    bottomInnerPadding: Dp = 0.dp,
) {
    val home by vm.home.collectAsStateWithLifecycle()
    // 「继续观看」历史（提升到 Composable 上下文，LazyListScope 里不能调 Composable）
    val history by com.zysher.ztv.history.WatchHistory.entries.collectAsState()
    val navigator = com.zysher.ztv.ui.navigation.LocalNavigator.current
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)

    Scaffold(
        topBar = {
            BlurredBar(backdrop) {
                TopAppBar(
                    color = if (backdrop != null) androidx.compose.ui.graphics.Color.Transparent
                    else top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surface,
                    title = "ZTV",
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        popupHost = { },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = home.refreshing,
            onRefresh = { vm.refreshHome(pull = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                home.loading -> {
                    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
                        ShimmerSection()
                        Spacer(Modifier.height(18.dp))
                        ShimmerSection()
                    }
                }
                home.error != null && home.sections.isEmpty() ->
                    ErrorBox(home.error ?: "") { vm.refreshHome() }
                else -> LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = innerPadding,
            ) {
                // 奈飞式 Hero 轮播横幅（首页第一屏大图: 各精选分区首片轮播, 4s 自动换页）
                val heroes = home.sections
                    .mapNotNull { it.vlist.firstOrNull() }
                    .distinctBy { it.id }
                    .take(5)
                if (heroes.isNotEmpty()) {
                    item(key = "hero") {
                        HeroCarousel(heroes, onOpenDetail)
                    }
                }
                // 「继续观看」断点续播区（有历史才显示，奈飞式首屏）
                if (history.isNotEmpty()) {
                    item(key = "continue") {
                        ContinueWatchingRow(
                            entries = history.take(12),
                            onResume = { e ->
                                // playDirect 统一由 Route.Player 的 PlayerRoute 调用（防双调用竞态）
                                navigator.push(
                                    com.zysher.ztv.ui.navigation.Route.Player(e.vodId),
                                )
                            },
                        )
                    }
                }
                if (home.sections.isEmpty()) {
                    item { EmptyBox("暂无推荐内容") }
                }
                    for (s in home.sections) {
                        item(key = "sec_${s.id}_${s.name}") {
                            SectionRow(s.name, s.vlist, onOpenDetail)
                        }
                    }
                    // 底部留出底栏空间, 内容从玻璃下透出
                    item { Spacer(Modifier.height(24.dp + bottomInnerPadding)) }
                }
            }
        }
    }
}
