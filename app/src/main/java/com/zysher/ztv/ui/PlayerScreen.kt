package com.zysher.ztv.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.widget.Toast
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed as itemsIndexedList
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.ui.theme.isInDarkTheme
import com.zysher.ztv.data.Episode
import com.zysher.ztv.data.VodDetail
import com.zysher.ztv.download.DownloadService
import com.zysher.ztv.download.DownloadStore
import com.zysher.ztv.ui.player.DOUBLE_TAP_BACKWARD_MS
import com.zysher.ztv.ui.player.DOUBLE_TAP_FORWARD_MS
import com.zysher.ztv.ui.player.DoubleTapZone
import com.zysher.ztv.ui.player.clampSeekMs
import com.zysher.ztv.ui.player.doubleTapTargetMs
import com.zysher.ztv.ui.player.doubleTapZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** bilibili 品牌粉 — 播放器进度条专用 */
private val BiliPink = Color(0xFFFB7299)

/**
 * 全屏播放器 — bilibili 风格控制层:
 * - 自绘控制器: 上下渐变遮罩 + 时间/缓冲进度条(拖动加粗+时间气泡) + 选集/倍速/全屏
 * - 手势: 单击显隐控制层 / 双击左右 ±10s / 横滑快进(预览) / 左半屏竖滑亮度 / 右半屏竖滑音量
 * - 自动隐藏 4s / 播完自动下一集 / 横屏返回先退全屏
 * - 竖屏: 16:9 画面 + 线路切换 + 选集面板; 横屏: 全屏 + 选集底部弹层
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

    val player = remember { ExoPlayer.Builder(context).build() }

    // ---- 播放器状态 ----
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var bufferedMs by remember { mutableStateOf(0L) }
    var ended by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1f) }

    // ---- 控制层状态 ----
    var controlsVisible by remember { mutableStateOf(true) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubPos by remember { mutableStateOf(0L) }
    var scrubForward by remember { mutableStateOf(true) }
    var seekFeedback by remember { mutableStateOf(0) } // -1 快退 / 1 快进
    var seekFeedbackSec by remember { mutableStateOf(10) } // 双击偏移秒数
    var vvKind by remember { mutableStateOf(0) } // 0 无 / 1 亮度 / 2 音量
    var vvValue by remember { mutableStateOf(0.5f) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showEpSheet by remember { mutableStateOf(false) }
    var speedBoost by remember { mutableStateOf(false) } // 长按 3x 倍速畅看中 (B 站交互)
    var infoExpanded by remember { mutableStateOf(false) } // 简介展开
    val epListLayout by com.zysher.ztv.ZtvPrefs.epListLayoutFlow.collectAsState() // 选集布局: 方格/列表
    var portraitFull by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(false)
    } // 竖屏比例视频(如 9:16)的竖屏全屏
    var videoScale by remember { mutableStateOf(1f) } // 双指缩放画面 (1x-4x, B 站同款)
    var videoOffX by remember { mutableStateOf(0f) }
    var videoOffY by remember { mutableStateOf(0f) }

    // 下载/复制：本集真实直链在 PlayState.Ready
    val clipboard = LocalClipboardManager.current
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var brightness by remember {
        mutableStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f,
        )
    }
    var volume by remember {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        mutableStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) durationMs = player.duration.coerceAtLeast(0L)
                if (state == Player.STATE_ENDED) ended = true
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    // 位置轮询
    LaunchedEffect(player) {
        while (true) {
            if (!scrubbing) positionMs = player.currentPosition.coerceAtLeast(0L)
            bufferedMs = player.bufferedPosition.coerceAtLeast(0L)
            if (durationMs <= 0) durationMs = player.duration.coerceAtLeast(0L)
            delay(500)
        }
    }

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            player.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            setSystemBarsHidden(activity, false)
            // 恢复系统亮度：播放器内手动调的亮度不能泄漏到其他页面
            activity?.window?.attributes = activity?.window?.attributes?.apply {
                screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }

    val fullscreen = landscape || portraitFull
    LaunchedEffect(fullscreen) { setSystemBarsHidden(activity, fullscreen) }

    // ---- 播放历史: 断点续播 + 进度保存 ----
    // 注意: 全部读 vm 的实时 flow（LaunchedEffect 协程闭包会捕获启动时的旧 Session，
    // state 变 Ready 时 key 不变协程不重启——读捕获的 s 会永远是 Resolving，血泪教训）
    var sourceRestored by remember { mutableStateOf(false) }
    var positionRestored by remember { mutableStateOf(false) }

    fun saveProgress() {
        val cur = vm.session.value ?: return
        val d = vm.detail.value.detail ?: return
        if (d.id == 0L || durationMs <= 0) return
        if (cur.state !is AppViewModel.PlayState.Ready) return
        // 刚起播不记；快看完不记（重看从头）
        if (positionMs < 10_000 || durationMs - positionMs < 20_000) return
        com.zysher.ztv.history.WatchHistory.put(
            com.zysher.ztv.history.WatchHistory.Entry(
                vodId = d.id,
                title = cur.vodName,
                pic = d.pic,
                sourceIndex = cur.sourceIndex,
                epIndex = cur.index,
                epName = cur.episodes.getOrNull(cur.index)?.name.orEmpty(),
                positionMs = positionMs,
                durationMs = durationMs,
                ts = System.currentTimeMillis(),
            ),
        )
    }

    // 进入时恢复上次的源/集（只一次；读实时 session）
    LaunchedEffect(detail.detail?.id) {
        val vid = detail.detail?.id ?: 0L
        if (vid == 0L || sourceRestored) return@LaunchedEffect
        sourceRestored = true
        val h = com.zysher.ztv.history.WatchHistory.get(vid) ?: return@LaunchedEffect
        val cur = vm.session.value ?: return@LaunchedEffect
        if (h.sourceIndex != cur.sourceIndex || h.epIndex != cur.index) {
            vm.playEpisode(h.sourceIndex, h.epIndex)
        }
    }

    // 源集对齐且 Ready 后跳到上次位置（只在匹配历史集时消耗，防第 0 集先 Ready 吃掉标记）
    LaunchedEffect(s.state, s.sourceIndex, s.index) {
        val st = s.state
        if (st is AppViewModel.PlayState.Ready && !positionRestored) {
            val vid = detail.detail?.id ?: 0L
            val h = com.zysher.ztv.history.WatchHistory.get(vid)
            if (h != null && h.sourceIndex == s.sourceIndex && h.epIndex == s.index) {
                positionRestored = true
                if (h.positionMs > 10_000 &&
                    (durationMs <= 0 || h.positionMs < durationMs - 15_000)
                ) {
                    player.seekTo(h.positionMs)
                }
            }
        }
    }

    // 定期保存进度（每 5s）
    LaunchedEffect(detail.detail?.id, s.sourceIndex, s.index) {
        if ((detail.detail?.id ?: 0L) != 0L) {
            while (true) {
                delay(5000)
                saveProgress()
            }
        }
    }

    // 退出播放器时保存
    DisposableEffect(Unit) {
        onDispose { saveProgress() }
    }

    // 播完自动下一集
    LaunchedEffect(ended) {
        if (ended) {
            ended = false
            if (s.index < s.episodes.size - 1) vm.playAdjacent(1)
        }
    }

    // 换集: 重置进度 + 显示控制层 + 复位双指缩放
    LaunchedEffect(s.index) {
        positionMs = 0
        durationMs = 0
        controlsVisible = true
        videoScale = 1f
        videoOffX = 0f
        videoOffY = 0f
    }

    // 双击快进/快退反馈气泡 650ms 后消失
    LaunchedEffect(seekFeedback) {
        if (seekFeedback != 0) {
            delay(650)
            seekFeedback = 0
        }
    }

    // 控制层自动隐藏 (播放中 4s)
    val sheetOpen = showSpeedSheet || showEpSheet
    LaunchedEffect(controlsVisible, isPlaying, scrubbing, sheetOpen, seekFeedback, vvKind) {
        if (controlsVisible && isPlaying && !scrubbing && !sheetOpen &&
            seekFeedback == 0 && vvKind == 0
        ) {
            delay(4000)
            controlsVisible = false
        }
    }

    // 倍速
    LaunchedEffect(speed) { player.setPlaybackSpeed(speed) }

    // 解析成功 → 装载媒体 (换集/换源/重试都会触发)
    LaunchedEffect(s.state) {
        val st = s.state
        if (st is AppViewModel.PlayState.Resolving) {
            // 点了新集/新源: 立即停掉旧集画面和声音，不能等新集解析完还在放旧集
            player.stop()
            player.clearMediaItems()
        }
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

    // 全屏(横屏或竖屏全屏)时返回手势 = 先退全屏 (优先于关闭播放器)
    PredictiveBackHandler(enabled = fullscreen) { flow ->
        try {
            flow.collect { }
            when {
                landscape ->
                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                portraitFull -> {
                    portraitFull = false
                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
        } catch (_: CancellationException) {
        }
    }

    val onBackOut: () -> Unit = {
        when {
            landscape ->
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            portraitFull -> {
                portraitFull = false
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            else -> onClose()
        }
    }

    // 全屏: 按视频画面比例自动选方向——竖屏比例(如抖音 9:16)竖屏全屏, 其余横屏全屏
    val toggleFullscreen: () -> Unit = {
        if (landscape || portraitFull) {
            portraitFull = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            val vs = player.videoSize
            if (vs.width > 0 && vs.height > vs.width) {
                portraitFull = true
                activity?.requestedOrientation =
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            } else {
                activity?.requestedOrientation =
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // ---- 画面区 ----
        Box(
            Modifier
                .fillMaxWidth()
                .then(
                    if (fullscreen) {
                        Modifier.fillMaxSize()
                    } else {
                        // 竖屏: 画面从状态栏下开始（状态栏叠在上方黑区上，不再压住视频）
                        Modifier
                            .aspectRatio(16f / 9f)
                            .statusBarsPadding()
                    },
                ),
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
                    PlayerTopBar(s, onBackOut, Modifier.align(Alignment.TopCenter))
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
                    PlayerTopBar(s, onBackOut, Modifier.align(Alignment.TopCenter))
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
                        modifier = Modifier
                            .fillMaxSize()
                            // 双指缩放画面 (B 站同款): graphicsLayer 平移+缩放
                            .graphicsLayer {
                                scaleX = videoScale
                                scaleY = videoScale
                                translationX = videoOffX
                                translationY = videoOffY
                            },
                    )

                    // 手势层: 单击显隐 / 双击 ±10s / 长按 3x 倍速 / 拖动 (横滑快进, 左亮度右音量)
                    Box(
                        Modifier
                            .matchParentSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { controlsVisible = !controlsVisible },
                                    onDoubleTap = { off ->
                                        // bilibili 双击分区（bilibili-pure-apk, MIT）:
                                        // 左 30% 快退 10s / 右 30% 快进 15s / 中央 播放暂停
                                        val d = player.duration
                                        when (doubleTapZone(off.x, size.width)) {
                                            DoubleTapZone.BACKWARD -> {
                                                player.seekTo(doubleTapTargetMs(player.currentPosition, DoubleTapZone.BACKWARD, d))
                                                seekFeedbackSec = (DOUBLE_TAP_BACKWARD_MS / 1000).toInt()
                                                seekFeedback = -1
                                            }
                                            DoubleTapZone.FORWARD -> {
                                                player.seekTo(doubleTapTargetMs(player.currentPosition, DoubleTapZone.FORWARD, d))
                                                seekFeedbackSec = (DOUBLE_TAP_FORWARD_MS / 1000).toInt()
                                                seekFeedback = 1
                                            }
                                            DoubleTapZone.PAUSE -> {
                                                if (player.isPlaying) player.pause() else player.play()
                                            }
                                        }
                                    },
                                    onLongPress = {
                                        // bilibili-pure SpeedController.startOverride:
                                        // 长按 2x 倍速畅看（参照项目默认 2.0f）+ 长按触觉反馈
                                        if (!speedBoost) {
                                            view.performHapticFeedback(
                                                android.view.HapticFeedbackConstants.LONG_PRESS,
                                            )
                                            speedBoost = true
                                            player.setPlaybackSpeed(2f)
                                        }
                                    },
                                    onPress = {
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            // 手势取消/释放都要恢复原速，防倍速卡死
                                            if (speedBoost) {
                                                speedBoost = false
                                                player.setPlaybackSpeed(speed)
                                            }
                                        }
                                    },
                                )
                            }
                            .pointerInput(Unit) {
                                var mode = 0 // 0 未定 / 1 快进 / 2 亮度 / 3 音量
                                var ax = 0f
                                var ay = 0f
                                // bilibili-pure: 系统触觉阈值做轴锁定（不用魔数）
                                val slop = android.view.ViewConfiguration.get(context)
                                    .scaledTouchSlop.toFloat()
                                detectDragGestures(
                                    onDragStart = {
                                        mode = 0; ax = 0f; ay = 0f
                                    },
                                    onDragEnd = {
                                        if (mode == 1) {
                                            player.seekTo(scrubPos)
                                        }
                                        mode = 0
                                        scrubbing = false
                                        vvKind = 0
                                    },
                                    onDragCancel = {
                                        mode = 0
                                        scrubbing = false
                                        vvKind = 0
                                    },
                                ) { change, amt ->
                                    change.consume()
                                    // bilibili-pure: 倍速畅看中忽略拖动手势
                                    if (speedBoost) return@detectDragGestures
                                    if (mode == 0) {
                                        ax += amt.x
                                        ay += amt.y
                                        if (abs(ax) > slop || abs(ay) > slop) {
                                            mode = if (abs(ax) > abs(ay)) {
                                                1
                                            } else if (change.position.x < size.width * 0.5f) {
                                                2
                                            } else {
                                                3
                                            }
                                            if (mode == 1) {
                                                scrubbing = true
                                                scrubPos = player.currentPosition
                                            }
                                        }
                                    } else {
                                        when (mode) {
                                            1 -> {
                                                val msPerPx = 90_000f / size.width
                                                scrubForward = amt.x >= 0
                                                scrubPos = (scrubPos + (amt.x * msPerPx).toLong())
                                                    .coerceAtLeast(0L)
                                            }

                                            2 -> {
                                                brightness =
                                                    (brightness - amt.y / (size.height * 0.8f))
                                                        .coerceIn(0.02f, 1f)
                                                vvKind = 1
                                                vvValue = brightness
                                                activity?.window?.let { w ->
                                                    w.attributes = w.attributes
                                                        .also { it.screenBrightness = brightness }
                                                }
                                            }

                                            3 -> {
                                                val max =
                                                    audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                                        .coerceAtLeast(1)
                                                volume = (volume - amt.y / (size.height * 0.8f))
                                                    .coerceIn(0f, 1f)
                                                audio.setStreamVolume(
                                                    AudioManager.STREAM_MUSIC,
                                                    (volume * max).roundToInt(),
                                                    0,
                                                )
                                                vvKind = 2
                                                vvValue = volume
                                            }
                                        }
                                    }
                                }
                            },
                    )

                    // 双指缩放画面 (B 站同款): 1x-4x, 双指拖动平移, 缩回 1x 自动复位
                    Box(
                        Modifier
                            .matchParentSize()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        if (event.changes.size >= 2) {
                                            val zoom = event.calculateZoom()
                                            val pan = event.calculatePan()
                                            videoScale = (videoScale * zoom).coerceIn(1f, 4f)
                                            val maxX = (videoScale - 1f) * size.width / 2f
                                            val maxY = (videoScale - 1f) * size.height / 2f
                                            videoOffX = (videoOffX + pan.x).coerceIn(-maxX, maxX)
                                            videoOffY = (videoOffY + pan.y).coerceIn(-maxY, maxY)
                                            event.changes.forEach { it.consume() }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            },
                    )

                    // 缓冲指示
                    if (isBuffering) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }

                    // 暂停时中央播放按钮 (bilibili 同款)
                    if (!isPlaying && !isBuffering) {
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.4f))
                                .clickable { player.play() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = "播放",
                                modifier = Modifier.size(42.dp),
                                tint = Color.White,
                            )
                        }
                    }

                    // 长按 3x 倍速畅看提示 (B 站交互)
                    if (speedBoost) {
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text("3.0x 倍速畅看中", color = Color.White, fontSize = 13.sp)
                        }
                    }

                    // 双击快进/快退反馈
                    if (seekFeedback != 0) {
                        Row(
                            Modifier
                                .align(if (seekFeedback > 0) Alignment.CenterEnd else Alignment.CenterStart)
                                .padding(horizontal = 44.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (seekFeedback < 0) {
                                Icon(
                                    Icons.Filled.KeyboardArrowLeft,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${seekFeedbackSec}秒", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    if (seekFeedback > 0) "快进" else "快退",
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 11.sp,
                                )
                            }
                            if (seekFeedback > 0) {
                                Icon(
                                    Icons.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    }

                    // 横滑快进预览
                    if (scrubbing) {
                        Column(
                            Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                "${fmtTime(scrubPos)} / ${fmtTime(durationMs)}",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (scrubForward) "快进中" else "快退中",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 12.sp,
                            )
                        }
                    }

                    // 亮度/音量指示
                    if (vvKind != 0) {
                        Column(
                            Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                if (vvKind == 1) "亮度" else "音量",
                                color = Color.White,
                                fontSize = 12.sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                Modifier
                                    .width(120.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.3f)),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(vvValue.coerceIn(0f, 1f))
                                        .height(4.dp)
                                        .background(Color.White),
                                )
                            }
                        }
                    }

                    // 顶部渐变遮罩 + 标题栏
                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible,
                        modifier = Modifier.align(Alignment.TopCenter),
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(200)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                                    ),
                                ),
                        ) {
                            PlayerTopBar(s, onBackOut)
                        }
                    }

                    // 底部渐变遮罩: 时间 + 进度条 + 选集/倍速/全屏
                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .then(if (fullscreen) Modifier.navigationBarsPadding() else Modifier),
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(200)),
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)),
                                    ),
                                ),
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    fmtTime(if (scrubbing) scrubPos else positionMs),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                )
                                BiliSlider(
                                    positionMs = positionMs,
                                    durationMs = durationMs,
                                    bufferedMs = bufferedMs,
                                    onSeek = { player.seekTo(it) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp),
                                )
                                Text(fmtTime(durationMs), color = Color.White, fontSize = 11.sp)
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(end = 8.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (fullscreen) {
                                    BarTextBtn("选集") { showEpSheet = true }
                                }
                                BarTextBtn("下载") {
                                    val st = s.state
                                    if (st is AppViewModel.PlayState.Ready) {
                                        // Android 13+ 请求通知权限（下载进度可见）
                                        if (Build.VERSION.SDK_INT >= 33 &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                android.Manifest.permission.POST_NOTIFICATIONS,
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notifPermLauncher.launch(
                                                android.Manifest.permission.POST_NOTIFICATIONS,
                                            )
                                        }
                                        val ok = DownloadStore.enqueue(
                                            title = s.vodName,
                                            sub = "第${s.index + 1}集",
                                            url = st.url,
                                            headers = st.headers,
                                        )
                                        if (ok) {
                                            DownloadService.start(context)
                                            Toast.makeText(context, "已加入下载", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "已在下载列表中", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        Toast.makeText(context, "链接解析中，请稍候", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                BarTextBtn("复制") {
                                    val st = s.state
                                    if (st is AppViewModel.PlayState.Ready) {
                                        clipboard.setText(AnnotatedString(st.url))
                                        Toast.makeText(context, "已复制本集真实链接", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "链接解析中，请稍候", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                BarTextBtn("倍速") { showSpeedSheet = true }
                                BarTextBtn(if (fullscreen) "退出全屏" else "全屏", onClick = toggleFullscreen)
                            }
                        }
                    }
                }
            }
        }

        // ---- 竖屏: 详情信息卡 + 线路 + 选集（奈飞式播放详情页） ----
        if (!fullscreen) {
            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                // 视频信息卡: 片名 + 元信息 + 简介可展开
                item(key = "info") {
                    Box(Modifier.animateItem(fadeInSpec = tween(350))) {
                        VodInfoCard(detail.detail, s, infoExpanded) { infoExpanded = !infoExpanded }
                    }
                }

                // 线路
                val sources = detail.detail?.sources.orEmpty()
                if (sources.size > 1) {
                    item(key = "sources") {
                        Box(Modifier.animateItem(fadeInSpec = tween(350, delayMillis = 60))) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(sources.size) { i ->
                                    SourceChip(
                                        text = sources[i].name.ifBlank { "线路${i + 1}" },
                                        selected = i == s.sourceIndex,
                                        onClick = { vm.switchSource(i) },
                                    )
                                }
                            }
                        }
                    }
                }

                // 选集标题 + 布局切换（方格/列表）
                item(key = "eptitle") {
                    Box(Modifier.animateItem(fadeInSpec = tween(350, delayMillis = 120))) {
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
                            // 方格 ⇄ 列表 布局切换
                            Text(
                                if (epListLayout) "方格" else "列表",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { com.zysher.ztv.ZtvPrefs.setEpListLayout(!epListLayout) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                if (epListLayout) {
                    // ---- 列表模式: 一行一集，上下滑动选集 ----
                    itemsIndexedList(
                        s.episodes,
                        key = { i, _ -> "ep$i" },
                    ) { i, ep ->
                        Box(Modifier.padding(bottom = 8.dp)) {
                            EpisodeRow(vm, s, i, ep)
                        }
                    }
                } else {
                    // ---- 方格模式: 4 列等宽等高方格（行级回收，行间距 8dp 不黏连） ----
                    itemsIndexedList(
                        s.episodes.chunked(4),
                        key = { rowIdx, _ -> "eprow$rowIdx" },
                    ) { rowIdx, row ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .animateItem(fadeInSpec = tween(350, delayMillis = 160 + (rowIdx % 3) * 40))
                                .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEachIndexed { colIdx, ep ->
                                Box(Modifier.weight(1f)) {
                                    EpisodeCell(vm, s, rowIdx * 4 + colIdx, ep)
                                }
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                item(key = "bottom") { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    // ---- 倍速弹层 ----
    if (showSpeedSheet) {
        SpeedSheet(
            current = speed,
            onSelect = {
                speed = it
                showSpeedSheet = false
            },
            onDismiss = { showSpeedSheet = false },
        )
    }

    // ---- 横屏选集弹层 (含竖屏全屏模式) ----
    if (showEpSheet && fullscreen) {
        EpisodeSheet(
            vm = vm,
            s = s,
            sources = detail.detail?.sources.orEmpty(),
            onDismiss = { showEpSheet = false },
        )
    }
}

// ---- 子组件 ----

/** 顶部栏: 返回 + 标题 + 集数 */
@Composable
private fun PlayerTopBar(s: AppViewModel.Session, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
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

/** 底栏文字按钮 (bilibili: 选集/倍速/全屏) */
@Composable
private fun BarTextBtn(text: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.height(32.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(text, color = Color.White, fontSize = 13.sp)
    }
}

/** bilibili 风格进度条: 细轨道(拖动加粗) + 缓冲段 + 粉色播放段 + 时间气泡 */
@Composable
private fun BiliSlider(
    positionMs: Long,
    durationMs: Long,
    bufferedMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableStateOf(0L) }
    val dur = durationMs.coerceAtLeast(1L)
    val pos = (if (dragging) dragPos else positionMs).coerceIn(0L, dur)
    val f = (pos.toFloat() / dur).coerceIn(0f, 1f)
    val bf = (bufferedMs.toFloat() / dur).coerceIn(0f, 1f)

    BoxWithConstraints(modifier.height(28.dp)) {
        val w = maxWidth
        val h = if (dragging) 3.dp else 2.dp
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { off ->
                            dragging = true
                            dragPos = (off.x / size.width * dur).toLong().coerceIn(0L, dur)
                        },
                        onDragEnd = {
                            dragging = false
                            onSeek(dragPos)
                        },
                        onDragCancel = {
                            dragging = false
                            onSeek(dragPos)
                        },
                    ) { change, _ ->
                        change.consume()
                        dragPos = (change.position.x / size.width * dur).toLong().coerceIn(0L, dur)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { off ->
                        onSeek((off.x / size.width * dur).toLong().coerceIn(0L, dur))
                    }
                },
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .height(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.30f)),
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(w * bf)
                    .height(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.50f)),
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(w * f)
                    .height(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(BiliPink),
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = w * f - if (dragging) 7.dp else 5.dp)
                    .size(if (dragging) 14.dp else 10.dp)
                    .clip(CircleShape)
                    .background(if (dragging) Color.White else BiliPink),
            )
            if (dragging) {
                Text(
                    fmtTime(dragPos),
                    color = Color.White,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (w * f - 22.dp).coerceAtLeast(0.dp))
                        .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/** 倍速弹层 (bilibili 底部弹层) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedSheet(current: Float, onSelect: (Float) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(
                "播放倍速",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            listOf(
                listOf(0.5f, 0.75f, 1.0f),
                listOf(1.25f, 1.5f, 2.0f),
            ).forEach { rowSpeeds ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowSpeeds.forEach { sp ->
                        FilterChip(
                            selected = current == sp,
                            onClick = { onSelect(sp) },
                            label = { Text("${sp}x") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/** 横屏选集弹层: 线路 + 4 列选集网格 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EpisodeSheet(
    vm: AppViewModel,
    s: AppViewModel.Session,
    sources: List<com.zysher.ztv.data.PlaySource>,
    onDismiss: () -> Unit,
) {
    val gridState = rememberLazyGridState()
    LaunchedEffect(Unit) { runCatching { gridState.scrollToItem(s.index) } }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.heightIn(max = 460.dp)) {
            if (sources.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sources.size) { i ->
                        SourceChip(
                            text = sources[i].name.ifBlank { "线路${i + 1}" },
                            selected = i == s.sourceIndex,
                            onClick = { vm.switchSource(i) },
                        )
                    }
                }
            }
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
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                state = gridState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(s.episodes) { i, ep ->
                    EpisodeCell(vm, s, i, ep)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** 视频信息卡：片名 + 元信息 + 简介可展开（奈飞式详情头部） */
@Composable
private fun VodInfoCard(
    d: VodDetail?,
    s: AppViewModel.Session,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    top.yukonga.miuix.kmp.basic.Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(Modifier.padding(12.dp)) {
            // 海报缩略
            Box(
                Modifier
                    .size(width = 74.dp, height = 100.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (!d?.pic.isNullOrBlank()) {
                    coil.compose.AsyncImage(
                        model = d?.pic,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    d?.name ?: s.vodName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    d?.year?.takeIf { it.isNotBlank() },
                    d?.area?.takeIf { it.isNotBlank() },
                    d?.remarks?.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        meta,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!d?.actor.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "主演: ${d?.actor}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val blurb = d?.blurb?.takeIf { it.isNotBlank() }
                    ?: d?.content?.takeIf { it.isNotBlank() }
                if (!blurb.isNullOrEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        blurb,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) 20 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clickable(onClick = onToggle)
                            .animateContentSize(
                                animationSpec = tween(300, easing = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)),
                            ),
                    )
                    Text(
                        if (expanded) "收起" else "展开",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable(onClick = onToggle),
                    )
                }
            }
        }
    }
}

/**
 * 黑白规范色（用户规定，不受主题影响）:
 * 浅色模式 = 纯黑底白字；深色模式 = 纯白底黑字。
 */
@Composable
private fun monoSolid(): Color = if (isInDarkTheme()) Color.White else Color.Black

@Composable
private fun monoInvert(): Color = if (isInDarkTheme()) Color.Black else Color.White

/** 线路切换按钮（黑白规范胶囊） */
@Composable
private fun SourceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val solid = monoSolid()
    val invert = monoInvert()
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) solid else solid.copy(alpha = 0.08f))
            .border(
                width = 1.dp,
                color = if (selected) solid else solid.copy(alpha = 0.30f),
                shape = RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text,
            color = if (selected) invert else solid,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 方格模式: 单个选集方格——等宽(weight) 等高(40dp) 固定尺寸，黑白规范 */
@Composable
private fun EpisodeCell(vm: AppViewModel, s: AppViewModel.Session, i: Int, ep: Episode) {
    val current = i == s.index
    val resolving = current && s.state is AppViewModel.PlayState.Resolving
    val solid = monoSolid()
    val invert = monoInvert()
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    resolving -> solid.copy(alpha = 0.45f)
                    current -> solid
                    else -> solid.copy(alpha = 0.08f)
                },
            )
            .clickable { vm.playEpisodeAt(i) },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (current) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = invert,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(3.dp))
        }
        Text(
            ep.name.ifBlank { "第${i + 1}集" },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
            color = if (current) invert else solid,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 列表模式: 一行一集（46dp 等高，黑白规范） */
@Composable
private fun EpisodeRow(vm: AppViewModel, s: AppViewModel.Session, i: Int, ep: Episode) {
    val current = i == s.index
    val resolving = current && s.state is AppViewModel.PlayState.Resolving
    val solid = monoSolid()
    val invert = monoInvert()
    Row(
        Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    resolving -> solid.copy(alpha = 0.45f)
                    current -> solid
                    else -> solid.copy(alpha = 0.06f)
                },
            )
            .clickable { vm.playEpisodeAt(i) }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (current) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = invert,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            "第${i + 1}集",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
            color = if (current) invert else solid,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            ep.name,
            style = MaterialTheme.typography.labelMedium,
            color = if (current) invert else solid.copy(alpha = 0.75f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---- 工具 ----

private fun fmtTime(ms: Long): String {
    val t = ms / 1000
    val h = t / 3600
    val m = (t % 3600) / 60
    val sec = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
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
