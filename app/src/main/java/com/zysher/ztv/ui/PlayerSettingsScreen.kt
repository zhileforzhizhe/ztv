package com.zysher.ztv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zysher.ztv.ZtvPrefs
import com.zysher.ztv.ui.navigation.LocalNavigator
import com.zysher.ztv.ui.navigation.Route
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.GlassCard
import com.zysher.ztv.ui.util.TopImmersiveBar
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/** 秒 → "1 分 30 秒" / "30 秒"（设置摘要展示用） */
internal fun fmtSkipSec(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return when {
        m > 0 && s > 0 -> "${m} 分 ${s} 秒"
        m > 0 -> "${m} 分钟"
        else -> "${s} 秒"
    }
}

/** 设置二级页通用外壳：莫奈渐变背景 + 玻璃顶栏 + 返回 */
@Composable
private fun SettingsSubpage(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val monetOn = monetActive()
    val barTint = monetBarTint()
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
                        title = title,
                        navigationIcon = {
                            MiuixIconButton(onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                onBack()
                            }) {
                                MiuixIcon(imageVector = MiuixIcons.Back, contentDescription = "返回")
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            popupHost = { },
        ) { innerPadding ->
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
                        Spacer(Modifier.height(10.dp))
                        content()
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

/**
 * 播放器设置（设置 → 播放 → 播放器设置）：
 * 把原来摊在设置主页播放卡里的细项收进二级页——画面 / 快进与跳片 / 特效。
 */
@Composable
fun PlayerSettingsScreen(onBack: () -> Unit) {
    val navigator = LocalNavigator.current
    val videoTopOffset by ZtvPrefs.videoTopOffsetFlow.collectAsState()
    var videoOffsetSlider by remember(videoTopOffset) {
        mutableFloatStateOf(videoTopOffset.toFloat())
    }
    val boostSpeed by ZtvPrefs.longPressBoostSpeedFlow.collectAsState()
    val skipOn by ZtvPrefs.skipIntroOutroFlow.collectAsState()
    val skipIntroSec by ZtvPrefs.skipIntroSecFlow.collectAsState()
    val skipOutroSec by ZtvPrefs.skipOutroSecFlow.collectAsState()
    val particleFxOn by ZtvPrefs.particleFxFlow.collectAsState()
    val skipSummary = if (!skipOn) "已关闭"
        else "已开启 · 片头 ${fmtSkipSec(skipIntroSec)} / 片尾 ${fmtSkipSec(skipOutroSec)}"

    SettingsSubpage(title = "播放器设置", onBack = onBack) {
        // ---- 画面 ----
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            val videoOffsetSliderState = videoOffsetSlider
            ArrowPreference(
                title = "视频高度",
                summary = "调节竖屏播放画面上下位置：往左更贴状态栏，往右更靠屏幕中间（默认 28dp）",
                endActions = {
                    Text(
                        text = "${videoOffsetSliderState.roundToInt()}dp",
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
        }

        // ---- 快进与跳片 ----
        GlassCard(
            modifier = Modifier
                .padding(top = 12.dp)
                .fillMaxWidth(),
        ) {
            // 长按快进倍数（默认 3x，可调 1.5x-4x）
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 6.dp),
            ) {
                Text(
                    "长按快进倍数",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "长按画面时的倍速快进倍数（默认 3x）；倍速过高部分机型可能卡顿",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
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
            ArrowPreference(
                title = "跳过开头和结尾",
                summary = skipSummary,
                onClick = {
                    com.zysher.ztv.ui.util.Haptics.tap()
                    navigator.push(Route.SkipIntroOutro)
                },
            )
        }

        // ---- 特效 ----
        GlassCard(
            modifier = Modifier
                .padding(top = 12.dp)
                .fillMaxWidth(),
        ) {
            SwitchPreference(
                title = "粒子特效",
                summary = "播放条拖动粒子与进入播放页的过渡粒子；关闭后全部停用",
                checked = particleFxOn,
                onCheckedChange = {
                    com.zysher.ztv.ui.util.Haptics.tick()
                    ZtvPrefs.setParticleFx(it)
                },
            )
        }
    }
}

/**
 * 跳过片头片尾（播放器设置二级页）：
 * 开关 + 常用电视剧预设（片头 1.5/2 分钟、片尾 2.5 分钟）+ 自定义秒数（1-300，持久化）。
 */
@Composable
fun SkipIntroOutroScreen(onBack: () -> Unit) {
    val skipOn by ZtvPrefs.skipIntroOutroFlow.collectAsState()
    val skipIntroSec by ZtvPrefs.skipIntroSecFlow.collectAsState()
    val skipOutroSec by ZtvPrefs.skipOutroSecFlow.collectAsState()
    var showSkipIntroDialog by remember { mutableStateOf(false) }
    var showSkipOutroDialog by remember { mutableStateOf(false) }

    val skipPreset = when {
        !skipOn -> "off"
        skipIntroSec == 15 && skipOutroSec == 15 -> "short"
        skipIntroSec == 30 && skipOutroSec == 30 -> "standard"
        skipIntroSec == 90 && skipOutroSec == 150 -> "tv15"
        skipIntroSec == 120 && skipOutroSec == 150 -> "tv20"
        else -> "custom"
    }

    SettingsSubpage(title = "跳过片头片尾", onBack = onBack) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            SwitchPreference(
                title = "跳过开头和结尾",
                summary = "播放时在片头/片尾显示「跳过」按钮：跳过开头直接到片头结束处，跳过结尾切下一集",
                checked = skipOn,
                onCheckedChange = {
                    com.zysher.ztv.ui.util.Haptics.tick()
                    ZtvPrefs.setSkipIntroOutro(it)
                },
            )

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 2.dp, bottom = 10.dp),
            ) {
                Text(
                    "时长预设",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (skipPreset == "custom") "当前为自定义时长 · 可在下方单独修改"
                    else "电视剧常见：片头 1.5 或 2 分钟、片尾 2.5 分钟；也可在下方自定义",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("off", "关闭", 0 to 0),
                        Triple("short", "短 15秒", 15 to 15),
                        Triple("standard", "标准 30秒", 30 to 30),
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
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("tv15", "电视剧 1.5 / 2.5 分", 90 to 150),
                        Triple("tv20", "电视剧 2 / 2.5 分", 120 to 150),
                    ).forEach { (id, label, values) ->
                        FilterChip(
                            selected = skipPreset == id,
                            onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                ZtvPrefs.setSkipIntroOutro(true)
                                ZtvPrefs.setSkipIntroSec(values.first)
                                ZtvPrefs.setSkipOutroSec(values.second)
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
        }
    }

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
}

/** 跳过时长输入对话框（1-300 秒） */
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
            TextButton(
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
            TextButton(onClick = {
                com.zysher.ztv.ui.util.Haptics.tick()
                onDismiss()
            }) {
                Text("取消")
            }
        },
    )
}