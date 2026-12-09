package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.VideoItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankScreen(vm: AppViewModel, onOpenDetail: (VideoItem) -> Unit) {
    val ui by vm.rank.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("榜单") })
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(ui.ranks.size) { i ->
                val r = ui.ranks[i]
                FilterChip(
                    selected = r.id == ui.selectedRank,
                    onClick = { vm.selectRank(r.id) },
                    label = { Text(r.name) },
                )
            }
        }
        Box(Modifier.fillMaxSize()) {
            when {
                ui.loading && ui.items.isEmpty() -> ShimmerGrid()
                ui.error != null && ui.items.isEmpty() -> ErrorBox(ui.error ?: "") { vm.loadRank(reset = true) }
                ui.items.isEmpty() && !ui.loading -> EmptyBox("暂无榜单内容")
                else -> VideoGrid(ui.items, onLoadMore = { vm.loadRank(reset = false) }, onClick = onOpenDetail)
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
