package com.zysher.ztv.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zysher.ztv.ZtvPrefs
import com.zysher.ztv.ui.util.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * 关于线路（v5.4.35）：把线路选择 / 自动切换线路 / 线路拟合 收进同一个二级页。
 * 线路中文名功能已移除（直接显示服务端原始线路名）。
 */
@Composable
fun LineSettingsScreen(onBack: () -> Unit) {
    var showLineDialog by remember { mutableStateOf(false) }
    var lineSel by remember { mutableStateOf(com.zysher.ztv.net.Protocol.currentLine()) }
    val autoSwitch by ZtvPrefs.autoSwitchSourceFlow.collectAsState()
    val lineAlign by ZtvPrefs.lineAlignFlow.collectAsState()

    SettingsSubpage(title = "关于线路", onBack = onBack) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            ArrowPreference(
                title = "线路选择",
                summary = "当前使用线路 ${lineSel + 1} · " +
                    com.zysher.ztv.net.Protocol.lineLabel(lineSel),
                onClick = {
                    com.zysher.ztv.ui.util.Haptics.tap()
                    showLineDialog = true
                },
            )
            SwitchPreference(
                title = "自动切换线路",
                summary = "播放失败时自动尝试其他线路；手动选择的线路失败会先询问；观看中失败只询问不自动跳",
                checked = autoSwitch,
                onCheckedChange = {
                    com.zysher.ztv.ui.util.Haptics.tick()
                    ZtvPrefs.setAutoSwitchSource(it)
                },
            )
            SwitchPreference(
                title = "线路拟合",
                summary = "切换线路时按集名/集号对齐当前观看的集数，不跳回第 1 集；关闭后切线路从第 1 集播放",
                checked = lineAlign,
                onCheckedChange = {
                    com.zysher.ztv.ui.util.Haptics.tick()
                    ZtvPrefs.setLineAlign(it)
                },
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "提示：线路名称直接采用资源站下发的原始名称；同名线路会自动加序号区分。播放过程中加载变慢或失败不会自动跳源，只会询问你是否切换线路或重新加载。",
            style = MaterialTheme.typography.bodySmall,
            color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackgroundVariant,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }

    if (showLineDialog) {
        AlertDialog(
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
