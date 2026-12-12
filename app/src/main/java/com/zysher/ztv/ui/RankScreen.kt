package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.ui.theme.LocalEnableBlur
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import com.zysher.ztv.ui.util.FloatingPanelSettle
import com.zysher.ztv.ui.util.GlassChip
import com.zysher.ztv.ui.util.GlassPanel
import com.zysher.ztv.ui.util.LocalImmersiveStatusHeight
import com.zysher.ztv.ui.util.TopFadeExtra
import com.zysher.ztv.ui.util.floatingPanelScroll
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import com.zysher.ztv.ui.util.rememberFloatingPanelState
import top.yukonga.miuix.kmp.blur.layerBackdrop

/**
 * 榜单页（v5.4.9 悬浮面板重设计）：
 * - 封面流从状态栏下开始（内容铺满，滚动时从玻璃面板底下穿过）
 * - 玻璃胶囊面板改**悬浮层**：向下滑动内容→收出到屏幕外，
 *   向上滑动→回到视野；滚动停止按 0.5 阈值+顶部判断弹性吸附
 * - 玻璃面板取样真实封面流（本页自建 backdrop；面板在 layerBackdrop
 *   内容层之外=兄弟覆盖层，无 RenderEffect 自引用——v5.4.2 崩溃教训）
 * - 顶栏完全透明（渐变画在 Scaffold 后面，颜色与页面统一）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankScreen(
    vm: AppViewModel,
    onOpenDetail: (VideoItem) -> Unit,
    bottomInnerPadding: Dp = 0.dp,
) {
    val ui by vm.rank.collectAsStateWithLifecycle()
    // v5.4.2 修复: 本页自建 backdrop——渐变+封面流喂给它(下方 layerBackdrop),
    // 玻璃 chips 取样真实封面流; **不能用 MainApp 的全局 backdrop**:
    // 那层的 layerBackdrop 包着整个 pager, 玻璃层自己也在里面 → RenderEffect
    // 自引用 → hwui RenderThread 递归爆栈闪退(v5.4.2 首发崩溃根因)
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)

    Box(Modifier.fillMaxSize()) {
        // v5.4.4: 渐变移回最外层全屏（含顶栏/状态栏区域）——顶栏区域与内容区
        // 颜色统一（v5.4.3 画在 layerBackdrop 内容区导致顶栏区域无渐变、色差）
        Box(Modifier.matchParentSize().monetGradient())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                // v5.4.9: 只留沉浸占位——封面流从状态栏下开始,
                // 玻璃面板改悬浮层(见内容区覆盖层), 不再占布局位
                Spacer(Modifier.height(LocalImmersiveStatusHeight.current))
            },
            popupHost = { },
        ) { innerPadding ->
            // v5.4.4 教训保留: miuix Scaffold slot 多元素会被全部 place(0,0) 叠放,
            // 必须包成单元素
            Box(Modifier.fillMaxSize()) {
                // v5.4.9: 悬浮面板状态 + 网格滚动状态(收起/出现/吸附都靠它)
                val panelState = rememberFloatingPanelState()
                val gridState: LazyGridState = rememberLazyGridState()
                val atTop by remember {
                    derivedStateOf {
                        gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset < 8
                    }
                }
                FloatingPanelSettle(panelState, gridState.isScrollInProgress, atTop)
                val statusH = LocalImmersiveStatusHeight.current
                // 内容(封面流)整体喂给本页 backdrop——悬浮玻璃面板取样真实封面流;
                // 面板在 layerBackdrop 内容层之外(下方兄弟覆盖层), 无自引用
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                        // v5.4.9: 滚动驱动面板收/放(含 fling)
                        .floatingPanelScroll(panelState),
                ) {
                    // v5.4.9: 封面流从状态栏下开始(不再从玻璃面板下开始),
                    // 面板悬浮覆盖其上, 滚动时封面从玻璃后穿过
                    val topPad = innerPadding.calculateTopPadding()
                    Box(Modifier.fillMaxSize()) {
                        when {
                            ui.loading && ui.items.isEmpty() ->
                                Box(Modifier.fillMaxSize().padding(top = topPad)) { ShimmerGrid() }
                            ui.error != null && ui.items.isEmpty() ->
                                Box(Modifier.fillMaxSize().padding(top = topPad)) {
                                    ErrorBox(ui.error ?: "") { vm.loadRank(reset = true) }
                                }
                            ui.items.isEmpty() && !ui.loading -> Box(Modifier.fillMaxSize().padding(top = topPad)) {
                                EmptyBox("暂无榜单内容")
                            }
                            else -> VideoGrid(
                                ui.items,
                                onLoadMore = { vm.loadRank(reset = false) },
                                bottomPadding = 24.dp + bottomInnerPadding,
                                topPadding = topPad,
                                scrollState = gridState,
                                onClick = onOpenDetail,
                            )
                        }
                        if (ui.loading && ui.items.isNotEmpty()) {
                            CircularProgressIndicator(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(16.dp),
                            )
                        }
                    }
                }
                // v5.4.10: 顶栏渐变模糊带（同主屏 noiseCoefficient=0 纯净渐变,
                // 封面滚过顶部被渐进虚化）——面板浮在它上面(z 序在面板之下)
                if (backdrop != null && top.yukonga.miuix.kmp.shader.isRenderEffectSupported()) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(statusH + TopFadeExtra)
                            .progressiveTextureBlur(
                                backdrop = backdrop,
                                shape = androidx.compose.ui.graphics.RectangleShape,
                                blurRadius = 32f,
                                gradient = ProgressiveBlur.Top,
                                noiseCoefficient = 0f,
                                colors = BlurColors(
                                    blendColors = listOf(
                                        BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(alpha = 0.30f)),
                                    ),
                                ),
                            ),
                    )
                }
                // ---- v5.4.9 悬浮玻璃胶囊面板: 向下滑动收出到屏外/向上滑动出现 ----
                var panelH by remember { mutableIntStateOf(0) }
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer {
                            translationY = statusH.toPx() -
                                panelState.hide.value * (panelH + 24.dp.toPx())
                        },
                ) {
                    GlassPanel(
                        backdrop = backdrop,
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .onSizeChanged { panelH = it.height },
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(ui.ranks.size) { i ->
                                val r = ui.ranks[i]
                                GlassChip(
                                    selected = r.id == ui.selectedRank,
                                    onClick = { vm.selectRank(r.id) },
                                    label = r.name,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
