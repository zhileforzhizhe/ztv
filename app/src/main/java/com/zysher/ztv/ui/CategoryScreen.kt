package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.NavItem
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.ui.theme.LocalEnableBlur
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import com.zysher.ztv.ui.util.BlurredBar
import com.zysher.ztv.ui.util.GlassChip
import com.zysher.ztv.ui.util.GlassPanel
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.basic.TopAppBar

/**
 * 分类页（v5.4.2 全屏贯通重设计）：
 * - 封面流从状态栏一直贯通到小白条（网格全屏铺满，滚动时封面从
 *   顶栏/筛选器玻璃后面穿过）
 * - **整个筛选器（分类切换 + 类型/地区/年份/语言）收进一个大圆角玻璃
 *   矩形**：与屏幕左右边缘留距（不再触碰屏幕边缘），textureBlur 取样
 *   封面流——矩形背景透出高斯模糊的封面流（液态玻璃）
 * - 顶栏完全透明（渐变画在 Scaffold 后面，颜色统一）
 * - 筛选胶囊全部改液态玻璃 GlassChip（背景可见封面流）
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
    val scrollBehavior = MiuixScrollBehavior()
    // v5.4.2 修复: 本页自建 backdrop——渐变+封面流喂给它(下方 layerBackdrop),
    // 顶栏/玻璃筛选器取样真实封面流; 不能用 MainApp 全局 backdrop(顶栏在
    // 其内容层内 → RenderEffect 自引用 → RenderThread 爆栈闪退)
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val monetOn = monetActive()
    val barTint = monetBarTint()

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BlurredBar(backdrop, tint = if (monetOn) barTint else null) {
                    TopAppBar(
                        color = Color.Transparent,
                        title = "分类",
                        scrollBehavior = scrollBehavior,
                    )
                }
                Spacer(Modifier.height(4.dp))
                // ---- 大玻璃圆角矩形筛选器（不触屏幕边缘, 背景透出模糊封面流）----
                GlassPanel(
                    backdrop = backdrop,
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // 分类切换（玻璃胶囊）
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(ui.nav.size) { i ->
                                val n = ui.nav[i]
                                GlassChip(
                                    backdrop = backdrop,
                                    selected = n.typeId == ui.selectedType,
                                    onClick = { vm.selectType(n.typeId) },
                                    label = n.typeName,
                                )
                            }
                        }
                        // 筛选维度（玻璃胶囊）
                        nav?.let { n ->
                            FilterRow(backdrop, "类型", n.classes, ui.fClass) { vm.setClass(it) }
                            FilterRow(backdrop, "地区", n.areas, ui.fArea) { vm.setArea(it) }
                            FilterRow(backdrop, "年份", n.years.sortedDescending(), ui.fYear) { vm.setYear(it) }
                            if (n.langs.isNotEmpty()) {
                                FilterRow(backdrop, "语言", n.langs, ui.fLang) { vm.setLang(it) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            },
            popupHost = { },
        ) { innerPadding ->
            // v5.4.2: 渐变+内容整体喂给本页 backdrop——顶栏/玻璃筛选器取样真实
            // 封面流; topBar 在此范围外, 无自引用
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
            ) {
                // 全屏莫奈渐变（画在 Scaffold 之后 → 顶栏/状态栏后面同色）
                Box(Modifier.matchParentSize().monetGradient())
                // 顶栏+玻璃筛选器高度只作网格顶部 contentPadding——网格本体
                // 全屏贯通（状态栏→小白条），滚动时封面从玻璃筛选器后穿过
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
        }
    }
}

/** 单行筛选: "全部" + 候选值; 传 null = 全部（v5.4.2 胶囊改液态玻璃） */
@Composable
private fun FilterRow(
    backdrop: LayerBackdrop?,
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
                    backdrop = backdrop,
                    selected = selected == null,
                    onClick = { onSelect(null) },
                    label = "全部",
                )
            }
            items(values.size) { i ->
                val v = values[i]
                GlassChip(
                    backdrop = backdrop,
                    selected = selected == v,
                    onClick = { onSelect(v) },
                    label = v,
                )
            }
        }
    }
}
