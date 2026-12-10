package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.ZtvPrefs
import com.zysher.ztv.download.DownloadStore
import com.zysher.ztv.ui.navigation.LocalNavigator
import com.zysher.ztv.ui.navigation.Route
import com.zysher.ztv.ui.theme.ColorMode
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.BlurredBar
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 设置页（prelook SettingsScreen / KernelSU SettingPagerMiuix 1:1 结构）：
 * BlurredBar 顶栏 + LazyColumn(scrollEndHaptic/overScrollVertical/nestedScroll) + Card 分组。
 */
@Composable
fun SettingsScreen(vm: AppViewModel, bottomInnerPadding: Dp = 0.dp) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val search by vm.search.collectAsState()
    val themeMode by ZtvPrefs.themeModeFlow.collectAsState()
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val barColor = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface

    fun versionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    val mode = ColorMode.fromValue(themeMode)
    val themeSummary = when {
        mode.isSystem -> "跟随系统"
        mode.isDark -> "深色"
        mode.isMonet -> "动态取色"
        else -> "浅色"
    }

    val downloads by DownloadStore.records.collectAsState()
    val dlActive = downloads.count {
        it.status == DownloadStore.Status.QUEUED || it.status == DownloadStore.Status.RUNNING
    }
    val dlSummary = when {
        downloads.isEmpty() -> "查看历史下载"
        dlActive > 0 -> "下载中 $dlActive 项 · 共 ${downloads.size} 条"
        else -> "共 ${downloads.size} 条记录"
    }

    val history by com.zysher.ztv.history.WatchHistory.entries.collectAsState()
    val threads by ZtvPrefs.downloadThreadsFlow.collectAsState()

    Scaffold(
        topBar = {
            BlurredBar(backdrop) {
                TopAppBar(
                    color = barColor,
                    title = "设置",
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        popupHost = { },
    ) { innerPadding ->
        LazyColumn(
            Modifier
                .fillMaxWidth()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(horizontal = 12.dp),
            contentPadding = innerPadding,
        ) {
            item {
                Spacer(Modifier.height(12.dp))

                // ---- 界面 ----
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "主题设置",
                        summary = themeSummary,
                        onClick = { navigator.push(Route.ColorPalette) },
                    )
                }

                // ---- 播放 ----
                Card(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "播放历史",
                        summary = if (history.isEmpty()) "暂无记录"
                        else "${history.size} 部 · 支持断点续播",
                        onClick = { navigator.push(Route.History) },
                    )
                    ArrowPreference(
                        title = "清除搜索历史",
                        summary = "${search.history.size} 条记录",
                        onClick = vm::clearHistory,
                    )
                }

                // ---- 下载 ----
                Card(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "下载管理",
                        summary = dlSummary,
                        onClick = { navigator.push(Route.Downloads) },
                    )
                    ArrowPreference(
                        title = "下载线程数",
                        summary = "同时下载 $threads 个分片 · 点击调整（1-8）",
                        onClick = { ZtvPrefs.setDownloadThreads(threads % 8 + 1) },
                    )
                }

                // ---- 关于 ----
                Card(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "版本",
                        summary = versionName(),
                    )
                    ArrowPreference(
                        title = "包名",
                        summary = context.packageName,
                    )
                }

                Text(
                    "ZTV · 在线视频聚合播放。" +
                        "全部内容来自第三方公开接口，本应用不存储、不分发任何媒体资源。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 20.dp),
                )
                Spacer(Modifier.height(24.dp + bottomInnerPadding))
            }
        }
    }
}
