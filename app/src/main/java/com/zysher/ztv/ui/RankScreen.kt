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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.ui.theme.LocalEnableBlur
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import com.zysher.ztv.ui.util.BlurredBar
import com.zysher.ztv.ui.util.GlassChip
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.basic.TopAppBar

/**
 * 榜单页（v5.4.2 全屏贯通重设计）：
 * - 封面流从状态栏一直贯通到小白条（网格 contentPadding 只挪 item 位，
 *   网格本体全屏铺满，滚动时封面从顶栏/玻璃 chips 后面穿过）
 * - 顶栏完全透明（渐变画在 Scaffold 后面，颜色与页面统一，无独立色块）
 * - 日榜/周榜切换改**液态玻璃胶囊**：textureBlur 取样封面流，
 *   按钮背景透出模糊的封面流（本页自建 backdrop 的真实内容层，
 *   v5.4.0 前自造 backdrop 无内容可取样 = 死色块）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankScreen(
    vm: AppViewModel,
    onOpenDetail: (VideoItem) -> Unit,
    bottomInnerPadding: Dp = 0.dp,
) {
    val ui by vm.rank.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    // v5.4.2 修复: 本页自建 backdrop——渐变+封面流喂给它(下方 layerBackdrop),
    // 顶栏/玻璃 chips 取样真实封面流; **不能用 MainApp 的全局 backdrop**:
    // 那层的 layerBackdrop 包着整个 pager, 顶栏自己也在里面 → RenderEffect
    // 自引用 → hwui RenderThread 递归爆栈闪退(v5.4.2 首发崩溃根因)
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val monetOn = monetActive()
    val barTint = monetBarTint()

    Box(Modifier.fillMaxSize()) {
        // v5.4.4: 渐变移回最外层全屏（含顶栏/状态栏区域）——顶栏区域与内容区
        // 颜色统一（v5.4.3 画在 layerBackdrop 内容区导致顶栏区域无渐变、色差）
        Box(Modifier.matchParentSize().monetGradient())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                // v5.4.4: miuix Scaffold 会把 topBar slot 里多个元素全部
                // place(0,0) 叠放（榜单按钮飞进状态栏的根因）——必须用
                // Column 包成单元素：TopAppBar 占状态栏+标题，chips 行在其下
                Column {
                    BlurredBar(backdrop, tint = if (monetOn) barTint else null) {
                        TopAppBar(
                            color = Color.Transparent,
                            title = "榜单",
                            scrollBehavior = scrollBehavior,
                        )
                    }
                    // 玻璃胶囊行（v5.4.4: chips 已去 textureBlur，纯半透明+描边）
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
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
            },
            popupHost = { },
        ) { innerPadding ->
            // 顶栏+chips 行整体喂给本页 backdrop——顶栏玻璃取样真实封面流;
            // topBar 在此范围外, 无自引用
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
            ) {
                // v5.4.4: 顶栏+chips 高度作为网格顶部 contentPadding + 6dp 间距
                // （不与玻璃行粘连）; 网格本体全屏贯通，滚动时封面穿过玻璃层
                val topPad = innerPadding.calculateTopPadding() + 6.dp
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
