package com.zysher.ztv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zysher.ztv.download.DownloadStore
import com.zysher.ztv.ui.navigation.LocalNavigator
import com.zysher.ztv.ui.navigation.Route
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.GlassCard
import com.zysher.ztv.ui.util.TopImmersiveBar
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class DownloadGroup(
    val key: String,
    val vodId: Long,
    val title: String,
    val sourceIndex: Int,
    val sourceCode: String,
    val sourceName: String,
    val records: List<DownloadStore.Record>,
)

/** 下载管理：按影视作品分组（一部剧/电影一个条目，可点进详情、可整部删除） */
@Composable
fun DownloadsScreen(onBack: () -> Unit) {
    val records by DownloadStore.records.collectAsState()
    val navigator = LocalNavigator.current
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val monetOn = monetActive()
    val barTint = monetBarTint()
    var deleteGroup by remember { mutableStateOf<DownloadGroup?>(null) }

    val groups = remember(records) {
        records.groupBy { downloadGroupKey(it) }.map { (key, list) ->
            val sorted = list.sortedByDescending { it.ts }
            val first = sorted.first()
            DownloadGroup(
                key = key,
                vodId = if (list.any { it.vodId > 0 }) list.firstOrNull { it.vodId > 0 }!!.vodId else 0L,
                title = first.title,
                sourceIndex = first.sourceIndex,
                sourceCode = first.sourceCode,
                sourceName = downloadSourceLabel(first),
                records = sorted,
            )
        }.sortedByDescending { g -> g.records.maxOf { it.ts } }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.background),
    ) {
        Box(Modifier.matchParentSize().monetGradient())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopImmersiveBar(backdrop, tint = if (monetOn) barTint else null) {
                    TopAppBar(
                        color = Color.Transparent,
                        title = "下载管理",
                        navigationIcon = {
                            MiuixIconButton(onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                onBack()
                            }) {
                                MiuixIcon(imageVector = MiuixIcons.Back, contentDescription = "返回")
                            }
                        },
                        // v5.4.35: 下载设置收进下载管理右上角
                        actions = {
                            IconButton(onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                navigator.push(Route.DownloadSettings)
                            }) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = "下载设置",
                                    tint = MiuixTheme.colorScheme.onBackgroundVariant,
                                )
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            popupHost = { },
        ) { innerPadding ->
            if (groups.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("暂无下载记录", style = MaterialTheme.typography.bodyMedium)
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
                items(groups, key = { it.key }) { g ->
                    DownloadGroupCard(
                        group = g,
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            navigator.push(
                                Route.Player(
                                    vodId = g.vodId,
                                    downloadMode = true,
                                    lockedSourceIndex = g.sourceIndex,
                                    lockedSourceCode = g.sourceCode,
                                    lockedSourceName = g.records.first().sourceName,
                                    downloadTitle = g.title,
                                ),
                            )
                        },
                        onDelete = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            deleteGroup = g
                        },
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    val deleting = deleteGroup
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { deleteGroup = null },
            title = { Text("删除整部剧", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text("确定删除《${deleting.title}》（${deleting.sourceName}）的全部 ${deleting.records.size} 个下载记录及本地文件吗？正在下载的任务也会被取消。")
            },
            confirmButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tick()
                    deleting.records.forEach { DownloadStore.removeAndCleanup(it.id) }
                    if (deleting.vodId > 0 &&
                        DownloadStore.records.value.none { it.vodId == deleting.vodId }
                    ) {
                        DownloadStore.removeCachedVod(deleting.vodId)
                    }
                    deleteGroup = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tap()
                    deleteGroup = null
                }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun DownloadGroupCard(
    group: DownloadGroup,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val first = group.records.first()
    val cover = group.records.firstNotNullOfOrNull { it.cover.takeIf { c -> c.isNotBlank() } }.orEmpty()
    val year = group.records.firstNotNullOfOrNull { it.year.takeIf { c -> c.isNotBlank() } }.orEmpty()
    val area = group.records.firstNotNullOfOrNull { it.area.takeIf { c -> c.isNotBlank() } }.orEmpty()
    val remarks = group.records.firstNotNullOfOrNull { it.remarks.takeIf { c -> c.isNotBlank() } }.orEmpty()
    val meta = listOf(year, area, remarks).filter { it.isNotBlank() }.joinToString(" · ")
    val done = group.records.count { it.status == DownloadStore.Status.DONE }
    val failed = group.records.count { it.status == DownloadStore.Status.FAILED }
    val active = group.records.count {
        it.status == DownloadStore.Status.RUNNING || it.status == DownloadStore.Status.QUEUED
    }
    val progress = aggregateActiveProgress(group.records)
    val status = buildString {
        if (active > 0) append("下载中 $active 项 · ")
        append("已下载 $done 集")
        if (failed > 0) append(" · 失败 $failed 集")
    }

    GlassCard(
        modifier = Modifier
            .padding(top = 10.dp)
            .fillMaxWidth(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .clickable(onClick = onClick),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(width = 64.dp, height = 86.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (cover.isNotBlank()) {
                        AsyncImage(
                            model = cover,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            Icons.Filled.Movie,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        group.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "下载源：${group.sourceName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (meta.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        status,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (progress != null) {
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(50)),
                        )
                    } else {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${group.records.size} 个下载任务",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "删除整部剧",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
