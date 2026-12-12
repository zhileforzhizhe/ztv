package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.zysher.ztv.data.NavItem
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
 * 分类页（v5.4.9 悬浮面板重设计）：
 * - 封面流从状态栏下开始（内容铺满，滚动时从玻璃筛选器底下穿过）
 * - **整个筛选器（分类切换 + 类型/地区/年份/语言）悬浮玻璃矩形**：
 *   向下滑动内容→收出到屏幕外，向上滑动→回到视野，停止按阈值弹性吸附
 * - 玻璃矩形取样真实封面流（本页自建 backdrop；面板在 layerBackdrop
 *   内容层之外=兄弟覆盖层，无 RenderEffect 自引用）
 * - 顶栏完全透明（渐变画在 Scaffold 后面，颜色统一）
 * - 筛选胶囊全部液态玻璃 GlassChip（背景可见封面流）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    vm: AppViewModel,
    onOpenDetail: (VideoItem) -> Unit,
    bottomInnerPadding: Dp = 0.dp,
) {
    val ui by vm.category.collectAsStateWithLifecycle()
    val nav = ui.nav.firstOrNull { it.typeId == ui.selectedType }
    // v5.4.2 修复: 本页自建 backdrop——渐变+封面流喂给它(下方 layerBackdrop),
    // 玻璃筛选器取样真实封面流; 不能用 MainApp 全局 backdrop(玻璃层在
    // 其内容层内 → RenderEffect 自引用 → RenderThread 爆栈闪退)
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)

    Box(Modifier.fillMaxSize()) {
        // v5.4.4: 渐变移回最外层全屏（含顶栏/状态栏区域）——颜色统一
        Box(Modifier.matchParentSize().monetGradient())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                // v5.4.9: 只留沉浸占位——封面流从状态栏下开始,
                // 玻璃筛选器改悬浮层(见内容区覆盖层), 不再占布局位
                Spacer(Modifier.height(LocalImmersiveStatusHeight.current))
            },
            popupHost = { },
        ) { innerPadding ->
            // v5.4.4 教训保留: miuix Scaffold slot 多元素会被全部 place(0,0) 叠放,
            // 必须包成单元素
            Box(Modifier.fillMaxSize()) {
                // v5.4.10: 分类页反向模式（用户设计）——初始隐藏,
                // 往下浏览内容→筛选器出现, 回到顶部→筛选器消失
                val panelState = rememberFloatingPanelState(initialHide = 1f)
                val gridState: LazyGridState = rememberLazyGridState()
                val atTop by remember {
                    derivedStateOf {
                        gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset < 8
                    }
                }
                FloatingPanelSettle(panelState, gridState.isScrollInProgress, atTop, reversed = true)
                val statusH = LocalImmersiveStatusHeight.current
                // 内容(封面流)整体喂给本页 backdrop——悬浮玻璃筛选器取样真实封面流;
                // 面板在 layerBackdrop 内容层之外(下方兄弟覆盖层), 无自引用
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                        // v5.4.10: 反向滚动驱动(往下浏览→面板出现/回顶→消失, 含 fling)
                        .floatingPanelScroll(panelState, reverse = true),
                ) {
                    // v5.4.9: 封面流从状态栏下开始(不再从玻璃筛选器下开始),
                    // 面板悬浮覆盖其上, 滚动时封面从玻璃后穿过
                    val topPad = innerPadding.calculateTopPadding()
                    Box(Modifier.fillMaxSize()) {
                        when {
                            ui.loading && ui.items.isEmpty() ->
                                Box(Modifier.fillMaxSize().padding(top = topPad)) { ShimmerGrid() }
                            ui.error != null && ui.items.isEmpty() ->
                                Box(Modifier.fillMaxSize().padding(top = topPad)) {
                                    ErrorBox(ui.error ?: "") { vm.loadCategory(reset = true) }
                                }
                            ui.items.isEmpty() && !ui.loading -> Box(Modifier.fillMaxSize().padding(top = topPad)) {
                                EmptyBox("暂无内容")
                            }
                            else -> VideoGrid(
                                ui.items,
                                onLoadMore = { vm.loadCategory(reset = false) },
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
                // 封面滚过顶部被渐进虚化）——筛选器浮在它上面(z 序在其上)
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
                // ---- v5.4.10 反向悬浮大玻璃筛选器: 往下浏览出现/回顶消失 ----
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
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // 分类切换（玻璃胶囊）
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                items(ui.nav.size) { i ->
                                    val n = ui.nav[i]
                                    GlassChip(
                                        selected = n.typeId == ui.selectedType,
                                        onClick = { vm.selectType(n.typeId) },
                                        label = n.typeName,
                                    )
                                }
                            }
                            // 筛选维度（玻璃胶囊）
                            nav?.let { n ->
                                FilterRow("类型", n.classes, ui.fClass) { vm.setClass(it) }
                                FilterRow("地区", n.areas, ui.fArea) { vm.setArea(it) }
                                FilterRow("年份", n.years.sortedDescending(), ui.fYear) { vm.setYear(it) }
                                if (n.langs.isNotEmpty()) {
                                    FilterRow("语言", n.langs, ui.fLang) { vm.setLang(it) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 单行筛选: "全部" + 候选值; 传 null = 全部（v5.4.2 胶囊改液态玻璃; v5.4.4 chips 去 blur） */
@Composable
private fun FilterRow(
    label: String,
    values: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    if (values.isEmpty()) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(end = 6.dp),
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            item {
                GlassChip(
                    selected = selected == null,
                    onClick = { onSelect(null) },
                    label = "全部",
                )
            }
            items(values.size) { i ->
                val v = values[i]
                GlassChip(
                    selected = selected == v,
                    onClick = { onSelect(v) },
                    label = v,
                )
            }
        }
    }
}
