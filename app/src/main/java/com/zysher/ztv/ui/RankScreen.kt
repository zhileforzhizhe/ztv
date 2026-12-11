package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import com.zysher.ztv.data.VideoItem
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.BlurredBar
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.TopAppBar

/** 榜单页 — KSU 结构: Scaffold + GlassTopAppBar + 榜单切换 + 网格。
 *  v5.0.4 奈飞化: 前十名改 TOP 10 横滑（大描边数字叠竖海报），11 名起网格。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankScreen(
    vm: AppViewModel,
    onOpenDetail: (VideoItem) -> Unit,
    bottomInnerPadding: Dp = 0.dp,
) {
    val ui by vm.rank.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    // v5.0.3: 全页莫奈渐变背景 + 顶栏跟随背景着色
    val monetOn = monetActive()
    val barTint = monetBarTint()
    val barColor = when {
        backdrop != null -> androidx.compose.ui.graphics.Color.Transparent
        monetOn -> barTint
        else -> top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surface
    }

    Scaffold(
        topBar = {
            BlurredBar(backdrop, tint = if (monetOn) barTint else null) {
                TopAppBar(
                    color = barColor,
                    title = "榜单",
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
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ui.ranks.size) { i ->
                    val r = ui.ranks[i]
                    PandaChip(
                        selected = r.id == ui.selectedRank,
                        onClick = { vm.selectRank(r.id) },
                        label = r.name,
                    )
                }
            }
            Box(Modifier.fillMaxSize()) {
                when {
                    ui.loading && ui.items.isEmpty() -> ShimmerGrid()
                    ui.error != null && ui.items.isEmpty() -> ErrorBox(ui.error ?: "") { vm.loadRank(reset = true) }
                    ui.items.isEmpty() && !ui.loading -> EmptyBox("暂无榜单内容")
                    else -> Column(Modifier.fillMaxSize()) {
                        // v5.0.4: 奈飞 TOP 10 横滑（前十名, 大描边数字叠竖海报）
                        TopTenRow(ui.items.take(10), onClick = onOpenDetail)
                        // 11 名起回落常规网格（与 TOP 10 各自滚动）
                        Box(Modifier.weight(1f)) {
                            VideoGrid(
                                ui.items.drop(10),
                                onLoadMore = { vm.loadRank(reset = false) },
                                bottomPadding = 24.dp + bottomInnerPadding,
                                onClick = onOpenDetail,
                            )
                        }
                    }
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
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}
