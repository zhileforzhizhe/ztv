package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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

/** 搜索页 — KSU 结构: Scaffold + GlassTopAppBar + 搜索框 + 网格 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    vm: AppViewModel,
    onOpenDetail: (VideoItem) -> Unit,
    bottomInnerPadding: Dp = 0.dp,
) {
    val ui by vm.search.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf(ui.submitted ?: "") }
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val navigator = com.zysher.ztv.ui.navigation.LocalNavigator.current
    // v5.0.3: 全页莫奈渐变背景 + 顶栏跟随背景着色
    val monetOn = com.zysher.ztv.ui.util.monetActive()
    val barTint = com.zysher.ztv.ui.util.monetBarTint()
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
                    title = "搜索",
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        popupHost = { },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .monetGradient(),
        ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                placeholder = { Text("搜索影片名 / 演员") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "清空")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.search(query) }),
            )

            // 搜索历史（v5.0.3: 不再一键清除——点「管理」进搜索历史页, 单条/全部删除可选）
            if (ui.submitted == null && ui.history.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "历史",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(ui.history.size) { i ->
                            AssistChip(
                                onClick = {
                                    query = ui.history[i]
                                    vm.search(ui.history[i])
                                },
                                label = { Text(ui.history[i]) },
                            )
                        }
                    }
                    TextButton(onClick = {
                        navigator.push(com.zysher.ztv.ui.navigation.Route.SearchHistory)
                    }) { Text("管理") }
                }
            }

            Box(Modifier.fillMaxSize()) {
                when {
                    ui.loading && ui.items.isEmpty() -> ShimmerGrid()
                    ui.error != null && ui.items.isEmpty() -> ErrorBox(ui.error ?: "") { vm.search(query) }
                    ui.items.isEmpty() && ui.submitted != null && !ui.loading -> EmptyBox("没有找到「${ui.submitted}」相关内容")
                    ui.items.isEmpty() -> EmptyBox("输入关键词开始搜索")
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
}
