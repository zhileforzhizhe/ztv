package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.VideoItem
import top.yukonga.miuix.kmp.basic.Scaffold
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.LocalImmersiveStatusHeight
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop

/** 首页 — KSU HomePagerMiuix 结构: Scaffold + GlassTopAppBar + LazyColumn（v5.4.2 全屏贯通改版） */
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
    // v5.4.2 修复: 本页自建 backdrop——渐变+内容喂给它(下方 layerBackdrop),
    // 顶栏玻璃取样真实封面流; 不能用 MainApp 全局 backdrop(顶栏在其内容层
    // 内 → RenderEffect 自引用 → RenderThread 爆栈闪退)
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    // v5.4.35: 首页回顶按钮
    val homeListState = rememberLazyListState()
    val homeScope = rememberCoroutineScope()
    val showBackTop by remember {
        derivedStateOf {
            backToTopVisible(
                homeListState.firstVisibleItemIndex,
                homeListState.firstVisibleItemScrollOffset,
            )
        }
    }

    // ---- 整页莫奈背景(v5.0.3 全局化): 首页轮播取色写入 MonetBg 单例 ----
    // 五个主 tab + 所有推入页共用同一组渐变色(monetGradient), 跨页视觉连续。
    val context = androidx.compose.ui.platform.LocalContext.current
    // 轮播精选片(各分区首片去重取 5)——提升到组合根, 背景取色/轮播共用
    val heroes = remember(home.sections) {
        home.sections.mapNotNull { it.vlist.firstOrNull() }
            .distinctBy { it.id }
            .take(5)
    }
    var heroPage by remember { mutableIntStateOf(0) }
    // 预取全部轮播封面两色入全局缓存: 翻页时缓存必命中, 颜色过渡与翻页同步开始——
    // 消除"取色网络延迟导致背景先没色后直接变", 换封面 3.5s 匀速无感过渡(v5.0.4)
    LaunchedEffect(heroes) {
        heroes.forEach { h ->
            val pic = h.pic
            if (!pic.isNullOrBlank() && com.zysher.ztv.ui.util.MonetBg.cache[pic] == null) {
                com.zysher.ztv.ui.util.Monet.twoColors(context, pic)?.let {
                    com.zysher.ztv.ui.util.MonetBg.cache[pic] = it
                }
            }
        }
    }
    LaunchedEffect(heroes, heroPage) {
        val pic = heroes.getOrNull(heroPage)?.pic
        val pair = if (pic.isNullOrBlank()) null
        else com.zysher.ztv.ui.util.MonetBg.cache[pic]
            ?: com.zysher.ztv.ui.util.Monet.twoColors(context, pic)?.also {
                com.zysher.ztv.ui.util.MonetBg.cache[pic] = it
            }
        com.zysher.ztv.ui.util.MonetBg.set(pair)
    }

    // v5.4.4: 渐变移回最外层全屏（含顶栏/状态栏区域）——颜色统一;
    // 内容整体喂给本页 backdrop（topBar 在范围外无自引用）
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().monetGradient())
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            // v5.4.23: 顶栏只留沉浸状态栏占位——去掉旧的 TopFadeExtra+10dp,
            // 与分类/榜单页内容起点(statusH)对齐, 不再多留一截空白
            topBar = {
                Spacer(Modifier.height(LocalImmersiveStatusHeight.current))
            },
            popupHost = { },
        ) { innerPadding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),            ) {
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
                        Modifier.fillMaxSize(),
                        state = homeListState,
                        // v5.4.6: topBar=状态栏+10dp → 轮播与屏幕顶端保持距离不顶格
                        contentPadding = PaddingValues(
                            top = innerPadding.calculateTopPadding(),
                            bottom = innerPadding.calculateBottomPadding(),
                        ),
                    ) {
                // 奈飞式 Hero 轮播横幅（首页第一屏大图: 各精选分区首片轮播, 6s 自动换页）
                if (heroes.isNotEmpty()) {
                    item(key = "hero") {
                        HeroCarousel(
                            heroes,
                            onOpenDetail,
                            onPageChanged = { heroPage = it },
                        )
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
        BackToTopButton(
            backdrop = backdrop,
            visible = showBackTop && !home.loading && home.sections.isNotEmpty(),
            onClick = { homeScope.launch { homeListState.animateScrollToItem(0) } },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = bottomInnerPadding + 18.dp),
        )
    }
    }
}
