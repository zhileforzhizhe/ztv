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
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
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
import com.zysher.ztv.ui.player.EDGE_ZONE_RATIO
import com.zysher.ztv.ui.player.FULL_WIDTH_SEEK_MS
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
    var speedBoost by remember { mutableStateOf(false) } // 长按 2x 倍速畅看中 (bilibili-pure 同款)
    var infoExpanded by remember { mutableStateOf(false) } // 简介展开
    val epListLayout by com.zysher.ztv.ZtvPrefs.epListLayoutFlow.collectAsState() // 选集布局: 方格/列表
    var portraitFull by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(false)
    } // 竖屏比例视频(如 9:16)的竖屏全屏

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
    // 源/集的续播已在 VM 层完成（AppViewModel.playDirect 直接用历史起播，所有入口统一走
    // PlayerRoute → playDirect 单一调用点，防双协程赛跑把恢复的集数冲回第 0 集）。
    // 这里只负责: ① Ready 后 seek 到上次进度 ② 定期/退出时保存进度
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

    // 换集: 重置进度 + 显示控制层（双指缩放随画面区 AndroidView 重建自动复位 1x）
    LaunchedEffect(s.index) {
        positionMs = 0
        durationMs = 0
        controlsVisible = true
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
                    // ---- bilibili-pure 手势层 (View 级, 参照 bilibili-pure-apk) ----
                    // GestureDetector(单击/双击/长按) + ScaleGestureDetector(双指缩放) +
                    // 手写轴锁定状态机(横滑 seek / 边缘竖滑亮度音量)。
                    // 不用 Compose 多个 pointerInput 叠罗汉——多层手势检测器之间的指针分发
                    // 存在微妙冲突 (v3.4.0 触控失效的教训)。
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

                                // 双指缩放画面 (1x-4x), 缩回 1x 自动复位; 换集时画面区重建自动回 1x
                                var zoomScale = 1f
                                var zoomOffX = 0f
                                var zoomOffY = 0f
                                fun applyZoom() {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    translationX = zoomOffX
                                    translationY = zoomOffY
                                }

                                var touchStartX = 0f
                                var touchStartY = 0f
                                var isOnLeftEdge = false
                                var isOnRightEdge = false
                                var isVerticalSwipe = false
                                var isHorizontalSeek = false
                                var axisLocked = false
                                var multiTouch = false
                                var seekStartPositionMs = 0L
                                val touchSlop =
                                    android.view.ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()

                                val gestureDetector = android.view.GestureDetector(
                                    ctx,
                                    object : android.view.GestureDetector.SimpleOnGestureListener() {
                                        // 单击切换控制层。用 onSingleTapConfirmed 而非 onTapUp:
                                        // 双击快进时不会顺手把控制层闪出来 (bilibili-pure 同款)
                                        override fun onSingleTapConfirmed(e: android.view.MotionEvent): Boolean {
                                            controlsVisible = !controlsVisible
                                            return true
                                        }

                                        // 长按 2x 倍速畅看 (SpeedController.startOverride 同款) + 触觉反馈
                                        override fun onLongPress(e: android.view.MotionEvent) {
                                            performHapticFeedback(
                                                android.view.HapticFeedbackConstants.LONG_PRESS,
                                            )
                                            if (!speedBoost) {
                                                speedBoost = true
                                                player.setPlaybackSpeed(2f)
                                            }
                                        }

                                        // 双击分区: 左 30% 快退 10s / 右 30% 快进 15s / 中央 播放暂停
                                        override fun onDoubleTap(e: android.view.MotionEvent): Boolean {
                                            when (doubleTapZone(e.x, width)) {
                                                DoubleTapZone.BACKWARD -> {
                                                    player.seekTo(
                                                        doubleTapTargetMs(
                                                            player.currentPosition,
                                                            DoubleTapZone.BACKWARD,
                                                            player.duration,
                                                        ),
                                                    )
                                                    seekFeedbackSec = (DOUBLE_TAP_BACKWARD_MS / 1000).toInt()
                                                    seekFeedback = -1
                                                }

                                                DoubleTapZone.FORWARD -> {
                                                    player.seekTo(
                                                        doubleTapTargetMs(
                                                            player.currentPosition,
                                                            DoubleTapZone.FORWARD,
                                                            player.duration,
                                                        ),
                                                    )
                                                    seekFeedbackSec = (DOUBLE_TAP_FORWARD_MS / 1000).toInt()
                                                    seekFeedback = 1
                                                }

                                                DoubleTapZone.PAUSE -> {
                                                    if (player.isPlaying) player.pause() else player.play()
                                                }
                                            }
                                            return true
                                        }
                                    },
                                )

                                val scaleDetector = android.view.ScaleGestureDetector(
                                    ctx,
                                    object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                                        override fun onScale(detector: android.view.ScaleGestureDetector): Boolean {
                                            zoomScale = (zoomScale * detector.scaleFactor).coerceIn(1f, 4f)
                                            if (zoomScale <= 1.001f) {
                                                zoomOffX = 0f
                                                zoomOffY = 0f
                                            }
                                            applyZoom()
                                            return true
                                        }
                                    },
                                )

                                var lastFocusX = 0f
                                var lastFocusY = 0f
                                var hasFocus = false

                                setOnTouchListener { _, ev ->
                                    gestureDetector.onTouchEvent(ev)
                                    scaleDetector.onTouchEvent(ev)
                                    when (ev.actionMasked) {
                                        android.view.MotionEvent.ACTION_DOWN -> {
                                            multiTouch = false
                                            hasFocus = false
                                            touchStartX = ev.x
                                            touchStartY = ev.y
                                            val w = width
                                            isOnLeftEdge = w > 0 && ev.x < w * EDGE_ZONE_RATIO
                                            isOnRightEdge = w > 0 && ev.x > w * (1f - EDGE_ZONE_RATIO)
                                            isVerticalSwipe = isOnLeftEdge || isOnRightEdge
                                            isHorizontalSeek = false
                                            axisLocked = false
                                        }

                                        android.view.MotionEvent.ACTION_POINTER_DOWN -> {
                                            multiTouch = true
                                            isHorizontalSeek = false
                                            scrubbing = false
                                            vvKind = 0
                                        }

                                        android.view.MotionEvent.ACTION_MOVE -> {
                                            if (multiTouch) {
                                                // 双指平移画面 (缩放 >1x 时, 跟随双指中点)
                                                if (ev.pointerCount >= 2 && zoomScale > 1f) {
                                                    val fx = (ev.getX(0) + ev.getX(1)) / 2f
                                                    val fy = (ev.getY(0) + ev.getY(1)) / 2f
                                                    if (hasFocus) {
                                                        val maxX = (zoomScale - 1f) * width / 2f
                                                        val maxY = (zoomScale - 1f) * height / 2f
                                                        zoomOffX = (zoomOffX + fx - lastFocusX).coerceIn(-maxX, maxX)
                                                        zoomOffY = (zoomOffY + fy - lastFocusY).coerceIn(-maxY, maxY)
                                                        applyZoom()
                                                    }
                                                    lastFocusX = fx
                                                    lastFocusY = fy
                                                    hasFocus = true
                                                }
                                            } else {
                                                // 倍速畅看中忽略拖动 (bilibili-pure 同款)
                                                if (speedBoost) return@setOnTouchListener true
                                                val dx = ev.x - touchStartX
                                                val dy = ev.y - touchStartY
                                                if (!axisLocked &&
                                                    (abs(dx) > touchSlop || abs(dy) > touchSlop)
                                                ) {
                                                    axisLocked = true
                                                    if (abs(dx) > abs(dy)) {
                                                        isHorizontalSeek = true
                                                        seekStartPositionMs = player.currentPosition
                                                        scrubbing = true
                                                        scrubPos = seekStartPositionMs
                                                        controlsVisible = false
                                                    }
                                                }
                                                if (isHorizontalSeek) {
                                                    // 整屏宽 = 90s (FULL_WIDTH_SEEK_MS)
                                                    val w = width
                                                    val deltaMs =
                                                        if (w > 0) (dx / w * FULL_WIDTH_SEEK_MS).toLong() else 0L
                                                    val target =
                                                        clampSeekMs(seekStartPositionMs + deltaMs, durationMs)
                                                    scrubForward = target >= scrubPos
                                                    scrubPos = target
                                                } else if (isVerticalSwipe && axisLocked) {
                                                    // 仅左右 30% 边缘竖滑有效 (bilibili-pure EDGE_ZONE_RATIO)
                                                    if (isOnLeftEdge) {
                                                        brightness =
                                                            (brightness - dy / (height * 0.8f)).coerceIn(0.02f, 1f)
                                                        vvKind = 1
                                                        vvValue = brightness
                                                        (ctx as? android.app.Activity)?.window?.let { w ->
                                                            w.attributes = w.attributes
                                                                .also { it.screenBrightness = brightness }
                                                        }
                                                    } else {
                                                        val max =
                                                            audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                                                .coerceAtLeast(1)
                                                        volume = (volume - dy / (height * 0.8f)).coerceIn(0f, 1f)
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

                                        android.view.MotionEvent.ACTION_UP,
                                        android.view.MotionEvent.ACTION_CANCEL,
                                        -> {
                                            if (ev.actionMasked == android.view.MotionEvent.ACTION_UP) {
                                                if (isHorizontalSeek) player.seekTo(scrubPos)
                                                // 松手恢复原速 (SpeedController.stopOverride 同款)
                                                if (speedBoost) {
                                                    speedBoost = false
                                                    player.setPlaybackSpeed(speed)
                                                }
                                            }
                                            scrubbing = false
                                            vvKind = 0
                                            axisLocked = false
                                            isHorizontalSeek = false
                                            multiTouch = false
                                            hasFocus = false
                                        }
                                    }
                                    true
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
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

                    // 长按 2x 倍速畅看提示 (bilibili-pure SpeedController 同款)
                    if (speedBoost) {
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text("2.0x 倍速畅看中", color = Color.White, fontSize = 13.sp)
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

                    // 底部渐变遮罩 (bilibili 布局): 上行 ⏯/时间/功能按钮/全屏图标, 下行进度条贴底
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
                            // 上行: 播放暂停 + 时间 | 弹性 | 倍速/选集/下载/复制 + 全屏图标
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 8.dp, top = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // 播放/暂停 (bilibili 同款)
                                Icon(
                                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "暂停" else "播放",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            if (player.isPlaying) player.pause() else player.play()
                                        }
                                        .size(34.dp)
                                        .padding(5.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "${'$'}{fmtTime(if (scrubbing) scrubPos else positionMs)} / ${'$'}{fmtTime(durationMs)}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                                Spacer(Modifier.weight(1f))
                                BarTextBtn("倍速") { showSpeedSheet = true }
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
                                            sub = "第${'$'}{s.index + 1}集",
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
                                // 全屏切换图标 (bilibili 同款)
                                Icon(
                                    if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                    contentDescription = if (fullscreen) "退出全屏" else "全屏",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = toggleFullscreen)
                                        .size(34.dp)
                                        .padding(5.dp),
                                )
                            }
                            // 下行: 进度条贴底 (bilibili 同款)
                            BiliSlider(
                                positionMs = positionMs,
                                durationMs = durationMs,
                                bufferedMs = bufferedMs,
                                onSeek = { player.seekTo(it) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp),
                            )
                            Spacer(Modifier.height(2.dp))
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
                    // ---- 列表模式: 一行一集，上下滑动选集（左右留边不贴屏幕） ----
                    itemsIndexedList(
                        s.episodes,
                        key = { i, _ -> "ep$i" },
                    ) { i, ep ->
                        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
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
