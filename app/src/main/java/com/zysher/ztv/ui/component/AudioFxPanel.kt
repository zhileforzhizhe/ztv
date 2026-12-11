package com.zysher.ztv.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zysher.ztv.ZtvPrefs
import com.zysher.ztv.ui.util.AudioFx
import com.zysher.ztv.ui.util.Haptics
import kotlin.math.roundToInt

/**
 * 音效增强面板（v5.3.0，"杜比风格"音效调节）：均衡器（设备段数动态竖滑条）
 * + 环绕声/低音增强/响度增强三个开关与强度滑条。
 *
 * - 设置 → 声音设置 与 播放器内音效弹层 共用本组件；
 * - 均衡器段数/电平范围/中心频率运行时从设备读取（jellyfin/canopas 开源
 *   同款做法）：临时 Equalizer(0, outputMix) 只读元数据后立即 release；
 * - 拖动中经 [AudioFx.applyEqBand] 实时应用（播放器内即时听感），
 *   松手落盘 SharedPreferences；
 * - 电平单位 dB×100（mB），存储为逗号分隔字符串，段数按设备 coerce 兜底。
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
        androidx.compose.material3.Card(
            modifier = Modifier.fillMaxWidth(),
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
                        "分段调节各频段增益",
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
    var sliderPos by remember(value) { androidx.compose.runtime.mutableFloatStateOf(value.toFloat()) }
    Column(
        Modifier
            .fillMaxWidth()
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
                    onValueChange = { sliderPos = it },
                    onValueChangeFinished = { onValueFinished(sliderPos.roundToInt()) },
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

/** EQ 元数据（段数/电平范围/中心频率），临时实例只读后 release */
private data class EqMeta(val bands: Int, val range: IntRange, val freqs: List<Int>)

@Composable
private fun EqualizerBands() {
    val meta = remember {
        runCatching {
            val eq = android.media.audiofx.Equalizer(0, 0)
            val bands = eq.numberOfBands.toInt()
            val r = eq.bandLevelRange // short[]! 必须 toInt() 才能构 IntRange
            val freqs = (0 until bands).map { eq.getCenterFreq(it.toShort()).toInt() }
            eq.release()
            EqMeta(bands, r[0].toInt()..r[1].toInt(), freqs)
        }.getOrNull()
    }
    val savedLevels = remember { parseLevels(ZtvPrefs.eqBandLevelsFlow.value) }
    if (meta == null || meta.bands <= 0) {
        Text(
            "当前设备不支持均衡器",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        return
    }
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
                range = meta.range,
                freqLabel = freqLabel(meta.freqs.getOrNull(band) ?: 0),
            )
        }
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
                            // 落盘全部段（当前段新值 + 其余原值）
                            val cur = parseLevels(ZtvPrefs.eqBandLevelsFlow.value)
                            val out = (0..9).map { if (it == band) levelState else cur.getOrNull(it) ?: 0 }
                            ZtvPrefs.setEqBandLevels(out)
                        },
                    ) { change, dragAmount ->
                        val h = size.height.toFloat()
                        if (h > 0f) {
                            val delta = -(dragAmount / h * (range.last - range.first)).roundToInt()
                            val new = (levelState + delta).coerceIn(range.first, range.last)
                            if (new != levelState) {
                                levelState = new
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
                    val blockH = kotlin.math.abs(frac - 0.5f) * size.height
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
