package com.zysher.ztv.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zysher.ztv.data.Episode
import com.zysher.ztv.data.Repository
import com.zysher.ztv.data.VodDetail
import com.zysher.ztv.download.DownloadService
import com.zysher.ztv.download.DownloadStore
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.GlassCard
import com.zysher.ztv.ui.util.TopImmersiveBar
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class DownloadEpisodeItem(
    val index: Int,
    val name: String,
    val episode: Episode?,
    val record: DownloadStore.Record?,
)

/**
 * 下载详情（某部影视的下载页）：
 * - 封面 + 影片信息 + 剧集网格
 * - 联网：显示全量剧集（含新集）；已下载右上角绿点，下载中跑描边，失败红点，未下载可点击下载
 * - 断网：仅已下载剧集亮起可播放，其余灰色不可点
 * - 正在下载/失败/已完成均可长按或点击操作：删除/继续、重试/放弃
 */
@Composable
fun DownloadDetailScreen(
    vodId: Long,
    title: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val online by rememberIsOnline()
    val storeRecords by DownloadStore.records.collectAsState()
    val cachedMap by DownloadStore.cachedVods.collectAsState()
    @Suppress("UNUSED_VARIABLE")
    val catalogVer by DownloadStore.catalogVersion.collectAsState()

    val groupRecords = remember(storeRecords, vodId, title) {
        if (vodId > 0) storeRecords.filter { it.vodId == vodId }
        else storeRecords.filter { it.vodId <= 0 && it.title == title }
    }
    val cached = if (vodId > 0) cachedMap[vodId] else null

    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val monetOn = monetActive()
    val barTint = monetBarTint()

    var detail by remember(vodId) { mutableStateOf<VodDetail?>(null) }
    var sourceIndex by remember(vodId) { mutableIntStateOf(-1) }
    var loading by remember(vodId) { mutableStateOf(false) }
    var actionRecord by remember { mutableStateOf<DownloadStore.Record?>(null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }

    LaunchedEffect(vodId, online) {
        if (vodId <= 0 || !online) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        runCatching { Repository.videoDetail(vodId) }
            .onSuccess { d ->
                detail = d
                val cache = DownloadStore.cachedVod(vodId)
                val si = when {
                    cache != null && cache.sourceCode.isNotBlank() ->
                        d.sources.indexOfFirst { it.code == cache.sourceCode }.takeIf { it >= 0 }
                            ?: cache.sourceIndex.takeIf { it in d.sources.indices }
                            ?: 0
                    cache != null && cache.sourceIndex in d.sources.indices -> cache.sourceIndex
                    else -> 0
                }
                sourceIndex = si
                d.sources.getOrNull(si)?.let { src ->
                    DownloadStore.cacheVod(
                        DownloadStore.CachedVod(
                            vodId = vodId,
                            name = d.name,
                            pic = d.pic,
                            year = d.year,
                            area = d.area,
                            remarks = d.remarks,
                            actor = d.actor,
                            director = d.director,
                            blurb = d.content.takeIf { it.isNotBlank() } ?: d.blurb,
                            sourceIndex = si,
                            sourceCode = src.code,
                            sourceName = src.name,
                            episodes = src.episodes.map { it.name },
                        )
                    )
                }
            }
        loading = false
    }

    val onlineSource = if (online) {
        detail?.sources?.getOrNull(sourceIndex.coerceAtLeast(0))
    } else null

    // 组装剧集列表：在线优先全量；离线用缓存全量；没有缓存则退回下载记录
    val items = remember(groupRecords, cached, online, detail, sourceIndex) {
        val out = ArrayList<DownloadEpisodeItem>()
        val matched = HashSet<String>()
        val base: List<Pair<Int, String>> = when {
            online && onlineSource != null ->
                onlineSource.episodes.mapIndexed { i, ep -> i to ep.name }
            cached != null && cached.episodes.isNotEmpty() ->
                cached.episodes.mapIndexed { i, n -> i to n }
            else -> emptyList()
        }
        val nameCounts = base.groupingBy { it.second }.eachCount()
        for ((i, name) in base) {
            // v5.4.40: 同名重复剧集（如两个「第一集」）不做按名字兜底，严格按集索引匹配，
            // 避免下载了其中一集后同名另一格也显示进度/绿点/红点。
            val rec = pickRecord(
                groupRecords,
                i,
                name,
                allowNameFallback = name.isNotBlank() && nameCounts[name] == 1,
            )
            if (rec != null) matched += rec.id
            val ep = onlineSource?.episodes?.getOrNull(i)
            out += DownloadEpisodeItem(
                index = i,
                name = name.ifBlank { "第${i + 1}集" },
                episode = ep,
                record = rec,
            )
        }
        // 已下载但不在当前列表里的集数（例如在线列表变动/旧缓存）仍保留可播
        groupRecords
            .filter { it.id !in matched }
            .sortedWith(compareBy({ it.episodeIndex }, { it.ts }))
            .forEach { rec ->
                out += DownloadEpisodeItem(
                    index = rec.episodeIndex,
                    name = rec.episodeName.ifBlank { rec.sub.ifBlank { "未知集数" } },
                    episode = null,
                    record = rec,
                )
            }
        out
    }

    // 影片信息：在线详情 > 离线缓存 > 下载记录里的快照
    val firstRec = groupRecords.firstOrNull { it.cover.isNotBlank() } ?: groupRecords.firstOrNull()
    val showTitle = detail?.name?.takeIf { it.isNotBlank() }
        ?: cached?.name?.takeIf { it.isNotBlank() }
        ?: groupRecords.firstOrNull()?.title?.takeIf { it.isNotBlank() }
        ?: title.ifBlank { "下载详情" }
    val showPic = detail?.pic?.takeIf { it.isNotBlank() }
        ?: cached?.pic?.takeIf { it.isNotBlank() }
        ?: firstRec?.cover.orEmpty()
    val showYear = detail?.year?.takeIf { it.isNotBlank() } ?: cached?.year.orEmpty()
    val showArea = detail?.area?.takeIf { it.isNotBlank() } ?: cached?.area.orEmpty()
    val showRemarks = detail?.remarks?.takeIf { it.isNotBlank() } ?: cached?.remarks.orEmpty()
    val showActor = detail?.actor?.takeIf { it.isNotBlank() } ?: cached?.actor.orEmpty()
    val showBlurb = detail?.content?.takeIf { it.isNotBlank() }
        ?: detail?.blurb?.takeIf { it.isNotBlank() }
        ?: cached?.blurb?.takeIf { it.isNotBlank() }
        ?: firstRec?.blurb.orEmpty()
    val meta = listOf(showYear, showArea, showRemarks)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    val progress = aggregateActiveProgress(groupRecords)
    val doneCount = groupRecords.count { it.status == DownloadStore.Status.DONE }
    val activeCount = groupRecords.count {
        it.status == DownloadStore.Status.RUNNING || it.status == DownloadStore.Status.QUEUED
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
                        title = "下载详情",
                        navigationIcon = {
                            MiuixIconButton(onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                onBack()
                            }) {
                                MiuixIcon(imageVector = MiuixIcons.Back, contentDescription = "返回")
                            }
                        },
                        actions = {
                            if (groupRecords.isNotEmpty()) {
                                IconButton(onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tick()
                                    confirmDeleteAll = true
                                }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "删除整部剧",
                                        tint = MiuixTheme.colorScheme.onBackgroundVariant,
                                    )
                                }
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            popupHost = { },
        ) { innerPadding ->
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                    .padding(horizontal = 12.dp),
                contentPadding = innerPadding,
            ) {
                item(key = "header") {
                    GlassCard(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(width = 86.dp, height = 118.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (showPic.isNotBlank()) {
                                        AsyncImage(
                                            model = showPic,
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
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        showTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (meta.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            meta,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (showActor.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "主演: $showActor",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        if (activeCount > 0) "已下载 $doneCount 集 · 下载中 $activeCount 项"
                                        else "已下载 $doneCount 集",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (progress != null) {
                                        Spacer(Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(50)),
                                        )
                                    }
                                }
                            }
                            if (showBlurb.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    showBlurb,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                item(key = "listTitle") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "剧集",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "${items.size} 集",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        if (!online) {
                            Text(
                                "离线 · 仅已下载可看",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else if (loading) {
                            Text(
                                "正在刷新剧集…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                val rows = items.chunked(4)
                items(rows.size) { rowIdx ->
                    val row = rows[rowIdx]
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { item ->
                            Box(Modifier.weight(1f)) {
                                DownloadEpisodeCell(
                                    item = item,
                                    online = online,
                                    canDownload = online && onlineSource != null && item.episode != null,
                                    onClick = {
                                        val rec = item.record
                                        when {
                                            rec == null -> {
                                                val src = onlineSource
                                                val ep = item.episode
                                                if (online && src != null && ep != null) {
                                                    com.zysher.ztv.ui.util.Haptics.tap()
                                                    val newRec = buildDownloadRecordFromSource(
                                                        vodId = vodId,
                                                        title = showTitle,
                                                        pic = showPic,
                                                        year = showYear,
                                                        area = showArea,
                                                        remarks = showRemarks,
                                                        actor = showActor,
                                                        director = detail?.director ?: cached?.director.orEmpty(),
                                                        blurb = showBlurb,
                                                        source = src,
                                                        sourceIndex = sourceIndex,
                                                        epIndex = item.index,
                                                        ep = ep,
                                                    )
                                                    DownloadStore.cacheVod(
                                                        DownloadStore.CachedVod(
                                                            vodId = vodId,
                                                            name = showTitle,
                                                            pic = showPic,
                                                            year = showYear,
                                                            area = showArea,
                                                            remarks = showRemarks,
                                                            actor = showActor,
                                                            director = detail?.director ?: cached?.director.orEmpty(),
                                                            blurb = showBlurb,
                                                            sourceIndex = sourceIndex,
                                                            sourceCode = src.code,
                                                            sourceName = src.name,
                                                            episodes = onlineSource.episodes.map { e -> e.name },
                                                        )
                                                    )
                                                    val ok = DownloadStore.enqueue(newRec)
                                                    if (ok) {
                                                        DownloadService.start(context)
                                                        Toast.makeText(context, "已加入下载", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, "该集已在下载列表中", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                            rec.status == DownloadStore.Status.DONE -> {
                                                com.zysher.ztv.ui.util.Haptics.tap()
                                                rec.localUri?.let { playLocal(context, it) }
                                            }
                                            else -> {
                                                com.zysher.ztv.ui.util.Haptics.tap()
                                                actionRecord = rec
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        val rec = item.record
                                        if (rec != null) {
                                            com.zysher.ztv.ui.util.Haptics.tick()
                                            actionRecord = rec
                                        }
                                    },
                                )
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    DownloadRecordDialog(
        rec = actionRecord,
        onDismiss = { actionRecord = null },
    )

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("删除整部剧", style = MaterialTheme.typography.titleMedium) },
            text = { Text("确定删除《$showTitle》的全部 ${groupRecords.size} 个下载记录及本地文件吗？") },
            confirmButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tick()
                    groupRecords.forEach { DownloadStore.removeAndCleanup(it.id) }
                    if (vodId > 0) DownloadStore.removeCachedVod(vodId)
                    confirmDeleteAll = false
                    onBack()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tap()
                    confirmDeleteAll = false
                }) { Text("取消") }
            },
        )
    }
}

private fun pickRecord(
    records: List<DownloadStore.Record>,
    index: Int,
    name: String,
    allowNameFallback: Boolean = true,
): DownloadStore.Record? {
    if (records.isEmpty()) return null
    val exact = records.filter { it.episodeIndex == index && (it.episodeName == name || name.isBlank()) }
    if (exact.isNotEmpty()) return exact.maxByOrNull { it.ts }
    if (allowNameFallback && name.isNotBlank()) {
        val byName = records.filter { it.episodeName == name }
        if (byName.isNotEmpty()) return byName.maxByOrNull { it.ts }
    }
    return records.filter { it.episodeIndex == index }.maxByOrNull { it.ts }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadEpisodeCell(
    item: DownloadEpisodeItem,
    online: Boolean,
    canDownload: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val rec = item.record
    val done = rec?.status == DownloadStore.Status.DONE
    val failed = rec?.status == DownloadStore.Status.FAILED
    val running = rec?.status == DownloadStore.Status.RUNNING
    val queued = rec?.status == DownloadStore.Status.QUEUED
    // 断网时只有已下载剧集亮起可点；联网时全显示可点
    val enabled = online || done
    val bg = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        done -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
    }
    val fg = if (enabled) MaterialTheme.colorScheme.onSurface
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val progress = if (running && rec != null && rec.total > 0) {
        (rec.done.toFloat() / rec.total.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        Modifier
            .fillMaxWidth()
            .height(44.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .combinedClickable(
                    enabled = enabled,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                item.name.ifBlank { "第${item.index + 1}集" },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (done) FontWeight.Bold else FontWeight.Normal,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        if (rec != null) {
            DownloadProgressBorder(
                progress = progress,
                modifier = Modifier.matchParentSize(),
                visible = running || queued,
                queued = queued,
                color = DownloadMarqueeRed,
                cornerRadius = 10.dp,
            )
        }
        if (done) {
            DownloadStatusDot(
                color = Color(0xFF22C55E),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                size = 8.dp,
            )
        } else if (failed) {
            DownloadStatusDot(
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                size = 8.dp,
            )
        }
    }
}

private fun playLocal(context: android.content.Context, uriStr: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(uriStr), "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }
}
