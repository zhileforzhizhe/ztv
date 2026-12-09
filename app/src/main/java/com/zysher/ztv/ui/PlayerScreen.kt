package com.zysher.ztv.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.zysher.ztv.AppViewModel
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

/**
 * 全屏播放器:
 * - 自绘控制层 (自动隐藏): 返回/标题/倍速/上一集/播放/下一集/进度条/全屏
 * - 手势: 单击呼出控制层, 双击左右±10s, 双击中间播放暂停, 长按 2x,
 *   横向拖动 seek 预览, 左半纵向拖动亮度, 右半纵向拖动音量
 * - 竖屏: 16:9 画面 + 选集面板; 横屏: 全屏画面, 隐藏系统栏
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
    val s = session ?: initial ?: return
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    // ---- 播放器状态 ----
    val player = remember { ExoPlayer.Builder(context).build() }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubPos by remember { mutableStateOf(0f) }
    var speed by remember { mutableStateOf(1f) }
    var controlsVisible by remember { mutableStateOf(true) }

    // ---- 手势状态 ----
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volumeIdx by remember {
        mutableStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume))
    }
    var brightness by remember {
        mutableStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0f..1f } ?: 0.5f,
        )
    }
    var dragMode by remember { mutableStateOf<String?>(null) } // "seek" | "bright" | "vol"
    var dragStartX by remember { mutableStateOf(0f) }
    var seekAccumMs by remember { mutableStateOf(0f) }
    var gestureMsg by remember { mutableStateOf<String?>(null) }
    var tickMsg by remember { mutableStateOf<String?>(null) }

    fun applyBrightness(v: Float) {
        brightness = v
        activity?.window?.attributes = activity?.window?.attributes?.apply {
            screenBrightness = v.coerceIn(0.01f, 1f)
        }
    }

    fun applyVolume(v: Int) {
        volumeIdx = v.coerceIn(0, maxVolume)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, volumeIdx, 0)
    }

    // ---- 生命周期 ----

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            player.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            setSystemBarsHidden(activity, false)
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY && player.duration > 0) durationMs = player.duration
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player) {
        while (true) {
            if (!scrubbing) positionMs = player.currentPosition.coerceAtLeast(0)
            if (durationMs <= 0) {
                val d = player.duration
                if (d > 0) durationMs = d
            }
            delay(500)
        }
    }

    LaunchedEffect(speed) { player.setPlaybackSpeed(speed) }

    LaunchedEffect(landscape) { setSystemBarsHidden(activity, landscape) }

    // 解析成功 → 装载媒体 (换集/换源/重试都会触发)
    LaunchedEffect(s.state) {
        val st = s.state
        if (st is AppViewModel.PlayState.Ready) {
            positionMs = 0
            durationMs = 0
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
            controlsVisible = true
        }
    }

    // 播放中自动隐藏控制层
    LaunchedEffect(controlsVisible, isPlaying, dragMode, speed) {
        if (controlsVisible && isPlaying && dragMode == null) {
            delay(3500)
            controlsVisible = false
        }
    }

    // 双击提示自动消失
    LaunchedEffect(tickMsg) {
        if (tickMsg != null) {
            delay(800)
            tickMsg = null
        }
    }

    // ---- 布局 ----

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .then(if (landscape) Modifier.fillMaxSize() else Modifier.aspectRatio(16f / 9f)),
        ) {
            // 画面 / 状态层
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
                            Text("解析失败", color = Color.White, style = MaterialTheme.typography.titleMedium)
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
                                useController = false
                                setShutterBackgroundColor(android.graphics.Color.BLACK)
                                this.player = player
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (isBuffering) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                }
            }

            // 手势层
            Box(
                Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                val w = size.width.toFloat()
                                val limit = if (player.duration > 0) player.duration else Long.MAX_VALUE
                                when {
                                    offset.x < w * 0.35f -> {
                                        player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0))
                                        tickMsg = "快退 10 秒"
                                    }

                                    offset.x > w * 0.65f -> {
                                        player.seekTo((player.currentPosition + 10_000).coerceAtMost(limit))
                                        tickMsg = "快进 10 秒"
                                    }

                                    else -> {
                                        if (player.isPlaying) player.pause() else player.play()
                                        tickMsg = null
                                    }
                                }
                            },
                            onLongPress = {
                                speed = if (speed == 2f) 1f else 2f
                            },
                        )
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                dragStartX = offset.x
                                dragMode = null
                            },
                            onDrag = { _, amount ->
                                if (dragMode == null) {
                                    dragMode = if (abs(amount.x) > abs(amount.y)) "seek"
                                    else if (dragStartX < size.width / 2f) "bright" else "vol"
                                    if (dragMode == "seek") seekAccumMs = 0f
                                }
                                when (dragMode) {
                                    "seek" -> {
                                        seekAccumMs += (amount.x / size.width) * 120_000f
                                        val limit = if (durationMs > 0) durationMs.toFloat() else Float.MAX_VALUE
                                        val target = (player.currentPosition + seekAccumMs).coerceIn(0f, limit)
                                        gestureMsg = (if (seekAccumMs >= 0) "快进 " else "快退 ") +
                                            fmt(target.toLong()) +
                                            if (durationMs > 0) " / " + fmt(durationMs) else ""
                                    }

                                    "bright" -> {
                                        val v = (brightness - amount.y / size.height).coerceIn(0f, 1f)
                                        applyBrightness(v)
                                        gestureMsg = "亮度 ${(v * 100).toInt()}%"
                                    }

                                    "vol" -> {
                                        val v = (volumeIdx - (amount.y / size.height) * maxVolume).toInt()
                                        applyVolume(v)
                                        gestureMsg = "音量 ${volumeIdx * 100 / maxVolume}%"
                                    }
                                }
                            },
                            onDragEnd = {
                                if (dragMode == "seek" && seekAccumMs != 0f) {
                                    val limit = if (durationMs > 0) durationMs else Long.MAX_VALUE
                                    player.seekTo(
                                        (player.currentPosition + seekAccumMs).toLong().coerceIn(0, limit),
                                    )
                                }
                                dragMode = null
                                seekAccumMs = 0f
                                gestureMsg = null
                            },
                            onDragCancel = {
                                dragMode = null
                                seekAccumMs = 0f
                                gestureMsg = null
                            },
                        )
                    },
            )

            // 控制层
            androidx.compose.animation.AnimatedVisibility(
                visible = controlsVisible || !isPlaying,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(250)),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.30f)),
                ) {
                    // 顶栏: 返回 / 标题 / 倍速
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopStart)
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
                        val speedLabel = when (speed) {
                            1.25f -> "1.25x"
                            1.5f -> "1.5x"
                            2f -> "2x"
                            else -> "倍速"
                        }
                        Box(
                            Modifier
                                .padding(end = 12.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.15f))
                                .clickable {
                                    speed = when (speed) {
                                        1f -> 1.25f
                                        1.25f -> 1.5f
                                        1.5f -> 2f
                                        else -> 1f
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(speedLabel, color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // 中控: 上一集 / 播放暂停 / 下一集
                    Row(
                        Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                    ) {
                        IconButton(
                            onClick = { vm.playAdjacent(-1) },
                            enabled = s.index > 0,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(IconSkipPrevious, contentDescription = "上一集", tint = Color.White,
                                modifier = Modifier.size(34.dp))
                        }
                        IconButton(
                            onClick = { if (player.isPlaying) player.pause() else player.play() },
                            modifier = Modifier.size(64.dp),
                        ) {
                            Icon(
                                if (isPlaying) IconPause else Icons.Filled.PlayArrow,
                                contentDescription = "播放/暂停",
                                tint = Color.White,
                                modifier = Modifier.size(52.dp),
                            )
                        }
                        IconButton(
                            onClick = { vm.playAdjacent(1) },
                            enabled = s.index < s.episodes.size - 1,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(IconSkipNext, contentDescription = "下一集", tint = Color.White,
                                modifier = Modifier.size(34.dp))
                        }
                    }

                    // 底栏: 进度条 + 全屏
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            fmt(if (scrubbing && durationMs > 0) (scrubPos * durationMs).toLong() else positionMs),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Slider(
                            value = when {
                                scrubbing -> scrubPos
                                durationMs > 0 -> positionMs.toFloat() / durationMs
                                else -> 0f
                            },
                            onValueChange = {
                                scrubbing = true
                                scrubPos = it
                            },
                            onValueChangeFinished = {
                                if (durationMs > 0) player.seekTo((scrubPos * durationMs).toLong())
                                scrubbing = false
                            },
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                                thumbColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp),
                        )
                        Text(fmt(durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                        IconButton(
                            onClick = {
                                activity?.requestedOrientation =
                                    if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                    else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            },
                        ) {
                            Icon(
                                if (landscape) IconFullscreenExit else IconFullscreen,
                                contentDescription = "全屏",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }

            // 中心提示 (手势/双击)
            val centerMsg = gestureMsg ?: tickMsg
            if (centerMsg != null) {
                Row(
                    Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val ic = when {
                        centerMsg.startsWith("亮度") -> IconBrightness
                        centerMsg.startsWith("音量") -> IconVolumeUp
                        else -> null
                    }
                    ic?.let {
                        Icon(it, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Text(centerMsg, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // 竖屏: 选集面板
        if (!landscape) {
            EpisodePanel(vm, s)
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
            .background(MaterialTheme.colorScheme.background),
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
                s.source.name.ifBlank { "源${s.sourceIndex + 1}" },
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

private fun fmt(ms: Long): String {
    val t = (ms.coerceAtLeast(0)) / 1000
    val h = t / 3600
    val m = (t % 3600) / 60
    val sec = t % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.US, "%02d:%02d", m, sec)
}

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
