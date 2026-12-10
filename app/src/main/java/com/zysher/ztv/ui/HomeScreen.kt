package com.zysher.ztv.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.VideoItem
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.glass.GlassTopAppBar

/** 首页 — KSU HomePagerMiuix 结构: Scaffold + GlassTopAppBar + LazyColumn */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel, onOpenDetail: (VideoItem) -> Unit) {
    val home by vm.home.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()

    Scaffold(
        topBar = {
            GlassTopAppBar(
                title = "ZTV",
                backdrop = null,
                scrollBehavior = scrollBehavior,
            )
        },
        popupHost = { },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = home.refreshing,
            onRefresh = { vm.refreshHome(pull = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                home.loading -> {
                    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
                        ShimmerSection()
                        Spacer(Modifier.height(18.dp))
                        ShimmerSection()
                    }
                }
                home.error != null && home.sections.isEmpty() ->
                    ErrorBox(home.error ?: "") { vm.refreshHome() }
                else -> LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = innerPadding,
                ) {
                    if (home.sections.isEmpty()) {
                        item { EmptyBox("暂无推荐内容") }
                    }
                    for (s in home.sections) {
                        item(key = "sec_${s.id}_${s.name}") {
                            SectionRow(s.name, s.vlist, onOpenDetail)
                        }
                    }
                    // 底部留出玻璃导航栏空间
                    item { Spacer(Modifier.height(128.dp)) }
                }
            }
        }
    }
}
