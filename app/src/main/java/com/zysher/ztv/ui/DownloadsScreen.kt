package com.zysher.ztv.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zysher.ztv.download.DownloadStore
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.util.TopImmersiveBar
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetBarSolid
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import com.zysher.ztv.ui.util.GlassCard
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 下载管理页：历史下载列表（进行中/已完成/失败），
 * 完成项可点击播放（外部播放器）或删除。
 */
@Composable
fun DownloadsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val records by DownloadStore.records.collectAsState()
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    // v5.0.3: 全页莫奈渐变背景 + 顶栏跟随背景着色
    val monetOn = monetActive()
    val barTint = monetBarTint()

    // v5.4.2: 渐变画在 Scaffold 后 + 顶栏纯透明（颜色统一）；内容层喂 backdrop
    // v5.4.4 残影修复: 根容器补实底（containerColor=Transparent 后半透明渐变下无实底,
    // 推入页透出 MainApp 页面 = 用户看到的"上一页残影"）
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
                        title = "下载管理",
                        navigationIcon = {
                            MiuixIconButton(onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                onBack()
                            }) {
                                MiuixIcon(
                                    imageVector = MiuixIcons.Back,
                                    contentDescription = "返回",
                                )
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            popupHost = { },
        ) { innerPadding ->
        if (records.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无下载记录", style = MaterialTheme.typography.bodyMedium)
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                .padding(horizontal = 12.dp),
            contentPadding = innerPadding,
        ) {
            items(records, key = { it.id }) { rec ->
                GlassCard(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .fillMaxWidth(),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 状态指示
                        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                            when (rec.status) {
                                DownloadStore.Status.QUEUED, DownloadStore.Status.RUNNING ->
                                    CircularProgressIndicator(
                                        progress = { if (rec.total > 0) rec.done.toFloat() / rec.total else 0f },
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp,
                                    )

                                DownloadStore.Status.DONE -> Icon(
                                    Icons.Filled.PlayArrow,
                                    contentDescription = "播放",
                                    tint = MaterialTheme.colorScheme.primary,
                                )

                                DownloadStore.Status.FAILED -> Box(
                                    Modifier
                                        .size(10.dp)
                                        .background(
                                            MaterialTheme.colorScheme.error,
                                            CircleShape,
                                        ),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                rec.title + rec.sub,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                statusText(rec),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        // 操作
                        if (rec.status == DownloadStore.Status.DONE && rec.localUri != null) {
                            TextButton(onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                playLocal(context, rec.localUri!!)
                            }) {
                                Text("播放")
                            }
                        }
                        if (rec.status == DownloadStore.Status.FAILED) {
                            TextButton(onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                DownloadStore.update(rec.id) { it.copy(status = DownloadStore.Status.QUEUED, done = 0) }
                                com.zysher.ztv.download.DownloadService.start(context)
                            }) {
                                Text("重试")
                            }
                        }
                        IconButton(onClick = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            // 同时删除已落盘文件
                            rec.localUri?.let { uri ->
                                runCatching { context.contentResolver.delete(Uri.parse(uri), null, null) }
                            }
                            DownloadStore.remove(rec.id)
                        }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "删除",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
        }
    }
    }


/** 字节数 → 人类可读（以 MB 为主单位：≥1GB 用 GB，其余一律 MB，不显示 B/KB 小单位） */
private fun formatBytes(b: Long): String = when {
    b >= 1L shl 30 -> String.format("%.2f GB", b / 1073741824.0)
    else -> String.format("%.1f MB", b / 1048576.0)
}

private fun statusText(rec: DownloadStore.Record): String = when (rec.status) {
    DownloadStore.Status.QUEUED -> "排队中"
    DownloadStore.Status.RUNNING ->
        if (rec.total > 0) "下载中 ${formatBytes(rec.done)} / ${formatBytes(rec.total)}（${rec.done * 100 / rec.total}%）"
        else "下载中"

    DownloadStore.Status.DONE -> "已完成 · ${formatBytes(rec.total)} · Downloads/ZTV"
    DownloadStore.Status.FAILED -> "失败：${rec.error ?: "未知错误"}"
}

private fun playLocal(context: android.content.Context, uriStr: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(uriStr), "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }
}
