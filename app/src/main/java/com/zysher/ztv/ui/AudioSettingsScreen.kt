package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zysher.ztv.ZtvPrefs
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.BlurredBar
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetBarSolid
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 声音设置页（设置 → 声音设置）：
 * 声道偏好(自动/立体声/单声道, media3 选轨) + 播放器音量滑条 + 静音开关。
 */
@Composable
fun AudioSettingsScreen(onBack: () -> Unit) {
    val channelMode by ZtvPrefs.audioChannelModeFlow.collectAsState()
    val volume by ZtvPrefs.playerVolumeFlow.collectAsState()
    val muted by ZtvPrefs.audioMutedFlow.collectAsState()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberBlurBackdrop(LocalEnableBlur.current)
    // v5.0.3: 全页莫奈渐变背景 + 顶栏跟随背景着色
    val monetOn = monetActive()
    val barTint = monetBarTint()
    val barColor = when {
        backdrop != null -> androidx.compose.ui.graphics.Color.Transparent
        monetOn -> monetBarSolid()
        else -> MiuixTheme.colorScheme.surface
    }
    // 滑条本地拖动值(松手落盘, 拖动中不写 prefs)
    var sliderPos by remember(volume) { mutableFloatStateOf(volume) }

    Scaffold(
        topBar = {
            BlurredBar(backdrop, tint = if (monetOn) barTint else null) {
                TopAppBar(
                    color = barColor,
                    title = "声音设置",
                    navigationIcon = {
                        top.yukonga.miuix.kmp.basic.IconButton(
                            onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                onBack()
                            },
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = MiuixIcons.Back,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        }
                    },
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

                // ---- 播放 ----
                Card(modifier = Modifier.fillMaxWidth()) {
                    // 声道偏好: 经 media3 TrackSelector 选轨(多声道源按偏好降选)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 14.dp, bottom = 6.dp),
                    ) {
                        Text(
                            "声道偏好",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "多声道片源按偏好选轨（立体声=双声道，单声道=合并）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("自动", "立体声", "单声道").forEachIndexed { i, label ->
                                FilterChip(
                                    selected = channelMode == i,
                                    onClick = {
                                        com.zysher.ztv.ui.util.Haptics.tap()
                                        ZtvPrefs.setAudioChannelMode(i)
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

                    // 播放器音量: 软件音量(独立于系统媒体音量)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 14.dp, bottom = 4.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "播放器音量",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "${(sliderPos * 100).toInt()}%",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            "软件增益音量（独立于系统音量，过大可能失真）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                        Slider(
                            value = sliderPos,
                            onValueChange = { sliderPos = it },
                            onValueChangeFinished = {
                                com.zysher.ztv.ui.util.Haptics.tick()
                                ZtvPrefs.setPlayerVolume(sliderPos)
                            },
                            enabled = !muted,
                        )
                    }

                    SwitchPreference(
                        title = "静音",
                        summary = "临时关闭播放声音（保留画面）",
                        checked = muted,
                        onCheckedChange = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            ZtvPrefs.setAudioMuted(it)
                        },
                    )
                }

                Spacer(Modifier.height(12.dp))

                // ---- 音效增强（v5.1.0, android.media.audiofx 挂播放器音频会话）----
                Card(modifier = Modifier.fillMaxWidth()) {
                    val fxSurround by ZtvPrefs.fxSurroundFlow.collectAsState()
                    val fxBass by ZtvPrefs.fxBassFlow.collectAsState()
                    val fxLoudness by ZtvPrefs.fxLoudnessFlow.collectAsState()
                    SwitchPreference(
                        title = "环绕声",
                        summary = "耳机/双扬声器空间声场扩展（Virtualizer）",
                        checked = fxSurround,
                        onCheckedChange = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            ZtvPrefs.setFxSurround(it)
                        },
                    )
                    SwitchPreference(
                        title = "低音增强",
                        summary = "强化低频下潜，影音氛围更浓（BassBoost）",
                        checked = fxBass,
                        onCheckedChange = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            ZtvPrefs.setFxBass(it)
                        },
                    )
                    SwitchPreference(
                        title = "响度增强",
                        summary = "拉平音量动态，小音量也能听清对白（LoudnessEnhancer）",
                        checked = fxLoudness,
                        onCheckedChange = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            ZtvPrefs.setFxLoudness(it)
                        },
                    )
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
