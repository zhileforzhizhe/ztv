package com.zysher.ztv.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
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
import kotlinx.coroutines.delay

/**
 * 全屏播放器:
 * - 控制层使用 media3 官方 PlayerView 控制器 (统一、完整的播放体验):
 *   播放/暂停、±10s、进度条、缓冲指示、自动隐藏、全屏按钮
 * - 竖屏: 标题栏 + 16:9 画面 + 线路切换 + 选集面板
 * - 横屏: 全屏画面, 隐藏系统栏
 * - 换集/换线路/重试自动重载
 */
@UnstableApi
@Composable
fun PlayerScreen(vm: AppViewModel, initial: AppViewModel.Session?, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = remember {
        var ctx: Context = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) break
            ctx = ctx.baseContext
        }
        ctx as? Activity
    }
    val view = LocalView.current
    val session by vm.session.collectAsStateWithLifecycle()
    val detail by vm.detail.collectAsStateWithLifecycle()
    val s = session ?: initial ?: return
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            // 官方控制器 ±10s 按钮的步长 (PlayerView 内部调 player.seekBack/Forward)
            setSeekBackIncrementMs(10_000)
            setSeekForwardIncrementMs(10_000)
        }
    }

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            player.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            setSystemBarsHidden(activity, false)
        }
    }

    LaunchedEffect(landscape) { setSystemBarsHidden(activity, landscape) }

    // 解析成功 → 装载媒体 (换集/换源/重试都会触发)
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
            val mediaSource =
                DefaultMediaSourceFactory(dsFactory).createMediaSource(MediaItem.fromUri(st.url))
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
        // ---- 竖屏标题栏 ----
        if (!landscape) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0D0D10))
                    .statusBarsPadding()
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
                Text(
                    "${s.index + 1}/${s.episodes.size}",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        }

        // ---- 画面 ----
        Box(
            Modifier
                .fillMaxWidth()
                .then(if (landscape) Modifier.fillMaxSize() else Modifier.aspectRatio(16f / 9f)),
        ) {
            when (val st = s.state) {
                is AppViewModel.PlayState.Resolving -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Color.White)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "正在解析播放地址…",
                                color = Color.White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.bodySmall,
                            )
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
                                if (s.index > 0) {
                                    Spacer(Modifier.width(10.dp))
                                    TextButton(onClick = { vm.playAdjacent(-1) }) { Text("上一集") }
                                }
                                if (s.index < s.episodes.size - 1) {
                                    Spacer(Modifier.width(10.dp))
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
                                setShutterBackgroundColor(android.graphics.Color.BLACK)
                                controllerAutoShow = true
                                this.player = player
                                setFullscreenButtonClickListener {
                                    val nowLandscape =
                                        resources.configuration.orientation ==
                                            Configuration.ORIENTATION_LANDSCAPE
                                    activity?.requestedOrientation =
                                        if (nowLandscape) {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                        } else {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // ---- 竖屏: 线路 + 选集 ----
        if (!landscape) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                val sources = detail.detail?.sources.orEmpty()
                if (sources.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(sources.size) { i ->
                            FilterChip(
                                selected = i == s.sourceIndex,
                                onClick = { vm.switchSource(i) },
                                label = { Text(sources[i].name.ifBlank { "线路${i + 1}" }) },
                            )
                        }
                    }
                }
                EpisodePanel(vm, s)
            }
        }
    }
}

/** 选集面板: 4 列小卡片, 当前集高亮, 自动滚到当前集 */
@Composable
private fun EpisodePanel(vm: AppViewModel, s: AppViewModel.Session) {
    val gridState = rememberLazyGridState()
    LaunchedEffect(s.index) {
        runCatching { gridState.animateScrollToItem(s.index) }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "选集",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "${s.episodes.size} 集",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text(
                s.source.name.ifBlank { "线路${s.sourceIndex + 1}" },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(s.episodes) { i, ep ->
                val current = i == s.index
                val resolving = current && s.state is AppViewModel.PlayState.Resolving
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                resolving -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                current -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.surfaceContainer
                            },
                        )
                        .clickable { vm.playEpisodeAt(i) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        ep.name.ifBlank { "第${i + 1}集" },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (current) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// ---- 工具 ----

private fun setSystemBarsHidden(activity: Activity?, hide: Boolean) {
    activity ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val controller = activity.window.insetsController
        if (hide) {
            controller?.hide(android.view.WindowInsets.Type.systemBars())
        } else {
            controller?.show(android.view.WindowInsets.Type.systemBars())
        }
    } else {
        @Suppress("DEPRECATION")
        activity.window.decorView.systemUiVisibility = if (hide) {
            (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                )
        } else {
            View.SYSTEM_UI_FLAG_VISIBLE
        }
    }
}
