package com.zysher.ztv.ui

import android.content.Context
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SweepGradient
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.data.Episode
import com.zysher.ztv.data.PlaySource
import com.zysher.ztv.data.VodDetail
import com.zysher.ztv.download.DownloadService
import com.zysher.ztv.download.DownloadStore

/** 稳定下载 id：同一部剧 + 同一线路 + 同一集（带集名 hash 防列表变更错位） */
fun downloadRecordId(vodId: Long, sourceIndex: Int, epIndex: Int, epName: String): String =
    "v${vodId}_s${sourceIndex}_e${epIndex}_${epName.hashCode()}"

fun downloadSourceLabel(rec: DownloadStore.Record): String = when {
    rec.sourceName.isNotBlank() -> rec.sourceName
    rec.sourceCode.isNotBlank() -> rec.sourceCode
    else -> "线路 ${rec.sourceIndex + 1}"
}

/** 下载分组：同一部剧的不同下载源拆成不同条目，方便分别进入且锁定各自源。
 * v5.4.36: 有 sourceCode 时只按 sourceCode 分组（不再拼 sourceIndex），
 * 避免资源站线路顺序变化后同一线路被拆成两个下载条目。 */
fun downloadGroupKey(rec: DownloadStore.Record): String {
    val src = if (rec.sourceCode.isNotBlank()) {
        "c:${rec.sourceCode}"
    } else {
        "i:${rec.sourceIndex}:n:${rec.sourceName.hashCode()}"
    }
    return if (rec.vodId > 0) "v:${rec.vodId}:$src" else "t:${rec.title}:$src"
}

/** 记录是否属于当前会话的锁定的下载源：优先按 sourceCode 判定，旧记录缺 code 才退回 index */
fun downloadRecordMatchesSource(
    rec: DownloadStore.Record,
    sourceIndex: Int,
    sourceCode: String,
): Boolean {
    if (sourceCode.isNotBlank()) {
        if (rec.sourceCode.isNotBlank()) return rec.sourceCode == sourceCode
        return rec.sourceIndex == sourceIndex
    }
    return rec.sourceIndex == sourceIndex
}

fun isNetworkOnline(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/** 监听联网状态变化（断网/恢复时详情页自动切换亮起/灰色规则） */
@Composable
fun rememberIsOnline(): State<Boolean> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(isNetworkOnline(context)) }
    DisposableEffect(context) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                state.value = isNetworkOnline(context)
            }

            override fun onLost(network: Network) {
                state.value = isNetworkOnline(context)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                state.value = isNetworkOnline(context)
            }
        }
        runCatching { cm?.registerDefaultNetworkCallback(cb) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(cb) } }
    }
    return state
}

/** 下载时缓存影片信息 + 当前线路完整剧集列表（断网也能展示灰色未下载集数） */
fun cacheSessionVod(detail: VodDetail?, session: AppViewModel.Session) {
    val vodId = session.vodId
    if (vodId <= 0) return
    DownloadStore.cacheVod(
        DownloadStore.CachedVod(
            vodId = vodId,
            name = detail?.name?.takeIf { it.isNotBlank() } ?: session.vodName,
            pic = detail?.pic.orEmpty(),
            year = detail?.year.orEmpty(),
            area = detail?.area.orEmpty(),
            remarks = detail?.remarks.orEmpty(),
            actor = detail?.actor.orEmpty(),
            director = detail?.director.orEmpty(),
            blurb = detail?.content?.takeIf { it.isNotBlank() } ?: detail?.blurb.orEmpty(),
            sourceIndex = session.sourceIndex,
            sourceCode = session.source.code,
            sourceName = session.source.name,
            episodes = session.episodes.map { it.name },
        )
    )
}

/** 从播放会话构造一条下载记录（播放器「下载本集 / 批量下载」共用） */
fun buildDownloadRecord(
    detail: VodDetail?,
    session: AppViewModel.Session,
    epIndex: Int,
    batch: Boolean,
): DownloadStore.Record? {
    val ep = session.episodes.getOrNull(epIndex) ?: return null
    val label = ep.name.ifBlank { "第${epIndex + 1}集" }
    return DownloadStore.Record(
        id = downloadRecordId(session.vodId, session.sourceIndex, epIndex, ep.name),
        vodId = session.vodId,
        title = detail?.name?.takeIf { it.isNotBlank() } ?: session.vodName,
        sub = label,
        url = ep.url,
        headers = session.source.headers,
        status = DownloadStore.Status.QUEUED,
        total = 0,
        done = 0,
        localUri = null,
        ts = System.currentTimeMillis(),
        cover = detail?.pic.orEmpty(),
        year = detail?.year.orEmpty(),
        area = detail?.area.orEmpty(),
        remarks = detail?.remarks.orEmpty(),
        actor = detail?.actor.orEmpty(),
        director = detail?.director.orEmpty(),
        blurb = detail?.content?.takeIf { it.isNotBlank() } ?: detail?.blurb.orEmpty(),
        sourceIndex = session.sourceIndex,
        sourceCode = session.source.code,
        sourceName = session.source.name,
        parseApi = session.source.parseApi,
        extraParseApis = session.source.extraParseApis,
        episodeIndex = epIndex,
        episodeName = ep.name,
        batch = batch,
    )
}

/** 从详情页（下载管理点入）构造单集下载记录 */
fun buildDownloadRecordFromSource(
    vodId: Long,
    title: String,
    pic: String,
    year: String,
    area: String,
    remarks: String,
    actor: String,
    director: String,
    blurb: String,
    source: PlaySource,
    sourceIndex: Int,
    epIndex: Int,
    ep: Episode,
): DownloadStore.Record {
    val label = ep.name.ifBlank { "第${epIndex + 1}集" }
    return DownloadStore.Record(
        id = downloadRecordId(vodId, sourceIndex, epIndex, ep.name),
        vodId = vodId,
        title = title,
        sub = label,
        url = ep.url,
        headers = source.headers,
        status = DownloadStore.Status.QUEUED,
        total = 0,
        done = 0,
        localUri = null,
        ts = System.currentTimeMillis(),
        cover = pic,
        year = year,
        area = area,
        remarks = remarks,
        actor = actor,
        director = director,
        blurb = blurb,
        sourceIndex = sourceIndex,
        sourceCode = source.code,
        sourceName = source.name,
        parseApi = source.parseApi,
        extraParseApis = source.extraParseApis,
        episodeIndex = epIndex,
        episodeName = ep.name,
        batch = false,
    )
}

/** 某部剧所有进行中的下载汇总进度（0f..1f；没有进行中的任务返回 null） */
fun aggregateActiveProgress(records: List<DownloadStore.Record>): Float? {
    val active = records.filter {
        it.status == DownloadStore.Status.RUNNING || it.status == DownloadStore.Status.QUEUED
    }
    if (active.isEmpty()) return null
    val sum = active.sumOf { rec ->
        if (rec.total > 0) (rec.done.toFloat() / rec.total.toFloat()).coerceIn(0f, 1f).toDouble() else 0.0
    }
    return (sum / active.size).toFloat().coerceIn(0f, 1f)
}

fun formatDownloadBytes(b: Long): String = when {
    b >= 1L shl 30 -> String.format("%.2f GB", b / 1073741824.0)
    else -> String.format("%.1f MB", b / 1048576.0)
}

/** 下载跑马灯主色：亮朱砂红（粗描边 + 高光旋转流光，像缓冲动画一样流动） */
val DownloadMarqueeRed = Color(0xFFFF4536)
private val DownloadMarqueeRedLight = Color(0xFFFFC7B8)
private val DownloadMarqueeRedHot = Color(0xFFFFF0EA)
private val DownloadMarqueeRedDeep = Color(0xFFB81F16)

/** 方框周围跑进度描边（圆角矩形周长进度）
 * v5.4.40: 4dp 粗描边亮朱砂红 + 外发光 + 全程绕框旋转的渐变追光（缓冲器质感），
 * 进度缓动过渡；贴按钮外轮廓绘制；排队时追光更亮，下载中叠在进度描边上流动。 */
@Composable
fun DownloadProgressBorder(
    progress: Float,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    queued: Boolean = false,
    color: Color = DownloadMarqueeRed,
    trackColor: Color = color.copy(alpha = 0.30f),
    strokeWidth: Dp = 4.dp,
    cornerRadius: Dp = 10.dp,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = if (visible) progress.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "downloadBorderProgress",
    )
    val marquee = rememberInfiniteTransition(label = "downloadBorderMarquee")
    val phase by marquee.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "downloadBorderPhase",
    )
    Box(modifier) {
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(220)),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas
                val sw = strokeWidth.toPx()
                val glowSw = sw * 2.15f
                val r = cornerRadius.toPx().coerceAtMost(minOf(w, h) / 2f)
                // 描边中心线落在按钮外轮廓上（0..w / 0..h），贴合集数按钮圆角边缘
                val path = android.graphics.Path().apply {
                    addRoundRect(0f, 0f, w, h, r, r, android.graphics.Path.Direction.CW)
                }
                val measure = android.graphics.PathMeasure(path, false)
                val len = measure.length
                if (len <= 0f) return@Canvas

                fun segment(startFrac: Float, endFrac: Float): android.graphics.Path {
                    val dst = android.graphics.Path()
                    val s0 = ((startFrac % 1f) + 1f) % 1f
                    val span = (endFrac - startFrac).coerceIn(0f, 1f)
                    val start = s0 * len
                    val length = span * len
                    if (length <= 0f) return dst
                    if (start + length <= len) {
                        measure.getSegment(start, start + length, dst, true)
                    } else {
                        measure.getSegment(start, len, dst, true)
                        measure.getSegment(0f, start + length - len, dst, true)
                    }
                    return dst
                }

                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = sw
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                // 底轨：整圈暗朱砂轮廓，下载/排队时按钮边界始终清晰
                paint.color = trackColor.toArgb()
                drawContext.canvas.nativeCanvas.drawPath(path, paint)

                val shader = SweepGradient(
                    w / 2f,
                    h / 2f,
                    intArrayOf(
                        DownloadMarqueeRedLight.toArgb(),
                        color.toArgb(),
                        DownloadMarqueeRedDeep.toArgb(),
                        color.toArgb(),
                        DownloadMarqueeRedLight.toArgb(),
                        DownloadMarqueeRedHot.toArgb(),
                        DownloadMarqueeRedLight.toArgb(),
                    ),
                    floatArrayOf(0f, 0.15f, 0.42f, 0.68f, 0.86f, 0.94f, 1f),
                )
                shader.setLocalMatrix(Matrix().apply {
                    setRotate(phase * 360f, w / 2f, h / 2f)
                })
                val p = animatedProgress.coerceIn(0f, 1f)

                // 缓冲器式绕框旋转追光：无论排队还是下载中都一直沿外框跑
                val comet = segment(phase, phase + 0.26f)
                val cometAlpha = if (queued || p <= 0.001f) 250 else 120
                paint.shader = shader
                paint.strokeWidth = glowSw
                paint.alpha = (cometAlpha * 0.42f).toInt().coerceIn(0, 255)
                drawContext.canvas.nativeCanvas.drawPath(comet, paint)
                paint.strokeWidth = sw
                paint.alpha = cometAlpha
                drawContext.canvas.nativeCanvas.drawPath(comet, paint)
                paint.alpha = 255

                if (p > 0.001f) {
                    val filled = if (p >= 0.999f) path else segment(0f, p)
                    // 外发光层：让粗描边在深色/选中白底上都足够醒目
                    paint.strokeWidth = glowSw
                    paint.color = color.toArgb()
                    paint.shader = null
                    paint.alpha = 68
                    drawContext.canvas.nativeCanvas.drawPath(filled, paint)
                    paint.alpha = 255
                    // 亮朱砂渐变主体
                    paint.strokeWidth = sw
                    paint.shader = shader
                    drawContext.canvas.nativeCanvas.drawPath(filled, paint)
                    if (p < 0.999f) {
                        val pos = FloatArray(2)
                        measure.getPosTan(len * p, pos, null)
                        paint.shader = null
                        paint.style = Paint.Style.FILL
                        paint.color = DownloadMarqueeRedLight.toArgb()
                        paint.alpha = 120
                        drawContext.canvas.nativeCanvas.drawCircle(pos[0], pos[1], sw * 1.9f, paint)
                        paint.alpha = 255
                        drawContext.canvas.nativeCanvas.drawCircle(pos[0], pos[1], sw * 0.95f, paint)
                        paint.color = DownloadMarqueeRedHot.toArgb()
                        drawContext.canvas.nativeCanvas.drawCircle(pos[0], pos[1], sw * 0.40f, paint)
                    }
                }
            }
        }
    }
}

/** 下载状态圆点（绿点=完成，红点=失败） */
@Composable
fun DownloadStatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp,
) {
    Box(
        modifier
            .size(size)
            .background(color, CircleShape),
    )
}

/** 下载记录操作弹窗：下载中=删除/继续；失败=重试/放弃；已完成=删除 */
@Composable
fun DownloadRecordDialog(
    rec: DownloadStore.Record?,
    onDismiss: () -> Unit,
) {
    val r = rec ?: return
    val context = LocalContext.current
    when (r.status) {
        DownloadStore.Status.RUNNING, DownloadStore.Status.QUEUED -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("正在下载", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text("${r.title} ${r.sub}\n\n删除会取消下载并清理临时文件；继续则保留当前下载进度。")
            },
            confirmButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tick()
                    DownloadStore.removeAndCleanup(r.id)
                    Toast.makeText(context, "已删除下载", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tap()
                    onDismiss()
                }) { Text("继续") }
            },
        )

        DownloadStore.Status.FAILED -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("下载失败", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text("${r.title} ${r.sub}\n${r.error ?: "未知错误"}\n\n重试会从断点继续下载。")
            },
            confirmButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tick()
                    DownloadStore.retry(r.id)
                    DownloadService.start(context)
                    onDismiss()
                }) { Text("重试") }
            },
            dismissButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tick()
                    DownloadStore.removeAndCleanup(r.id)
                    onDismiss()
                }) { Text("放弃", color = MaterialTheme.colorScheme.error) }
            },
        )

        DownloadStore.Status.DONE -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("已下载", style = MaterialTheme.typography.titleMedium) },
            text = { Text("${r.title} ${r.sub}\n\n删除会同时清理本地已下载文件。") },
            confirmButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tick()
                    DownloadStore.removeAndCleanup(r.id)
                    Toast.makeText(context, "已删除本地文件", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = {
                    com.zysher.ztv.ui.util.Haptics.tap()
                    onDismiss()
                }) { Text("取消") }
            },
        )
    }
}
