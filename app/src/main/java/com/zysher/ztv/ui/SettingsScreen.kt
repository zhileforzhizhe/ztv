package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableFloatStateOf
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
import com.zysher.ztv.ui.util.monetBarSolid
import com.zysher.ztv.ui.util.LocalImmersiveStatusHeight
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.monetWaveColor
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import kotlin.math.roundToInt
import com.zysher.ztv.ui.util.GlassCard
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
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
    // v5.4.2 修复: 本页自建 backdrop——渐变+内容喂给它(下方 layerBackdrop);
    // 不能用 MainApp 全局 backdrop(玻璃层在其内容层内
    // → RenderEffect 自引用 → RenderThread 爆栈闪退)
    val backdrop = rememberBlurBackdrop(LocalEnableBlur.current)
    // v5.0.3: 扭曲波过渡 —— 「应用信息」入口进详情页波浪过场
    val wave = LocalWaveTransition.current
    val waveScope = rememberCoroutineScope()
    val waveDark = isInDarkTheme()
    // v5.0.4: 波过场主题色取莫奈背景色(无取色回退主题主色)——过场与页面背景同源
    val waveBase = monetWaveColor(MiuixTheme.colorScheme.primary)
    val wavePalette = remember(waveDark, waveBase) {
        WavePalette.from(waveBase, waveDark)
    }
    fun openAbout() {
        // v5.4.8: 按钮震感统一清脆（原 heavy 档取消）
        com.zysher.ztv.ui.util.Haptics.tap()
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
    var showSkipIntroDialog by remember { mutableStateOf(false) }
    var showSkipOutroDialog by remember { mutableStateOf(false) }
    // v5.0.2 手动选线路: 读当前活线(容灾切换后可能与手动选择不同, 如实展示)
    var showLineDialog by remember { mutableStateOf(false) }
    var lineSel by remember { mutableStateOf(com.zysher.ztv.net.Protocol.currentLine()) }

    Box(Modifier.fillMaxSize()) {
        // v5.4.4: 渐变移回最外层全屏（含顶栏/状态栏区域）——颜色统一
        Box(Modifier.matchParentSize().monetGradient())
        Scaffold(
            containerColor = Color.Transparent,
            // v5.4.23: 顶栏只留沉浸状态栏占位——去掉旧的 TopFadeExtra+10dp,
            // 与分类/榜单页内容起点(statusH)对齐, 不再多留一截空白
            topBar = {
                Spacer(Modifier.height(LocalImmersiveStatusHeight.current))
            },
            popupHost = { },
        ) { innerPadding ->
        // 内容整体喂给本页 backdrop——顶栏玻璃取样真实内容;
        // topBar 在此范围外, 无自引用
        Box(
            Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
        ) {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .padding(horizontal = 12.dp),
                contentPadding = innerPadding,
            ) {
            item {
                Spacer(Modifier.height(12.dp))

                // ---- 界面 ----
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "主题设置",
                        summary = themeSummary,
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            navigator.push(Route.ColorPalette)
                        },
                    )
                    // v5.1.0: 莫奈背景渐变总开关（播放页 MonetBackdrop 独立实现，不受影响）
                    val monetBg by ZtvPrefs.monetBgFlow.collectAsState()
                    SwitchPreference(
                        title = "莫奈背景渐变",
                        summary = "页面背景跟随封面取色渐变，换色 3.5s 无感过渡；关闭后回纯色背景（播放页不受影响）",
                        checked = monetBg,
                        onCheckedChange = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            ZtvPrefs.setMonetBg(it)
                        },
                    )
                    // v5.4.2: 震动反馈主开关（默认开；关 = 所有交互震感静音）
                    val hapticsOn by ZtvPrefs.hapticsEnabledFlow.collectAsState()
                    SwitchPreference(
                        title = "震动反馈",
                        summary = "所有交互的触感震动（点按/拨动/重按分级震感）",
                        checked = hapticsOn,
                        onCheckedChange = {
                            ZtvPrefs.setHapticsEnabled(it)
                            com.zysher.ztv.ui.util.Haptics.enabled = it
                            if (it) com.zysher.ztv.ui.util.Haptics.tick()
                        },
                    )
                }

                // ---- 播放 ----
                GlassCard(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "播放历史",
                        summary = if (history.isEmpty()) "暂无记录"
                        else "${history.size} 部 · 支持断点续播",
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            navigator.push(Route.History)
                        },
                    )
                    // v5.1.0: 播放失败自动换源（默认开）
                    val autoSwitch by ZtvPrefs.autoSwitchSourceFlow.collectAsState()
                    SwitchPreference(
                        title = "自动切换线路",
                        summary = "播放失败时自动尝试其他线路；手动选择的线路失败会先询问；关闭后不做任何干预",
                        checked = autoSwitch,
                        onCheckedChange = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            ZtvPrefs.setAutoSwitchSource(it)
                        },
                    )
                    // v5.2.0: 线路名中文化（TX→腾讯/QY→爱奇艺，识别不出保留原名）
                    val sourceNamesZh by ZtvPrefs.sourceNamesFlow.collectAsState()
                    SwitchPreference(
                        title = "线路中文名",
                        summary = "只翻译服务端下发的已知缩写/别名（TX→腾讯、QY→爱奇艺）；原名是「线路一」这类泛称保持原样，重名线路自动加序号",
                        checked = sourceNamesZh,
                        onCheckedChange = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            ZtvPrefs.setSourceNames(it)
                        },
                    )
                    // v5.4.24: 线路拟合（切换线路保持当前观看集数）
                    val lineAlign by ZtvPrefs.lineAlignFlow.collectAsState()
                    SwitchPreference(
                        title = "线路拟合",
                        summary = "切换线路时按集名/集号对齐当前观看的集数，不跳回第 1 集；关闭后切线路从第 1 集播放",
                        checked = lineAlign,
                        onCheckedChange = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            ZtvPrefs.setLineAlign(it)
                        },
                    )
                    // v5.4.26: 视频高度（竖屏播放画面上下位置，默认 28dp 同旧版）
                    val videoTopOffset by ZtvPrefs.videoTopOffsetFlow.collectAsState()
                    var videoOffsetSlider by remember(videoTopOffset) {
                        mutableFloatStateOf(videoTopOffset.toFloat())
                    }
                    ArrowPreference(
                        title = "视频高度",
                        summary = "调节竖屏播放画面上下位置：往左更贴状态栏，往右更靠屏幕中间（默认 28dp）",
                        endActions = {
                            Text(
                                text = "${videoOffsetSlider.roundToInt()}dp",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                        },
                        bottomAction = {
                            Slider(
                                value = videoOffsetSlider,
                                onValueChange = { videoOffsetSlider = it },
                                onValueChangeFinished = {
                                    ZtvPrefs.setVideoTopOffset(videoOffsetSlider.roundToInt())
                                },
                                valueRange = 0f..220f,
                                showKeyPoints = true,
                                keyPoints = listOf(0f, 28f, 80f, 140f, 220f),
                                magnetThreshold = 4f,
                                hapticEffect = SliderDefaults.SliderHapticEffect.Step,
                            )
                        },
                    )
                    // v5.4.27: 跳过开头/结尾（可调时长 + 预设，持久化）
                    val skipOn by ZtvPrefs.skipIntroOutroFlow.collectAsState()
                    val skipIntroSec by ZtvPrefs.skipIntroSecFlow.collectAsState()
                    val skipOutroSec by ZtvPrefs.skipOutroSecFlow.collectAsState()
                    SwitchPreference(
                        title = "跳过开头和结尾",
                        summary = "播放时在片头/片尾显示「跳过」按钮：跳过开头直接到片头结束处，跳过结尾切下一集",
                        checked = skipOn,
                        onCheckedChange = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            ZtvPrefs.setSkipIntroOutro(it)
                        },
                    )
                    val skipPreset = when {
                        !skipOn -> "off"
                        skipIntroSec == 15 && skipOutroSec == 15 -> "short"
                        skipIntroSec == 30 && skipOutroSec == 30 -> "standard"
                        skipIntroSec == 60 && skipOutroSec == 45 -> "long"
                        else -> "custom"
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 2.dp, bottom = 8.dp),
                    ) {
                        Text(
                            "时长预设",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (skipPreset == "custom") "当前为自定义时长 · 可在下方单独修改"
                            else "选一套常用片头/片尾时长，也可在下方自定义",
                            style = MaterialTheme.typography.bodySmall,
                            color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                Triple("off", "关闭", 0 to 0),
                                Triple("short", "短", 15 to 15),
                                Triple("standard", "标准", 30 to 30),
                                Triple("long", "长", 60 to 45),
                            ).forEach { (id, label, values) ->
                                FilterChip(
                                    selected = skipPreset == id,
                                    onClick = {
                                        com.zysher.ztv.ui.util.Haptics.tap()
                                        if (values.first == 0) {
                                            ZtvPrefs.setSkipIntroOutro(false)
                                        } else {
                                            ZtvPrefs.setSkipIntroOutro(true)
                                            ZtvPrefs.setSkipIntroSec(values.first)
                                            ZtvPrefs.setSkipOutroSec(values.second)
                                        }
                                    },
                                    label = { Text(label) },
                                    colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    ArrowPreference(
                        title = "片头时长",
                        summary = "跳过开头跳到第 ${skipIntroSec} 秒 · 点击修改（1-300）",
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            showSkipIntroDialog = true
                        },
                    )
                    ArrowPreference(
                        title = "片尾时长",
                        summary = "剩余 ${skipOutroSec} 秒时显示跳过结尾 · 点击修改（1-300）",
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            showSkipOutroDialog = true
                        },
                    )
                    // v5.4.29: 长按快进倍速（默认 2x，可调 1.5x-4x）
                    val boostSpeed by ZtvPrefs.longPressBoostSpeedFlow.collectAsState()
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 14.dp, bottom = 6.dp),
                    ) {
                        Text(
                            "长按快进倍数",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "长按画面时的倍速快进倍数（默认 2x）；倍速过高部分机型可能卡顿",
                            style = MaterialTheme.typography.bodySmall,
                            color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1.5f, 2f, 3f, 4f).forEach { opt ->
                                FilterChip(
                                    selected = kotlin.math.abs(boostSpeed - opt) < 0.01f,
                                    onClick = {
                                        com.zysher.ztv.ui.util.Haptics.tap()
                                        ZtvPrefs.setLongPressBoostSpeed(opt)
                                    },
                                    label = {
                                        Text(
                                            if (opt % 1f == 0f) "${opt.toInt()}x"
                                            else "${opt}x",
                                        )
                                    },
                                    colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    // v5.4.9: 粒子特效总开关（播放条拖动粒子 + 进播放页过渡粒子）
                    val particleFxOn by ZtvPrefs.particleFxFlow.collectAsState()
                    SwitchPreference(
                        title = "粒子特效",
                        summary = "播放条拖动粒子与进入播放页的过渡粒子；关闭后全部停用",
                        checked = particleFxOn,
                        onCheckedChange = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            ZtvPrefs.setParticleFx(it)
                        },
                    )
                    ArrowPreference(
                        title = "声音设置",
                        summary = "声道偏好 · 音效增强 · 播放器音量 · 静音",
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            navigator.push(Route.Audio)
                        },
                    )
                    ArrowPreference(
                        title = "搜索历史",
                        summary = "${search.history.size} 条记录 · 支持单条删除",
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            navigator.push(Route.SearchHistory)
                        },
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

                // ---- 关于 (v5.0.4: 相关信息全部收进应用信息页, 这里只留一个入口) ----
                GlassCard(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "应用信息",
                        summary = "ZTV v" + com.zysher.ztv.BuildConfig.VERSION_NAME,
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            openAbout()
                        },
                    )
                }

                // ---- 网络 (v5.0.2: 手动选线路, 自动容灾保留) ----
                GlassCard(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "线路选择",
                        summary = "当前使用线路 ${lineSel + 1} · " +
                            com.zysher.ztv.net.Protocol.lineLabel(lineSel),
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            showLineDialog = true
                        },
                    )
                }

                // ---- 下载 ----
                GlassCard(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "下载管理",
                        summary = dlSummary,
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            navigator.push(Route.Downloads)
                        },
                    )
                    ArrowPreference(
                        title = "下载线程数",
                        summary = "同时下载 $threads 个分片 · 点击输入（1-64）",
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            threadInput = threads.toString()
                            showThreadDialog = true
                        },
                    )
                }

                Spacer(Modifier.height(24.dp + bottomInnerPadding))
            }
            }
        }
        }
    }

    // v5.4.27: 片头/片尾时长输入（1-300 秒）
    if (showSkipIntroDialog) {
        SkipSecondsDialog(
            title = "片头时长",
            initial = ZtvPrefs.skipIntroSecFlow.value,
            onConfirm = {
                ZtvPrefs.setSkipIntroSec(it)
                ZtvPrefs.setSkipIntroOutro(true)
                showSkipIntroDialog = false
            },
            onDismiss = { showSkipIntroDialog = false },
        )
    }
    if (showSkipOutroDialog) {
        SkipSecondsDialog(
            title = "片尾时长",
            initial = ZtvPrefs.skipOutroSecFlow.value,
            onConfirm = {
                ZtvPrefs.setSkipOutroSec(it)
                ZtvPrefs.setSkipIntroOutro(true)
                showSkipOutroDialog = false
            },
            onDismiss = { showSkipOutroDialog = false },
        )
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
                        if (n in 1..64) {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            ZtvPrefs.setDownloadThreads(n)
                        }
                        showThreadDialog = false
                    },
                    enabled = valid,
                ) { Text("确定") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tick()
                    showThreadDialog = false
                }) {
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

/** v5.4.27: 跳过时长输入对话框（1-300 秒） */
@Composable
private fun SkipSecondsDialog(
    title: String,
    initial: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf(initial.toString()) }
    val valid = Regex("^[1-9][0-9]{0,2}$").matches(input.trim()) &&
        input.trim().toInt() in 1..300
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                Text(
                    "单位：秒（1-300）。修改后立即生效并自动开启跳过开关。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = input,
                    onValueChange = { v ->
                        if (Regex("^[0-9]{0,3}$").matches(v)) input = v
                    },
                    singleLine = true,
                    isError = input.isNotBlank() && !valid,
                    supportingText = {
                        if (input.isNotBlank() && !valid) {
                            Text("请输入 1-300 之间的整数", color = MaterialTheme.colorScheme.error)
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
                    val n = input.trim().toIntOrNull() ?: return@TextButton
                    if (n in 1..300) {
                        com.zysher.ztv.ui.util.Haptics.tick()
                        onConfirm(n)
                    }
                },
                enabled = valid,
            ) { Text("确定") }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = {
                com.zysher.ztv.ui.util.Haptics.tick()
                onDismiss()
            }) {
                Text("取消")
            }
        },
    )
}
