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
import androidx.compose.foundation.border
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
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.shader.isRenderEffectSupported
import com.zysher.ztv.ui.util.Haptics
import com.zysher.ztv.ui.util.LocalImmersiveStatusHeight
import com.zysher.ztv.ui.util.TopFadeExtra
import com.zysher.ztv.ui.util.monetGradient
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.basic.Scaffold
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
    // v5.4.2 修复: 本页自建 backdrop——渐变+内容喂给它(下方 layerBackdrop);
    // 不能用 MainApp 全局 backdrop(玻璃层在其内容层内
    // → RenderEffect 自引用 → RenderThread 爆栈闪退)
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val navigator = com.zysher.ztv.ui.navigation.LocalNavigator.current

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
            // v5.4.6: 去顶栏——topBar 只占状态栏+10dp 间距
            topBar = {
                // v5.4.7: 沉浸占位(系统状态栏已隐藏) + 顶部渐变模糊带高度
                Spacer(Modifier.height(LocalImmersiveStatusHeight.current + TopFadeExtra + 10.dp))
            },
            popupHost = { },
        ) { innerPadding ->
            Box(Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = centered,
                    modifier = Modifier.fillMaxSize(),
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
                                // v5.4.6: 底部留白 130→250dp——搜索框组再上移
                                // 约 60dp（组中心落在屏高 38% 黄金位附近）
                                .padding(bottom = 250.dp),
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
                    // ---- v5.4.10 结果态: 长封面流——从状态栏铺到最底穿过搜索框,
                    // 搜索框悬浮其上(背后渐变模糊带), 封面滚动从框后穿过 ----
                    val statusH = LocalImmersiveStatusHeight.current
                    Box(Modifier.fillMaxSize()) {
                        // 封面流喂给本页 backdrop——渐变模糊带取样真实封面流;
                        // 模糊带在 layerBackdrop 内容层之外(兄弟覆盖层), 无自引用
                        Box(
                            Modifier
                                .fillMaxSize()
                                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
                        ) {
                            when {
                                ui.loading && ui.items.isEmpty() ->
                                    Box(Modifier.fillMaxSize().padding(top = statusH + 76.dp)) { ShimmerGrid() }
                                ui.error != null && ui.items.isEmpty() ->
                                    Box(Modifier.fillMaxSize().padding(top = statusH + 76.dp)) {
                                        ErrorBox(ui.error ?: "") { vm.search(query) }
                                    }
                                ui.items.isEmpty() && ui.submitted != null && !ui.loading ->
                                    Box(Modifier.fillMaxSize().padding(top = statusH + 76.dp)) {
                                        EmptyBox("没有找到「${ui.submitted}」相关内容")
                                    }
                                else -> VideoGrid(
                                    ui.items,
                                    onLoadMore = { vm.loadSearch(reset = false) },
                                    bottomPadding = 24.dp + bottomInnerPadding,
                                    // v5.4.10: 封面流从状态栏下开始铺满(穿过悬浮搜索框)
                                    topPadding = statusH,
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
                        // v5.4.10: 搜索框背后顶栏渐变模糊带(同主屏纯净渐变),
                        // 搜索框浮在模糊带上
                        if (backdrop != null && top.yukonga.miuix.kmp.shader.isRenderEffectSupported()) {
                            Box(
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .height(statusH + 76.dp)
                                    .progressiveTextureBlur(
                                        backdrop = backdrop,
                                        shape = androidx.compose.ui.graphics.RectangleShape,
                                        blurRadius = 32f,
                                        gradient = ProgressiveBlur.Top,
                                        noiseCoefficient = 0f,
                                        colors = BlurColors(
                                            blendColors = listOf(
                                                BlendColorEntry(
                                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.30f),
                                                ),
                                            ),
                                        ),
                                    ),
                            )
                        }
                        // 悬浮搜索框(在模糊带之上)
                        Column(
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Spacer(Modifier.height(statusH + 6.dp))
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
            .padding(vertical = 6.dp)
            // v5.4.7: 白粗描边（iOS 搜索框同款醒目包边）
            .border(2.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(26.dp)),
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
