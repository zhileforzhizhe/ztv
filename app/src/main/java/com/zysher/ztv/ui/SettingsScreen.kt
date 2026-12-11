package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.ZtvPrefs
import com.zysher.ztv.download.DownloadStore
import com.zysher.ztv.ui.fx.LocalWaveTransition
import com.zysher.ztv.ui.fx.WavePalette
import com.zysher.ztv.ui.navigation.LocalNavigator
import com.zysher.ztv.ui.navigation.Route
import com.zysher.ztv.ui.theme.ColorMode
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.theme.isInDarkTheme
import com.zysher.ztv.ui.util.BlurredBar
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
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
    // v5.0.3: 全页莫奈渐变背景 + 顶栏跟随背景着色
    val monetOn = monetActive()
    val barTint = monetBarTint()
    val barColor = when {
        backdrop != null -> Color.Transparent
        monetOn -> barTint
        else -> MiuixTheme.colorScheme.surface
    }
    // v5.0.3: 扭曲波过渡 —— 「当前版本/包名」点进应用信息页(dsh-go 同款波浪过场)
    val wave = LocalWaveTransition.current
    val waveScope = rememberCoroutineScope()
    val waveDark = isInDarkTheme()
    val wavePrimary = MiuixTheme.colorScheme.primary
    val wavePalette = remember(waveDark, wavePrimary) {
        WavePalette.from(wavePrimary, waveDark)
    }
    fun openAbout() {
        val activity = context as? android.app.Activity
        if (activity != null) {
            waveScope.launch { wave.enter(activity, wavePalette) { navigator.push(Route.About) } }
        } else {
            navigator.push(Route.About)
        }
    }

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
    val flowSpeed by ZtvPrefs.monetFlowSpeedFlow.collectAsState()
    var showThreadDialog by remember { mutableStateOf(false) }
    var threadInput by remember { mutableStateOf("16") }
    // v5.0.2 手动选线路: 读当前活线(容灾切换后可能与手动选择不同, 如实展示)
    var showLineDialog by remember { mutableStateOf(false) }
    var lineSel by remember { mutableStateOf(com.zysher.ztv.net.Protocol.currentLine()) }

    Scaffold(
        topBar = {
            BlurredBar(backdrop, tint = if (monetOn) barTint else null) {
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
                .fillMaxSize()
                .monetGradient()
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
                    // 首页轮播图高斯模糊强度(v5.0.3): 0-30dp 滑杆实时调, 0=关闭, 默认 8
                    val heroBlur by ZtvPrefs.heroBlurFlow.collectAsState()
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 4.dp, bottom = 2.dp),
                    ) {
                        Text(
                            "轮播图模糊",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "首页轮播封面的毛玻璃效果（0 为关闭）",
                            style = MaterialTheme.typography.bodySmall,
                            color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                        androidx.compose.material3.Slider(
                            value = heroBlur,
                            onValueChange = { ZtvPrefs.setHeroBlur(it) },
                            valueRange = 0f..30f,
                        )
                    }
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
                        title = "声音设置",
                        summary = "声道偏好 · 播放器音量 · 静音",
                        onClick = { navigator.push(Route.Audio) },
                    )
                    ArrowPreference(
                        title = "搜索历史",
                        summary = "${search.history.size} 条记录 · 支持单条删除",
                        onClick = { navigator.push(Route.SearchHistory) },
                    )
                    // 详情背景飘动速度: 低/中/高三档(飘动常开, 默认中)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 14.dp, bottom = 6.dp),
                    ) {
                        Text(
                            "详情背景飘动速度",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "莫奈取色背景的颜色流动快慢（背景取色常开）",
                            style = MaterialTheme.typography.bodySmall,
                            color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("低", "中", "高").forEachIndexed { i, label ->
                                FilterChip(
                                    selected = flowSpeed == i,
                                    onClick = {
                                        com.zysher.ztv.ui.util.Haptics.tap()
                                        ZtvPrefs.setMonetFlowSpeed(i)
                                    },
                                    label = { Text(label) },
                                    colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                )
                            }
                        }
                    }
                }

                // ---- 关于 (v5.0.2: 只保留个人站, 不透露任何项目信息) ----
                Card(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "当前版本",
                        summary = "v" + com.zysher.ztv.BuildConfig.VERSION_NAME,
                        onClick = { openAbout() },
                    )
                    ArrowPreference(
                        title = "个人主页",
                        summary = "zhileforzhizhe.github.io",
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse("https://zhileforzhizhe.github.io"),
                                    ),
                                )
                            }
                        },
                    )
                    ArrowPreference(
                        title = "包名",
                        summary = context.packageName,
                        onClick = { openAbout() },
                    )
                }

                // ---- 网络 (v5.0.2: 手动选线路, 自动容灾保留) ----
                Card(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "线路选择",
                        summary = "当前使用线路 ${lineSel + 1} · " +
                            com.zysher.ztv.net.Protocol.lineLabel(lineSel),
                        onClick = { showLineDialog = true },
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
                        summary = "同时下载 $threads 个分片 · 点击输入（1-64）",
                        onClick = {
                            threadInput = threads.toString()
                            showThreadDialog = true
                        },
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

    // 下载线程数键盘输入对话框（正则校验 1-64）
    if (showThreadDialog) {
        val valid = Regex("^[1-9][0-9]{0,1}$").matches(threadInput.trim()) &&
            threadInput.trim().toInt() in 1..64
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showThreadDialog = false },
            title = { Text("下载线程数", style = MaterialTheme.typography.titleMedium) },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text(
                        "同时下载的分片数量（1-64）。线程越多速度越快，" +
                            "但过高可能被源站限流或占用较多内存。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.material3.OutlinedTextField(
                        value = threadInput,
                        onValueChange = { v ->
                            // 只允许数字，最多 2 位（正则 ^[0-9]{0,2}$ 源头拦截）
                            if (Regex("^[0-9]{0,2}$").matches(v)) threadInput = v
                        },
                        singleLine = true,
                        isError = threadInput.isNotBlank() && !valid,
                        supportingText = {
                            if (threadInput.isNotBlank() && !valid) {
                                Text("请输入 1-64 之间的整数", color = MaterialTheme.colorScheme.error)
                            }
                        },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                        ),
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        val n = threadInput.trim().toIntOrNull() ?: return@TextButton
                        if (n in 1..64) ZtvPrefs.setDownloadThreads(n)
                        showThreadDialog = false
                    },
                    enabled = valid,
                ) { Text("确定") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showThreadDialog = false }) {
                    Text("取消")
                }
            },
        )
    }

    // 线路选择对话框（v5.0.2: 三选一, 点选即切换并关闭）
    if (showLineDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showLineDialog = false },
            title = { Text("线路选择", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column {
                    (0 until com.zysher.ztv.net.Protocol.lineCount()).forEach { i ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    com.zysher.ztv.net.Protocol.selectLine(i)
                                    lineSel = i
                                    showLineDialog = false
                                }
                                .padding(vertical = 10.dp),
                        ) {
                            RadioButton(selected = i == lineSel, onClick = null)
                            Column {
                                Text("线路 ${i + 1}", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    com.zysher.ztv.net.Protocol.lineLabel(i),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "选择后立即生效。线路故障时仍会自动切换到可用线路，恢复后切回。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {},
        )
    }
}
