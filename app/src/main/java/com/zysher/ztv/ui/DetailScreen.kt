package com.zysher.ztv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.VodDetail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(vm: AppViewModel, onBack: () -> Unit) {
    val ui by vm.detail.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        TopAppBar(
            title = {
                Text(
                    ui.detail?.name ?: "详情",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                }
            },
        )
        when {
            ui.loading -> LoadingBox()
            ui.error != null -> ErrorBox(ui.error ?: "") { vm.loadDetail(ui.vodId) }
            ui.detail != null -> DetailContent(vm, ui.detail!!, ui.selectedSource)
            else -> EmptyBox("加载中…")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailContent(vm: AppViewModel, d: VodDetail, selectedSource: Int) {
    var expanded by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // ---- 头部: 海报 + 信息 ----
        item {
            Row(Modifier.padding(16.dp)) {
                AsyncImage(
                    model = d.pic,
                    contentDescription = d.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(110.dp)
                        .aspectRatio(0.72f)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Column(
                    Modifier
                        .padding(start = 14.dp)
                        .align(Alignment.Top),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        d.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (d.remarks.isNotBlank()) {
                        Text(d.remarks, color = MaterialTheme.colorScheme.primary)
                    }
                    val meta = listOfNotNull(
                        d.year.takeIf { it.isNotBlank() },
                        d.area.takeIf { it.isNotBlank() },
                        d.lang.takeIf { it.isNotBlank() },
                        d.klass.takeIf { it.isNotBlank() },
                    ).joinToString(" / ")
                    if (meta.isNotBlank()) {
                        Text(meta, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (d.director.isNotBlank()) {
                        Text("导演: ${d.director}", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    if (d.actor.isNotBlank()) {
                        Text("演员: ${d.actor}", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // ---- 简介 ----
        if (d.content.isNotBlank()) {
            item {
                val text = if (expanded) d.content else {
                    if (d.content.length > 80) d.content.take(80) + "…" else d.content
                }
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp),
                )
                Text(
                    if (expanded) "收起" else "展开",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 4.dp)
                        .clickable { expanded = !expanded },
                )
            }
        }

        // ---- 播放源切换 ----
        if (d.sources.size > 1) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(d.sources.size) { i ->
                        FilterChip(
                            selected = i == selectedSource,
                            onClick = { vm.selectSource(i) },
                            label = { Text(d.sources[i].name.ifBlank { "源${i + 1}" }) },
                        )
                    }
                }
            }
        }

        // ---- 分集 ----
        item {
            val src = d.sources.getOrNull(selectedSource)
            if (src == null || src.episodes.isEmpty()) {
                EmptyBox("暂无播放资源")
            } else {
                Text(
                    if (src.episodes.size == 1) "播放" else "选集 (${src.episodes.size}集)",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    src.episodes.forEachIndexed { i, ep ->
                        OutlinedButton(
                            onClick = { vm.playEpisode(selectedSource, i) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(36.dp),
                        ) {
                            Text(
                                ep.name.ifBlank { "第${i + 1}集" },
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
