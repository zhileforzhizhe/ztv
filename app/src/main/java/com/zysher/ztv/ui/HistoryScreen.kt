package com.zysher.ztv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.history.WatchHistory
import com.zysher.ztv.ui.navigation.LocalNavigator
import com.zysher.ztv.ui.navigation.Route
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.TopImmersiveBar
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetBarSolid
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import com.zysher.ztv.ui.util.GlassCard
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** ms → m:ss / h:mm:ss */
private fun fmtDur(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/**
 * 播放历史页（奈飞式「继续观看」）：断点续播入口。
 * 点击条目 → 重新载入详情 → PlayerScreen 内自动恢复 源/集/进度。
 */
@Composable
fun HistoryScreen(vm: AppViewModel, onBack: () -> Unit) {
    val navigator = LocalNavigator.current
    val entries by WatchHistory.entries.collectAsState()
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    // v5.0.3: 全页莫奈渐变背景 + 顶栏跟随背景着色
    val monetOn = monetActive()
    val barTint = monetBarTint()

    // v5.4.2: 渐变画在 Scaffold 后 + 顶栏纯透明（颜色统一）；内容层喂给
    // backdrop 供顶栏玻璃取样（layerBackdrop 记录本屏内容）
    // v5.4.4 残影修复: 根容器补实底——v5.4.2 改 containerColor=Transparent 后
    // 半透明渐变下没有实底, 推入页半透明透出 MainApp 页面(用户看到的"上一页残影")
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
                        title = "播放历史",
                        navigationIcon = {
                            MiuixIconButton(onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                onBack()
                            }) {
                                MiuixIcon(imageVector = MiuixIcons.Back, contentDescription = "返回")
                            }
                        },
                        actions = {
                            if (entries.isNotEmpty()) {
                                TextButton(onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    WatchHistory.clear()
                                }) { Text("清空") }
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            popupHost = { },
        ) { innerPadding ->
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无播放记录", style = MaterialTheme.typography.bodyMedium)
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                .padding(horizontal = 12.dp),
            contentPadding = innerPadding,
        ) {
            items(entries, key = { it.vodId }) { e ->
                GlassCard(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .fillMaxWidth(),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                vm.playDirect(e.vodId)
                                navigator.push(Route.Player(e.vodId))
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 海报缩略 + 中央播放钮
                        Box(
                            Modifier
                                .size(width = 92.dp, height = 54.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (e.pic.isNotBlank()) {
                                AsyncImage(
                                    model = e.pic,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.PlayArrow,
                                    contentDescription = "续播",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(Modifier.weight(1f)) {
                            Text(
                                e.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                buildString {
                                    append(e.epName.ifBlank { "第${e.epIndex + 1}集" })
                                    if (e.durationMs > 0) {
                                        append(" · ")
                                        append(fmtDur(e.positionMs))
                                        append(" / ")
                                        append(fmtDur(e.durationMs))
                                    }
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(6.dp))
                            // 断点进度条
                            if (e.durationMs > 0) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(
                                                (e.positionMs.toFloat() / e.durationMs)
                                                    .coerceIn(0.02f, 1f),
                                            )
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                        }

                        // 删除单条
                        TextButton(onClick = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            WatchHistory.remove(e.vodId)
                        }) {
                            Text("删除", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
        }
    }
    }

