package com.zysher.ztv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.ui.fx.ParticleField
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.BlurredBar
import com.zysher.ztv.ui.util.Haptics
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarSolid
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 搜索页（v5.1.0 重设计）：
 * - iOS 风胶囊搜索框（填充式圆角、无下划线，聚焦边框色跟随主题）
 * - 搜索历史：时钟图标胶囊 chips 横滑 + 「管理」入口
 * - 初始空态：柔光粒子场（ParticleField）+ 引导图标文案
 * - 顶栏：有玻璃走玻璃；无玻璃回退不透明合成色（monetBarSolid）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    vm: AppViewModel,
    onOpenDetail: (VideoItem) -> Unit,
    bottomInnerPadding: Dp = 0.dp,
) {
    val ui by vm.search.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf(ui.submitted ?: "") }
    val focusManager = LocalFocusManager.current
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val navigator = com.zysher.ztv.ui.navigation.LocalNavigator.current
    // v5.0.3: 全页莫奈渐变背景 + 顶栏跟随背景着色
    val monetOn = monetActive()
    val barTint = monetBarTint()
    val barColor = when {
        backdrop != null -> Color.Transparent
        monetOn -> monetBarSolid()
        else -> MiuixTheme.colorScheme.surface
    }

    Scaffold(
        topBar = {
            BlurredBar(backdrop, tint = if (monetOn) barTint else null) {
                TopAppBar(
                    color = barColor,
                    title = "搜索",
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
            // ---- 搜索框: iOS 风填充胶囊 (v5.1.0) ----
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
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
                                .clickable {
                                    Haptics.tap()
                                    query = ""
                                }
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
                    onSearch = {
                        Haptics.tick()
                        vm.search(query)
                        focusManager.clearFocus()
                    },
                ),
            )

            // ---- 搜索历史 (v5.1.0: 时钟胶囊 chips 重设计) ----
            if (ui.submitted == null && ui.history.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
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
                            onClick = {
                                Haptics.tap()
                                navigator.push(com.zysher.ztv.ui.navigation.Route.SearchHistory)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) { Text("管理", style = MaterialTheme.typography.labelMedium) }
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(ui.history.size) { i ->
                            val h = ui.history[i]
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
                                    .clickable {
                                        Haptics.tap()
                                        query = h
                                        vm.search(h)
                                        focusManager.clearFocus()
                                    }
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

            Box(Modifier.fillMaxSize()) {
                when {
                    ui.loading && ui.items.isEmpty() -> ShimmerGrid()
                    ui.error != null && ui.items.isEmpty() -> ErrorBox(ui.error ?: "") { vm.search(query) }
                    ui.items.isEmpty() && ui.submitted != null && !ui.loading ->
                        EmptyBox("没有找到「${ui.submitted}」相关内容")
                    // ---- 初始空态: 柔光粒子 + 引导 (v5.1.0) ----
                    ui.items.isEmpty() -> {
                        Box(Modifier.fillMaxSize()) {
                            ParticleField(
                                Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 60.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    "输入关键词开始搜索",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "支持影片名、演员名",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                )
                            }
                        }
                    }
                    else -> VideoGrid(ui.items, onLoadMore = { vm.loadSearch(reset = false) }, bottomPadding = 24.dp + bottomInnerPadding, onClick = onOpenDetail)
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
