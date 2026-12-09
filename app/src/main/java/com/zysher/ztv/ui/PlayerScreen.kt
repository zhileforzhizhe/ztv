package com.zysher.ztv.ui

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.zysher.ztv.AppViewModel

/** 全屏播放器: 解析 → ExoPlayer 播放 (HLS/MP4), 上下集切换 */
@UnstableApi
@Composable
fun PlayerScreen(vm: AppViewModel, onClose: () -> Unit) {
    val session by vm.session.collectAsStateWithLifecycle()
    val s = session ?: return
    val context = LocalContext.current

    val player = remember {
        ExoPlayer.Builder(context).build()
    }
    DisposableEffect(Unit) {
        onDispose { player.release() }
    }

    // 解析成功 → 装载媒体
    LaunchedEffect(s.state) {
        val st = s.state
        if (st is AppViewModel.PlayState.Ready) {
            val ua = st.headers["user-agent"]
            val rest = st.headers.filterKeys { it != "user-agent" }
            val dsFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(20000)
                .apply {
                    if (rest.isNotEmpty()) setDefaultRequestProperties(rest)
                    if (!ua.isNullOrBlank()) setUserAgent(ua)
                }
            val mediaSourceFactory = DefaultMediaSourceFactory(dsFactory)
            val mediaSource = mediaSourceFactory.createMediaSource(MediaItem.fromUri(st.url))
            player.setMediaSource(mediaSource, true)
            player.prepare()
            player.playWhenReady = true
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // ---- 顶栏 ----
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "退出播放", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    s.vodName,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val epName = s.episodes.getOrNull(s.index)?.name
                if (!epName.isNullOrBlank()) {
                    Text(
                        epName,
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
            val epLabel = "${s.index + 1}/${s.episodes.size}"
            Text(
                epLabel,
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(end = 12.dp),
            )
        }

        // ---- 画面区 ----
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black),
        ) {
            when (val st = s.state) {
                is AppViewModel.PlayState.Resolving -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Color.White)
                            Spacer(Modifier.height(10.dp))
                            Text("正在解析播放地址…", color = Color.White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is AppViewModel.PlayState.Failed -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "解析失败",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                st.msg,
                                color = Color.White.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 24.dp),
                            )
                            Spacer(Modifier.height(14.dp))
                            Row {
                                OutlinedButton(onClick = vm::retryResolve) { Text("重试") }
                                Spacer(Modifier.width(10.dp))
                                if (s.index > 0) {
                                    TextButton(onClick = { vm.playAdjacent(-1) }) { Text("上一集") }
                                }
                                if (s.index < s.episodes.size - 1) {
                                    TextButton(onClick = { vm.playAdjacent(1) }) { Text("下一集") }
                                }
                            }
                        }
                    }
                }
                is AppViewModel.PlayState.Ready -> {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                useController = true
                                this.player = player
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // ---- 底部: 切集 ----
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF111318))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { vm.playAdjacent(-1) },
                enabled = s.index > 0 && s.state !is AppViewModel.PlayState.Resolving,
            ) { Text("上一集") }
            Spacer(Modifier.weight(1f))
            if (s.state is AppViewModel.PlayState.Ready) {
                Text(
                    s.source.name,
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { vm.playAdjacent(1) },
                enabled = s.index < s.episodes.size - 1 && s.state !is AppViewModel.PlayState.Resolving,
            ) { Text("下一集") }
        }
    }
}
