package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.zysher.ztv.ui.util.GlassCard
import com.zysher.ztv.ui.util.LocalImmersiveStatusHeight
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.monetWaveColor
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 设置页（v5.4.35 再分组）：
 * - 顶部：下载管理（下载设置已收进下载管理右上角）
 * - 播放：播放器设置（声音设置已并入播放器设置页）
 * - 线路：关于线路（线路选择/自动切换/线路拟合 全部收进二级页）
 * - 外观：主题设置（粒子特效/莫奈背景/飘动速度移入主题设置）+ 震动反馈
 * - 历史记录：播放历史 + 搜索历史 同一分类
 * - 关于：应用信息
 */
@Composable
fun SettingsScreen(vm: AppViewModel, bottomInnerPadding: Dp = 0.dp) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val search by vm.search.collectAsState()
    val themeMode by ZtvPrefs.themeModeFlow.collectAsState()
    val backdrop = rememberBlurBackdrop(LocalEnableBlur.current)
    val wave = LocalWaveTransition.current
    val waveScope = rememberCoroutineScope()
    val waveDark = isInDarkTheme()
    val waveBase = monetWaveColor(MiuixTheme.colorScheme.primary)
    val wavePalette = remember(waveDark, waveBase) {
        WavePalette.from(waveBase, waveDark)
    }
    fun openAbout() {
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
        downloads.isEmpty() -> "查看历史下载 · 下载设置"
        dlActive > 0 -> "下载中 $dlActive 项 · 共 ${downloads.size} 条"
        else -> "共 ${downloads.size} 条记录 · 下载设置"
    }

    val history by com.zysher.ztv.history.WatchHistory.entries.collectAsState()
    val hapticsOn by ZtvPrefs.hapticsEnabledFlow.collectAsState()
    val lineAlign by ZtvPrefs.lineAlignFlow.collectAsState()
    val autoSwitch by ZtvPrefs.autoSwitchSourceFlow.collectAsState()

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().monetGradient())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Spacer(Modifier.height(LocalImmersiveStatusHeight.current))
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
                        Spacer(Modifier.height(12.dp))

                        // ---- 下载（置顶；下载设置收进下载管理页）----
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
                        }

                        // ---- 播放器设置（含声音设置）----
                        GlassCard(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            ArrowPreference(
                                title = "播放器设置",
                                summary = "视频高度 · 长按快进 · 跳过片头片尾 · 声音设置",
                                onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    navigator.push(Route.PlayerSettings)
                                },
                            )
                        }

                        // ---- 线路（收进「关于线路」二级页）----
                        GlassCard(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            val lineSummary = buildString {
                                append("线路选择")
                                append(" · 自动切换")
                                append(if (autoSwitch) "开" else "关")
                                append(" · 线路拟合")
                                append(if (lineAlign) "开" else "关")
                            }
                            ArrowPreference(
                                title = "关于线路",
                                summary = lineSummary,
                                onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    navigator.push(Route.LineSettings)
                                },
                            )
                        }

                        // ---- 历史记录：播放历史 + 搜索历史 ----
                        GlassCard(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            ArrowPreference(
                                title = "播放历史",
                                summary = if (history.isEmpty()) "暂无记录"
                                else "${history.size} 部 · 支持断点续播 · 查看全部",
                                onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    navigator.push(Route.History)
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
                        }

                        // ---- 外观与交互：只留主题设置（含粒子/莫奈/飘动）+ 震动反馈 ----
                        GlassCard(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            ArrowPreference(
                                title = "主题设置",
                                summary = "$themeSummary · 粒子特效 · 莫奈背景渐变 · 飘动速度",
                                onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    navigator.push(Route.ColorPalette)
                                },
                            )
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

                        // ---- 关于 ----
                        GlassCard(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            ArrowPreference(
                                title = "应用信息",
                                summary = "ZTV v" + com.zysher.ztv.BuildConfig.VERSION_NAME,
                                onClick = {
                                    openAbout()
                                },
                            )
                        }

                        Spacer(Modifier.height(24.dp + bottomInnerPadding))
                    }
                }
            }
        }
    }
}
