package com.zysher.ztv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults.pinnedScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.Section
import com.zysher.ztv.data.VideoItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel, onOpenDetail: (VideoItem) -> Unit, onOpenSettings: () -> Unit) {
    val home by vm.home.collectAsStateWithLifecycle()
    val scrollBehavior = pinnedScrollBehavior()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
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
                androidx.compose.material3.TextButton(onClick = onOpenSettings) {
                    Text(
                        "设置",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            scrollBehavior = scrollBehavior,
        )
        PullToRefreshBox(
            isRefreshing = home.refreshing,
            onRefresh = { vm.refreshHome(pull = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                home.loading -> {
                    Column(Modifier.fillMaxSize()) {
                        ShimmerSection()
                        Spacer(Modifier.height(18.dp))
                        ShimmerSection()
                    }
                }
                home.error != null && home.sections.isEmpty() ->
                    ErrorBox(home.error ?: "") { vm.refreshHome() }
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    if (home.sections.isEmpty()) {
                        item { EmptyBox("暂无推荐内容") }
                    }
                    for (s in home.sections) {
                        item(key = "sec_${s.id}_${s.name}") {
                            SectionRow(s.name, s.vlist, onOpenDetail)
                        }
                    }
                    // 底部留出悬浮玻璃导航栏空间
                    item { Spacer(Modifier.height(104.dp)) }
                }
            }
        }
    }
}
