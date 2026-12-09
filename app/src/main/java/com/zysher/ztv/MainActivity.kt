package com.zysher.ztv

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.ui.CategoryScreen
import com.zysher.ztv.ui.DetailScreen
import com.zysher.ztv.ui.HomeScreen
import com.zysher.ztv.ui.PlayerScreen
import com.zysher.ztv.ui.RankScreen
import com.zysher.ztv.ui.SearchScreen
import com.zysher.ztv.ui.SettingsScreen
import com.zysher.ztv.ui.theme.ZtvTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZtvTheme {
                ZtvApp()
            }
        }
    }
}

private data class Tab(val label: String, val icon: @Composable () -> Unit)

@Composable
fun ZtvApp() {
    val vm: AppViewModel = viewModel()
    val session by vm.session.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(0) }
    var openDetail by remember { mutableStateOf<VideoItem?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    val tabs = listOf(
        Tab("首页") { Icon(Icons.Filled.Home, contentDescription = null) },
        Tab("分类") { Icon(Icons.Filled.List, contentDescription = null) },
        Tab("搜索") { Icon(Icons.Filled.Search, contentDescription = null) },
        Tab("榜单") { Icon(Icons.Filled.Star, contentDescription = null) },
    )

    val openVod: (VideoItem) -> Unit = { v ->
        vm.loadDetail(v.id)
        openDetail = v
    }

    // 返回键: 详情 → 关详情 (播放器层在下面单独注册, 优先级更高)
    BackHandler(enabled = openDetail != null && session == null) {
        openDetail = null
    }
    BackHandler(enabled = session != null) {
        vm.closeSession()
    }
    BackHandler(enabled = showSettings && session == null && openDetail == null) {
        showSettings = false
    }

    // 主内容 + 全屏覆盖层 (详情/播放器/设置盖在 Scaffold 之上, 隐藏底部导航)
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = {
                                tab = i
                                openDetail = null
                            },
                            icon = t.icon,
                            label = { Text(t.label) },
                        )
                    }
                }
            },
        ) { padding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                when (tab) {
                    0 -> HomeScreen(vm, openVod, onOpenSettings = { showSettings = true })
                    1 -> CategoryScreen(vm, openVod)
                    2 -> SearchScreen(vm, openVod)
                    else -> RankScreen(vm, openVod)
                }
            }
        }

        if (showSettings && session == null && openDetail == null) {
            SettingsScreen(vm, onBack = { showSettings = false })
        }

        if (openDetail != null && session == null) {
            DetailScreen(vm, onBack = { openDetail = null })
        }

        if (session != null) {
            PlayerScreen(vm, onClose = vm::closeSession)
        }
    }
}
