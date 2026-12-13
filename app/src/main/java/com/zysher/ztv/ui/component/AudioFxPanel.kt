package com.zysher.ztv.ui.component

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zysher.ztv.ZtvPrefs
import com.zysher.ztv.ui.util.AudioFx
import com.zysher.ztv.ui.util.Haptics
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 音效增强面板（v5.3.0 起，v5.4.0 加预设）：
 *
 * - 均衡器：**设备系统预设**（Normal/Classical/Dance/Flat/Folk/Heavy Metal/
 *   Hip Hop/Jazz/Pop/Rock——开源播放器同款来源，OEM 按设备实际段数配好的
 *   值）+ 「自定义」手动微调各频段；
 * - 元数据来源：优先播放器实时会话（[AudioFx.eqMeta]），无播放器时临时
 *   Equalizer(0, 0) 读全局混音（需 MODIFY_AUDIO_SETTINGS 权限，v5.4.0 已
 *   补——v5.3.0 缺权限导致部分设备直接显示「不支持」）；
 * - 选预设：临时 EQ usePreset 后回读电平落盘 → 播放器挂载的 EQ 经 prefs
 *   观察自动应用；拖滑条 → 自动切「自定义」；
 * - 环绕声/低音增强/响度增强：开关 + 强度滑条。
 *
 * 设置 → 声音设置 与 播放器内音效弹层 共用本组件。
 */
@Composable
fun AudioFxPanel(modifier: Modifier = Modifier) {
    val eqOn by ZtvPrefs.fxEqualizerFlow.collectAsState()
    val fxSurround by ZtvPrefs.fxSurroundFlow.collectAsState()
    val fxBass by ZtvPrefs.fxBassFlow.collectAsState()
    val fxLoudness by ZtvPrefs.fxLoudnessFlow.collectAsState()
    val surroundStrength by ZtvPrefs.fxSurroundStrengthFlow.collectAsState()
    val bassStrength by ZtvPrefs.fxBassStrengthFlow.collectAsState()
    val loudnessGain by ZtvPrefs.fxLoudnessGainFlow.collectAsState()

    Column(modifier = modifier.fillMaxWidth()) {

        // ---- 均衡器 ----
        // v5.4.6: animateContentSize——开关 EQ 时频段区/预设行展开收起平滑过渡
        androidx.compose.material3.Card(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    spring(
                        stiffness = Spring.StiffnessMediumLow,
                        dampingRatio = Spring.DampingRatioNoBouncy,
                    ),
                ),
            colors = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
            ),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "均衡器",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "预设一键切换，或拖动频段自定义",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = eqOn,
                    onCheckedChange = {
                        Haptics.tick()
                        ZtvPrefs.setFxEqualizer(it)
                    },
                )
            }
            if (eqOn) {
                EqualizerBands()
                TextButton(
                    onClick = {
                        Haptics.tap()
                        ZtvPrefs.setEqBandLevels(List(10) { 0 })
                        ZtvPrefs.setEqPreset("自定义")
                    },
                    modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
                ) { Text("重置为平直") }
            }
        }

        Spacer(Modifier.height(10.dp))

        // ---- 环绕声 / 低音增强 / 响度增强 ----
        androidx.compose.material3.Card(
            modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
            ),
        ) {
            FxRow(
                title = "环绕声",
                summary = "耳机/双扬声器空间声场扩展",
                checked = fxSurround,
                onChecked = { Haptics.tick(); ZtvPrefs.setFxSurround(it) },
                value = surroundStrength,
                maxValue = 1000,
                valueLabel = "强度 ${surroundStrength / 10}%",
                onValueFinished = { Haptics.tick(); ZtvPrefs.setFxSurroundStrength(it) },
            )
            FxRow(
                title = "低音增强",
                summary = "强化低频下潜，影音氛围更浓",
                checked = fxBass,
                onChecked = { Haptics.tick(); ZtvPrefs.setFxBass(it) },
                value = bassStrength,
                maxValue = 1000,
                valueLabel = "强度 ${bassStrength / 10}%",
                onValueFinished = { Haptics.tick(); ZtvPrefs.setFxBassStrength(it) },
            )
            FxRow(
                title = "响度增强",
                summary = "拉平音量动态，小音量听清对白",
                checked = fxLoudness,
                onChecked = { Haptics.tick(); ZtvPrefs.setFxLoudness(it) },
                value = loudnessGain,
                maxValue = 3000,
                valueLabel = "+${"%.1f".format(loudnessGain / 100f)} dB",
                onValueFinished = { Haptics.tick(); ZtvPrefs.setFxLoudnessGain(it) },
                last = true,
            )
        }
    }
}

/** 单个音效行：开关 + 强度滑条（开时显示） */
@Composable
private fun FxRow(
    title: String,
    summary: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    value: Int,
    maxValue: Int,
    valueLabel: String,
    onValueFinished: (Int) -> Unit,
    last: Boolean = false,
) {
    var sliderPos by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(
        Modifier
            .fillMaxWidth()
            // v5.4.6: 开关展开/收起强度滑条时平滑过渡（不再"直接凸出来"）
            .animateContentSize(
                spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = Spring.DampingRatioNoBouncy,
                ),
            )
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = if (last) 14.dp else 4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = checked, onCheckedChange = onChecked)
        }
        if (checked) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = sliderPos,
                    onValueChange = {
                        // v5.4.6: 拖动分档震感（每 10% 一档，40ms 节流）
                        val step = maxValue / 10f
                        if (step > 0f && (it / step).toInt() != (sliderPos / step).toInt()) {
                            Haptics.tick()
                        }
                        sliderPos = it
                    },
                    onValueChangeFinished = {
                        Haptics.tick()
                        onValueFinished(sliderPos.roundToInt())
                    },
                    valueRange = 0f..maxValue.toFloat(),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    valueLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
    }
}

/**
 * 读取 EQ 元数据（无播放器时的兜底）：临时 MediaPlayer 拿真实音频会话
 * 挂 EQ 读取（v5.4.1——v5.4.0 挂全局混音 session 0，部分 OEM 设备即使
 * 有 MODIFY_AUDIO_SETTINGS 权限也拒绝，直接抛异常导致面板误报
 * 「当前设备不支持均衡器」；MediaPlayer 会话任何设备都行）。
 */
private fun readEqMeta(): AudioFx.EqMeta? {
    AudioFx.eqMeta.value?.let { return it }
    return runCatching {
        val mp = android.media.MediaPlayer()
        val eq = android.media.audiofx.Equalizer(0, mp.audioSessionId)
        val bands = eq.numberOfBands.toInt()
        val meta = if (bands <= 0) null else AudioFx.EqMeta(
            bands = bands,
            minLevel = eq.bandLevelRange[0].toInt(),
            maxLevel = eq.bandLevelRange[1].toInt(),
            freqs = (0 until bands).map { eq.getCenterFreq(it.toShort()).toInt() },
            presetNames = (0 until eq.numberOfPresets).map { eq.getPresetName(it.toShort()) },
        )
        runCatching { eq.release() }
        runCatching { mp.release() }
        meta
    }.getOrNull()
}

/**
 * 应用设备系统预设并回读电平（v5.4.1 同样走 MediaPlayer 会话）：
 * usePreset 后 getBandLevel 逐段回读（预设即一组段电平，跨会话等价），
 * 落盘后播放器 EQ 经 prefs 观察自动应用。
 */
private fun presetLevels(presetIndex: Int, bands: Int): List<Int>? = runCatching {
    val mp = android.media.MediaPlayer()
    val eq = android.media.audiofx.Equalizer(0, mp.audioSessionId)
    eq.usePreset(presetIndex.toShort())
    val levels = (0 until bands).map { eq.getBandLevel(it.toShort()).toInt() }
    runCatching { eq.release() }
    runCatching { mp.release() }
    levels
}.getOrNull()

@Composable
private fun EqualizerBands() {
    // 播放器实时元数据：响应式跟随 EQ 挂载/释放（v5.4.1——v5.4.0 remember
    // 一次性快照，打开面板时 EQ 未挂载就永远显示「不支持」）
    val liveMeta by AudioFx.eqMeta.collectAsState()
    // 无播放器兜底：MediaPlayer 会话临时读取（组合后异步读一次）
    var fallbackMeta by remember { androidx.compose.runtime.mutableStateOf<AudioFx.EqMeta?>(null) }
    androidx.compose.runtime.LaunchedEffect(liveMeta) {
        if (liveMeta == null) fallbackMeta = readEqMeta()
    }
    val meta = liveMeta ?: fallbackMeta
    // 电平必须观察 Flow——选预设/重置后滑条要跟着走
    val levelsRaw by ZtvPrefs.eqBandLevelsFlow.collectAsState()
    val currentPreset by ZtvPrefs.eqPresetFlow.collectAsState()
    if (meta == null || meta.bands <= 0) {
        Text(
            "当前设备不支持均衡器",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        return
    }
    // ---- 预设行：设备系统预设 + 自定义（v5.4.0） ----
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(bottom = 2.dp),
    ) {
        items(meta.presetNames.size + 1) { i ->
            val isCustom = i == meta.presetNames.size
            val name = if (isCustom) "自定义" else meta.presetNames[i]
            PresetChip(
                label = name,
                selected = currentPreset == name,
                onClick = {
                    Haptics.tick()
                    if (isCustom) {
                        ZtvPrefs.setEqPreset("自定义")
                    } else {
                        val lv = presetLevels(i, meta.bands)
                        if (lv != null) {
                            ZtvPrefs.setEqBandLevels(lv)
                            ZtvPrefs.setEqPreset(name)
                        }
                    }
                },
            )
        }
    }
    // ---- 频段滑条 ----
    val savedLevels = parseLevels(levelsRaw)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        (0 until meta.bands).forEach { band ->
            val level = savedLevels.getOrNull(band) ?: 0
            BandSlider(
                band = band,
                level = level,
                range = meta.minLevel..meta.maxLevel,
                freqLabel = freqLabel(meta.freqs.getOrNull(band) ?: 0),
            )
        }
    }
}

/** 预设胶囊 chip（选自设备系统预设或自定义） */
@Composable
private fun PresetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) primary else primary.copy(alpha = 0.10f))
            .border(
                width = 1.dp,
                color = if (selected) primary else primary.copy(alpha = 0.30f),
                shape = RoundedCornerShape(50),
            )
            .clickable { Haptics.tick(); onClick() }
            .padding(horizontal = 13.dp, vertical = 6.dp),
    ) {
        Text(
            label,
            color = if (selected) onPrimary else primary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 竖向频段滑条：自绘轨道 + 中心 0dB 线 + 拖动实时应用/松手落盘 */
@Composable
private fun BandSlider(
    band: Int,
    level: Int,
    range: IntRange,
    freqLabel: String,
) {
    var levelState by remember(level) { mutableIntStateOf(level) }
    val fillColor = MaterialTheme.colorScheme.primary
    val centerLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(44.dp),
    ) {
        Box(
            Modifier
                .width(30.dp)
                .height(150.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f))
                .pointerInput(band, range) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            Haptics.tick()
                            // 落盘全部段（当前段新值 + 其余原值）；手动微调 → 切自定义
                            val cur = parseLevels(ZtvPrefs.eqBandLevelsFlow.value)
                            val out = (0..9).map { if (it == band) levelState else cur.getOrNull(it) ?: 0 }
                            ZtvPrefs.setEqBandLevels(out)
                            ZtvPrefs.setEqPreset("自定义")
                        },
                    ) { change, dragAmount ->
                        val h = size.height.toFloat()
                        if (h > 0f) {
                            val delta = -(dragAmount / h * (range.last - range.first)).roundToInt()
                            val new = (levelState + delta).coerceIn(range.first, range.last)
                            if (new != levelState) {
                                levelState = new
                                // v5.4.6: 频段拖动震感（40ms 节流防连震）
                                Haptics.tick()
                                // 播放器内实时听感（无播放器时为空操作）
                                AudioFx.applyEqBand?.invoke(band, new)
                            }
                        }
                        change.consume()
                    }
                }
                .drawBehind {
                    // 中心 0dB 基准线
                    val cy = size.height / 2f
                    drawLine(
                        color = centerLineColor,
                        start = Offset(0f, cy),
                        end = Offset(size.width, cy),
                        strokeWidth = 1.dp.toPx(),
                    )
                    // 填充块：增益从中心向上，衰减从中心向下（draw 阶段读 state 自动重绘）
                    val frac = (levelState - range.first).toFloat() / (range.last - range.first)
                    val blockH = abs(frac - 0.5f) * size.height
                    if (blockH >= 0.5f) {
                        val top = if (frac >= 0.5f) cy - blockH else cy
                        drawRect(
                            color = fillColor,
                            topLeft = Offset(0f, top),
                            size = Size(size.width, blockH),
                        )
                    }
                },
        )
        Text(
            if (levelState == 0) "0" else "${if (levelState > 0) "+" else ""}${"%.1f".format(levelState / 100f)}",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            freqLabel,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun parseLevels(raw: String): List<Int> =
    raw.split(',').mapNotNull { it.trim().toIntOrNull() }

private fun freqLabel(milliHz: Int): String {
    val hz = milliHz / 1000
    return if (hz >= 1000) "${hz / 1000}k" else "${hz}Hz"
}
