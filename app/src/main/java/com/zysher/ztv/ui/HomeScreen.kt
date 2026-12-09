package com.zysher.ztv.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.Banner
import com.zysher.ztv.data.VideoItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel, onOpenDetail: (VideoItem) -> Unit, onOpenSettings: () -> Unit) {
    val home by vm.home.collectAsStateWithLifecycle()
    var showNotice by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    "ZTV",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            actions = {
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = "设置")
                }
                IconButton(onClick = { showNotice = true }) {
                    Icon(Icons.Filled.Info, contentDescription = "公告")
                }
            },
        )
        PullToRefreshBox(
            isRefreshing = home.refreshing,
            onRefresh = { vm.refreshHome(pull = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                home.loading -> LoadingBox()
                home.error != null && home.sections.isEmpty() ->
                    ErrorBox(home.error ?: "") { vm.refreshHome() }
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    if (home.banners.isNotEmpty()) {
                        item { BannerRow(home.banners) }
                    }
                    if (home.sections.isEmpty()) {
                        item { EmptyBox("暂无推荐内容") }
                    }
                    for (s in home.sections) {
                        item(key = "sec_${s.id}_${s.name}") {
                            SectionRow(s.name, s.vlist, onOpenDetail)
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (showNotice) {
        AlertDialog(
            onDismissRequest = { showNotice = false },
            confirmButton = { TextButton(onClick = { showNotice = false }) { Text("知道了") } },
            title = { Text(home.notice?.title ?: "公告") },
            text = {
                Text(
                    (home.notice?.content?.ifBlank { home.notice?.intro }
                        ?: home.notice?.intro ?: "暂无公告"),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
        )
    }
}

@Composable
private fun BannerRow(banners: List<Banner>) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(banners.size) { i ->
            val b = banners[i]
            Box(
                Modifier
                    .width(300.dp)
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp)),
            ) {
                AsyncImage(
                    model = b.image,
                    contentDescription = b.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .fillMaxWidth()
                            .padding(vertical = 4.dp, horizontal = 8.dp),
                    ) {
                        Text(
                            b.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = androidx.compose.ui.graphics.Color.White,
                        )
                    }
                }
            }
        }
    }
}
