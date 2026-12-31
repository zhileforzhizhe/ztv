package com.zysher.ztv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zysher.ztv.ZtvPrefs
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.GlassCard
import com.zysher.ztv.ui.util.TopImmersiveBar
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/** 下载设置二级页：单集/批量线程上限、批量并发任务数、批量单次最多集数 */
@Composable
fun DownloadSettingsScreen(onBack: () -> Unit) {
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val monetOn = monetActive()
    val barTint = monetBarTint()
    val single by ZtvPrefs.singleDownloadThreadsFlow.collectAsState()
    val batch by ZtvPrefs.batchDownloadThreadsFlow.collectAsState()
    val tasks by ZtvPrefs.batchDownloadTasksFlow.collectAsState()
    val maxSel by ZtvPrefs.batchDownloadMaxFlow.collectAsState()

    var editing by remember { mutableStateOf<Int?>(null) }
    var input by remember { mutableStateOf("") }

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
                        title = "下载设置",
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
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            ArrowPreference(
                                title = "单集下载线程数",
                                summary = "$single 线程（1-64）· 单独下载一集时使用的分片并发数",
                                onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    input = single.toString()
                                    editing = 0
                                },
                            )
                            ArrowPreference(
                                title = "批量下载总线程数",
                                summary = "$batch 线程（1-64）· 批量任务共享的线程总上限，任务越多每集分配越少",
                                onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    input = batch.toString()
                                    editing = 1
                                },
                            )
                            ArrowPreference(
                                title = "批量同时下载任务数",
                                summary = "$tasks 个（1-6）· 同时下载的集数，受总线程数限制（每任务至少 1 线程）",
                                onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    input = tasks.toString()
                                    editing = 2
                                },
                            )
                            ArrowPreference(
                                title = "批量单次最多选择",
                                summary = "$maxSel 集（1-100）· 一次批量下载最多可勾选的集数上限",
                                onClick = {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    input = maxSel.toString()
                                    editing = 3
                                },
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "批量下载时线程会按当前同时下载的任务数动态平分：任务少每集分到的线程多，任务多每集分到的线程少，但总占用不会超过「批量下载总线程数」。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    val idx = editing
    if (idx != null) {
        val title = when (idx) {
            0 -> "单集下载线程数"
            1 -> "批量下载总线程数"
            2 -> "批量同时下载任务数"
            else -> "批量单次最多选择"
        }
        val range = when (idx) {
            0, 1 -> 1..64
            2 -> 1..6
            else -> 1..100
        }
        val desc = when (idx) {
            0 -> "单独下载一集时同时抓取的分片线程数。"
            1 -> "批量下载所有任务共享的总线程上限；系统会按并发任务数动态平分给每集。"
            2 -> "同时进行的批量下载集数；线程不够时会自动减少同时任务数，至少每任务 1 线程。"
            else -> "一次批量下载最多可勾选的集数。"
        }
        val n = input.trim().toIntOrNull()
        val valid = n != null && n in range
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(title, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column {
                    Text(
                        "$desc（${range.first}-${range.last}）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = { v ->
                            if (Regex("^[0-9]{0,3}$").matches(v)) input = v
                        },
                        singleLine = true,
                        isError = input.isNotBlank() && !valid,
                        supportingText = {
                            if (input.isNotBlank() && !valid) {
                                Text(
                                    "请输入 ${range.first}-${range.last} 之间的整数",
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val value = input.trim().toIntOrNull() ?: return@TextButton
                        if (value in range) {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            when (idx) {
                                0 -> ZtvPrefs.setSingleDownloadThreads(value)
                                1 -> ZtvPrefs.setBatchDownloadThreads(value)
                                2 -> ZtvPrefs.setBatchDownloadTasks(value)
                                3 -> ZtvPrefs.setBatchDownloadMax(value)
                            }
                        }
                        editing = null
                    },
                    enabled = valid,
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tap()
                    editing = null
                }) { Text("取消") }
            },
        )
    }
}
