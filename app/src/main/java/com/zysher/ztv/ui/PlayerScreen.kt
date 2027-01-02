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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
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
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.ui.theme.isInDarkTheme
import com.zysher.ztv.data.Episode
import com.zysher.ztv.data.VodDetail
import com.zysher.ztv.download.DownloadService
import com.zysher.ztv.download.DownloadStore
import com.zysher.ztv.ui.player.FULL_WIDTH_SEEK_MS
import com.zysher.ztv.ui.player.clampSeekMs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/** 播放器强调色（进度条/强调点缀回退色） */
private val PlayerPink = Color(0xFFFB7299)

/**
 * 全屏播放器 — 自绘控制层:
 * - 自绘控制器: 上下渐变遮罩 + 时间/缓冲进度条(拖动加粗+时间气泡) + 选集/倍速/全屏
 * - 手势: 单击显隐控制层 / 双击播放暂停 / 横滑快进(预览) / 长按倍速快进 / 双指缩放
 *   (左右分区双击快进快退、边缘竖滑亮度音量已按需求移除)
 * - 自动隐藏 4s / 播完自动下一集 / 横屏返回先退全屏
 * - 竖屏: 16:9 画面 + 线路切换 + 选集面板; 横屏: 全屏 + 选集底部弹层
 */
@UnstableApi
@OptIn(ExperimentalMaterial3Api::class) // v5.3.0: 函数体内新增音效弹层 ModalBottomSheet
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
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val s = session ?: initial
    if (s == null) {
        // 详情/会话加载中: 不转圈, 直接进页面骨架——入场动画天然遮住加载
        PlayerSkeleton(onClose)
        return
    }
    val downloadRecords by DownloadStore.records.collectAsState()
    val myDownloadRecords = remember(downloadRecords, s.vodId, s.vodName, s.sourceIndex, s.source.code) {
        val base = if (s.vodId > 0) downloadRecords.filter { it.vodId == s.vodId }
        else downloadRecords.filter { it.vodId <= 0 && it.title == s.vodName }
        // v5.4.36: 按 sourceCode 归属当前线路（线路顺序变化后旧记录 index 可能不同）
        base.filter { downloadRecordMatchesSource(it, s.sourceIndex, s.source.code) }
    }
    // 兼容旧记录 id：把记录映射到当前会话的集数 key，线路顺序变化后绿点/进度条/长按仍对得上。
    // v5.4.40: 同一线路里可能有多个同名集（两个「第一集」）——优先按 episodeIndex 精确归属，
    // 只有集名在当前列表中唯一时才允许按集名回退匹配，避免一集下载让两个同名按钮都跑进度。
    val myDownloadById = remember(myDownloadRecords, s.episodes, s.sourceIndex, s.vodId) {
        val map = HashMap<String, DownloadStore.Record>()
        val nameCounts = s.episodes.groupingBy { it.name }.eachCount()
        myDownloadRecords.forEach { rec ->
            val epIdx = when {
                rec.episodeIndex in s.episodes.indices &&
                    (rec.episodeName.isBlank() || s.episodes[rec.episodeIndex].name == rec.episodeName) ->
                    rec.episodeIndex
                rec.episodeName.isNotBlank() && nameCounts[rec.episodeName] == 1 ->
                    s.episodes.indexOfFirst { it.name == rec.episodeName }
                else -> -1
            }
            if (epIdx >= 0) {
                val key = downloadRecordId(s.vodId, s.sourceIndex, epIdx, s.episodes[epIdx].name)
                val old = map[key]
                if (old == null || rec.ts > old.ts) map[key] = rec
            }
        }
        map
    }
    val myActiveProgress = aggregateActiveProgress(myDownloadRecords)
    val onlineNow by rememberIsOnline()
    fun downloadRecordFor(epIndex: Int): DownloadStore.Record? {
        val ep = s.episodes.getOrNull(epIndex) ?: return null
        return myDownloadById[downloadRecordId(s.vodId, s.sourceIndex, epIndex, ep.name)]
    }
    fun episodeEnabled(epIndex: Int): Boolean =
        !s.downloadMode || onlineNow ||
            downloadRecordFor(epIndex)?.status == DownloadStore.Status.DONE
    fun playEpisodeFromUi(epIndex: Int) {
        if (!episodeEnabled(epIndex)) return
        s.episodes.getOrNull(epIndex) ?: return
        if (s.downloadMode) {
            val rec = downloadRecordFor(epIndex)
            if (rec?.status == DownloadStore.Status.DONE && !rec.localUri.isNullOrBlank()) {
                vm.playLocalDownload(rec.localUri, epIndex)
                return
            }
            vm.playEpisodeAt(
                epIndex,
                force = s.state is AppViewModel.PlayState.Idle || s.index != epIndex,
            )
        } else {
            vm.playEpisodeAt(epIndex)
        }
    }

    // 挂 trackSelector: 声道偏好(自动/立体声/单声道)经 maxAudioChannelCount 选轨
    val trackSelector = remember { androidx.media3.exoplayer.trackselection.DefaultTrackSelector(context) }
    // v5.1.0: 补音频属性——媒体用途+影视内容类型+音频焦点托管(此前完全没设,
    // 系统按默认路由/打断处理)；音效增强(audiofx 三件套)挂其音频会话
    val player = remember {
        ExoPlayer.Builder(context)
            // v5.4.43: 加大前向缓冲（默认仅 50s 且受字节数上限约束），
            // 长按 3x 播放时缓冲消耗是 1x 的三倍，留足缓冲减少倍速/松手时重新缓冲；
            // 优先按时间而非字节数保留缓冲，高码率源也能缓冲到位。
            .setLoadControl(
                androidx.media3.exoplayer.DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        /* minBufferMs = */ 60_000,
                        /* maxBufferMs = */ 180_000,
                        /* bufferForPlaybackMs = */ 2_500,
                        /* bufferForPlaybackAfterRebufferMs = */ 4_000,
                    )
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build(),
            )
            // v5.4.2: 长按 3x 松手恢复慢根治。默认 Sonic 变速要等已写进
            // AudioTrack 的音频缓冲(~0.5s 的 3x 拉伸音频)排干才切换速率，
            // 视频跟音频时钟走 → 松手体感延迟半秒不干脆。开启
            // AudioTrack 原生 playbackParams（平台 timestretch）后速率
            // 变化在 track 层即时生效（缓冲整体重定速率）；不支持的平台
            // 自动回退 Sonic 路径，无副作用。
            .setRenderersFactory(
                androidx.media3.exoplayer.DefaultRenderersFactory(context)
                    .setEnableAudioTrackPlaybackParams(true),
            )
            .setTrackSelector(trackSelector)
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .build()
    }

    // v5.4.28: 画面冻结自救——seek 后等待首帧渲染的截止时间戳(0=无需等待) + PlayerView 引用
    val playerViewRef = remember { java.util.concurrent.atomic.AtomicReference<PlayerView?>(null) }
    val pendingFrameDeadline = remember { java.util.concurrent.atomic.AtomicLong(0L) }

    // ---- 播放器状态 ----
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var showBufferSpinner by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var bufferedMs by remember { mutableStateOf(0L) }
    var ended by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1f) }
    var audioSessionId by remember { mutableStateOf(0) } // v5.1.0: 音频会话 id(音效增强挂载点)

    // v5.4.5: 音效不生效真根治（v5.4.2 预生成方案有致命守卫漏洞，设备实测踩坑）。
    // 字节码实锤（media3-exoplayer 1.4.1 ExoPlayerImpl 构造器）：build() 时就急切
    // 生成会话（Util.generateAudioSessionIdV21），player.audioSessionId 立即非 0
    // 且就是轨道实际使用的会话。v5.4.2 预生成的守卫 `player.audioSessionId == 0`
    // 因此恒 false → audioSessionId 状态永远 0 → 下面四个效果器挂载
    // `if (audioSessionId > 0 && …)` 一次都没执行过——设备实测铁证：音频轨道
    // 跑在 session 16945 上，整个播放窗口 logcat 零 createEffect（效果器从未
    // 创建），开关怎么切自然毫无声音变化。
    // 修法：直接采用播放器构造时自带的会话（= 轨道实际会话）；仅当异常地为 0
    // 才预生成兜底。效果器在轨道出现前挂上会话即注册（Android 12+ 按会话注册，
    // 轨道加入自动生效，17033 会话实测注册成功）。
    LaunchedEffect(player) {
        runCatching {
            var sid = player.audioSessionId
            if (sid == 0) {
                val am = context.getSystemService(android.media.AudioManager::class.java)
                sid = am?.generateAudioSessionId() ?: 0
                if (sid != 0) player.setAudioSessionId(sid)
            }
            if (sid != 0) audioSessionId = sid
        }
    }

    // ---- 控制层状态 ----
    var controllerVisible by remember { mutableStateOf(true) }
    var barScrubbing by remember { mutableStateOf(false) } // 底栏进度条拖动中
    var barScrubPos by remember { mutableStateOf(0L) }
    // v5.4.8: 松手后位置保持——seekTo 后 positionMs 要过一拍才跟上, 直接回读
    // 会先闪回旧进度再跳到目标(用户实测"拖动松手闪一下再回去"); 用 pending
    // 托住显示, 直到真实位置追上目标(±1.2s)或 1.5s 超时兜底(起播缓冲等)
    var barPendingSeek by remember { mutableStateOf<Long?>(null) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubPos by remember { mutableStateOf(0L) }
    var scrubForward by remember { mutableStateOf(true) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showEpSheet by remember { mutableStateOf(false) }
    var showAudioFxSheet by remember { mutableStateOf(false) } // v5.3.0: 播放器内音效弹层
    var showCastSheet by remember { mutableStateOf(false) }
    var showDownloadChoice by remember { mutableStateOf(false) }
    var showBatchDownload by remember { mutableStateOf(false) }
    var recordAction by remember { mutableStateOf<DownloadStore.Record?>(null) }
    var speedBoost by remember { mutableStateOf(false) } // 长按倍速快进畅看中
    var infoExpanded by remember { mutableStateOf(false) } // 简介展开
    val epListLayout by com.zysher.ztv.ZtvPrefs.epListLayoutFlow.collectAsState() // 选集布局: 方格/列表
    val flowSpeed by com.zysher.ztv.ZtvPrefs.monetFlowSpeedFlow.collectAsState() // 详情莫奈背景飘动速度: 0低/1中/2高(默认中, 常开)
    var monetColors by remember { mutableStateOf<List<Color>?>(null) } // 封面取色染层
    // v5.4.7: 原始(未压 alpha)取色——胶囊进度条/迷你条颜色追随本视频莫奈取色
    var monetRaw by remember { mutableStateOf<List<Color>?>(null) }
    val detailListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var portraitFull by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(false)
    } // 竖屏比例视频(如 9:16)的竖屏全屏

    // ---- 双指缩放(v5.0.3): 状态提升出 View 工厂, Compose 侧「复位缩放」直接调 ----
    // 竖屏禁止放大(只横屏允许); 任意方向捏合; 放大后单指/双指任意方向平移; 一键复位
    val zoomedState = remember { mutableStateOf(false) }
    val zoomScaleState = remember { mutableStateOf(1f) }
    val zoomCtl = remember {
        ZoomController().apply {
            onChanged = { s, z -> zoomScaleState.value = s; zoomedState.value = z }
        }
    }
    val zoomed by zoomedState
    val zoomScaleVal by zoomScaleState
    val resetZoom = {
        com.zysher.ztv.ui.util.Haptics.tap()
        zoomCtl.reset()
    }

    // 下载/复制：本集真实直链在 PlayState.Ready
    val clipboard = LocalClipboardManager.current
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    durationMs = player.duration.coerceAtLeast(0L)
                    // v5.1.0: 已成功起播——此后再出错算中途断流, 不自动换线
                    vm.markPlaybackReady()
                }
                if (state == Player.STATE_ENDED) ended = true
            }

            // v5.1.0: 音频会话 id(音效增强三件套挂载点)
            override fun onAudioSessionIdChanged(sessionId: Int) {
                audioSessionId = sessionId
            }

            // v5.1.0: 播放器错误——首次起播失败交 VM 按线路失败处置(自动换源)
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                vm.onPlaybackError(error.errorCodeName)
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                // 画中画窗口宽高比跟随视频画面
                if (videoSize.width > 0 && videoSize.height > 0) {
                    com.zysher.ztv.ui.util.PlayerGlobal.videoW = videoSize.width
                    com.zysher.ztv.ui.util.PlayerGlobal.videoH = videoSize.height
                }
            }
        }
        // v5.4.28: 解码器/画面 reset 后首帧渲染成功回调——解除冻结预警
        val analyticsListener = object : AnalyticsListener {
            override fun onRenderedFirstFrame(
                eventTime: AnalyticsListener.EventTime,
                output: Any,
                renderTimeMs: Long,
            ) {
                pendingFrameDeadline.set(0L)
            }
        }
        player.addListener(listener)
        player.addAnalyticsListener(analyticsListener)
        com.zysher.ztv.ui.util.PlayerGlobal.playerRef.value = player
        onDispose {
            player.removeAnalyticsListener(analyticsListener)
            player.removeListener(listener)
            if (com.zysher.ztv.ui.util.PlayerGlobal.playerRef.value === player) {
                com.zysher.ztv.ui.util.PlayerGlobal.playerRef.value = null
            }
        }
    }

    // v5.4.43: 变速/首帧切换瞬间的短暂缓冲(<350ms)不闪加载圈，持续缓冲才显示
    LaunchedEffect(isBuffering) {
        if (!isBuffering) {
            showBufferSpinner = false
        } else {
            delay(350)
            if (isBuffering) showBufferSpinner = true
        }
    }

    // v5.4.25: 正在观看时缓冲卡住(加载慢)超过 15s——不自动换源, 弹窗问用户
    // 「重新加载」还是「切换线路」(用户设计: 已开始播放期间不允许自动跳线)
    LaunchedEffect(isBuffering, isPlaying, s.state is AppViewModel.PlayState.Ready) {
        if (!isBuffering || !isPlaying || s.state !is AppViewModel.PlayState.Ready) return@LaunchedEffect
        delay(15_000)
        if (isBuffering && isPlaying) vm.onBufferingTimeout()
    }

    // 画中画: 全局播放状态上报(Activity 层按 Home 进小窗/小窗被划掉时暂停用)
    androidx.compose.runtime.LaunchedEffect(isPlaying) {
        com.zysher.ztv.ui.util.PlayerGlobal.isPlaying.value = isPlaying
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
            // v5.4.7: 播放页销毁——恢复自绘状态栏
            com.zysher.ztv.ui.util.AppStatusBarState.visible = true
            // 恢复系统亮度：播放器内手动调的亮度不能泄漏到其他页面
            activity?.window?.attributes = activity?.window?.attributes?.apply {
                screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }

    // v5.0.3: 进播放页收起输入法——搜索页输入框焦点常驻, 后台切回播放页
    // 时窗口复焦会自动弹 IME, 这里进页兜底收一次
    LaunchedEffect(Unit) {
        com.zysher.ztv.ui.util.ImeUtil.hide(context)
    }

    val fullscreen = landscape || portraitFull
    // v5.4.7: 全屏时摘掉根部自绘状态栏(AppStatusBar), 退全屏恢复;
    // 系统状态栏已全局隐藏, setSystemBarsHidden 只控导航栏
    val statusH = com.zysher.ztv.ui.util.LocalImmersiveStatusHeight.current
    LaunchedEffect(fullscreen) {
        if (fullscreen) {
            setSystemBarsHidden(activity, true)
            com.zysher.ztv.ui.util.AppStatusBarState.visible = false
        } else {
            // v5.4.30: 退出全屏先保持导航栏隐藏，等横竖屏切换稳定后再恢复，
            // 避免小白条在旋转过渡帧短暂露出白底（沉浸闪一下）
            kotlinx.coroutines.delay(180)
            setSystemBarsHidden(activity, false)
            com.zysher.ztv.ui.util.AppStatusBarState.visible = true
        }
    }

    // v5.1.0: 画中画模式已移除——按 Home 退后台即暂停（MainActivity.onStop），无小窗
    val fullscreenOrPip = fullscreen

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

    // 源集对齐且 Ready 后跳到上次位置（只在匹配历史集时消耗，防第 0 集先 Ready 吃掉标记）。
    // 必须等 durationMs > 0 再 seek: seek 与媒体装载两个 effect 同帧重启时,
    // 装载的 setMediaSource(resetPosition=true) 会把先执行的 seekTo 清回 0 —— 
    // 这就是 v3.5.0 进度不恢复的根因。durationMs>0 意味着 prepared, 此后 seek 不会被冲掉。
    // v5.4.30: 每次重新装载(换源/重试/换集)进入 Resolving 时重置恢复标记，
    // 让后续 Ready 能再次执行「携带进度续播」
    LaunchedEffect(s.state) {
        if (s.state is AppViewModel.PlayState.Resolving) positionRestored = false
    }

    LaunchedEffect(s.state, s.sourceIndex, s.index, durationMs > 0) {
        val st = s.state
        if (st is AppViewModel.PlayState.Ready && !positionRestored && durationMs > 0) {
            // v5.4.30: 换源/重新加载携带的进度优先——新线路就绪后直接续到当前观看位置
            val switchPos = s.resumePosMs
            if (switchPos > 0L) {
                positionRestored = true
                val target = switchPos.coerceAtMost((durationMs - 5000L).coerceAtLeast(0L))
                if (target > 0L) {
                    pendingFrameDeadline.set(
                        android.os.SystemClock.elapsedRealtime() + 4000L,
                    )
                    if (com.zysher.ztv.dlna.DlnaCast.isActive) {
                        com.zysher.ztv.dlna.DlnaCast.seek(target / 1000L)
                    } else {
                        player.seekTo(target)
                    }
                }
                return@LaunchedEffect
            }
            val vid = detail.detail?.id ?: 0L
            val h = com.zysher.ztv.history.WatchHistory.get(vid)
            if (h != null && h.sourceIndex == s.sourceIndex && h.epIndex == s.index) {
                positionRestored = true
                if (h.positionMs > 10_000 &&
                    (durationMs <= 0 || h.positionMs < durationMs - 15_000)
                ) {
                    pendingFrameDeadline.set(
                        android.os.SystemClock.elapsedRealtime() + 4000L,
                    )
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
            val next = s.index + 1
            if (next in s.episodes.indices) {
                if (s.downloadMode) {
                    if (episodeEnabled(next)) playEpisodeFromUi(next)
                } else {
                    vm.playAdjacent(1)
                }
            }
        }
    }

    // 换集/换源: 重置进度与恢复标记（控制器由 exo 在播放状态变化时自动弹出; 缩放随画面区重建自动复位 1x）
    LaunchedEffect(s.sourceIndex, s.index) {
        positionMs = 0
        durationMs = 0
        positionRestored = false
    }


    // 声道偏好: 自动不限 / 立体声≤2 / 单声道≤1 (media3 选轨参数)
    val audioChannelMode by com.zysher.ztv.ZtvPrefs.audioChannelModeFlow.collectAsState()
    LaunchedEffect(audioChannelMode) {
        trackSelector.parameters = trackSelector.buildUponParameters()
            .setMaxAudioChannelCount(
                when (audioChannelMode) {
                    1 -> 2
                    2 -> 1
                    else -> Int.MAX_VALUE
                },
            )
            .build()
    }

    // 播放器音量 + 静音(设置 → 声音设置)
    val playerVolume by com.zysher.ztv.ZtvPrefs.playerVolumeFlow.collectAsState()
    val audioMuted by com.zysher.ztv.ZtvPrefs.audioMutedFlow.collectAsState()
    LaunchedEffect(playerVolume, audioMuted) {
        player.volume = if (audioMuted) 0f else playerVolume
    }

    // v5.1.0: 音效增强三件套(设置 → 声音设置)——android.media.audiofx 挂播放器
    // 音频会话, 开关即时生效(DisposableEffect key 变化即重建/释放)
    // v5.3.0: 强度参数化 + 均衡器（段电平观察 prefs，拖动经 AudioFx 实时应用）
    val fxSurround by com.zysher.ztv.ZtvPrefs.fxSurroundFlow.collectAsState()
    val fxBass by com.zysher.ztv.ZtvPrefs.fxBassFlow.collectAsState()
    val fxLoudness by com.zysher.ztv.ZtvPrefs.fxLoudnessFlow.collectAsState()
    val surroundStrength by com.zysher.ztv.ZtvPrefs.fxSurroundStrengthFlow.collectAsState()
    val bassStrength by com.zysher.ztv.ZtvPrefs.fxBassStrengthFlow.collectAsState()
    val loudnessGain by com.zysher.ztv.ZtvPrefs.fxLoudnessGainFlow.collectAsState()
    val fxEqualizer by com.zysher.ztv.ZtvPrefs.fxEqualizerFlow.collectAsState()
    val eqLevelsRaw by com.zysher.ztv.ZtvPrefs.eqBandLevelsFlow.collectAsState()
    var eqRef by remember { mutableStateOf<android.media.audiofx.Equalizer?>(null) }
    DisposableEffect(audioSessionId, fxSurround, surroundStrength) {
        var fx: android.media.audiofx.Virtualizer? = null
        if (audioSessionId > 0 && fxSurround) {
            runCatching {
                fx = android.media.audiofx.Virtualizer(0, audioSessionId).apply {
                    setStrength(surroundStrength.toShort())
                    enabled = true
                }
            }
        }
        onDispose { runCatching { fx?.release() } }
    }
    DisposableEffect(audioSessionId, fxBass, bassStrength) {
        var fx: android.media.audiofx.BassBoost? = null
        if (audioSessionId > 0 && fxBass) {
            runCatching {
                fx = android.media.audiofx.BassBoost(0, audioSessionId).apply {
                    setStrength(bassStrength.toShort()) // 0-1000 设备标度
                    enabled = true
                }
            }
        }
        onDispose { runCatching { fx?.release() } }
    }
    DisposableEffect(audioSessionId, fxLoudness, loudnessGain) {
        var fx: android.media.audiofx.LoudnessEnhancer? = null
        if (audioSessionId > 0 && fxLoudness) {
            runCatching {
                fx = android.media.audiofx.LoudnessEnhancer(audioSessionId).apply {
                    setTargetGain(loudnessGain) // mB(0.1dB)
                    enabled = true
                }
            }
        }
        onDispose { runCatching { fx?.release() } }
    }
    // 均衡器：挂载 + prefs 电平应用 + 实时拖动回调注册
    DisposableEffect(audioSessionId, fxEqualizer) {
        var eq: android.media.audiofx.Equalizer? = null
        if (audioSessionId > 0 && fxEqualizer) {
            runCatching {
                eq = android.media.audiofx.Equalizer(0, audioSessionId).apply { enabled = true }
                eqRef = eq
                // v5.4.0: 发布实时元数据（段数/电平范围/中心频率/设备预设名）——
                // 面板（设置页/播放器弹层）优先读这里，全局混音兜底设备会抛异常
                eq?.let { e ->
                    com.zysher.ztv.ui.util.AudioFx.publishEqMeta(
                        com.zysher.ztv.ui.util.AudioFx.EqMeta(
                            bands = e.numberOfBands.toInt(),
                            minLevel = e.bandLevelRange[0].toInt(),
                            maxLevel = e.bandLevelRange[1].toInt(),
                            freqs = (0 until e.numberOfBands).map {
                                e.getCenterFreq(it.toShort()).toInt()
                            },
                            presetNames = (0 until e.numberOfPresets).map {
                                e.getPresetName(it.toShort())
                            },
                        ),
                    )
                }
            }
        }
        onDispose {
            com.zysher.ztv.ui.util.AudioFx.publishEqMeta(null)
            runCatching { eq?.release() }
            if (eqRef === eq) eqRef = null
        }
    }
    LaunchedEffect(eqLevelsRaw, fxEqualizer, audioSessionId) {
        val eq = eqRef ?: return@LaunchedEffect
        val levels = eqLevelsRaw.split(',').mapNotNull { it.trim().toIntOrNull() }
        (0 until eq.numberOfBands).forEach { b ->
            val lvl = (levels.getOrNull(b) ?: 0).coerceIn(
                eq.bandLevelRange[0].toInt(), eq.bandLevelRange[1].toInt(),
            )
            runCatching { eq.setBandLevel(b.toShort(), lvl.toShort()) }
        }
    }
    DisposableEffect(Unit) {
        onDispose { com.zysher.ztv.ui.util.AudioFx.applyEqBand = null }
    }
    LaunchedEffect(eqRef) {
        com.zysher.ztv.ui.util.AudioFx.applyEqBand = { band, level ->
            val eq = eqRef
            if (eq != null) {
                runCatching {
                    eq.setBandLevel(
                        band.coerceIn(0, eq.numberOfBands - 1).toShort(),
                        level.coerceIn(
                            eq.bandLevelRange[0].toInt(), eq.bandLevelRange[1].toInt(),
                        ).toShort(),
                    )
                }
            }
        }
    }

    // v5.1.0: 自动换线浮层 1.6s 自动消失 + 换线成功清脆震感
    val switchNoticeTop by vm.switchNotice.collectAsState()
    LaunchedEffect(switchNoticeTop) {
        if (switchNoticeTop != null) {
            com.zysher.ztv.ui.util.Haptics.success()
            delay(1600)
            vm.clearSwitchNotice()
        }
    }

    // 控制层自动隐藏 (播放中 4s)
    val sheetOpen = showSpeedSheet || showEpSheet || showAudioFxSheet || showCastSheet ||
        showDownloadChoice || showBatchDownload
    LaunchedEffect(controllerVisible, isPlaying, scrubbing, barScrubbing, sheetOpen, speedBoost) {
        if (controllerVisible && isPlaying && !scrubbing && !barScrubbing && !sheetOpen && !speedBoost) {
            delay(4000)
            controllerVisible = false
        }
    }

    // 详情区莫奈取色: 封面提取两色(vibrant 主色 + muted/派生 次色) →
    // 两色渐变流动染层(深色压暗浅色减淡), 详情区背景渐变用
    val monetDark = isInDarkTheme()
    val monetPic = detail.detail?.pic
    LaunchedEffect(monetPic, monetDark) {
        monetColors = null
        monetRaw = null
        if (monetPic.isNullOrBlank()) return@LaunchedEffect
        val (a, b) = com.zysher.ztv.ui.util.Monet.twoColors(context, monetPic)
            ?: return@LaunchedEffect
        monetRaw = listOf(Color(a), Color(b))
        monetColors = if (monetDark) {
            listOf(Color(a).copy(alpha = 0.38f), Color(b).copy(alpha = 0.20f))
        } else {
            listOf(Color(a).copy(alpha = 0.18f), Color(b).copy(alpha = 0.09f))
        }
    }
    // v5.4.7: 播放条颜色 = 本视频莫奈取色主色（无取色回退默认粉）
    val monetAccent = monetRaw?.firstOrNull() ?: PlayerPink
    // v5.4.9: 粒子特效总开关（拖动粒子 + 进播放页过渡粒子）
    val particleFxOn by com.zysher.ztv.ZtvPrefs.particleFxFlow.collectAsState()
    // v5.4.26: 竖屏画面上下位置（距状态栏额外下沉 dp）
    val videoTopOffset by com.zysher.ztv.ZtvPrefs.videoTopOffsetFlow.collectAsState()

    // 倍速
    val boostSpeed by com.zysher.ztv.ZtvPrefs.longPressBoostSpeedFlow.collectAsState()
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
            val isLocal = st.url.startsWith("content://") || st.url.startsWith("file://")
            val mediaSource = if (isLocal) {
                // 下载管理入口：直接播放本地已下载文件，不走外链解析/外部播放器
                DefaultMediaSourceFactory(context)
                    .createMediaSource(MediaItem.fromUri(st.url))
            } else {
                val ua = st.headers["user-agent"]
                val rest = st.headers.filterKeys { it != "user-agent" }
                val dsFactory = DefaultHttpDataSource.Factory()
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(8000)
                    .setReadTimeoutMs(12000)
                    .apply {
                        if (rest.isNotEmpty()) setDefaultRequestProperties(rest)
                        if (!ua.isNullOrBlank()) setUserAgent(ua)
                    }
                DefaultMediaSourceFactory(dsFactory)
                    .createMediaSource(MediaItem.fromUri(st.url))
            }
            player.setMediaSource(mediaSource, true)
            player.prepare()
            // 投屏中: 本机只装载不自动播(电视在放); 拉回手机/停投屏后由用户控制
            player.playWhenReady = !com.zysher.ztv.dlna.DlnaCast.isActive
        }
    }

    // 全屏(横屏或竖屏全屏)时返回手势 = 先关弹层，再退全屏 (优先于关闭播放器)
    // v5.4.31: 弹层打开时禁用预测返回，把返回手势让给弹层/BackHandler，避免先退全屏
    PredictiveBackHandler(enabled = fullscreen && !sheetOpen) { flow ->
        try {
            flow.collect { }
            when {
                showSpeedSheet -> showSpeedSheet = false
                showEpSheet -> showEpSheet = false
                showAudioFxSheet -> showAudioFxSheet = false
                showCastSheet -> showCastSheet = false
                showDownloadChoice -> showDownloadChoice = false
                showBatchDownload -> showBatchDownload = false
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

    // v5.4.30: 播放器内任意弹层(倍速/选集/音效/投屏)打开时，返回键优先关闭弹层，
    // 不再必须先手动下滑/点外部才能收起
    BackHandler(enabled = sheetOpen) {
        when {
            showSpeedSheet -> showSpeedSheet = false
            showEpSheet -> showEpSheet = false
            showAudioFxSheet -> showAudioFxSheet = false
            showCastSheet -> showCastSheet = false
            showDownloadChoice -> showDownloadChoice = false
            showBatchDownload -> showBatchDownload = false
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
    // orientation 必须 live 读取: 此 lambda 被 View 层(exo 全屏按钮)长期持有,
    // 捕获组合期的 landscape 会在旋转后过期
    val toggleFullscreen: () -> Unit = {
        val landscapeNow = context.resources.configuration.orientation ==
            Configuration.ORIENTATION_LANDSCAPE
        if (landscapeNow || portraitFull) {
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

    // v5.4.32: 下载入口支持「下载本集 / 批量下载」；下载记录按剧集缓存并支持离线展示
    fun enqueueSessionEpisodes(indices: List<Int>, batch: Boolean): Int {
        val cur = vm.session.value ?: return 0
        val d = detail.detail
        cacheSessionVod(d, cur)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        var added = 0
        var retried = 0
        indices.forEach { idx ->
            val ep = cur.episodes.getOrNull(idx) ?: return@forEach
            // v5.4.36: 按源 + 集查已有记录，避免线路顺序变化/旧 id 造成重复下载；
            // 已失败的集直接断点重试而不是新建一条。
            // v5.4.40: 同名剧集（两个「第一集」）先按集序号精确匹配；只有集名唯一时才按集名回退，
            // 否则下载其中一个会把另一个同名集也误判为「已在下载中」而一起跑进度。
            val nameCounts = cur.episodes.groupingBy { it.name }.eachCount()
            val existing = DownloadStore.records.value.firstOrNull { ex ->
                if (ex.vodId != cur.vodId ||
                    !downloadRecordMatchesSource(ex, cur.sourceIndex, cur.source.code)
                ) {
                    false
                } else {
                    val sameIndex = ex.episodeIndex == idx &&
                        (ex.episodeName.isBlank() || ex.episodeName == ep.name)
                    val uniqueNameFallback = ex.episodeName.isNotBlank() &&
                        ex.episodeName == ep.name && nameCounts[ep.name] == 1
                    sameIndex || uniqueNameFallback
                }
            }
            if (existing != null) {
                if (existing.status == DownloadStore.Status.FAILED) {
                    DownloadStore.retry(existing.id)
                    retried++
                }
                return@forEach
            }
            val rec = buildDownloadRecord(d, cur, idx, batch) ?: return@forEach
            if (DownloadStore.enqueue(rec)) added++
        }
        if (added > 0 || retried > 0) DownloadService.start(context)
        return added + retried
    }

    fun downloadSingleCurrent() {
        val cur = vm.session.value ?: return
        val added = enqueueSessionEpisodes(listOf(cur.index), batch = false)
        if (added > 0) {
            Toast.makeText(context, "已加入下载", Toast.LENGTH_SHORT).show()
        } else {
            val epName = cur.episodes.getOrNull(cur.index)?.name.orEmpty()
            val existing = myDownloadById[downloadRecordId(cur.vodId, cur.sourceIndex, cur.index, epName)]
            val msg = when (existing?.status) {
                DownloadStore.Status.DONE -> "该集已下载，可在下载管理中查看"
                DownloadStore.Status.RUNNING, DownloadStore.Status.QUEUED -> "该集正在下载"
                DownloadStore.Status.FAILED -> "该集下载失败，可在下载管理中重试"
                null -> "已在下载列表中"
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    // 复制: 供 View 层注入按钮调用, 读 vm 实时会话(按钮生命周期长于组合)

    fun copyCurrent() {
        val cur = vm.session.value ?: return
        val st = cur.state
        if (st is AppViewModel.PlayState.Ready) {
            clipboard.setText(AnnotatedString(st.url))
            Toast.makeText(context, "已复制本集真实链接", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "链接解析中，请稍候", Toast.LENGTH_SHORT).show()
        }
    }

    // ---- 投屏 (DLNA): 电视进度可控 + 投屏断点同步一次 + 手机/电视双控制 ----
    val cast by com.zysher.ztv.dlna.DlnaCast.state.collectAsState()
    var castDevices by remember { mutableStateOf<List<com.zysher.ztv.dlna.DlnaDevice>>(emptyList()) }
    var castSearching by remember { mutableStateOf(false) }
    // v5.4.30: 切线路/重新加载时取当前播放进度（本机/投屏统一），带到新源继续播
    fun currentPlaybackPosMs(): Long =
        if (cast.active) cast.posSec * 1000L else player.currentPosition.coerceAtLeast(0L)
    var lastCastUrl by remember { mutableStateOf<String?>(null) }

    fun rescanCast() {
        scope.launch {
            castSearching = true
            castDevices = emptyList()
            castDevices = com.zysher.ztv.dlna.Ssdp.discover(context)
            castSearching = false
        }
    }

    fun startCast(dev: com.zysher.ztv.dlna.DlnaDevice) {
        val st = s.state
        if (st !is AppViewModel.PlayState.Ready) {
            Toast.makeText(context, "视频解析中，稍后再试", Toast.LENGTH_SHORT).show()
            return
        }
        // 手机暂停保留断点; 投屏时同步一次手机进度到电视, 此后双端独立可控
        player.pause()
        lastCastUrl = st.url
        com.zysher.ztv.dlna.DlnaCast.start(
            dev,
            st.url,
            "${s.vodName} ${s.episodes.getOrNull(s.index)?.name ?: ""}".trim(),
            player.currentPosition / 1000,
        )
        showCastSheet = false
    }

    // 拉回手机: 同步电视当前进度到手机并本机续播
    fun pullBackToPhone() {
        val pos = cast.posSec
        com.zysher.ztv.dlna.DlnaCast.stopCast(alsoStopTv = true)
        if (pos > 0) player.seekTo(pos * 1000)
        player.play()
        showCastSheet = false
    }

    // 投屏中换集 → 电视跟随换集(从头播); 首次投屏/未投屏不触发
    val readyUrl = (s.state as? AppViewModel.PlayState.Ready)?.url
    // v5.4.28: 换源/换集后清除旧的等待首帧预警
    LaunchedEffect(readyUrl) {
        pendingFrameDeadline.set(0L)
    }
    LaunchedEffect(isPlaying) {
        if (isPlaying && pendingFrameDeadline.get() != 0L) {
            // 暂停中 seek 后恢复播放: 从恢复时刻重新计时, 避免一恢复就误判
            pendingFrameDeadline.set(android.os.SystemClock.elapsedRealtime() + 4000L)
        }
    }
    LaunchedEffect(readyUrl) {
        if (readyUrl == null) return@LaunchedEffect
        val prev = lastCastUrl
        if (prev != null && prev != readyUrl && com.zysher.ztv.dlna.DlnaCast.isActive) {
            com.zysher.ztv.dlna.DlnaCast.playUrl(
                readyUrl,
                "${s.vodName} ${s.episodes.getOrNull(s.index)?.name ?: ""}".trim(),
            )
        }
    }

    // v5.4.28: 画面冻结看门狗——每次 seek/刷新后等待 ExoPlayer 的「首帧已渲染」回调;
    // 超时(4s)仍在播放但没有首帧 = 声音在放画面冻住, 自动原地 seek 刷新;
    // 连续两次仍无效则重新挂载画面输出, 逼解码器/渲染器重建。
    LaunchedEffect(player, readyUrl) {
        var healCount = 0
        var lastHealAt = 0L
        while (true) {
            delay(1000)
            val deadline = pendingFrameDeadline.get()
            if (deadline <= 0L) {
                healCount = 0
                continue
            }
            if (!isPlaying || isBuffering || scrubbing || barScrubbing ||
                ended || readyUrl == null
            ) continue
            if (player.videoFormat == null) continue
            val now = android.os.SystemClock.elapsedRealtime()
            if (now > deadline && now - lastHealAt > 4500L) {
                lastHealAt = now
                healCount++
                val pos = player.currentPosition.coerceAtLeast(0L)
                player.seekTo(pos)
                pendingFrameDeadline.set(now + 4500L)
                if (healCount >= 2) {
                    // 二级自救：重新挂载画面输出，逼解码器重建
                    (playerViewRef.get()?.videoSurfaceView as? android.view.SurfaceView)?.let { sv ->
                        runCatching {
                            player.clearVideoSurfaceView(sv)
                            player.setVideoSurfaceView(sv)
                        }
                    }
                }
            }
        }
    }

    // 投屏连接成功提示(仅新连接时弹一次; 重进播放页接回已有投屏不弹)
    var wasCastActive by remember { mutableStateOf(cast.active) }
    LaunchedEffect(cast.active) {
        if (cast.active && !wasCastActive && cast.deviceName.isNotEmpty()) {
            Toast.makeText(context, "已投屏到 ${cast.deviceName}", Toast.LENGTH_SHORT).show()
        }
        wasCastActive = cast.active
    }

    // 电视端播完自动下一集(片尾 3s 内触发; 跟随换集后电视从头播)
    var castEndHandled by remember { mutableStateOf(false) }
    LaunchedEffect(readyUrl) { castEndHandled = false }
    LaunchedEffect(cast.posSec, cast.durSec) {
        if (cast.active && !castEndHandled && cast.durSec > 30 && cast.posSec >= cast.durSec - 3) {
            castEndHandled = true
            val next = s.index + 1
            if (next in s.episodes.indices) {
                if (s.downloadMode) {
                    if (episodeEnabled(next)) playEpisodeFromUi(next)
                } else {
                    vm.playAdjacent(1)
                }
            }
        }
    }

    // v5.4.27: 跳过开头/结尾（设置可调时长 + 预设，持久化）
    val skipOn by com.zysher.ztv.ZtvPrefs.skipIntroOutroFlow.collectAsState()
    val skipIntroSec by com.zysher.ztv.ZtvPrefs.skipIntroSecFlow.collectAsState()
    val skipOutroSec by com.zysher.ztv.ZtvPrefs.skipOutroSecFlow.collectAsState()
    var skipIntroDismissed by remember { mutableStateOf(false) }
    var skipOutroDismissed by remember { mutableStateOf(false) }
    LaunchedEffect(readyUrl, s.index) {
        skipIntroDismissed = false
        skipOutroDismissed = false
    }
    val skipCurPosMs = if (cast.active) cast.posSec * 1000L else positionMs
    val skipCurDurMs = if (cast.active) cast.durSec * 1000L else durationMs
    val skipIntroEndMs = skipIntroSec * 1000L
    val canSkipIntro = skipOn && !skipIntroDismissed && readyUrl != null && !ended &&
        skipIntroSec > 0 && skipCurDurMs > skipIntroEndMs + 15_000L &&
        skipCurPosMs < skipIntroEndMs - 800L
    val canSkipOutro = skipOn && !skipOutroDismissed && readyUrl != null && !ended &&
        skipOutroSec > 0 && skipCurDurMs > 30_000L && !canSkipIntro &&
        skipCurPosMs >= skipCurDurMs - skipOutroSec * 1000L &&
        skipCurPosMs < skipCurDurMs - 500L

    // v5.4.10: 进播放页过渡粒子改**全屏层**（根 Column 外包 Box，粒子铺满整屏，
    // 不只画面区）；设置「粒子特效」可关
    Box(Modifier.fillMaxSize()) {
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
                    if (fullscreenOrPip) {
                        Modifier.fillMaxSize()
                    } else {
                        // 竖屏: 画面从自绘状态栏下开始再往下沉(默认 28dp, 设置「视频高度」可调 0-220dp)
                        Modifier
                            .padding(top = statusH + videoTopOffset.dp)
                            .aspectRatio(16f / 9f)
                    },
                ),
        ) {
            val st = s.state

            // ---- 手势层 (View 级) ----
            // GestureDetector(单击/双击/长按) + ScaleGestureDetector(双指缩放) +
            // 手写轴锁定状态机(横滑 seek / 边缘竖滑亮度音量)。
            // 不用 Compose 多个 pointerInput 叠罗汉——多层手势检测器之间的指针分发
            // 存在微妙冲突 (v3.4.0 触控失效的教训)。
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        playerViewRef.set(this)
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        // ---- 自绘控制层, 不用 exo 控制器 ----
                        useController = false
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        this.player = player

                        // 双指缩放画面 (1x-4x): v5.0.3 状态提升到 zoomCtl(Compose 侧
                        // 复位按钮/缩放指示共用), 工厂重建(换集/旋转)时 attach 重置回 1x
                        zoomCtl.attach(this)

                        var touchStartX = 0f
                        var touchStartY = 0f
                        var isHorizontalSeek = false
                        var axisLocked = false
                        var multiTouch = false
                        var seekStartPositionMs = 0L
                        // v5.0.3: 已放大时的单指平移轨迹
                        var panTracking = false
                        var lastPanX = 0f
                        var lastPanY = 0f
                        val touchSlop =
                            android.view.ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()

                        val gestureDetector = android.view.GestureDetector(
                            ctx,
                            object : android.view.GestureDetector.SimpleOnGestureListener() {
                                // 单击切换控制层。用 onSingleTapConfirmed 而非 onTapUp:
                                // 双击快进时不会顺手把控制层闪出来
                                override fun onSingleTapConfirmed(e: android.view.MotionEvent): Boolean {
                                    controllerVisible = !controllerVisible
                                    return true
                                }

                                // 长按倍速快进畅看 (v5.4.28: 3x→2x 防部分机型解码冻帧) + 触觉反馈
                                // v5.4.17: 统一走 Haptics(受「震动反馈」开关管控,
                                // 之前直调 performHapticFeedback 绕过开关)
                                override fun onLongPress(e: android.view.MotionEvent) {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    if (!speedBoost) {
                                        speedBoost = true
                                        player.setPlaybackSpeed(boostSpeed)
                                    }
                                }

                                // 双击播放/暂停 (左右分区双击快进快退已按需求移除)
                                override fun onDoubleTap(e: android.view.MotionEvent): Boolean {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    if (player.isPlaying) player.pause() else player.play()
                                    return true
                                }
                            },
                        )

                        val scaleDetector = android.view.ScaleGestureDetector(
                            ctx,
                            object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                                override fun onScale(detector: android.view.ScaleGestureDetector): Boolean {
                                    // v5.0.3: 竖屏禁止放大画面, 只有横屏才行
                                    if (resources.configuration.orientation !=
                                        android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                    ) return false
                                    // 捏合(任意方向)驱动缩放; 缩回 1x 自动复位居中
                                    zoomCtl.scale = (zoomCtl.scale * detector.scaleFactor).coerceIn(1f, 4f)
                                    if (zoomCtl.scale <= 1.001f) {
                                        zoomCtl.offX = 0f
                                        zoomCtl.offY = 0f
                                    }
                                    zoomCtl.apply()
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
                                    panTracking = false
                                    touchStartX = ev.x
                                    touchStartY = ev.y
                                    isHorizontalSeek = false
                                    axisLocked = false
                                }

                                android.view.MotionEvent.ACTION_POINTER_DOWN -> {
                                    multiTouch = true
                                    isHorizontalSeek = false
                                    scrubbing = false
                                    panTracking = false
                                }

                                android.view.MotionEvent.ACTION_MOVE -> {
                                    if (multiTouch && ev.pointerCount >= 2) {
                                        // 双指平移画面 (缩放 >1x 时, 跟随双指中点, 任意方向)
                                        if (zoomCtl.scale > 1f) {
                                            val fx = (ev.getX(0) + ev.getX(1)) / 2f
                                            val fy = (ev.getY(0) + ev.getY(1)) / 2f
                                            if (hasFocus) {
                                                val maxX = (zoomCtl.scale - 1f) * width / 2f
                                                val maxY = (zoomCtl.scale - 1f) * height / 2f
                                                zoomCtl.offX = (zoomCtl.offX + fx - lastFocusX).coerceIn(-maxX, maxX)
                                                zoomCtl.offY = (zoomCtl.offY + fy - lastFocusY).coerceIn(-maxY, maxY)
                                                zoomCtl.apply()
                                            }
                                            lastFocusX = fx
                                            lastFocusY = fy
                                            hasFocus = true
                                        }
                                    } else if (zoomCtl.scale > 1.01f) {
                                        // v5.0.3: 已放大时单指拖动平移画面(任意方向, 含双指抬剩一指)
                                        if (speedBoost) return@setOnTouchListener true
                                        if (!panTracking) {
                                            panTracking = true
                                            lastPanX = ev.x
                                            lastPanY = ev.y
                                        }
                                        val maxX = (zoomCtl.scale - 1f) * width / 2f
                                        val maxY = (zoomCtl.scale - 1f) * height / 2f
                                        zoomCtl.offX = (zoomCtl.offX + ev.x - lastPanX).coerceIn(-maxX, maxX)
                                        zoomCtl.offY = (zoomCtl.offY + ev.y - lastPanY).coerceIn(-maxY, maxY)
                                        lastPanX = ev.x
                                        lastPanY = ev.y
                                        zoomCtl.apply()
                                    } else if (!multiTouch) {
                                        // 倍速畅看中忽略拖动
                                        if (speedBoost) return@setOnTouchListener true
                                        val dx = ev.x - touchStartX
                                        val dy = ev.y - touchStartY
                                        if (!axisLocked &&
                                            (abs(dx) > touchSlop || abs(dy) > touchSlop)
                                        ) {
                                            axisLocked = true
                                            if (abs(dx) > abs(dy)) {
                                                isHorizontalSeek = true
                                                // v5.4.6: 拖动快进起手震感
                                                com.zysher.ztv.ui.util.Haptics.tick()
                                                seekStartPositionMs = player.currentPosition
                                                scrubbing = true
                                                scrubPos = seekStartPositionMs
                                                controllerVisible = false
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
                                        }
                                    }
                                }

                                android.view.MotionEvent.ACTION_UP,
                                android.view.MotionEvent.ACTION_CANCEL,
                                -> {
                                    if (ev.actionMasked == android.view.MotionEvent.ACTION_UP) {
                                        if (isHorizontalSeek) {
                                            // v5.4.6: 松手快进成功震感
                                            com.zysher.ztv.ui.util.Haptics.tap()
                                            pendingFrameDeadline.set(
                                                android.os.SystemClock.elapsedRealtime() + 4000L,
                                            )
                                            player.seekTo(scrubPos)
                                        }
                                        // 松手恢复原速 (SpeedController.stopOverride 同款)
                                        if (speedBoost) {
                                            speedBoost = false
                                            player.setPlaybackSpeed(speed)
                                            // v5.4.43: 不再每次松手都 seekTo 原地刷新——
                                            // 那次 seek 会清空已缓冲数据、重新拉流/等首帧，
                                            // 网络和本地下载都会闪一下加载圈（本地虽不拉流也要
                                            // 重建解码器）。改为松手后检测是否真的冻帧：
                                            // 700ms 内进度没往前走且处于 READY 才触发原地刷新。
                                            val releasePos = player.currentPosition.coerceAtLeast(0L)
                                            val wasPlayingAtRelease = player.isPlaying && !isHorizontalSeek
                                            if (wasPlayingAtRelease) {
                                                scope.launch {
                                                    delay(700)
                                                    if (!speedBoost && player.isPlaying &&
                                                        player.playbackState == Player.STATE_READY
                                                    ) {
                                                        val moved = player.currentPosition - releasePos
                                                        if (moved in 0L..150L) {
                                                            pendingFrameDeadline.set(
                                                                android.os.SystemClock.elapsedRealtime() + 4000L,
                                                            )
                                                            player.seekTo(player.currentPosition.coerceAtLeast(0L))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    scrubbing = false
                                    axisLocked = false
                                    isHorizontalSeek = false
                                    multiTouch = false
                                    hasFocus = false
                                    panTracking = false
                                }
                            }
                            true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // 解析失败覆盖层 (画面/手势层常驻 → 任何状态下单击/手势都有效)
            if (st is AppViewModel.PlayState.Failed) {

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
                                TextButton(onClick = { com.zysher.ztv.ui.util.Haptics.tap(); if (episodeEnabled(s.index - 1)) playEpisodeFromUi(s.index - 1) }) { Text("上一集") }
                            }
                            if (s.index < s.episodes.size - 1) {
                                Spacer(Modifier.width(10.dp))
                                TextButton(onClick = { com.zysher.ztv.ui.util.Haptics.tap(); if (episodeEnabled(s.index + 1)) playEpisodeFromUi(s.index + 1) }) { Text("下一集") }
                            }
                        }
                    }
                }
            }

            // 缓冲指示
            if (st is AppViewModel.PlayState.Ready && showBufferSpinner) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            }

            // 长按倍速快进畅看提示（v5.4.28: 3x→2x 防部分机型解码冻帧）
            if (speedBoost) {
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        "${"%.1f".format(boostSpeed)}x 倍速快进中",
                        color = Color.White,
                        fontSize = 13.sp,
                    )
                }
            }

            // v5.1.0: 手选线路失败 → 询问是否自动换线（自动换源总开关见设置页）
            val switchPrompt by vm.switchPrompt.collectAsState()
            if (switchPrompt != null) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = vm::dismissSwitchPrompt,
                    title = { Text("线路无法播放", fontWeight = FontWeight.Bold) },
                    text = { Text("当前线路「$switchPrompt」无法播放，是否自动切换到其他线路？") },
                    confirmButton = {
                        TextButton(onClick = { vm.confirmSwitchSource(currentPlaybackPosMs()) }) { Text("切换线路") }
                    },
                    dismissButton = {
                        TextButton(onClick = vm::dismissSwitchPrompt) { Text("取消") }
                    },
                )
            }

            // v5.4.25: 观看途中中断/加载超时询问——绝不自动换线, 用户选择重试或换线
            val interruptPrompt by vm.interruptPrompt.collectAsState()
            if (interruptPrompt != null) {
                val p = interruptPrompt!!
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = vm::dismissInterruptPrompt,
                    title = { Text("播放中断", fontWeight = FontWeight.Bold) },
                    text = {
                        Text(
                            "当前线路「${p.lineName}」${p.msg}。" +
                                if (p.canSwitch) "是否重新加载，或切换到其他线路？" else "是否重新加载？",
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { vm.retryFromPrompt(currentPlaybackPosMs()) }) { Text("重新加载") }
                    },
                    dismissButton = {
                        Row {
                            if (p.canSwitch) {
                                TextButton(onClick = { vm.switchFromPrompt(currentPlaybackPosMs()) }) { Text("切换线路") }
                            }
                            TextButton(onClick = vm::dismissInterruptPrompt) { Text("取消") }
                        }
                    },
                )
            }

            // v5.1.0: 自动换线浮层（顶中，1.6s 自动消失）
            val switchNotice by vm.switchNotice.collectAsState()
            if (switchNotice != null) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text("已切换线路：$switchNotice", color = Color.White, fontSize = 12.sp)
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

            // 顶部渐变遮罩 + 标题栏
            androidx.compose.animation.AnimatedVisibility(
                visible = controllerVisible,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(200)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.58f),
                                    Color.Black.copy(alpha = 0.30f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                ) {
                    Column {
                        PlayerTopBar(
                            s, onBackOut, castActive = cast.active,
                            onCast = { showCastSheet = true },
                            onAudioFx = { showAudioFxSheet = true },
                            // v5.4.7: 竖屏补自绘状态栏占位(全屏 0, 顶到屏边)
                            topInset = if (fullscreen) 0.dp else statusH,
                        )
                    }
                }
            }

            // 投屏中: 顶栏下小胶囊(点击展开投屏控制面板)
            if (cast.active) {
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        // v5.4.7: 竖屏补自绘状态栏高度(全屏时 AppStatusBar 已摘除, 顶到边)
                        .padding(top = if (fullscreen) 54.dp else statusH + 54.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { com.zysher.ztv.ui.util.Haptics.tap(); showCastSheet = true }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.CastConnected,
                        contentDescription = null,
                        tint = Color(0xFFFB7299),
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (cast.starting) "投屏连接中 · ${cast.deviceName}"
                        else "投屏中 · ${cast.deviceName}",
                        color = Color.White,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }

            // 底部控制层:
            // (底栏半透明黑 + 播放键 + 时间 + 进度条 + 全屏),
            // 配色: 粉色进度条 #FB7299, 文字按钮 13sp 粗体白
            androidx.compose.animation.AnimatedVisibility(
                visible = controllerVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(200)),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)),
                            ),
                        ),
                ) {
                    // v5.0.3: 投屏中进度条直接控电视(拖动 Seek 电视), 不投屏控本机
                    // v5.4.8: pending 保持的退出条件——真实位置追上目标(±1.2s)即释放;
                    // 1.5s 超时兜底(缓冲中位置不推进); 换视频清空
                    LaunchedEffect(barPendingSeek, positionMs, cast.posSec) {
                        val p = barPendingSeek ?: return@LaunchedEffect
                        val now = if (cast.active) cast.posSec * 1000 else positionMs
                        if (kotlin.math.abs(now - p) < 1200) barPendingSeek = null
                    }
                    LaunchedEffect(barPendingSeek, readyUrl) {
                        if (barPendingSeek != null) {
                            kotlinx.coroutines.delay(1500)
                            barPendingSeek = null
                        }
                    }
                    CapsuleProgress(
                        // v5.4.8: 位置优先读 pending(松手后托住显示防闪回)
                        positionMs = barPendingSeek ?: (if (cast.active) cast.posSec * 1000 else positionMs),
                        durationMs = if (cast.active) cast.durSec * 1000 else durationMs,
                        bufferedMs = if (cast.active) 0L else bufferedMs,
                        accent = monetAccent,
                        // v5.4.9: 拖动粒子特效开关（设置「粒子特效」）
                        particlesEnabled = particleFxOn,
                        onScrubStart = {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            barScrubbing = true
                        },
                        onScrubMove = { pos ->
                            // v5.4.6: 拖动每 30s 一档震感（40ms 节流）
                            if (pos / 30_000L != barScrubPos / 30_000L) {
                                com.zysher.ztv.ui.util.Haptics.tick()
                            }
                            barScrubPos = pos
                        },
                        onScrubEnd = { pos ->
                            barScrubbing = false
                            // v5.4.8: 托住目标位置显示, 防松手闪回旧进度
                            barPendingSeek = pos
                            // v5.4.6: 拖动进度条松手=定位成功震感（本机/投屏同款）
                            com.zysher.ztv.ui.util.Haptics.tap()
                            if (cast.active) {
                                com.zysher.ztv.dlna.DlnaCast.seek(pos / 1000)
                            } else {
                                pendingFrameDeadline.set(
                                    android.os.SystemClock.elapsedRealtime() + 4000L,
                                )
                                player.seekTo(pos)
                            }
                        },
                    )
                    // v5.4.18: 底栏按钮重排(用户反馈)——非全屏去掉无用的选集钮
                    // (集数列表就在下方页面, 无需底栏跳转), 音效钮移到顶栏投屏钮
                    // 左边; 全屏与竖屏统一为图标钮(全屏不再用文字钮)。
                    // 非全屏 4 钮(倍速/下载/复制/全屏)固定内容约 320dp,
                    // 360dp 级窄屏也全放得下, 不再需要宽度逐级裁剪
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            when {
                                // v5.0.3: 投屏中播放/暂停控电视
                                cast.active ->
                                    if (cast.playing) {
                                        com.zysher.ztv.dlna.DlnaCast.pause()
                                    } else {
                                        com.zysher.ztv.dlna.DlnaCast.resume()
                                    }
                                player.isPlaying -> player.pause()
                                else -> player.play()
                            }
                        }) {
                            Icon(
                                when {
                                    cast.active -> if (cast.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow
                                    isPlaying -> Icons.Filled.Pause
                                    else -> Icons.Filled.PlayArrow
                                },
                                contentDescription = if (isPlaying) "暂停" else "播放",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Text(
                            // v5.4.8: 时间文本同步 pending 托住(与进度条一致, 防松手闪回旧时间)
                            "${fmtTime(if (barScrubbing) barScrubPos else (barPendingSeek ?: (if (cast.active) cast.posSec * 1000 else positionMs)))} / " +
                                "${fmtTime(if (cast.active) cast.durSec * 1000 else durationMs)}",
                            color = Color.White.copy(alpha = 0.95f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            // 等宽数字: 时间跳动时宽度不抖, 更精致
                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Spacer(Modifier.weight(1f))
                        // v5.4.27: 全屏按钮顺序按用户要求——
                        // 非全屏: 倍速/下载/复制/全屏(无选集, 音效在顶栏)
                        // 全屏:   选集/倍速/复制/下载/全屏
                        // (投屏中倍速由电视决定, 倍速钮隐藏)
                        if (fullscreen) {
                            PlayerIconBtn(Icons.Filled.PlaylistPlay, "选集") { showEpSheet = true }
                        }
                        if (!cast.active) {
                            PlayerIconBtn(Icons.Filled.Speed, "倍速") { showSpeedSheet = true }
                        }
                        if (fullscreen) {
                            PlayerIconBtn(Icons.Filled.ContentCopy, "复制") { copyCurrent() }
                            PlayerDownloadBtn(progress = myActiveProgress) { showDownloadChoice = true }
                        } else {
                            PlayerDownloadBtn(progress = myActiveProgress) { showDownloadChoice = true }
                            PlayerIconBtn(Icons.Filled.ContentCopy, "复制") { copyCurrent() }
                        }
                        PlayerIconBtn(
                            if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            "全屏",
                        ) {
                            toggleFullscreen()
                        }
                        } // Row
                    // v5.4.30: 全屏控制条出现时，时间+电量居中显示在播放条正下方
                    if (fullscreen) {
                        com.zysher.ztv.ui.util.AppStatusBar(
                            centered = true,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }
            }

            // v5.4.27: 跳过开头 / 跳过结尾 悬浮按钮（片头/片尾区间显示）
            if (canSkipIntro || canSkipOutro) {
                Row(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = 12.dp,
                            // v5.4.30: 固定位置，不随播放条显隐上下跳动
                            bottom = 96.dp,
                        )
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.58f))
                        .clickable {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            if (canSkipIntro) {
                                skipIntroDismissed = true
                                if (cast.active) {
                                    com.zysher.ztv.dlna.DlnaCast.seek(skipIntroSec.toLong())
                                } else {
                                    barPendingSeek = skipIntroEndMs
                                    pendingFrameDeadline.set(
                                        android.os.SystemClock.elapsedRealtime() + 4000L,
                                    )
                                    player.seekTo(skipIntroEndMs)
                                }
                            } else {
                                skipOutroDismissed = true
                                if (s.index < s.episodes.size - 1) {
                                    val next = s.index + 1
                                    if (episodeEnabled(next)) playEpisodeFromUi(next)
                                } else if (cast.active) {
                                    com.zysher.ztv.dlna.DlnaCast.seek(skipCurDurMs / 1000L)
                                } else {
                                    barPendingSeek = skipCurDurMs
                                    pendingFrameDeadline.set(
                                        android.os.SystemClock.elapsedRealtime() + 4000L,
                                    )
                                    player.seekTo(skipCurDurMs)
                                }
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (canSkipIntro) "跳过开头" else "跳过结尾",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Filled.SkipNext,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            // v5.0.3: 画面放大时常驻「复位缩放」胶囊(控制层隐藏也可见, 一键回 1x 居中)
            if (zoomed) {
                Row(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 52.dp, end = 12.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { com.zysher.ztv.ui.util.Haptics.tap(); resetZoom() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "复位",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "%.1fx".format(zoomScaleVal),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                    )
                }
            }

            // 控制层隐藏时: 底部 2dp 粉色细进度条 (细节)
            if (!controllerVisible && (if (cast.active) cast.durSec > 0 else durationMs > 0)) {
                Canvas(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.dp),
                ) {
                    val pos = if (cast.active) cast.posSec * 1000 else positionMs
                    val dur = if (cast.active) cast.durSec * 1000 else durationMs
                    val f = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
                    val h = 1.5.dp.toPx()
                    drawRect(Color.White.copy(alpha = 0.25f), size = Size(size.width, h))
                    // v5.4.7: 迷你条颜色同主进度条——追随本视频莫奈取色
                    drawRect(monetAccent, size = Size(size.width * f, h))
                }
            }

        }

        // ---- 竖屏: 详情信息卡 + 线路 + 选集（奈飞式播放详情页） ----
        // 介绍/线路/选集标题固定不滚, 仅集数区上下滑(选集滑动不影响上面的介绍)
        if (!fullscreenOrPip) {
            MonetBackdrop(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                base = MaterialTheme.colorScheme.background,
                colors = monetColors,
                flowSpeed = flowSpeed,
            ) {
                Column(Modifier.fillMaxSize()) {
                    // 固定区 1: 视频信息卡(片名 + 元信息 + 简介可展开) — 错峰入场
                    StaggerIn(0) {
                        VodInfoCard(detail.detail, s, infoExpanded) { infoExpanded = !infoExpanded }
                    }

                    // 固定区 2: 线路(多线路换行, 摆不下进第二行/第三行)
                    // 下载管理入口锁定下载源，只展示当前下载资源的这一条源且不可切换
                    val sources = if (s.downloadMode) listOf(s.source) else detail.detail?.sources.orEmpty()
                    // v5.4.35: 移除线路中文名功能——直接显示服务端原始线路名(仅做敏感词净化)
                    val sourceLabels = remember(sources) {
                        com.zysher.ztv.data.SourceNames.displayAll(sources, false)
                    }
                    if (sources.size > 1 || s.downloadMode) {
                        StaggerIn(1) {
                            FlowRow(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                sources.forEachIndexed { i, src ->
                                    SourceChip(
                                        text = if (s.downloadMode) {
                                            "下载源：" + sourceLabels.getOrElse(i) { src.name.ifBlank { src.code } }
                                        } else sourceLabels.getOrElse(i) { src.name },
                                        selected = if (s.downloadMode) i == 0 else i == s.sourceIndex,
                                        onClick = {
                                            if (!s.downloadMode) vm.switchSource(i, currentPlaybackPosMs())
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // 固定区 3: 选集标题 + 布局切换(方格/列表) — 错峰入场
                    StaggerIn(2) {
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
                            if (epListLayout) "方格" else "列表",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { com.zysher.ztv.ui.util.Haptics.tick(); com.zysher.ztv.ZtvPrefs.setEpListLayout(!epListLayout) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    }

                    // 滚动区: 仅集数(上下滑不出集数范围)
                    LazyColumn(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        state = detailListState,
                    ) {
                        if (epListLayout) {
                            // ---- 列表模式: 一行一集，上下滑动选集（左右留边不贴屏幕） ----
                            itemsIndexedList(
                                s.episodes,
                                key = { i, _ -> "ep$i" },
                            ) { i, ep ->
                                Box(
                                    Modifier
                                        .animateItem(fadeInSpec = tween(350, delayMillis = 60 + (i % 6) * 40))
                                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                                ) {
                                    EpisodeRow(
                                        vm, s, i, ep,
                                        rec = downloadRecordFor(i),
                                        onRecordLongClick = { recordAction = it },
                                        enabled = episodeEnabled(i),
                                        onEpisodeClick = { playEpisodeFromUi(i) },
                                    )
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
                                            val epIndex = rowIdx * 4 + colIdx
                                            EpisodeCell(
                                                vm, s, epIndex, ep,
                                                rec = downloadRecordFor(epIndex),
                                                onRecordLongClick = { recordAction = it },
                                                enabled = episodeEnabled(epIndex),
                                                onEpisodeClick = { playEpisodeFromUi(epIndex) },
                                            )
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
        }
    }

    // v5.4.17: 进场光尘触发时机对齐设计规格——视频**真正起播**（能播放出来）
    // 时才触发，非进页面立刻；震动随粒子同时触发；仅本次进入的第一次
    // （换线路/换集数 isPlaying 会再走 false→true，被 firstPlay 守卫拦住）。
    // 粒子开关只管视觉，震动是「加载成功」反馈独立于粒子开关。
    var firstPlay by remember { mutableStateOf(false) }
    LaunchedEffect(isPlaying) {
        if (isPlaying && !firstPlay) {
            firstPlay = true
            com.zysher.ztv.ui.util.Haptics.success()
        }
    }

    // v5.4.10: 进播放页全屏过渡粒子——慢动作大粒子半透光斑铺满整屏（根层，
    // 在 Column 之上、弹层之下），设置「粒子特效」可关
    EntranceBurst(accent = monetAccent, enabled = particleFxOn, trigger = firstPlay)

    // ---- 投屏弹层 ----
    if (showCastSheet) {
        CastSheet(
            cast = cast,
            devices = castDevices,
            searching = castSearching,
            onRescan = ::rescanCast,
            onDevice = ::startCast,
            onResume = { com.zysher.ztv.dlna.DlnaCast.resume() },
            onPause = { com.zysher.ztv.dlna.DlnaCast.pause() },
            onSeek = { com.zysher.ztv.dlna.DlnaCast.seek(it) },
            onStopCast = { com.zysher.ztv.dlna.DlnaCast.stopCast(true) },
            onPullBack = ::pullBackToPhone,
            onDismiss = { showCastSheet = false },
        )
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

    // ---- 音效弹层（v5.3.0: 均衡器/环绕/低音/响度，与设置页同款面板，实时生效） ----
    if (showAudioFxSheet) {
        if (fullscreen) {
            // v5.4.31: 全屏自绘音效面板也支持返回键直接收起
            BackHandler { showAudioFxSheet = false }
            // v5.4.21: 观感对齐投屏/倍速弹层——底部弹起+拖杆+下拉关闭,
            // 但底层弃用 M3 ModalBottomSheet: 其拖拽状态机在全屏拉到顶部
            // (FullyExpanded)后会吞掉后续指针事件 → 面板按钮全部"冻住"
            // (v5.4.20 复发即此根因, v5.4.12 的内容滚动只治了"够不着")。
            // 改为窗口内自绘底部弹层: 底部对齐+自绘拖杆(32x4dp 同 M3),
            // 拖杆区下拉关闭(自管 Animatable 无锚点状态机), 遮罩淡入,
            // 面板自底部滑入; 不走独立 Dialog 窗口, 不惊动沉浸式系统栏。
            // 竖屏非全屏保留 ModalBottomSheet 原生手感(面板不满一屏, 无此病)。
            val scrimInteraction = remember { MutableInteractionSource() }
            val panelInteraction = remember { MutableInteractionSource() }
            val maxPanelH = (LocalConfiguration.current.screenHeightDp - 48).dp
            val density = LocalDensity.current
            val screenHpx = with(density) { maxPanelH.toPx() + 100.dp.toPx() }
            val closeThresholdPx = with(density) { 90.dp.toPx() }
            // 进场进度: 遮罩淡入 + 面板自底部滑入
            val showProgress = remember { Animatable(0f) }
            LaunchedEffect(Unit) { showProgress.animateTo(1f, tween(200)) }
            // 拖杆下拉位移
            val dragY = remember { Animatable(0f) }
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = showProgress.value }
                    .background(Color.Black.copy(alpha = 0.55f))
                    // 点遮罩空白处关闭(无水波纹)
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                    ) { showAudioFxSheet = false },
            ) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .heightIn(max = maxPanelH)
                        .graphicsLayer {
                            translationY =
                                (1f - showProgress.value) * screenHpx + dragY.value
                        }
                        // 吃掉落在面板本体(含空白区)的点击, 防穿透到遮罩误关
                        .clickable(
                            interactionSource = panelInteraction,
                            indication = null,
                        ) {},
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        // 拖杆(同 M3 BottomSheetDefaults 观感): 32x4dp 胶囊,
                        // 拖杆区手势下拉关闭——超过阈值滑出屏收起, 否则弹回
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onVerticalDrag = { change, dy ->
                                            change.consume()
                                            scope.launch {
                                                dragY.snapTo(
                                                    (dragY.value + dy).coerceAtLeast(0f),
                                                )
                                            }
                                        },
                                        onDragEnd = {
                                            if (dragY.value > closeThresholdPx) {
                                                scope.launch {
                                                    dragY.animateTo(
                                                        screenHpx,
                                                        tween(160),
                                                    )
                                                    showAudioFxSheet = false
                                                }
                                            } else {
                                                scope.launch {
                                                    dragY.animateTo(0f, tween(150))
                                                }
                                            }
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .padding(top = 12.dp, bottom = 8.dp)
                                    .width(32.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                            .copy(alpha = 0.4f),
                                    ),
                            )
                        }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp)
                                .navigationBarsPadding(),
                        ) {
                            Text(
                                "音效",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                            com.zysher.ztv.ui.component.AudioFxPanel(Modifier.fillMaxWidth())
                            Spacer(Modifier.height(18.dp))
                        }
                    }
                }
            }
        } else {
            ModalBottomSheet(onDismissRequest = { showAudioFxSheet = false }) {
                BackHandler { showAudioFxSheet = false }
                Column(
                    Modifier
                        .fillMaxWidth()
                        // v5.4.12: 横屏(全屏)屏高只有 ~411dp, 音效面板内容比屏高——
                        // 弹层本体不可滚动时拉满后底部按钮永远在裁剪区外"锁死"。
                        // 内容改可滚动, 横屏滚动可达所有控件, 竖屏无感(不满一屏不滚)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .navigationBarsPadding(),
                ) {
                    Text(
                        "音效",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    com.zysher.ztv.ui.component.AudioFxPanel(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    }

    // ---- 横屏选集弹层 (含竖屏全屏模式) ----
    if (showEpSheet && fullscreen) {
        EpisodeSheet(
            vm = vm,
            s = s,
            sources = if (s.downloadMode) listOf(s.source) else detail.detail?.sources.orEmpty(),
            existingDownloads = myDownloadById,
            lockedSource = s.downloadMode,
            onRecordLongClick = { recordAction = it },
            onSwitchSource = { vm.switchSource(it, currentPlaybackPosMs()) },
            onEpisodeClick = { playEpisodeFromUi(it) },
            isEpisodeEnabled = { episodeEnabled(it) },
            onDismiss = { showEpSheet = false },
        )
    }

    // ---- 下载入口：下载本集 / 批量下载 ----
    if (showDownloadChoice) {
        val curEpName = s.episodes.getOrNull(s.index)?.name?.ifBlank { "第${s.index + 1}集" }
            ?: "第${s.index + 1}集"
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDownloadChoice = false },
            title = { Text("下载", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        "请选择下载方式",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            showDownloadChoice = false
                            downloadSingleCurrent()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("下载本集 · $curEpName") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            showDownloadChoice = false
                            showBatchDownload = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("批量下载") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tap()
                    showDownloadChoice = false
                }) { Text("取消") }
            },
        )
    }
    if (showBatchDownload) {
        val maxSelect by com.zysher.ztv.ZtvPrefs.batchDownloadMaxFlow.collectAsState()
        BatchDownloadDialog(
            episodes = s.episodes,
            vodId = s.vodId,
            sourceIndex = s.sourceIndex,
            existingById = myDownloadById,
            maxSelect = maxSelect,
            onConfirm = { indices ->
                showBatchDownload = false
                val added = enqueueSessionEpisodes(indices, batch = true)
                if (added > 0) {
                    Toast.makeText(context, "已加入批量下载 $added 集", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "所选剧集已在下载列表中", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showBatchDownload = false },
        )
    }
    DownloadRecordDialog(rec = recordAction, onDismiss = { recordAction = null })
    } // v5.4.10: 关闭全屏粒子层外层 Box
}

// ---- 子组件 ----

/** 详情/会话加载中的页面骨架: 不转圈, 直接呈现页面结构(黑画面区+返回), 就绪后无缝接管 */
@Composable
private fun PlayerSkeleton(onBack: () -> Unit) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // v5.4.7: 系统状态栏已全局隐藏, 竖屏占位改读自绘状态栏高度
    val statusH = com.zysher.ztv.ui.util.LocalImmersiveStatusHeight.current
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // 黑色画面区(含状态栏高度, 与正式播放器同构), 横屏则全屏黑
        Box(
            Modifier
                .fillMaxWidth()
                .then(
                    if (landscape) {
                        Modifier.fillMaxSize().background(Color.Black)
                    } else {
                        // background 在 padding 之前 → 黑色延伸到自绘状态栏底下
                        Modifier.background(Color.Black).padding(top = statusH).aspectRatio(16f / 9f)
                    },
                ),
        )
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                // 横屏全屏黑直接顶到边; 竖屏补自绘状态栏高度
                .then(if (landscape) Modifier else Modifier.padding(top = statusH)),
        ) {
            Icon(Icons.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
        }
    }
}

/** 顶部栏: 返回 + 标题 + 集数 */
@Composable
private fun PlayerTopBar(
    s: AppViewModel.Session,
    onBack: () -> Unit,
    castActive: Boolean = false,
    onCast: () -> Unit = {},
    // v5.4.18: 音效钮移到顶栏(投屏钮左边)——底栏不再放音效
    onAudioFx: () -> Unit = {},
    // v5.4.7: 竖屏=自绘状态栏高度, 全屏=0(原 statusBarsPadding 已随系统栏隐藏失效)
    topInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = topInset + 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = {
            com.zysher.ztv.ui.util.Haptics.tap()
            onBack()
        }) {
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
            val idle = s.state is AppViewModel.PlayState.Idle
            val epName = s.episodes.getOrNull(s.index)?.name
            if (idle) {
                Text(
                    "点击剧集开始播放",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            } else if (!epName.isNullOrBlank()) {
                Text(
                    epName,
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            }
        }
        if (s.state !is AppViewModel.PlayState.Idle) {
            Text(
                "${s.index + 1}/${s.episodes.size}",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(end = 4.dp),
            )
        }
        // v5.4.18: 音效钮(投屏钮左边, 从底栏移来)
        IconButton(onClick = {
            com.zysher.ztv.ui.util.Haptics.tap()
            onAudioFx()
        }) {
            Icon(
                Icons.Filled.GraphicEq,
                contentDescription = "音效",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        // 投屏按钮: 空心=未连接, 高亮实心=投屏中(点击打开设备列表/控制面板)
        IconButton(onClick = {
            com.zysher.ztv.ui.util.Haptics.tap()
            onCast()
        }) {
            Icon(
                if (castActive) Icons.Filled.CastConnected else Icons.Filled.Cast,
                contentDescription = "投屏",
                tint = if (castActive) Color(0xFFFB7299) else Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * 播放器内自绘底部弹层（v5.4.35）：
 * 不再使用独立 Dialog 窗口的 ModalBottomSheet —— 之前选集/倍速/投屏弹层在返回键下
 * 无法被系统正确分发关闭；改为窗口内自绘遮罩+面板，配合顶部 BackHandler 保证
 * 返回键/返回手势 100% 先收起弹层。遮罩点击、拖杆下拉同样可关闭。
 */
@Composable
private fun PlayerSheetScaffold(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    BackHandler { onDismiss() }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val maxPanelH = (LocalConfiguration.current.screenHeightDp - 36).dp
    val screenHpx = with(density) { maxPanelH.toPx() + 120.dp.toPx() }
    val closeThresholdPx = with(density) { 80.dp.toPx() }
    val showProgress = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val scrimInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }
    LaunchedEffect(Unit) { showProgress.animateTo(1f, tween(220)) }
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(20f)
            .graphicsLayer { alpha = showProgress.value }
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
            ) { onDismiss() },
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxPanelH)
                .graphicsLayer {
                    translationY = (1f - showProgress.value) * screenHpx + dragY.value
                }
                // 吃掉面板空白处点击，防止穿透遮罩误关
                .clickable(
                    interactionSource = panelInteraction,
                    indication = null,
                ) {},
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(Modifier.fillMaxWidth()) {
                // 拖杆：下拉超过阈值关闭，否则弹回
                Box(
                    Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dy ->
                                    change.consume()
                                    scope.launch {
                                        dragY.snapTo((dragY.value + dy).coerceAtLeast(0f))
                                    }
                                },
                                onDragEnd = {
                                    if (dragY.value > closeThresholdPx) {
                                        scope.launch {
                                            dragY.animateTo(screenHpx, tween(160))
                                            onDismiss()
                                        }
                                    } else {
                                        scope.launch { dragY.animateTo(0f, tween(150)) }
                                    }
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .padding(top = 12.dp, bottom = 8.dp)
                            .width(32.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            ),
                    )
                }
                content()
            }
        }
    }
}

/** 倍速弹层 (底部弹层) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedSheet(current: Float, onSelect: (Float) -> Unit, onDismiss: () -> Unit) {
    PlayerSheetScaffold(onDismiss = onDismiss) {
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
                            onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                onSelect(sp)
                            },
                            label = { Text("${sp}x") },
                            modifier = Modifier.weight(1f),
                            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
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
    existingDownloads: Map<String, DownloadStore.Record>,
    lockedSource: Boolean = false,
    onRecordLongClick: (DownloadStore.Record) -> Unit,
    onSwitchSource: (Int) -> Unit,
    onEpisodeClick: (Int) -> Unit,
    isEpisodeEnabled: (Int) -> Boolean,
    onDismiss: () -> Unit,
) {
    // v5.4.41: 选集弹层打开时直接把 LazyGrid 初始位置放在当前播放集所在行
    // （上方留一行上下文）——旧版记住 0 后再 LaunchedEffect 等两帧 scrollToItem，
    // 全屏横屏(弹层 Surface 正在做入场位移动画)下首帧布局未就绪，滚动会被吞掉。
    // 同时在打开/切线路/换集后用布局信息确认当前集确实已进入可视区，未命中则重试。
    val initialRow = ((s.index / 4) - 1).coerceAtLeast(0)
    val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = initialRow)
    LaunchedEffect(s.index, s.sourceIndex, s.episodes.size) {
        // 等网格真正完成首次布局（最多等约半秒），不再盲等两帧
        var waited = 0
        while (gridState.layoutInfo.totalItemsCount == 0 && waited < 30) {
            withFrameNanos { }
            waited++
        }
        val row = ((s.index / 4) - 1).coerceAtLeast(0)
        runCatching { gridState.scrollToItem(row) }
        withFrameNanos { }
        // 当前集仍不在可视区（例如刚切换线路/换集后网格还没吃进新数据）：
        // 再等一帧重试，必要时直接滚到当前集所在行保证可见。
        if (gridState.layoutInfo.visibleItemsInfo.none { it.index == s.index }) {
            withFrameNanos { }
            val target = if (s.index < gridState.layoutInfo.totalItemsCount) {
                ((s.index / 4) - 1).coerceAtLeast(0)
            } else row
            runCatching { gridState.scrollToItem(target) }
            withFrameNanos { }
            if (gridState.layoutInfo.visibleItemsInfo.none { it.index == s.index }) {
                runCatching { gridState.scrollToItem(s.index / 4) }
            }
        }
    }
    // v5.4.35: 移除线路中文名功能——直接显示服务端原始线路名(仅做敏感词净化)
    // 重名线路自动加序号(如两个同名线路 → 线路 1 / 线路 2)
    val sourceLabels = remember(sources) {
        com.zysher.ztv.data.SourceNames.displayAll(sources, false)
    }
    PlayerSheetScaffold(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth()) {
            if (sources.size > 1 || lockedSource) {
                // 多线路换行排布, 不再左右滚动；下载管理入口只显示锁定的下载源
                FlowRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sources.forEachIndexed { i, src ->
                        SourceChip(
                            text = if (lockedSource) {
                                "下载源：" + sourceLabels.getOrElse(i) { src.name.ifBlank { src.code } }
                            } else sourceLabels.getOrElse(i) { src.name },
                            selected = if (lockedSource) i == 0 else i == s.sourceIndex,
                            onClick = { if (!lockedSource) onSwitchSource(i) },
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
            // 横屏全屏高度有限：网格高度随屏高自适应，保证当前集与周边集都点得到
            val gridH = (LocalConfiguration.current.screenHeightDp - 190).coerceIn(180, 340).dp
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                state = gridState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridH),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(s.episodes) { i, ep ->
                    EpisodeCell(
                        vm, s, i, ep,
                        rec = existingDownloads[downloadRecordId(s.vodId, s.sourceIndex, i, ep.name)],
                        onRecordLongClick = onRecordLongClick,
                        enabled = isEpisodeEnabled(i),
                        onEpisodeClick = { onEpisodeClick(i) },
                    )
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
            .clickable { com.zysher.ztv.ui.util.Haptics.tap(); onClick() }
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

/** 方格模式: 单个选集方格——等宽(weight) 等高(40dp) 固定尺寸，黑白规范；附带下载状态 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeCell(
    vm: AppViewModel,
    s: AppViewModel.Session,
    i: Int,
    ep: Episode,
    rec: DownloadStore.Record? = null,
    onRecordLongClick: (DownloadStore.Record) -> Unit = {},
    enabled: Boolean = true,
    onEpisodeClick: () -> Unit = { vm.playEpisodeAt(i) },
) {
    val current = i == s.index && s.state !is AppViewModel.PlayState.Idle
    val resolving = current && s.state is AppViewModel.PlayState.Resolving
    val solid = monoSolid()
    val invert = monoInvert()
    val done = rec?.status == DownloadStore.Status.DONE
    val failed = rec?.status == DownloadStore.Status.FAILED
    val running = rec?.status == DownloadStore.Status.RUNNING
    val queued = rec?.status == DownloadStore.Status.QUEUED
    val progress = if (running && rec != null && rec.total > 0) {
        (rec.done.toFloat() / rec.total.toFloat()).coerceIn(0f, 1f)
    } else 0f
    Box(
        Modifier
            .fillMaxWidth()
            .height(40.dp),
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    when {
                        resolving -> solid.copy(alpha = 0.45f)
                        current -> solid
                        !enabled -> solid.copy(alpha = 0.04f)
                        else -> solid.copy(alpha = 0.08f)
                    },
                )
                .combinedClickable(
                    onClick = {
                        if (enabled) {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            onEpisodeClick()
                        }
                    },
                    onLongClick = {
                        if (rec != null) {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            onRecordLongClick(rec)
                        }
                    },
                ),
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
                color = if (current) invert else solid.copy(alpha = if (enabled) 1f else 0.35f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (rec != null) {
            DownloadProgressBorder(
                progress = progress,
                modifier = Modifier.matchParentSize(),
                visible = running || queued,
                queued = queued,
                color = DownloadMarqueeRed,
                cornerRadius = 10.dp,
            )
        }
        if (done) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(24.dp)
                    .clickable(enabled = rec != null) {
                        if (rec != null) {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            onRecordLongClick(rec)
                        }
                    },
                contentAlignment = Alignment.TopEnd,
            ) {
                DownloadStatusDot(
                    color = Color(0xFF22C55E),
                    modifier = Modifier.padding(3.dp),
                    size = 7.dp,
                )
            }
        } else if (failed) {
            // v5.4.36: 点红点直接弹「重试 / 放弃」；长按整格同样打开操作弹窗
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(24.dp)
                    .clickable(enabled = rec != null) {
                        if (rec != null) {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            onRecordLongClick(rec)
                        }
                    },
                contentAlignment = Alignment.TopEnd,
            ) {
                DownloadStatusDot(
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(3.dp),
                    size = 7.dp,
                )
            }
        }
    }
}

/** 列表模式: 一行一集（46dp 等高，黑白规范）；附带下载状态 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeRow(
    vm: AppViewModel,
    s: AppViewModel.Session,
    i: Int,
    ep: Episode,
    rec: DownloadStore.Record? = null,
    onRecordLongClick: (DownloadStore.Record) -> Unit = {},
    enabled: Boolean = true,
    onEpisodeClick: () -> Unit = { vm.playEpisodeAt(i) },
) {
    val current = i == s.index && s.state !is AppViewModel.PlayState.Idle
    val resolving = current && s.state is AppViewModel.PlayState.Resolving
    val solid = monoSolid()
    val invert = monoInvert()
    val done = rec?.status == DownloadStore.Status.DONE
    val failed = rec?.status == DownloadStore.Status.FAILED
    val running = rec?.status == DownloadStore.Status.RUNNING
    val queued = rec?.status == DownloadStore.Status.QUEUED
    val progress = if (running && rec != null && rec.total > 0) {
        (rec.done.toFloat() / rec.total.toFloat()).coerceIn(0f, 1f)
    } else 0f
    Box(
        Modifier
            .fillMaxWidth()
            .height(46.dp),
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    when {
                        resolving -> solid.copy(alpha = 0.45f)
                        current -> solid
                        !enabled -> solid.copy(alpha = 0.04f)
                        else -> solid.copy(alpha = 0.06f)
                    },
                )
                .combinedClickable(
                    onClick = {
                        if (enabled) {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            onEpisodeClick()
                        }
                    },
                    onLongClick = {
                        if (rec != null) {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            onRecordLongClick(rec)
                        }
                    },
                )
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
                color = if (current) invert else solid.copy(alpha = if (enabled) 1f else 0.35f),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                ep.name,
                style = MaterialTheme.typography.labelMedium,
                color = if (current) invert else solid.copy(alpha = if (enabled) 0.75f else 0.25f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (rec != null) {
            DownloadProgressBorder(
                progress = progress,
                modifier = Modifier.matchParentSize(),
                visible = running || queued,
                queued = queued,
                color = DownloadMarqueeRed,
                cornerRadius = 10.dp,
            )
        }
        if (done) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(24.dp)
                    .clickable(enabled = rec != null) {
                        if (rec != null) {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            onRecordLongClick(rec)
                        }
                    },
                contentAlignment = Alignment.TopEnd,
            ) {
                DownloadStatusDot(
                    color = Color(0xFF22C55E),
                    modifier = Modifier.padding(4.dp),
                    size = 7.dp,
                )
            }
        } else if (failed) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(24.dp)
                    .clickable(enabled = rec != null) {
                        if (rec != null) {
                            com.zysher.ztv.ui.util.Haptics.tick()
                            onRecordLongClick(rec)
                        }
                    },
                contentAlignment = Alignment.TopEnd,
            ) {
                DownloadStatusDot(
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(4.dp),
                    size = 7.dp,
                )
            }
        }
    }
}

/** 批量下载选集弹窗：手动勾选，最多 maxSelect 集；已存在下载记录的集数不可选并显示状态 */
@Composable
private fun BatchDownloadDialog(
    episodes: List<Episode>,
    vodId: Long,
    sourceIndex: Int,
    existingById: Map<String, DownloadStore.Record>,
    maxSelect: Int,
    onConfirm: (List<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    val dialogContext = LocalContext.current
    var selected by remember { mutableStateOf(listOf<Int>()) }
    val available = remember(episodes, existingById, vodId, sourceIndex) {
        episodes.indices.filter { i ->
            existingById[downloadRecordId(vodId, sourceIndex, i, episodes[i].name)] == null
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量下载", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "已选 ${selected.size}/$maxSelect · 一次最多下载 $maxSelect 集",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected.size >= maxSelect) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                // 横屏时对话框高度有限，网格高度随屏高收缩，底部按钮不被挤出屏幕
                val gridHeight = (LocalConfiguration.current.screenHeightDp - 250)
                    .coerceIn(130, 300).dp
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridHeight),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(episodes) { i, ep ->
                        val rec = existingById[downloadRecordId(vodId, sourceIndex, i, ep.name)]
                        val isSelected = i in selected
                        BatchDownloadCell(
                            label = ep.name.ifBlank { "第${i + 1}集" },
                            selected = isSelected,
                            rec = rec,
                            onClick = {
                                if (rec == null) {
                                    com.zysher.ztv.ui.util.Haptics.tap()
                                    selected = if (isSelected) {
                                        selected - i
                                    } else if (selected.size < maxSelect) {
                                        selected + i
                                    } else {
                                        Toast.makeText(
                                            dialogContext,
                                            "一次最多选择 $maxSelect 集",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        selected
                                    }
                                }
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selected) },
                enabled = selected.isNotEmpty(),
            ) { Text("一键下载（${selected.size}）") }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        val remain = available.filter { it !in selected }
                            .take((maxSelect - selected.size).coerceAtLeast(0))
                        if (remain.isNotEmpty()) {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            selected = selected + remain
                        }
                    },
                    enabled = selected.size < maxSelect && available.any { it !in selected },
                ) { Text("全选") }
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tap()
                    onDismiss()
                }) { Text("取消") }
            }
        },
    )
}

@Composable
private fun BatchDownloadCell(
    label: String,
    selected: Boolean,
    rec: DownloadStore.Record?,
    onClick: () -> Unit,
) {
    val done = rec?.status == DownloadStore.Status.DONE
    val failed = rec?.status == DownloadStore.Status.FAILED
    val running = rec?.status == DownloadStore.Status.RUNNING
    val queued = rec?.status == DownloadStore.Status.QUEUED
    val progress = if (running && rec != null && rec.total > 0) {
        (rec.done.toFloat() / rec.total.toFloat()).coerceIn(0f, 1f)
    } else 0f
    Box(
        Modifier
            .fillMaxWidth()
            .height(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(9.dp))
                .background(
                    when {
                        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                        rec != null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                    },
                )
                .then(
                    if (selected) Modifier.border(
                        2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(9.dp),
                    ) else Modifier
                )
                .clickable(enabled = rec == null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface.copy(
                    alpha = if (rec != null) 0.45f else 1f,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (rec != null) {
            DownloadProgressBorder(
                progress = progress,
                modifier = Modifier.matchParentSize(),
                visible = running || queued,
                queued = queued,
                color = DownloadMarqueeRed,
                cornerRadius = 9.dp,
            )
        }
        if (done) {
            DownloadStatusDot(
                color = Color(0xFF22C55E),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp),
                size = 7.dp,
            )
        } else if (failed) {
            DownloadStatusDot(
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp),
                size = 7.dp,
            )
        }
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
    // v5.4.30: 恢复导航栏前确保透明底 + 关闭系统对比 scrim，
    // 防止退出全屏瞬间小白条露出白底/黑底（沉浸短暂失效）
    activity.window.let { w ->
        if (Build.VERSION.SDK_INT >= 29) {
            w.isNavigationBarContrastEnforced = false
            w.isStatusBarContrastEnforced = false
        }
        @Suppress("DEPRECATION")
        w.navigationBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        w.statusBarColor = android.graphics.Color.TRANSPARENT
    }
    // v5.4.7: 状态栏已由 MainActivity 全局隐藏(AppStatusBar 自绘时间/电量),
    // 这里只控导航栏(小白条)——全屏隐藏 / 非全屏恢复, 状态栏不再动
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val controller = activity.window.insetsController
        controller?.systemBarsBehavior =
            android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hide) {
            controller?.hide(android.view.WindowInsets.Type.navigationBars())
        } else {
            controller?.show(android.view.WindowInsets.Type.navigationBars())
        }
    } else {
        @Suppress("DEPRECATION")
        activity.window.decorView.systemUiVisibility = if (hide) {
            (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        } else {
            View.SYSTEM_UI_FLAG_VISIBLE
        }
    }
}


/** 详情区莫奈取色背景（v5.4.7 苹果式有机律动版）:
 *  v5.4.6 旧版两色对角匀速互换——用户实测"律动太线性, 没有苹果的感觉"。
 *  新版: 双色斑各带独立周期/相位绕屏慢漂移(位置=sin(2π·相位), 匀速相位 +
 *  正弦位置 = 端点天然缓入缓出, 无匀速换向的机械感), 半径随第三相位呼吸,
 *  底铺两色对角渐变托底(端点也随相位缓慢摆动); 永不同步的三相位让背景
 *  处于持续但极缓的"流动"状态。drawBehind 读动画相位 → 只重绘背景层。 */
@Composable
private fun MonetBackdrop(
    modifier: Modifier = Modifier,
    base: Color,
    colors: List<Color>?,
    flowSpeed: Int = 1,
    content: @Composable () -> Unit,
) {
    if (!colors.isNullOrEmpty()) {
        // 取色完成过渡: 封面取色就绪后染层 800ms 渐入(默认底色 → 莫奈色渐变)
        val reveal = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            reveal.animateTo(1f, tween(800))
        }
        // 飘动速度档: 低 0.6x / 中 1x(默认) / 高 1.6x
        val sp = when (flowSpeed) {
            0 -> 0.6f
            2 -> 1.6f
            else -> 1f
        }
        // 三个独立相位: 色斑A(13s) / 色斑B(18s) / 呼吸(11s)
        val phaseA = rememberInfiniteTransition(label = "monetA").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween((13000 / sp).toInt(), easing = LinearEasing)),
            label = "monetPhaseA",
        ).value
        val phaseB = rememberInfiniteTransition(label = "monetB").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween((18000 / sp).toInt(), easing = LinearEasing)),
            label = "monetPhaseB",
        ).value
        val phaseC = rememberInfiniteTransition(label = "monetC").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween((11000 / sp).toInt(), easing = LinearEasing)),
            label = "monetPhaseC",
        ).value
        val a = colors.first()
        val b = colors.getOrElse(1) { colors.first() }
        val rv = reveal.value
        Box(
            modifier
                .background(base)
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    // 1. 托底: 两色对角渐变, 端点随相位缓慢摆动(不是死固定对角)
                    drawRect(
                        Brush.linearGradient(
                            listOf(
                                a.copy(alpha = a.alpha * 0.8f * rv),
                                b.copy(alpha = b.alpha * 0.8f * rv),
                            ),
                            start = Offset(w * (0.1f + 0.15f * kotlin.math.sin(6.2831855f * phaseA)), 0f),
                            end = Offset(w * (0.9f - 0.15f * kotlin.math.sin(6.2831855f * phaseA)), h),
                        ),
                    )
                    // 2. 色斑A: 主色大径向光斑绕上半屏漂移 + 半径呼吸
                    val cAx = w * (0.35f + 0.30f * kotlin.math.sin(6.2831855f * phaseA + 0.7f))
                    val cAy = h * (0.28f + 0.16f * kotlin.math.sin(6.2831855f * phaseA + 1.9f))
                    drawRect(
                        Brush.radialGradient(
                            listOf(a.copy(alpha = a.alpha * rv), Color.Transparent),
                            center = Offset(cAx, cAy),
                            radius = w * (0.62f + 0.10f * kotlin.math.sin(6.2831855f * phaseC)),
                        ),
                    )
                    // 3. 色斑B: 次色光斑绕下半屏反向漂移(周期/相位与A错开)
                    val cBx = w * (0.65f + 0.28f * kotlin.math.sin(6.2831855f * phaseB + 2.6f))
                    val cBy = h * (0.62f + 0.18f * kotlin.math.sin(6.2831855f * phaseB + 0.4f))
                    drawRect(
                        Brush.radialGradient(
                            listOf(b.copy(alpha = b.alpha * 0.9f * rv), Color.Transparent),
                            center = Offset(cBx, cBy),
                            radius = w * (0.70f + 0.08f * kotlin.math.sin(6.2831855f * phaseC + 1.5f)),
                        ),
                    )
                    // 4. 整层呼吸: 混合色极缓地亮暗(几乎不可察的"活"感)
                    val breathe = 0.5f + 0.5f * kotlin.math.sin(6.2831855f * phaseC)
                    drawRect(
                        androidx.compose.ui.graphics.lerp(a, b, 0.5f).copy(alpha = 0.06f * breathe * rv),
                    )
                },
        ) { content() }
    } else {
        Box(modifier.background(base)) { content() }
    }
}

/** v5.4.7 拖动粒子（粗胶囊进度条左右滑动时的粒子特效） */
private class SeekParticle(
    var x: Float,
    var y: Float,
    val vx: Float,
    var vy: Float,
    var lifeMs: Float,
    val maxLifeMs: Float,
    val radius: Float,
    val color: Color,
)

/** v5.4.10 过渡粒子种子（进播放页全屏慢动作光斑，参数化绘制——每帧由动画
 *  进度直接推位置，无逐帧状态写入；一次性动画结束后全透明静止） */
private class BurstSeed(
    val angle: Float, // 飞出方向（弧度）
    val speed: Float, // 归一化位移速度
    val radiusDp: Float, // 粒子半径 dp（大光斑）
    val delay: Float, // 出场延迟（0~0.3 归一化，慢动作有层次）
    val alpha: Float, // 半透基色透明度
    val color: Color,
)

/**
 * v5.4.10 进播放页全屏过渡粒子（用户设计稿：全屏/慢动作/大粒子/半透）：
 * 点击封面进入播放页时，画面区中心向**全屏**散开大号半透光斑——
 * v5.4.11 再放慢: ~3s 慢动作（立方慢启动酝酿 45% + 二次缓出长尾），
 * 颜色跟随本视频莫奈取色（回退默认粉），30% 白色光斑提亮；
 * 粒子半径 5~13dp，alpha 0.18~0.4 渐隐。
 * 挂在 PlayerScreen 根部（全屏 Canvas），不消费触摸。
 * 设置「粒子特效」总开关可关（enabled=false 直接不组合）。
 */
@Composable
private fun EntranceBurst(
    accent: Color,
    enabled: Boolean,
    // v5.4.17: 设计规格——视频真正起播才触发（非进页面立刻），震动伴行
    trigger: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val progress = remember { Animatable(0f) }
    val seeds = remember(accent) {
        List(26) {
            val white = Math.random() < 0.30
            BurstSeed(
                angle = (Math.random() * Math.PI * 2).toFloat(),
                // v5.4.15: 速度 0.30~0.90→0.16~0.46 行程减半——炸开感根除
                speed = (0.16f + Math.random() * 0.30f).toFloat(),
                radiusDp = (5f + Math.random() * 8f).toFloat(),
                // v5.4.15: 错峰 0~0.3→0~0.5 拉长——不再齐步炸出
                delay = (Math.random() * 0.5f).toFloat(),
                // v5.4.15: 透明度 0.18~0.40→0.10~0.26 更含蓄
                alpha = (0.10f + Math.random() * 0.16f).toFloat(),
                color = if (white) Color.White else accent,
            )
        }
    }
    LaunchedEffect(trigger) {
        if (!trigger) return@LaunchedEffect
        // v5.4.15: 再放慢 3s→5s(用户实测仍嫌快像炸开), 慢绽放节奏
        progress.animateTo(1f, tween(5000, easing = CubicBezierEasing(0.16f, 0.72f, 0.24f, 1f)))
    }
    Canvas(modifier.fillMaxSize()) {
        val t = progress.value
        if (t <= 0f || t >= 1f) return@Canvas
        // 绽放源点=画面区中心（竖屏画面区约在屏幕上部 28% 高度处）
        val ox = size.width * 0.5f
        val oy = size.height * 0.24f
        val maxDist = size.maxDimension * 0.85f
        for (s in seeds) {
            val lt = ((t - s.delay) / (1f - s.delay)).coerceIn(0f, 1f)
            if (lt <= 0f) continue
            // v5.4.15: 立方慢启动拉长(前半程只酝酿 20% 行程)+二次缓出长尾——
            // 光尘先原地酝酿再缓缓漂散, 配合 5s 时长=慢绽放
            val eased = if (lt < 0.5f) {
                (lt / 0.5f).let { q -> q * q * q * 0.20f } // 立方慢启动: 前半程 20% 行程
            } else {
                val u = (lt - 0.5f) / 0.5f
                0.20f + (1f - (1f - u) * (1f - u)) * 0.80f // 二次缓出长尾
            }
            val dist = maxDist * s.speed * eased
            // v5.4.15: sin 弧线漂移(垂直于辐射方向)——直线辐射=炸开感根源,
            // 改弧线飘散轨迹有机不生硬
            val sway = kotlin.math.sin(lt * 3.1415927f + s.angle) * dist * 0.30f
            val px = kotlin.math.cos(s.angle)
            val py = kotlin.math.sin(s.angle)
            val cx = ox + px * dist - py * sway
            val cy = oy + py * dist + px * sway - lt * 80f // 缓缓上飘
            drawCircle(
                color = s.color.copy(alpha = s.alpha * (1f - lt)),
                radius = s.radiusDp.dp.toPx() * (1f + lt * 0.9f), // 光斑随漂散柔和膨胀
                center = Offset(cx, cy),
            )
        }
    }
}

/** 胶囊粗进度条（v5.4.7 重做）：
 *  - 整条粗胶囊形轨道（静置 12dp / 拖动 16dp），进度填充为**直角**矩形
 *    （clip 进胶囊轮廓——胶囊形整体 + 直角进度，滑动仍是连续的左右拖动）
 *  - 拖动时进度前沿喷发粒子（上飞+微重力+渐隐，颜色 = 进度色/白混合）
 *  - 颜色追随本视频莫奈取色（accent，无取色回退默认粉）
 *  - 拖动时间气泡保留；触摸/拖动手势与旧版完全一致 */
@Composable
private fun CapsuleProgress(
    positionMs: Long,
    durationMs: Long,
    bufferedMs: Long,
    accent: Color,
    // v5.4.9: 粒子特效开关（设置「粒子特效」，关=纯进度条无粒子）
    particlesEnabled: Boolean = true,
    onScrubStart: () -> Unit,
    onScrubMove: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
) {
    var scrubbing by remember { mutableStateOf(false) }
    var scrubPos by remember { mutableStateOf(0L) }
    val frac = if (durationMs > 0) {
        (if (scrubbing) scrubPos else positionMs).toFloat() / durationMs
    } else 0f
    val bufFrac = if (durationMs > 0) {
        (bufferedMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else 0f
    // v5.4.17 粒子池重构(根治拖动粒子卡顿): 普通 ArrayList——位置是每帧
    // 原地改的普通字段, 本就不该走快照系统。之前用 SnapshotStateList,
    // 重绘全靠"死亡粒子 remove"隐式触发: 拖动结束后死亡频率骤降, 粒子
    // 位置攒好几帧才重绘一次 → 一顿一顿跳帧(用户实测卡顿的根因)
    val particles = remember { ArrayList<SeekParticle>(64) }
    // 帧驱动重绘: 帧循环每帧 +1, 绘制层读它——粒子飞行期间每帧必重绘,
    // 位置不跳帧; mutableIntStateOf 免装箱
    var tick by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // v5.4.17: 喷发节流——高刷屏 move 回调(120Hz)高于帧率, 不节流会超喷
    val lastSpawnAt = remember { longArrayOf(0L) }
    // 粒子帧循环：拖动期间持续运转; 拖动结束后余粒子继续更新至排空
    // (若在 scrubbing=false 时直接退出, 残留粒子会冻结在画面上)
    LaunchedEffect(scrubbing) {
        if (!scrubbing && particles.isEmpty()) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000f).coerceAtMost(48f)
            last = now
            if (particles.isNotEmpty()) {
                val it2 = particles.iterator()
                while (it2.hasNext()) {
                    val p = it2.next()
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.vy += 0.00045f * dt // 微重力（粒子升到顶缓缓回落）
                    p.lifeMs -= dt
                    if (p.lifeMs <= 0f) it2.remove()
                }
                tick++ // 有活粒子才驱动重绘(空转帧不白刷)
            }
            // 非拖动且粒子已排空 → 退出循环(帧循环不常驻)
            if (!scrubbing && particles.isEmpty()) break
        }
    }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .height(32.dp)
            .pointerInput(durationMs) {
                detectTapGestures { pos ->
                    if (durationMs > 0) {
                        val f = (pos.x / size.width).coerceIn(0f, 1f)
                        com.zysher.ztv.ui.util.Haptics.tap()
                        onScrubEnd((f * durationMs).toLong())
                    }
                }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { pos ->
                        if (durationMs > 0) {
                            val f = (pos.x / size.width).coerceIn(0f, 1f)
                            scrubbing = true
                            scrubPos = (f * durationMs).toLong()
                            onScrubStart()
                        }
                    },
                    onDragEnd = {
                        if (scrubbing) {
                            scrubbing = false
                            onScrubEnd(scrubPos)
                        }
                    },
                    onDragCancel = {
                        if (scrubbing) {
                            scrubbing = false
                            onScrubEnd(scrubPos)
                        }
                    },
                ) { change, _ ->
                    if (durationMs > 0) {
                        val f = (change.position.x / size.width).coerceIn(0f, 1f)
                        scrubPos = (f * durationMs).toLong()
                        onScrubMove(scrubPos)
                        // 粒子喷发：进度前沿（限流 36 个 + 8ms 节流; 设置可关）
                        val nowMs = android.os.SystemClock.uptimeMillis()
                        if (particlesEnabled && particles.size < 36 &&
                            nowMs - lastSpawnAt[0] >= 8L
                        ) {
                            lastSpawnAt[0] = nowMs
                            val px = change.position.x.coerceIn(0f, size.width.toFloat())
                            val barTop = size.height - (if (scrubbing) 16.dp.toPx() else 12.dp.toPx()) - 3.dp.toPx()
                            repeat(if (particles.size < 6) 2 else 1) {
                                particles.add(
                                    SeekParticle(
                                        x = px + ((Math.random() - 0.5) * 6.dp.toPx()).toFloat(),
                                        y = barTop + ((Math.random() - 0.5) * 2.dp.toPx()).toFloat(),
                                        vx = ((Math.random() - 0.5) * 0.06f).toFloat(),
                                        vy = (-0.18f - Math.random() * 0.16f).toFloat(),
                                        lifeMs = (360f + Math.random() * 340f).toFloat(),
                                        maxLifeMs = 700f,
                                        radius = (3f + Math.random() * 5f).toFloat(), // px
                                        color = if (Math.random() < 0.35f) Color.White else accent,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
    ) {
        val trackWidth = maxWidth
        // v5.4.17: drawWithCache——胶囊 Path 只在尺寸/拖动态变化时重建
        // (之前每帧新建 Path, 拖动全程高频分配 GC 压力); 绘制块读 tick:
        // 帧循环每帧 +1 显式驱动重绘, 粒子位置(普通字段)每帧上屏不跳帧
        Spacer(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val barH = (if (scrubbing) 16.dp else 12.dp).toPx()
                    val y0 = size.height - barH - 3.dp.toPx()
                    val y1 = y0 + barH
                    val capsule = Path().apply {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                0f, y0, size.width, y1, CornerRadius(barH / 2),
                            ),
                        )
                    }
                    onDrawBehind {
                        tick // 读帧驱动 tick: 粒子飞行期间每帧重绘(粒子池是普通 ArrayList)
                        // 胶囊轮廓内：轨道(半透明白) → 缓冲 → 直角进度填充
                        clipPath(capsule) {
                            drawRect(Color.White.copy(alpha = 0.16f), topLeft = Offset(0f, y0), size = Size(size.width, barH))
                            drawRect(Color.White.copy(alpha = 0.30f), topLeft = Offset(0f, y0), size = Size(size.width * bufFrac, barH))
                            drawRect(accent, topLeft = Offset(0f, y0), size = Size(size.width * frac, barH))
                        }
                        // v5.4.10: 移除进度前沿圆形光晕（用户要求播放条头上不要加圆形）,
                        // 进度填充到哪前沿就是哪, 胶囊直角推进
                        // 粒子（拖动时喷发）
                        for (p in particles) {
                            drawCircle(
                                color = p.color.copy(alpha = (p.lifeMs / p.maxLifeMs).coerceIn(0f, 1f)),
                                radius = p.radius,
                                center = Offset(p.x, p.y),
                            )
                        }
                    }
                },
        )
        // 拖动时间气泡 (跟进度前沿走)
        if (scrubbing) {
            Text(
                fmtTime(scrubPos),
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(
                        x = (trackWidth * frac - 26.dp).coerceIn(
                            0.dp,
                            (trackWidth - 52.dp).coerceAtLeast(0.dp),
                        ),
                    )
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

/**
 * 双指缩放状态机(v5.0.3)：scale/off 状态提升出 View 工厂，
 * Compose 侧「复位缩放」按钮与缩放指示直接读写。
 * attach() 在画面区重建(换集/旋转)时重置回 1x 居中。
 */
private class ZoomController {
    var scale = 1f
    var offX = 0f
    var offY = 0f
    var view: android.view.View? = null

    /** (当前缩放倍数, 是否处于放大态)——Compose 状态写入回调 */
    var onChanged: (Float, Boolean) -> Unit = { _, _ -> }

    fun attach(v: android.view.View) {
        view = v
        scale = 1f
        offX = 0f
        offY = 0f
        apply()
    }

    fun apply() {
        view?.let { v ->
            v.scaleX = scale
            v.scaleY = scale
            v.translationX = offX
            v.translationY = offY
        }
        onChanged(scale, scale > 1.01f)
    }

    /** 一键复位：回 1x 居中 */
    fun reset() {
        scale = 1f
        offX = 0f
        offY = 0f
        apply()
    }
}

/** 下载按钮：该视频有下载任务时外圈跑进度条（环形），无任务时普通图标 */
@Composable
private fun PlayerDownloadBtn(progress: Float?, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(50))
            .clickable {
                com.zysher.ztv.ui.util.Haptics.tap()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (progress != null) {
            if (progress > 0f) {
                CircularProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.size(34.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f),
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(34.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f),
                )
            }
            Icon(
                Icons.Filled.Download,
                contentDescription = "下载",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        } else {
            Icon(
                Icons.Filled.Download,
                contentDescription = "下载",
                tint = Color.White,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

/** v5.4.7 紧凑图标控制钮（底栏用）——38dp 圆形热区 + 21dp 图标,
 *  同一排可容纳全部功能且全屏钮不被挤出屏; 点击自带震动反馈 */
@Composable
private fun PlayerIconBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(50))
            .clickable {
                com.zysher.ztv.ui.util.Haptics.tap()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = desc,
            tint = Color.White,
            modifier = Modifier.size(21.dp),
        )
    }
}

/**
 * 详情区块入场动画: 等导航转场动画完成后, 依次错峰由无到有渐入+上移。
 * 转场期间不播(否则动画在转场中播完, 看起来像闪一下), 转场结束才从 alpha=0 开始。
 */
@Composable
private fun StaggerIn(index: Int, content: @Composable () -> Unit) {
    val ready = com.zysher.ztv.ui.util.rememberContentReady()
    val a = remember { Animatable(0f) }
    LaunchedEffect(ready) {
        if (ready) {
            kotlinx.coroutines.delay(index * 70L)
            a.animateTo(1f, tween(380, easing = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)))
        }
    }
    Box(
        Modifier.graphicsLayer {
            alpha = a.value
            translationY = (1f - a.value) * 18.dp.toPx()
        },
    ) { content() }
}


/** 投屏弹层: 未连接=设备列表(SSDP 搜索); 已连接=电视进度控制面板(双控制) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CastSheet(
    cast: com.zysher.ztv.dlna.DlnaCast.CastState,
    devices: List<com.zysher.ztv.dlna.DlnaDevice>,
    searching: Boolean,
    onRescan: () -> Unit,
    onDevice: (com.zysher.ztv.dlna.DlnaDevice) -> Unit,
    onResume: () -> Unit,
    onPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onStopCast: () -> Unit,
    onPullBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    PlayerSheetScaffold(onDismiss = onDismiss) {
        if (!cast.active) {
            // ---- 设备选择 ----
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Cast, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "投屏到设备",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "电视/盒子需与手机连接同一 Wi-Fi（DLNA 多屏互动）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                if (searching) {
                    Row(
                        Modifier.padding(vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("正在搜索附近设备…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                devices.forEach { dev ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                onDevice(dev)
                            }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Tv,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(dev.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (!searching && devices.isEmpty()) {
                    Text(
                        "未找到设备，请确认：\n· 电视与手机在同一 Wi-Fi\n· 电视的 DLNA/多屏互动开关已打开",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        com.zysher.ztv.ui.util.Haptics.tap()
                        onRescan()
                    },
                    enabled = !searching,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (searching) "搜索中…" else if (devices.isEmpty()) "重新搜索" else "再次搜索")
                }
                Spacer(Modifier.height(30.dp))
            }
        } else {
            // ---- 投屏控制面板: 电视进度可控 ----
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.CastConnected,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            "正在投屏",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            cast.deviceName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))

                // 电视进度条(拖动即 Seek 电视, 1.5s 轮询回显)
                var scrub by remember { mutableStateOf<Float?>(null) }
                val durF = cast.durSec.toFloat().coerceAtLeast(1f)
                val posF = (scrub ?: cast.posSec.toFloat()).coerceIn(0f, durF)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "电视进度",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${fmtTime(posF.toLong() * 1000)} / " +
                            if (cast.durSec > 0) fmtTime(cast.durSec * 1000) else "--:--",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                Slider(
                    value = posF,
                    onValueChange = {
                        // v5.4.6: 拖动中每 30s 一档震感（格子感）
                        val old = scrub ?: posF
                        if ((it / 30f).toInt() != (old / 30f).toInt()) {
                            com.zysher.ztv.ui.util.Haptics.tick()
                        }
                        scrub = it
                    },
                    onValueChangeFinished = {
                        com.zysher.ztv.ui.util.Haptics.tap()
                        scrub?.let { onSeek(it.toLong()) }
                        scrub = null
                    },
                    valueRange = 0f..durF,
                )
                Spacer(Modifier.height(4.dp))

                // 电视播放控制(±10s / 播放暂停)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        com.zysher.ztv.ui.util.Haptics.tap()
                        onSeek((cast.posSec - 10).coerceAtLeast(0))
                    }) {
                        Icon(Icons.Filled.Replay10, contentDescription = "快退10秒")
                    }
                    IconButton(
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            if (cast.playing) onPause() else onResume()
                        },
                        modifier = Modifier.padding(horizontal = 24.dp),
                    ) {
                        Icon(
                            if (cast.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (cast.playing) "暂停" else "播放",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = {
                        com.zysher.ztv.ui.util.Haptics.tap()
                        onSeek(cast.posSec + 10)
                    }) {
                        Icon(Icons.Filled.Forward10, contentDescription = "快进10秒")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "投屏时已同步一次手机进度。此后手机与电视进度各自独立，互不影响；" +
                        "「回到手机播放」会把电视当前进度拉回手机续播。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            onPullBack()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("回到手机播放")
                    }
                    Button(
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            onStopCast()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("停止投屏")
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}
