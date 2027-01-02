package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.ui.theme.LocalEnableBlur
import top.yukonga.miuix.kmp.basic.Scaffold
import com.zysher.ztv.ui.util.GlassChip
import com.zysher.ztv.ui.util.GlassPanel
import com.zysher.ztv.ui.util.LocalImmersiveStatusHeight
import com.zysher.ztv.ui.util.ParticleDisintegrateBox
import com.zysher.ztv.ui.util.ParticlePanelSettle
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.particlePanelScroll
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import com.zysher.ztv.ui.util.rememberParticlePanelState
import top.yukonga.miuix.kmp.blur.layerBackdrop

/**
 * 榜单页（v5.4.13 粒子相变面板）：
 * - 封面流从状态栏下开始（内容铺满，滚动时从玻璃面板底下穿过）
 * - 玻璃胶囊面板悬浮于底栏 tab 上方、与 tab 栏同宽：
 *   页面往下翻(浏览)→面板碎成粒子四散淡出消失(分解动画)；
 *   页面往回顶→粒子聚拢成型、内容淡入显示(聚合动画)。
 *   拖动过程无反馈，松手按最后一次滑动方向整场相变（纯方向判定，用户定案）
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
                // v5.4.14: 粒子相变面板(拖动即响应+慢速细腻, 用户定案迭代):
                // ① 位置=底栏 tab 上面一点, 与 tab 栏同宽(28dp 边距)——v5.4.12 定案
                // ② 方向(v5.4.13 定案): 页面往下翻(浏览)→粒子四散消失;
                //    页面往回顶→粒子聚拢显示
                // ③ 拖动实时驱动相变(v5.4.13 等松手才动=迟钝, 已废);
                //    松手按最后方向慢速收尾(1050ms), 每帧限速防猛滑炸裂
                val panelState = rememberParticlePanelState(initialVisible = true)
                val gridState: LazyGridState = rememberLazyGridState()
                val rankScope = rememberCoroutineScope()
                val showBackTop by remember {
                    derivedStateOf {
                        backToTopVisible(
                            gridState.firstVisibleItemIndex,
                            gridState.firstVisibleItemScrollOffset,
                        )
                    }
                }
                ParticlePanelSettle(panelState, gridState.isScrollInProgress)
                // 内容(封面流)整体喂给本页 backdrop——悬浮玻璃面板取样真实封面流;
                // 面板在 layerBackdrop 内容层之外(下方兄弟覆盖层), 无自引用
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                        // v5.4.13: 只记滚动方向供松手判定(拖动过程面板不动)
                        .particlePanelScroll(panelState),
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
                BackToTopButton(
                    backdrop = backdrop,
                    visible = ui.items.isNotEmpty() && showBackTop,
                    onClick = { rankScope.launch { gridState.animateScrollToItem(0) } },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 18.dp, bottom = bottomInnerPadding + 72.dp),
                )
                // v5.4.11: 顶栏模糊带整条移除(同分类页)。详见 CategoryScreen 注释。
                // ---- v5.4.14 悬浮玻璃胶囊面板: 底栏 tab 上方, 粒子分解/聚合 ----
                ParticleDisintegrateBox(
                    state = panelState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        // 与 FloatingBottomBar 同宽(其左右边距 28dp)
                        .padding(horizontal = 28.dp)
                        // tab 栏上面一点(8dp 间隙)
                        .padding(bottom = bottomInnerPadding + 8.dp),
                ) {
                    GlassPanel(
                        backdrop = backdrop,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            // v5.4.12: 胶囊出角区——首尾胶囊可完整滚入视野, 不被
                            // 面板圆角裁掉缺角
                            contentPadding = PaddingValues(horizontal = 2.dp),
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
