package com.zysher.ztv.ui.util

import android.graphics.Bitmap
import android.graphics.Picture
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.jvm.functions.Function1
import kotlin.random.Random

/**
 * v5.4.16 粒子相变悬浮面板（榜单/分类/搜索框，用户定案迭代）：
 *
 * - **拖动即开始**：滚动量实时换算相变进度（跟随手指/fling），
 *   松手按最后一次方向慢速收尾归位。
 * - **飞行曲线 smoothstep**（实测"起飞太猛"）：双端零速度——起飞轻、
 *   入位轻，中段加速飘移；不再 easeOutCubic 弹射起步。
 * - **收尾距离比例时长 + easeInOut**（实测"收尾太急"）：短尾 ≥800ms、
 *   全程 ~2.1s，从静止无缝起速、缓入缓出无急刹。
 * - **波次=弱横扫+空间块噪声**（实测"太齐/太散"）：相邻粒子同相位
 *   成团起飞（有机不齐步），块间哈希错峰 + 独立抖动。
 * - **GPU 图层录制捕获**（v5.4.16 五修定稿，四版粒子全没的完整死因链）：
 *   死因一(前三版)：录制没换血——"新开 scope 调 drawContent"画的还是
 *   屏幕画布，录进 GraphicsLayer/Picture 的永远是空。
 *   死因二(第四/五版)：软件 Picture 回放必炸——换血成功后内容确实录进
 *   去了，但海报是 HARDWARE 位图(Coil 缓存后)/模糊是 RenderNode，软件
 *   画布 drawPicture 抛异常被吞。用户实测佐证：榜单首秀(海报未加载)
 *   粒子完美，回访(海报已缓存)粒子消失。
 *   正解：反射官方 `LayoutNodeDrawScope.record-JVtK1S4`(internal 不可直调
 *   但字节码 public)——完整换血 drawContext 后以本 scope 执行录制，
 *   目标是 GPU GraphicsLayer(硬件位图/RenderNode 原生支持)，捕获时
 *   `toImageBitmap()` GPU 读出 + `copy(ARGB_8888)` 软件采样；
 *   软件 Picture 路径降级保留(反射失败/海报未加载场景兜底)。
 * - 方向（v5.4.13 定案）：页面往下翻(浏览)→散尽；回顶→聚拢。
 *   **反向模式**（分类/搜索框用户定案）：浏览→聚拢出现、回顶→散尽隐藏。
 */
class ParticlePanelState(
    initialVisible: Boolean = true,
    /** 反向模式（分类页/搜索框用户定案）：浏览→聚拢出现，回顶→散尽隐藏 */
    val reverse: Boolean = false,
) {
    /** 最近一次滚动手势方向（dy 符号）：负=向下浏览（手指上滑） 正=向顶回滚（手指下滑） */
    @Volatile
    var lastDirection: Float = 0f

    /** 当前相变趋势：true=正在散开（淡出曲线） false=正在聚合 */
    @Volatile
    var dispersing: Boolean = !initialVisible

    /** 相变进度：0=成型可见 1=完全散尽（拖动实时 snapTo，松手 animateTo 收尾） */
    val t = Animatable(if (initialVisible) 0f else 1f)

    // v5.4.41: 分类页丝滑模式改为「方向触发一次完整相变」的内部状态。
    // 手势方向累计、触发后锁定到本次滚动结束，避免滚动到头/回弹 overscroll
    // 把动画打断又弹回上一状态。
    @Volatile
    var gestureDir: Float = 0f
    @Volatile
    var gestureAccum: Float = 0f
    @Volatile
    var gestureLocked: Boolean = false
    @Volatile
    var oneShotRunning: Boolean = false
}

@Composable
fun rememberParticlePanelState(
    initialVisible: Boolean = true,
    reverse: Boolean = false,
): ParticlePanelState = remember { ParticlePanelState(initialVisible, reverse) }

/**
 * v5.4.41: 播放一次完整的一次性粒子相变（visible=true → t=0 聚拢；
 * visible=false → t=1 散尽）。不跟随手指/滚动位置，一旦启动就完整播完；
 * 若正在播则忽略重复触发，保证动画不被截断。
 */
private val OneShotEasing = CubicBezierEasing(0.37f, 0f, 0.16f, 1f)
suspend fun ParticlePanelState.animateVisibilityOneShot(visible: Boolean) {
    val target = if (visible) 0f else 1f
    if (oneShotRunning) return
    if (t.value == target) return
    oneShotRunning = true
    dispersing = target > t.value
    try {
        t.animateTo(target, tween(1050, easing = OneShotEasing))
    } finally {
        oneShotRunning = false
    }
}

/** 相变全程最短时长(秒)：拖动/收尾的视觉速度下限——短促猛滑也看得清（v5.4.16: 0.8→1.05 再放缓） */
private const val MIN_TRANSITION_S = 1.05f

/**
 * 时间基准限速器（v5.4.15）：相变进度速率 ≤ 1/[MIN_TRANSITION_S]。
 * 旧版按"每事件固定步长"限速，120Hz/一帧多次派发/高帧率机型实际跑得飞快
 * （用户实测"短促滑动松手动画快到看不清"）——改为按真实流逝时间限额，
 * 与帧率、派发频率、滑动速度全部解耦。
 */
private class ScrubRateLimiter(private val minTransitionS: Float = MIN_TRANSITION_S) {
    private var lastNanos = 0L

    fun cap(rawDt: Float): Float {
        val now = System.nanoTime()
        val maxStep = if (lastNanos == 0L) {
            1f / 60f / minTransitionS // 首个事件按一帧配额
        } else {
            ((now - lastNanos) / 1_000_000_000f) / minTransitionS
        }.coerceAtLeast(0f) // 时钟回退防护: 负配额会让 coerceIn(-max, max) 成空区间崩
        lastNanos = now
        if (maxStep <= 0f) return 0f
        return rawDt.coerceIn(-maxStep, maxStep)
    }
}

/** 拖动全程换算：滚动 360px（~103dp）扫完全程 */
private const val SCROLL_TRAVEL_PX = 360f

/**
 * 挂在滚动内容祖先：滚动量实时换算相变进度（限速），并记录方向。
 *
 * v5.4.41: 分类页（silky + reverse）改为一次性方向触发——手指朝某个方向滑过
 * 一小段阈值后，立即播放一整段完整的粒子相变（浏览→聚拢显示，回顶→散尽隐藏），
 * 之后本次手势内不再跟随手指位置改动进度、也不被页面到头后的 overscroll
 * 弹簧回弹反向打断；等这次滚动彻底结束才重新接受下一次滑动。
 * 榜单/搜索仍保留原先的实时跟随 + 松手收尾手感。
 */
fun Modifier.particlePanelScroll(
    state: ParticlePanelState,
    silky: Boolean = false,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    // v5.4.40: 丝滑模式再放慢到全程 0.9s 下限（旧 0.55s 短促猛滑仍会瞬间掉进度）
    val limiter = remember(silky) { ScrubRateLimiter(if (silky) 0.9f else MIN_TRANSITION_S) }
    val density = LocalDensity.current
    val triggerPx = with(density) { 14.dp.toPx() }
    val connection = remember(silky, triggerPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy == 0f) return Offset.Zero
                state.lastDirection = dy

                // v5.4.41 分类页：方向触发一次完整相变，完全脱离滚动进度与 overscroll 回弹
                if (silky && state.reverse) {
                    // 只认手指真实拖动；fling / overscroll 弹簧回弹（SideEffect）一律不触发
                    if (source != NestedScrollSource.UserInput) return Offset.Zero
                    if (state.oneShotRunning || state.gestureLocked) return Offset.Zero
                    val dir = if (dy < 0f) -1f else 1f
                    // 手指上滑 = 往下浏览 → 面板聚拢出现（t → 0）；
                    // 手指下滑 = 往顶部回滚 → 面板散尽隐藏（t → 1）
                    val target = if (dir < 0f) 0f else 1f
                    val tNow = state.t.value
                    val alreadyThere = if (target == 0f) tNow <= 0.001f else tNow >= 0.999f
                    if (alreadyThere) {
                        state.gestureAccum = 0f
                        state.gestureDir = 0f
                        return Offset.Zero
                    }
                    if (state.gestureDir != 0f && state.gestureDir != dir) {
                        state.gestureAccum = 0f
                    }
                    state.gestureDir = dir
                    state.gestureAccum += abs(dy)
                    if (state.gestureAccum >= triggerPx) {
                        state.gestureAccum = 0f
                        state.gestureDir = 0f
                        state.gestureLocked = true
                        scope.launch {
                            state.animateVisibilityOneShot(visible = target == 0f)
                        }
                    }
                    return Offset.Zero
                }

                // 正向(榜单): 浏览(dy<0)→t 增大(散开)；反向(搜索): 浏览→t 减小(聚拢)
                val rawDt = (if (state.reverse) dy else -dy) / SCROLL_TRAVEL_PX
                // 时间基准限速: 短促猛滑/高帧率/fling 都跑不出一闪而过
                val dt = limiter.cap(rawDt)
                if (dt != 0f) {
                    state.dispersing = dt > 0f
                    scope.launch { state.t.snapTo((state.t.value + dt).coerceIn(0f, 1f)) }
                }
                return Offset.Zero
            }
        }
    }
    this.nestedScroll(connection)
}

/**
 * 滚动停止后的慢速收尾（纯方向判定哲学，用户定案）：
 * 只看最后一次滑动方向——正向：浏览→慢速散尽、回顶→慢速聚拢；
 * 反向（分类/搜索）：浏览→慢速聚拢、回顶→慢速散尽。
 */
@Composable
fun ParticlePanelSettle(
    state: ParticlePanelState,
    scrollInProgress: Boolean,
    /** v5.4.22: 暂停自动收尾——调用方另有强制定位(如搜索空结果页强制显示搜索框)时传 true */
    paused: Boolean = false,
    /** v5.4.37: 丝滑模式——临界阻尼弹簧收尾，速度曲线没有硬拐点 */
    silky: Boolean = false,
) {
    LaunchedEffect(scrollInProgress, paused) {
        if (paused) return@LaunchedEffect
        // v5.4.41 分类页：相变完全由内部一次性动画负责，收尾不再依据 lastDirection
        // 反转/回弹。等这次滚动（含 fling / overscroll 弹簧）彻底结束后才解锁，
        // 让下一次新的滑动可以再次触发。
        if (silky && state.reverse) {
            if (!scrollInProgress) {
                delay(80)
                // 若相变动画还在播，等它完整播完再解锁；期间即使已松手/开始新拖动，
                // oneShotRunning 也会挡住新的触发，保证动画绝不被截断。
                while (state.oneShotRunning) delay(16)
                delay(40)
                state.gestureLocked = false
                state.gestureAccum = 0f
                state.gestureDir = 0f
            }
            return@LaunchedEffect
        }
        if (scrollInProgress) return@LaunchedEffect
        val dir = state.lastDirection
        if (dir == 0f) return@LaunchedEffect // 尚无手势，保持当前状态
        // 回顶(dir>0): 正向→聚拢(0), 反向→散尽(1); 浏览反之
        var target = when {
            dir > 0f -> if (state.reverse) 1f else 0f
            else -> if (state.reverse) 0f else 1f
        }
        // v5.4.40: 分类页短促滑动「苹果式」迟滞回弹——
        // 浏览(显示)只划了一小段、松手时进度还没越过中线（t>0.58），
        // 就柔和弹回隐藏，绝不因一次短促轻划就突然聚拢出面板；
        // 反过来面板已显示时，轻划回顶(t<0.42)也柔和回弹保持显示。
        if (silky && state.reverse) {
            val tNow = state.t.value
            if (target == 0f && tNow > 0.58f) {
                target = 1f
            } else if (target == 1f && tNow < 0.42f) {
                target = 0f
            }
        }
        if (state.t.value != target) {
            state.dispersing = target > state.t.value
            // 时长按剩余距离比例；easeInOut 从静止无缝起速、缓入缓出无急刹
            val dist = abs(target - state.t.value)
            if (silky) {
                // v5.4.40: 丝滑模式改用慢速缓入缓出（全程约 1.2s），
                // 旧版 spring(140) 全程只要 0.4s 左右，看起来像粒子瞬间没了面板突然出现
                state.t.animateTo(
                    target,
                    tween(
                        (560f + 620f * dist).toInt(),
                        easing = CubicBezierEasing(0.37f, 0f, 0.16f, 1f),
                    ),
                )
            } else {
                state.t.animateTo(
                    target,
                    tween(
                        (800f + 1300f * dist).toInt(),
                        easing = CubicBezierEasing(0.62f, 0f, 0.2f, 1f),
                    ),
                )
            }
        }
    }
}

/** 单粒子：原位、四散向量、弧线扰动、波次延迟、半径、颜色 */
private class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val sx: Float,
    val sy: Float,
    val delay: Float,
    val radius: Float,
    val color: Color,
    val phase: Float,
    val glow: Boolean,
    val glint: Boolean,
)

/** 粒子飞行窗口：delay∈[0,~0.58]，raw=(t-delay)/FLIGHT_WINDOW */
private const val FLIGHT_WINDOW = 0.42f
/** v5.4.37 丝滑模式：更长的飞行窗口 + 更小的错峰延迟 = 连续细密的流沙感 */
private const val FLIGHT_WINDOW_SILKY = 0.74f

/**
 * 粒子相变容器：内容成型度在 t<0.25 内完成淡入/淡出（graphicsLayer，
 * 仅重绘层）；粒子层状态读取全在绘制阶段（过渡逐帧仅重绘不重组）；
 * 完全散尽(t≥0.999)后内容退出组合——不挡触摸、零开销。
 *
 * 内容每帧反射官方 record-JVtK1S4（完整换血 drawContext 后以本 scope
 * 执行录制）录进 GPU GraphicsLayer——硬件位图/RenderNode 原生支持；
 * 反射失败降级软件 Picture（换血同款，海报未加载场景完整可用）。
 * 捕获与窗口合成/外层淡入淡出无关：反向面板首秀聚合途中
 * （内容 alpha=0）也能取到像素放粒子。
 */
@Composable
fun ParticleDisintegrateBox(
    state: ParticlePanelState,
    modifier: Modifier = Modifier,
    /** 四散偏置方向：false=向上为主（底部面板·榜单）true=向下为主（顶部面板·分类/搜索框） */
    scatterDown: Boolean = false,
    /** v5.4.37: 丝滑细腻模式（分类页筛选器） */
    silky: Boolean = false,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val dustColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    val accentColor = androidx.compose.material3.MaterialTheme.colorScheme.primary
    // v5.4.17: 粒子特效总开关(设置「粒子特效」)——关=零捕获零粒子层,
    // 面板内容淡入淡出保留(t 驱动的显隐行为不变)。单点接开关,
    // 榜单/分类/搜索三处调用方自动继承, 不逐页传参
    val fxOn by com.zysher.ztv.ZtvPrefs.particleFxFlow.collectAsState()
    // GPU 录制层: 反射官方 record-JVtK1S4 换血录进这里(硬件位图/RenderNode 原生支持)
    val graphicsLayer = rememberGraphicsLayer()
    // 软件兜底: 海报未加载(无 GPU 内容)时完整可用——用户实测榜单首秀即此路径
    val picture = remember { Picture() }
    // 诊断: 录制块运行计数(捕获时读——0=录制块从未跑过)
    val recCount = remember { intArrayOf(0) }
    // v5.4.35: 录制节流时间戳(ms)——静止/过渡期间不再每帧反射录 GPU 层
    val lastRecordMs = remember { longArrayOf(0L) }
    // 反射缓存: record-JVtK1S4 解析一次; null=解析失败(R8 改名等), 走软件兜底
    val gpuMethod = remember { arrayOfNulls<java.lang.reflect.Method>(1) }
    val gpuTried = remember { booleanArrayOf(false) }
    var particles by remember { mutableStateOf<List<Particle>?>(null) }
    var windowBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }

    // 预捕获时机信号：成型(t=0)刷新粒子颜色；内容组合中随时可截
    val atZero by remember { derivedStateOf { state.t.value <= 0.0001f } }
    // 内容仅在未散尽时组合（边界由 derivedStateOf 收敛，过渡中不逐帧重组）
    val showContent by remember { derivedStateOf { state.t.value < 0.999f } }
    val revealShiftPx = with(density) { 8.dp.toPx() }

    Box(
        modifier
            .onGloballyPositioned { windowBounds = it.boundsInWindow() },
    ) {
        if (showContent) {
            Box(
                Modifier.graphicsLayer {
                    // 成型度：正向面板仍 t<0.25 内快速淡出。
                    // v5.4.40 分类反向丝滑面板：内容只在粒子几乎聚拢的最后 42% 才渐显，
                    // 并带 8dp 轻微下落 + 0.985→1 的柔和缩放——粒子不会先消失，
                    // 面板也不是突然弹出来，收尾像 iOS 一样自然。
                    if (state.reverse && silky) {
                        val x = ((0.42f - state.t.value) / 0.42f).coerceIn(0f, 1f)
                        val eased = x * x * (3f - 2f * x)
                        alpha = eased
                        translationY = -(1f - eased) * revealShiftPx
                        val sc = 0.985f + 0.015f * eased
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    } else {
                        val a = if (state.reverse) {
                            val x = (1f - state.t.value).coerceIn(0f, 1f)
                            x * x * (3f - 2f * x)
                        } else {
                            (1f - state.t.value / 0.25f).coerceIn(0f, 1f)
                        }
                        alpha = a
                    }
                },
            ) {
                // 内容每帧录进 GPU 图层——粒子捕获的像素源(海报硬件位图原生支持)
                Box(
                    Modifier.drawWithCache {
                        onDrawWithContent {
                            // 开关关: 直接上屏, 零反射录制零 GPU 开销
                            if (!fxOn) {
                                drawContent()
                                return@onDrawWithContent
                            }
                            // v5.4.35 性能: 只在首次捕获 / 面板完全成型(t≈0)时低频刷新录制;
                            // 相变飞行与静止期间不重复录 GPU 层——旧版每帧反射录制整块面板,
                            // 正是榜单/分类页掉帧与发热的主因。绘制本身始终正常上屏。
                            val nowMs = android.os.SystemClock.uptimeMillis()
                            val shouldRecord = lastRecordMs[0] == 0L ||
                                (state.t.value <= 0.002f && nowMs - lastRecordMs[0] >= 700L)
                            if (!shouldRecord) {
                                drawContent()
                                return@onDrawWithContent
                            }
                            lastRecordMs[0] = nowMs
                            recCount[0]++
                            // ── 主路径: 反射官方 record-JVtK1S4(完整换血配方)录进 GPU 层 ──
                            // LayoutNodeDrawScope.record$lambda 实锤: 换 drawContext 五字段后
                            // 以本 scope 执行 block → drawContent 画进录制目标。
                            // Kotlin internal 不可直调 → 反射; 字节码 public 免 setAccessible;
                            // R8 勿改名(proguard-rules.pro 有 keep)。
                            var m = gpuMethod[0]
                            if (m == null && !gpuTried[0]) {
                                gpuTried[0] = true
                                m = runCatching {
                                    this::class.java.getMethod(
                                        "record-JVtK1S4",
                                        GraphicsLayer::class.java,
                                        Long::class.javaPrimitiveType!!,
                                        Function1::class.java,
                                    )
                                }.getOrNull()
                                gpuMethod[0] = m
                            }
                            var gpuOk = false
                            if (m != null) {
                                gpuOk = runCatching {
                                    // 换血后 block 以本 scope 执行——只需调 drawContent
                                    val block: (DrawScope) -> Unit = { drawContent() }
                                    // record-JVtK1S4 的 long 参数是 IntSize 位打包(反汇编
                                    // IntSize.getWidth-impl 实锤: width=int 高 32 位,
                                    // height=int 低 32 位)——不是 Size 的 float 位模式!
                                    // 传 Size packed 会让图层尺寸变成 floatBits(1440f)≈
                                    // 11.5 亿像素, createBitmap 分配失败静默返回 null → NPE
                                    val packedSize =
                                        (size.width.toInt().toLong() shl 32) or
                                            (size.height.toInt().toLong() and 0xFFFFFFFFL)
                                    m.invoke(this, graphicsLayer, packedSize, block)
                                    true
                                }.getOrElse {
                                    android.util.Log.w("ZTVP", "gpu record fail: $it")
                                    gpuMethod[0] = null // 本回合禁用, 下帧起走软件兜底
                                    false
                                }
                            }
                            if (gpuOk) {
                                drawContent() // 屏幕正常上屏(图层只做捕获源)
                            } else {
                                // ── 兜底: 软件 Picture(第四版换血配方, 免反射) ──
                                val w = size.width.toInt().coerceAtLeast(1)
                                val h = size.height.toInt().coerceAtLeast(1)
                                val recCanvas = picture.beginRecording(w, h)
                                val dc = drawContext
                                val oldCanvas = dc.canvas
                                val oldSize = dc.size
                                val picCanvas = androidx.compose.ui.graphics.Canvas(recCanvas)
                                picCanvas.save()
                                dc.canvas = picCanvas
                                dc.size = size
                                try {
                                    drawContent()
                                } finally {
                                    picCanvas.restore()
                                    dc.canvas = oldCanvas
                                    dc.size = oldSize
                                    picture.endRecording()
                                }
                                drawContent()
                            }
                        }
                    },
                ) {
                    content()
                }
            }
        }
        // 粒子层：状态读取全部在绘制阶段——过渡逐帧仅重绘，不重组
        val ps = particles
        if (fxOn && ps != null) {
            Canvas(Modifier.matchParentSize()) {
                val t = state.t.value
                if (t <= 0.0005f || t >= 0.9995f) return@Canvas
                val disperse = state.dispersing
                if (silky) {
                    // ── v5.4.37 丝滑模式：连续流沙 ──
                    // 1) smootherstep 双端二阶零速度，启停都没有折角
                    // 2) 正弦钟形透明度包络：出现与消散都从 0 渐起渐落，像微尘被光轻轻托起
                    // 3) 窄锥角 + 小位移 + 相干波纹，不再像炸开的碎纸片
                    for (p in ps) {
                        val raw = ((t - p.delay) / FLIGHT_WINDOW_SILKY).coerceIn(0f, 1f)
                        if (raw <= 0.0005f || raw >= 0.9995f) continue
                        val bell = sin(raw * 3.1415927f)
                        if (bell <= 0.01f) continue
                        val e = raw * raw * raw * (raw * (raw * 6f - 15f) + 10f)
                        val arc = bell
                        val center = Offset(
                            p.x + p.vx * e + p.sx * arc,
                            p.y + p.vy * e + p.sy * arc,
                        )
                        val twinkle = 0.90f + 0.10f * sin(raw * 5.2f + p.phase)
                        // 微尘柔和但清晰可见，随整段 1.1s 过渡缓慢聚拢/散开
                        val alpha = (bell * (0.50f + 0.46f * bell) * twinkle).coerceIn(0f, 1f)
                        if (alpha <= 0.012f) continue
                        val radius = p.radius * (0.62f + 0.56f * bell)
                        if (p.glow) {
                            drawCircle(
                                color = p.color.copy(alpha = alpha * 0.07f),
                                radius = radius * 2.2f,
                                center = center,
                            )
                        }
                        drawCircle(
                            color = p.color.copy(alpha = alpha),
                            radius = radius,
                            center = center,
                        )
                        if (p.glint && alpha > 0.2f) {
                            drawCircle(
                                color = Color.White.copy(alpha = alpha * 0.32f),
                                radius = radius * 0.34f,
                                center = Offset(center.x - radius * 0.2f, center.y - radius * 0.2f),
                            )
                        }
                    }
                    return@Canvas
                }
                for (p in ps) {
                    // raw: 粒子飞行进度 0=原位 1=四散位；波次错峰
                    val raw = ((t - p.delay) / FLIGHT_WINDOW).coerceIn(0f, 1f)
                    if (raw <= 0f) continue
                    // 散开: 淡出延后(先飞后散)更耐看; 聚合: 途中渐显、到位即融入
                    val baseAlpha = if (disperse) {
                        1f - raw * sqrt(raw)
                    } else {
                        min(1f, (1f - raw) * 3f) * min(1f, raw * 6f)
                    }
                    if (baseAlpha <= 0.015f) continue
                    // 小心思(v5.4.35): 聚拢时加轻微闪烁，像玻璃尘被光唤醒
                    val twinkle = if (disperse) 1f
                    else 0.80f + 0.20f * sin(raw * 7f + p.phase)
                    val alpha = (baseAlpha * twinkle).coerceIn(0f, 1f)
                    if (alpha <= 0.015f) continue
                    // smoothstep 双端零速度——起飞轻、入位轻，中段加速飘移
                    val e = raw * raw * (3f - 2f * raw)
                    // 主弧线 + 细微二次卷曲：轨迹更自然，不呆板
                    val arc = sin(raw * 3.1415927f) +
                        0.28f * sin(raw * 6.2831853f + p.phase * 0.35f)
                    val center = Offset(
                        p.x + p.vx * e + p.sx * arc,
                        p.y + p.vy * e + p.sy * arc,
                    )
                    val radius = p.radius * (1f - 0.28f * raw)
                    // 少量粒子带柔和光晕，叠出通透的玻璃微尘层次(不增加主体粒子数)
                    if (p.glow) {
                        val glowAlpha = alpha * (if (disperse) 0.12f else 0.22f) *
                            (0.78f + 0.22f * sin(raw * 5f + p.phase))
                        if (glowAlpha > 0.012f) {
                            drawCircle(
                                color = p.color.copy(alpha = glowAlpha),
                                radius = radius * 2.5f,
                                center = center,
                            )
                        }
                    }
                    drawCircle(
                        color = p.color.copy(alpha = alpha),
                        radius = radius,
                        center = center,
                    )
                    // 更细的高光核心：少量颗粒顶部点白，像反光碎屑
                    if (p.glint && alpha > 0.25f) {
                        drawCircle(
                            color = Color.White.copy(alpha = alpha * 0.36f),
                            radius = radius * 0.32f,
                            center = Offset(center.x - radius * 0.18f, center.y - radius * 0.18f),
                        )
                    }
                }
            }
        }
    }

    // 捕获：无粒子→内容一组合就截（首秀聚合粒子就位）；
    // 已有粒子→仅在 t=0 成型时刷新保颜色新鲜
    LaunchedEffect(showContent, atZero, windowBounds) {
        if (!fxOn) return@LaunchedEffect // 开关关: 不捕获不生成粒子
        if (!showContent) return@LaunchedEffect
        val bounds = windowBounds ?: return@LaunchedEffect
        // 崩溃修复(v5.4.14 实锤): 榜单 chips 来自异步数据, 数据未到时
        // LazyRow 0 项、GlassPanel 只剩 12dp*2 内边距≈24dp 高——
        // 内容没长成不截(圆角半径钳制另兜底); 数据到了 bounds 变化自动重截
        val minCapturePx = with(density) { 36.dp.toPx() }
        if (bounds.width < minCapturePx || bounds.height < minCapturePx) return@LaunchedEffect
        if (particles != null && !atZero) return@LaunchedEffect
        // 分类页"偶尔只渐隐没粒子"根治: 内容刚组合/刚布局时可能还没画过
        // ——空抓重试(最多 5 帧)而不是放弃; 放弃=本回合永远没粒子
        var tries = 0
        while (tries < 5) {
            lastRecordMs[0] = 0L // 强制下一帧重新录制最新内容
            withFrameNanos { } // 等一帧确保内容已录进图层
            val w = bounds.width.toInt().coerceAtLeast(1)
            val h = bounds.height.toInt().coerceAtLeast(1)
            // ── 主路径: GPU 读出(toImageBitmap 挂起读 GPU → copy 成软件 ARGB_8888 采样) ──
            val bmp = runCatching {
                graphicsLayer.toImageBitmap().asAndroidBitmap()
                    .copy(Bitmap.Config.ARGB_8888, false)
            }.getOrElse {
                android.util.Log.w("ZTVP", "gpu readout fail: $it")
                null
            } ?: runCatching {
                // ── 兜底: 软件 Picture 栅格化(海报未加载场景) ──
                // drawPicture 异常可见化(之前被吞, 分不清空图还是炸)
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                    try {
                        android.graphics.Canvas(it).drawPicture(picture)
                    } catch (t: Throwable) {
                        android.util.Log.w(
                            "ZTVP",
                            "sw playback fail: ${t.javaClass.simpleName}: ${t.message}",
                        )
                        throw t
                    }
                }
            }.getOrNull()
            if (bmp != null) {
                if (bmp.width >= 4 && bmp.height >= 4) {
                    val ps = runCatching {
                        buildParticles(
                            bmp = bmp,
                            spacingPx = with(density) {
                                (if (silky) 3.4f else 4.6f).dp.toPx()
                            },
                            radiusPx = with(density) {
                                (if (silky) 1.05f else 1.55f).dp.toPx()
                            },
                            cornerPx = with(density) { 24.dp.toPx() },
                            scatterDown = scatterDown,
                            silky = silky,
                            dustColor = dustColor,
                            accentColor = accentColor,
                        )
                    }.getOrNull()
                    if (!ps.isNullOrEmpty()) {
                        android.util.Log.d(
                            "ZTVP",
                            "capture ok ${bmp.width}x${bmp.height} particles=${ps.size} tries=$tries",
                        )
                        particles = ps
                        break
                    }
                }
            }
            tries++
        }
        if (tries >= 5) {
            android.util.Log.w(
                "ZTVP",
                "capture empty after 5 tries bounds=${bounds.width}x${bounds.height} " +
                    "pic=${picture.width}x${picture.height}",
            )
        }
    }
}

/** 空间块噪声(确定性哈希, v5.4.16)：相邻粒子共享相位——成团起飞有机不齐步，块间错峰 */
private fun spatialNoise(nx: Float, ny: Float): Float {
    val cx = (nx * 8f).toInt()
    val cy = (ny * 4f).toInt()
    var h = cx * 0x27d4eb2d xor (cy * 0x165667b1)
    h = h xor (h ushr 15)
    h *= 0x2545f491
    h = h xor (h ushr 13)
    return (h and 0x7fffffff).toFloat() / 2147483647f
}

/**
 * 按细网格把 Picture 位图碎成微尘（~600+ 粒，5dp 网格）：
 * - 取样中心像素颜色（录制=面板自身绘制，玻璃半透明原样保留）
 * - 近透明像素 + 圆角矩形剪影之外（cornerPx 圆角）双剔除——粒子云即面板轮廓
 *   （Picture 位图自带透明通道，PixelCopy 窗口合成像素时代没有）
 * - 四散向量：向上为主的半球随机；弧线扰动=垂直方向 sin 摆幅
 * - 波次延迟：弱横扫 + 空间块噪声（成团错峰）+ 独立抖动
 */
private fun buildParticles(
    bmp: Bitmap,
    spacingPx: Float,
    radiusPx: Float,
    cornerPx: Float,
    scatterDown: Boolean,
    silky: Boolean = false,
    dustColor: Color = Color.White,
    accentColor: Color = Color.White,
): List<Particle> {
    val w = bmp.width.toFloat()
    val h = bmp.height.toFloat()
    if (w < 2f || h < 2f) return emptyList()
    // v5.4.35: 自适应采样密度——面板越大网格越疏，主体粒子稳定控制在 ~500 以内
    // (旧版固定 5dp 网格在宽面板上会生成 700-900+ 粒，逐帧 Canvas 绘制偏重)
    val spacing = maxOf(spacingPx, sqrt(w * h / (if (silky) 780f else 520f)))
    val baseRadius = if (silky) {
        radiusPx.coerceAtMost(spacing * 0.30f)
    } else {
        radiusPx.coerceAtMost(spacing * 0.34f)
    }
    val rnd = Random(if (silky) 20261237 else 20261214)
    val dustLum = 0.2126f * dustColor.red + 0.7152f * dustColor.green + 0.0722f * dustColor.blue
    // 四散偏置: 底部面板向上散(入内容区), 顶部面板向下散(入内容区)
    val bias = if (scatterDown) 1.5708f else -1.5708f
    val list = ArrayList<Particle>()
    val row = IntArray(bmp.width)
    var y = spacing / 2f
    while (y < h) {
        val py = y.toInt().coerceAtMost(bmp.height - 1)
        // 整行一次取出，避免逐点 getPixel 的高频 JNI 开销
        bmp.getPixels(row, 0, bmp.width, 0, py, bmp.width, 1)
        var x = spacing / 2f
        while (x < w) {
            val px = x.toInt().coerceAtMost(bmp.width - 1)
            val c = row[px]
            // 透明剔除(图层快照自带 alpha 通道)+圆角剪影外剔除——粒子云即面板轮廓
            if ((c ushr 24) >= 26 && !outsideRoundedRect(x, y, w, h, cornerPx)) {
                val idx = list.size
                if (silky) {
                    // 丝滑模式：窄锥角 + 短位移 + 低幅相干侧摆；延迟按高度柔和渐变
                    val theta = (rnd.nextFloat() * 2f - 1f) * 0.72f + bias
                    val dist = spacing * (3.4f + rnd.nextFloat() * 4.6f)
                    val vx = cos(theta) * dist
                    val vy = sin(theta) * dist
                    val sway = dist * 0.16f * (0.4f + rnd.nextFloat() * 0.6f)
                    val sx = -vy / dist * sway
                    val sy = vx / dist * sway
                    val sampled = Color(c)
                    val lum = 0.2126f * sampled.red + 0.7152f * sampled.green +
                        0.0722f * sampled.blue
                    val pick = when {
                        idx % 9 == 0 -> accentColor.copy(alpha = 1f)
                        abs(lum - dustLum) > 0.18f -> sampled.copy(alpha = 1f)
                        else -> dustColor.copy(alpha = 1f)
                    }
                    list += Particle(
                        x = x,
                        y = y,
                        vx = vx,
                        vy = vy,
                        sx = sx,
                        sy = sy,
                        delay = 0.02f + 0.20f * (y / h) +
                            0.06f * spatialNoise(x / w, y / h) + 0.03f * rnd.nextFloat(),
                        radius = baseRadius * (0.78f + rnd.nextFloat() * 0.46f),
                        color = pick,
                        phase = rnd.nextFloat() * 6.2831853f,
                        glow = idx % 11 == 0,
                        glint = idx % 5 == 0,
                    )
                } else {
                    val theta = (rnd.nextFloat() * 2f - 1f) * 1.7f + bias // 偏置方向 ±97°
                    val dist = spacing * (7.5f + rnd.nextFloat() * 12.5f)
                    val vx = cos(theta) * dist
                    val vy = sin(theta) * dist
                    // 弧线扰动：单位垂直向量 × 随机摆幅（0~35% 飞行距离）
                    val sway = dist * 0.35f * rnd.nextFloat()
                    val sx = -vy / dist * sway
                    val sy = vx / dist * sway
                    list += Particle(
                        x = x,
                        y = y,
                        vx = vx,
                        vy = vy,
                        sx = sx,
                        sy = sy,
                        // 波次：弱横扫 + 空间块噪声(相邻粒子成团错峰) + 纵向微差 + 独立抖动
                        delay = 0.13f * (x / w) + 0.31f * spatialNoise(x / w, y / h) +
                            0.04f * (y / h) + 0.08f * rnd.nextFloat(),
                        radius = baseRadius * (0.62f + rnd.nextFloat() * 0.56f),
                        color = Color(c),
                        phase = rnd.nextFloat() * 6.2831853f,
                        glow = idx % 6 == 0,
                        glint = idx % 4 == 0,
                    )
                }
            }
            x += spacing
        }
        y += spacing
    }
    return list
}

/** 点是否在圆角矩形之外（SDF：夹取到圆角区再比半径） */
private fun outsideRoundedRect(x: Float, y: Float, w: Float, h: Float, r: Float): Boolean {
    if (w <= 0f || h <= 0f) return true
    // 崩溃修复: 圆角半径钳到半边长以内——r>min(w,h)/2 时 coerceIn(r, size-r)
    // 是空区间必崩(v5.4.14 实锤: 内容未加载的 24dp 矮面板比 24dp 圆角还矮)。
    // 半径超限退化为胶囊/矩形轮廓, 数学上就是圆角约束的正确松弛
    val rr = r.coerceAtMost(min(w, h) / 2f)
    val cx = x.coerceIn(rr, w - rr)
    val cy = y.coerceIn(rr, h - rr)
    val dx = x - cx
    val dy = y - cy
    return dx * dx + dy * dy > rr * rr
}
