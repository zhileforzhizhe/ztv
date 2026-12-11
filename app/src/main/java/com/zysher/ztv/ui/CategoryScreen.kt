package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.NavItem
import com.zysher.ztv.data.VideoItem
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.BlurredBar
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetBarSolid
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.TopAppBar

/** 分类页 — KSU 结构: Scaffold + GlassTopAppBar + 筛选 + 网格 */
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
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    // v5.0.3: 全页莫奈渐变背景 + 顶栏跟随背景着色
    val monetOn = monetActive()
    val barTint = monetBarTint()
    val barColor = when {
        backdrop != null -> androidx.compose.ui.graphics.Color.Transparent
        monetOn -> monetBarSolid()
        else -> top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surface
    }

    Scaffold(
        topBar = {
            BlurredBar(backdrop, tint = if (monetOn) barTint else null) {
                TopAppBar(
                    color = barColor,
                    title = "分类",
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        popupHost = { },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .monetGradient()
                .padding(top = innerPadding.calculateTopPadding())
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            // 分类切换
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ui.nav.size) { i ->
                    val n = ui.nav[i]
                    PandaChip(
                        selected = n.typeId == ui.selectedType,
                        onClick = { vm.selectType(n.typeId) },
                        label = n.typeName,
                    )
                }
            }

            // 筛选维度
            nav?.let { n ->
                FilterRow("类型", n.classes, ui.fClass) { vm.setClass(it) }
                FilterRow("地区", n.areas, ui.fArea) { vm.setArea(it) }
                FilterRow("年份", n.years.sortedDescending(), ui.fYear) { vm.setYear(it) }
                if (n.langs.isNotEmpty()) {
                    FilterRow("语言", n.langs, ui.fLang) { vm.setLang(it) }
                }
            }

            Box(Modifier.fillMaxSize()) {
                when {
                    ui.loading && ui.items.isEmpty() -> ShimmerGrid()
                    ui.error != null && ui.items.isEmpty() -> ErrorBox(ui.error ?: "") { vm.loadCategory(reset = true) }
                    ui.items.isEmpty() && !ui.loading -> EmptyBox("暂无内容")
                    else -> VideoGrid(ui.items, onLoadMore = { vm.loadCategory(reset = false) }, bottomPadding = 24.dp + bottomInnerPadding, onClick = onOpenDetail)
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

/** 筛选按钮: 选中态走主题主色(panda 模式即黑底白字/白底黑字), 全 App 统一 */
@Composable
private fun PandaChip(selected: Boolean, onClick: () -> Unit, label: String) {
    FilterChip(
        selected = selected,
        onClick = {
            com.zysher.ztv.ui.util.Haptics.tap()
            onClick()
        },
        label = { Text(label) },
        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}

/** 单行筛选: "全部" + 候选值; 传 null = 全部 */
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
            // v5.2.0: 浅色模式 onSurfaceVariant 是浅灰看不清 → onSurface
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                PandaChip(
                    selected = selected == null,
                    onClick = { onSelect(null) },
                    label = "全部",
                )
            }
            items(values.size) { i ->
                val v = values[i]
                PandaChip(
                    selected = selected == v,
                    onClick = { onSelect(v) },
                    label = v,
                )
            }
        }
    }
}
