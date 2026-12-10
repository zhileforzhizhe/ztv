package com.zysher.ztv.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

    // ---- 整页莫奈背景: 跟随当前轮播封面取色(两色渐变), 换封面平滑过渡不硬切 ----
    val context = androidx.compose.ui.platform.LocalContext.current
    val monetDark = com.zysher.ztv.ui.theme.isInDarkTheme()
    // 轮播精选片(各分区首片去重取 5)——提升到组合根, 背景取色/轮播共用
    val heroes = remember(home.sections) {
        home.sections.mapNotNull { it.vlist.firstOrNull() }
            .distinctBy { it.id }
            .take(5)
    }
    var heroPage by remember { mutableIntStateOf(0) }
    // 当前轮播封面的两色(arGB); null = 无(渐隐回透明)
    var monetPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    // 已取色封面缓存(轮播循环回来不重算, 弱机友好)
    val monetCache = remember { mutableMapOf<String, Pair<Int, Int>>() }
    LaunchedEffect(heroes, heroPage, monetDark) {
        val pic = heroes.getOrNull(heroPage)?.pic
        if (pic.isNullOrBlank()) {
            monetPair = null
            return@LaunchedEffect
        }
        // 深浅色无关, 缓存按 url; 深浅只影响染层 alpha(绘制时定)
        val cached = monetCache[pic]
        monetPair = cached ?: com.zysher.ztv.ui.util.Monet.twoColors(context, pic)?.also {
            monetCache[pic] = it
        }
    }
    // 两色各自动画过渡: 换封面 900ms 平滑渐变到下一组颜色(不硬切)
    // 浅色模式: 浓度加大一倍 + 提取色太浅时压暗到中亮(白底上淡彩看不见)
    val (pairA, pairB) = monetPair ?: (0 to 0)
    val topColor by animateColorAsState(
        if (monetPair != null) {
            val c = if (monetDark) Color(pairA) else Color(pairA).punchyForLight()
            c.copy(alpha = if (monetDark) 0.32f else 0.32f)
        } else Color.Transparent,
        tween(900),
    )
    val bottomColor by animateColorAsState(
        if (monetPair != null) {
            val c = if (monetDark) Color(pairB) else Color(pairB).punchyForLight()
            c.copy(alpha = if (monetDark) 0.16f else 0.18f)
        } else Color.Transparent,
        tween(900),
    )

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
            // 整页莫奈背景: 当前轮播封面两色对角渐变, 换封面 900ms 平滑过渡
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        Brush.linearGradient(
                            listOf(topColor, bottomColor),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height),
                        ),
                    )
                },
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
                if (heroes.isNotEmpty()) {
                    item(key = "hero") {
                        HeroCarousel(heroes, onOpenDetail, onPageChanged = { heroPage = it })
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

/** 浅色模式染层归一化: 提取色太浅(亮度>0.7)时压暗到中亮, 白底上淡彩才看得见 */
private fun androidx.compose.ui.graphics.Color.punchyForLight(): androidx.compose.ui.graphics.Color {
    val lum = red * 0.299f + green * 0.587f + blue * 0.114f
    if (lum <= 0.70f) return this
    val f = 0.58f / lum
    return androidx.compose.ui.graphics.Color(red * f, green * f, blue * f)
}
