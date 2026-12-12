package com.zysher.ztv.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.ui.fx.ParticleField
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.BlurredBar
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import com.zysher.ztv.ui.util.Haptics
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetGradient
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 搜索页（v5.4.2 重设计）：
 * - **初始态搜索框居中**：未提交搜索时搜索框 + 多行历史在屏幕中央，
 *   柔光粒子背景；提交搜索后搜索框**上移到顶部**、结果铺满下方；
 *   清空搜索框整体回到初始态（vm.search("") 即重置）
 * - 历史胶囊 chips **FlowRow 多行换行**（v5.1.0 单行横滑装不下）
 * - 提交后搜索框失焦 + 收键盘（不再一直处于激活状态）
 * - 顶栏完全透明：全屏渐变画在 Scaffold 后面（延伸到顶栏/状态栏后面），
 *   顶栏无独立色块，颜色与页面统一（v5.4.2 全局统一改法）
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    vm: AppViewModel,
    onOpenDetail: (VideoItem) -> Unit,
    bottomInnerPadding: Dp = 0.dp,
) {
    val ui by vm.search.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf(ui.submitted ?: "") }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scrollBehavior = MiuixScrollBehavior()
    // v5.4.2 修复: 本页自建 backdrop——渐变+内容喂给它(下方 layerBackdrop),
    // 顶栏玻璃取样真实内容; 不能用 MainApp 全局 backdrop(顶栏在其内容层内
    // → RenderEffect 自引用 → RenderThread 爆栈闪退)
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val navigator = com.zysher.ztv.ui.navigation.LocalNavigator.current
    // v5.0.3: 全页莫奈渐变背景；v5.4.2: 渐变提升到 Scaffold 后面 + 顶栏纯透明
    val monetOn = monetActive()
    val barTint = monetBarTint()

    // 初始居中态 = 尚未提交搜索（清空按钮触发 vm.search("") 重置即回此态）
    val centered = ui.submitted == null

    /** 提交搜索：失焦 + 收键盘 + 滚动复位 */
    fun submit(raw: String) {
        Haptics.tick()
        vm.search(raw)
        focusManager.clearFocus()
        keyboard?.hide()
    }

    Box(Modifier.fillMaxSize()) {
        // v5.4.4: 渐变移回最外层全屏（含顶栏/状态栏区域）——顶栏与内容区颜色统一
        Box(Modifier.matchParentSize().monetGradient())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BlurredBar(backdrop, tint = if (monetOn) barTint else null) {
                    TopAppBar(
                        color = Color.Transparent,
                        title = "搜索",
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            popupHost = { },
        ) { innerPadding ->
            // 内容整体喂给本页 backdrop——顶栏玻璃取样真实内容;
            // topBar 在此范围外, 无自引用
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
            ) {
                AnimatedContent(
                    targetState = centered,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    transitionSpec = {
                        if (targetState) {
                            // 回初始态：整体下移淡入
                            (fadeIn(tween(280)) + slideInVertically(tween(280)) { it / 4 })
                                .togetherWith(fadeOut(tween(180)))
                        } else {
                            // 进结果态：整体上移淡入
                            (fadeIn(tween(280)) + slideInVertically(tween(280)) { -it / 6 })
                                .togetherWith(fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 8 })
                        }
                    },
                    label = "searchStage",
                ) { isCentered ->
                if (isCentered) {
                    // ---- 初始态: 搜索框 + 多行历史居中, 粒子背景 ----
                    Box(Modifier.fillMaxSize()) {
                        ParticleField(
                            Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Column(
                            Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp)
                                // v5.4.4: 底部留白 40→130dp——搜索框组从"屏幕正中"
                                // 上移约 90dp（视觉黄金位，不与顶栏挤）
                                .padding(bottom = 130.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            SearchField(
                                query = query,
                                onQueryChange = { query = it },
                                onSubmit = { submit(it) },
                                onClear = {
                                    Haptics.tap()
                                    query = ""
                                    vm.search("") // 重置 → 回初始态
                                    focusManager.clearFocus()
                                    keyboard?.hide()
                                },
                            )
                            if (ui.history.isNotEmpty()) {
                                Spacer(Modifier.height(28.dp))
                                HistoryFlow(
                                    history = ui.history,
                                    onPick = { h ->
                                        query = h
                                        submit(h)
                                    },
                                    onManage = {
                                        Haptics.tap()
                                        navigator.push(com.zysher.ztv.ui.navigation.Route.SearchHistory)
                                    },
                                )
                            }
                        }
                    }
                } else {
                    // ---- 结果态: 搜索框在顶部, 结果铺满 ----
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                    ) {
                        SearchField(
                            query = query,
                            onQueryChange = { query = it },
                            onSubmit = { submit(it) },
                            onClear = {
                                Haptics.tap()
                                query = ""
                                vm.search("") // 重置 → 回初始态
                                focusManager.clearFocus()
                                keyboard?.hide()
                            },
                        )
                        Box(Modifier.fillMaxSize()) {
                            when {
                                ui.loading && ui.items.isEmpty() -> ShimmerGrid()
                                ui.error != null && ui.items.isEmpty() ->
                                    ErrorBox(ui.error ?: "") { vm.search(query) }
                                ui.items.isEmpty() && ui.submitted != null && !ui.loading ->
                                    EmptyBox("没有找到「${ui.submitted}」相关内容")
                                else -> VideoGrid(
                                    ui.items,
                                    onLoadMore = { vm.loadSearch(reset = false) },
                                    bottomPadding = 24.dp + bottomInnerPadding,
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
        }
    }
}

/** 搜索框：iOS 风填充胶囊（v5.4.2 抽出，居中态/顶部态共用同一外观） */
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onClear: () -> Unit,
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        placeholder = {
            Text("搜索影片名 / 演员", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
        },
        leadingIcon = {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "清空",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onClear)
                        .padding(6.dp),
                )
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(26.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = MaterialTheme.colorScheme.primary,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = { onSubmit(query) },
        ),
    )
}

/**
 * 搜索历史（v5.4.2）：FlowRow 多行换行排列——v5.1.0 单行 LazyRow
 * 横滑装不下，改为多行全部直接可见；最多展示 12 条（管理页可看全量）。
 */
@Composable
private fun HistoryFlow(
    history: List<String>,
    onPick: (String) -> Unit,
    onManage: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "搜索历史",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(
                onClick = onManage,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            ) { Text("管理", style = MaterialTheme.typography.labelMedium) }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            history.take(12).forEach { h ->
                Row(
                    Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
                        .clickable { com.zysher.ztv.ui.util.Haptics.tick(); onPick(h) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        Icons.Filled.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        h,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
