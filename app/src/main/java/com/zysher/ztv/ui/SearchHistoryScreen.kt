package com.zysher.ztv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.TopImmersiveBar
import com.zysher.ztv.ui.util.Haptics
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetBarSolid
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import com.zysher.ztv.ui.util.GlassCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 搜索历史管理页（v5.0.3）：像播放历史一样进去看，
 * 单条删除（条目右侧垃圾桶）与全部清空（顶栏「清空」+ 二次确认）分开可选。
 * 点击条目 = 直接以该关键词搜索并返回搜索页。
 */
@Composable
fun SearchHistoryScreen(vm: AppViewModel, onBack: () -> Unit) {
    val search by vm.search.collectAsState()
    val history = search.history
    var showClearDialog by remember { mutableStateOf(false) }
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val monetOn = monetActive()
    val barTint = monetBarTint()

    // v5.4.2: 渐变画在 Scaffold 后 + 顶栏纯透明（颜色统一）
    // v5.4.4 残影修复: 根容器补实底（containerColor=Transparent 后半透明渐变下无实底,
    // 推入页透出 MainApp 页面 = 用户看到的"上一页残影"）
    Box(
        Modifier
            .fillMaxSize()
            .background(top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.background),
    ) {
        Box(Modifier.matchParentSize().monetGradient())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopImmersiveBar(backdrop, tint = if (monetOn) barTint else null) {
                    TopAppBar(
                        color = Color.Transparent,
                        title = "搜索历史",
                        navigationIcon = {
                            MiuixIconButton(onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                onBack()
                            }) {
                                MiuixIcon(imageVector = MiuixIcons.Back, contentDescription = "返回")
                            }
                        },
                        actions = {
                            if (history.isNotEmpty()) {
                                TextButton(onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    showClearDialog = true
                                }) { Text("清空") }
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            popupHost = { },
        ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            if (history.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("暂无搜索记录", style = MaterialTheme.typography.bodyMedium)
                }
                return@Box
            }
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                    .padding(horizontal = 12.dp),
                contentPadding = innerPadding,
            ) {
                items(history, key = { it }) { q ->
                    GlassCard(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth(),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    Haptics.tap()
                                    vm.search(q)
                                    onBack()
                                }
                                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.size(12.dp))
                            Text(
                                q,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            // 单条删除：只删这一条（不碰其他记录）
                            IconButton(onClick = {
                                Haptics.tap()
                                vm.removeSearchHistory(q)
                            }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "删除",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                item(key = "footer") {
                    Text(
                        "共 ${history.size} 条 · 点条目直接搜索，点垃圾桶删除单条",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
                    )
                }
            }
        }
        }
    }

    // 全部清空二次确认（防误触：清空不可恢复）
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("清空搜索历史", style = MaterialTheme.typography.titleMedium) },
            text = { Text("确定删除全部 ${history.size} 条搜索记录？此操作不可恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    // v5.4.8: 按钮震感统一清脆（原 heavy 档取消）
                    com.zysher.ztv.ui.util.Haptics.tap()
                    vm.clearHistory()
                    showClearDialog = false
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = {
                    Haptics.tick()
                    showClearDialog = false
                }) { Text("取消") }
            },
        )
    }
}
