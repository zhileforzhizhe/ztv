package com.zysher.ztv.ui.fx

/*
 * 扭曲波过渡（dsh-go / Libraries.dev「Distortion waves」移植，0.7.5）。
 *
 * 原作：Libraries.dev "Distortion waves"，作者 Jakub Antalik
 *      (https://github.com/Jakubantalik/Libraries.dev)，MIT License。
 *      经 dsh-go (github.com/ccch1mneyyy/dsh-Go) 移植到移动端，本项目再移植到
 *      Jetpack Compose + AGSL。原理与参数推导见 docs/wave-transition.md。
 *
 * 结构（对应原作五件套）：
 *   WaveStyle     —— 样式参数（distortion_wave_style.dart，时长按本项目压缩）
 *   waveFront()   —— 波前几何：进度的纯函数（wave_front.dart，vertical 型）
 *   WAVE_SHADER_SRC —— AGSL 单 pass：距离场+透镜+色散+色带+边缘衣+发丝线
 *                    （field/lens/band 三个 shader 合并；ring/hold/lump 简化掉）
 *   WaveParticle  —— 星屑粒子（wave_front.dart WaveParticle，CPU 算位置画圆点）
 *   WavePalette   —— 主题色调色板（fromScheme：HSL→OKLab，7 色+前后色边）
 *
 * 用法：设置页「应用信息」入口触发 enter()（截屏→push Route.About→波从
 * 屏幕底部横条出发向上扫过全屏揭开详情页，dsh-go waveDefaultSource 同款
 * 波源）；详情页返回触发 exit()（截详情屏→pop→波从屏幕顶部向下扫，详情
 * 页被收走露出设置页）。两向共用「旧屏快照浮在新屏之上被波扫掉」的路径，
 * 只是快照内容与波源位置不同——与 dsh-go 的 push/pop 同构。
 *
 * v5.0.4 退场对齐 dsh-go 路由节奏：reverseTransitionDuration =
 * duration/returnSpeed(1.45) ≈ 2.4966s，_RouteProgress 反向
 * value = from·(1-easing(clamp((start-t)/start))) 叠加主缓动。本实现
 * 几何与 dsh-go 互为镜像（dsh-go 波前收回 ↔ 本实现波前展开），按
 * WaveEasing.inverse 反解出等价前沿动态（公式见 Overlay 退场分支）。
 *
 * 快照用 PixelCopy（API 26+），波本体用 RuntimeShader+AGSL（API 33+），
 * 低版本/着色器编译失败自动降级为快照整层淡出。
 */

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// ════════════════════════ 样式参数（长度=逻辑像素，时间=秒） ════════════════════════
// dsh-go DistortionWaveStyle.vertical 原值 + 调用点 copyWith(aberration: 0.35)。
// 0.7.5 曾压缩到 2.15s（高频切换节奏），用户要求与 dsh-go 一模一样的速度，
// 0.7.6 全部恢复原值——duration 按 dsh-go 公式推导 = 3.62s。

object WaveStyle {
    const val anticipation = 0.50f    // 发射前引力聚拢
    const val travel = 2.28f          // 波前扫屏
    const val launchGap = 0f
    const val linger = -0.35f         // 擦边缘的后发波延迟
    const val rimFade = 3.03f         // 后发波扫完边缘用时
    const val pull = 24f              // 引力位移峰值
    const val inhale = 56f            // 发射前半径回吸
    const val gatherGlow = 0.33f
    const val gatherDots = 1f
    const val amplitude = 34f         // 波峰位移
    const val lensWidth = 150f        // 透镜宽度
    const val aberration = 0.35f      // 色散（dsh-go 调用点 copyWith 值；原作 0.78）
    const val swell = 22f
    const val blur = 18f
    const val blurAhead = 90f
    const val blurBehind = 240f
    const val lead = 130f             // 前色边宽
    const val tail = 300f             // 后色边宽
    const val strength = 0.92f        // 色带强度
    const val rimWidth = 14f          // 边缘色衣宽
    const val rimSoftness = 343f
    const val rimStrength = 0.82f
    // 0.7.7：屏幕圆角归零——dsh-go 的 62 是按开发者手机屏幕圆角调的，本机
    // 圆角没那么大，shader 里画圆角=在屏幕上叠出虚假圆角。归零后揭开边缘
    // 为直角，四角轮廓完全跟随硬件真实圆角。
    const val cornerRadius = 0f
    const val hairlineWidth = 1.5f
    const val hairlineOpacity = 0.9f
    const val hairlineWhite = 0.95f
    const val hairlineLinger = 0.47f
    const val hairlineFade = 3.0f
    const val particleCount = 64
    const val particleSize = 1.8f
    const val particleReach = 150f
    const val particleFlight = 30f
    const val particleGap = 24f
    const val particleLife = 2.19f
    const val particleSpread = 1f

    /** dsh-go duration 公式：整个过程秒数（鼓包停、边缘清、粒子灭）。= 0.5 + 3.12 = 3.62s */
    val duration: Float = anticipation + maxOf(
        travel * 0.6f,
        linger + rimFade,
        linger + hairlineLinger + hairlineFade,
        particleLife,
    )

    /**
     * 退场加速比：reverseTransitionDuration = duration/returnSpeed。
     * v5.2.0: 1.45→1.0（原 2.50s 退场比 3.62s 进场快 45%，且曲线
     * 「静止→加速扫屏」——用户反馈退出去"突然变快、不柔和、比进来怪"）。
     * 改 1.0 后退场与进场同长同节奏，观感一致。
     */
    const val returnSpeed = 1.0f

    val easing = WaveEasing(0.22f, 1f, 0.36f, 1f)   // 主缓动（扫屏）
    val rimEasing = WaveEasing(0.42f, 0f, 0.58f, 1f) // 后发波缓动
}

 const val COVER_ZONE = 60f        // 波前后新旧屏交叉淡化半宽
private const val ARC_SQUASH = 1.4f        // 弧形 x 轴压缩（胶囊→弧展开上限）
private const val OVERSHOOT = 100f
private const val RELEASE = 0.22f          // 发射后引力松手用时
private const val GATHERED_GLOW_CAP = 0.5f
private const val MAX_TILT = 0.45f

/** cubic-bezier 缓动（对 x 分量二分求参，dsh-go DistortionWaveEasing 同款）。 */
 class WaveEasing(private val x1: Float, private val y1: Float, private val x2: Float, private val y2: Float) {
    operator fun invoke(x: Float): Float {
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        var low = 0f
        var high = 1f
        repeat(24) {
            val s = (low + high) / 2f
            if (component(s, x1, x2) < x) low = s else high = s
        }
        val s = (low + high) / 2f
        return component(s, y1, y2)
    }

    private fun component(t: Float, c1: Float, c2: Float): Float {
        val u = 1f - t
        return 3f * u * u * t * c1 + 3f * u * t * t * c2 + t * t * t
    }

    /** 反函数：给定 y 二分求 x（v5.0.4 退场曲线反解波前位置用，曲线单调递增）。 */
    fun inverse(y: Float): Float {
        if (y <= 0f) return 0f
        if (y >= 1f) return 1f
        var low = 0f
        var high = 1f
        repeat(24) {
            val s = (low + high) / 2f
            if (invoke(s) < y) low = s else high = s
        }
        return (low + high) / 2f
    }
}

 fun smooth(a: Float, b: Float, x: Float): Float {
    val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

// ════════════════════════ 波前几何（wave_front.dart 直译，vertical 型） ════════════════════════

 class WaveFront(
    val origin: Offset,
    val spine: Float,
    val radius: Float,
    val moved: Float,
    val squash: Float,
    val time: Float,
    val energy: Float,
    val swell: Float,
    val gravity: Float,
    val glow: Float,
    val clearRadius: Float,
    val hairClearRadius: Float,
    val rim: Float,
    val sparkle: Float,
    val flying: Float,
    val launched: Boolean,
)

/**
 * 波前在哪——[progress] 的纯函数（可倒放/冻结）。
 * 源恒为入口按钮中心（focus=null→无倾角，tilt 恒 0，着色器据此省去旋转）。
 */
 fun waveFront(progress: Float, source: RectF, size: Size, style: WaveStyle = WaveStyle): WaveFront {
    val t = progress.coerceIn(0f, 1f) * style.duration
    val sinceLaunch = t - style.anticipation
    val gathered = smooth(0f, max(style.anticipation, 0.001f), t)
    val x = (sinceLaunch / style.travel).coerceIn(0f, 1f)
    val moved = style.easing(x)

    val startRadius = min(source.width(), source.height()) / 2f
    val length = source.width()
    val startSpine = max(0f, length / 2f - startRadius)
    val centre = Offset(source.centerX(), source.centerY())
    val opening = smooth(0f, 0.45f, moved)

    // 波前离屏最远角多远（squash 把 x 轴压窄后波更弯，等效提前越角）
    var reach = 0f
    for (c in arrayOf(
        Offset.Zero, Offset(size.width, 0f),
        Offset(0f, size.height), Offset(size.width, size.height),
    )) {
        reach = max(reach, hypot((c.x - centre.x) * ARC_SQUASH, c.y - centre.y))
    }
    val crossed = reach + (style.swell + COVER_ZONE) * ARC_SQUASH
    val settling = 1f - smooth(0.2f, 0.55f, x)

    val launchRadius = startRadius + max(style.launchGap, 0f)
    val radius = if (sinceLaunch < 0f) {
        launchRadius + style.inhale * (1f - gathered)
    } else {
        launchRadius + (crossed + OVERSHOOT - launchRadius) * moved
    }
    val gatheredGlow = min(GATHERED_GLOW_CAP * max(style.gatherGlow, 0f), 1f)
    val clearStart = startRadius - style.rimSoftness
    val clearEnd = reach + (style.rimSoftness + style.swell) * ARC_SQUASH

    return WaveFront(
        origin = centre,
        spine = startSpine * (1f - opening),
        radius = radius,
        moved = moved,
        squash = 1f + (ARC_SQUASH - 1f) * smooth(0f, 0.5f, moved),
        time = t,
        energy = smooth(0f, 0.05f, x) * settling,
        swell = style.swell * smooth(0f, 0.3f, moved),
        gravity = style.pull * gathered * (1f - smooth(0f, RELEASE, sinceLaunch)),
        glow = if (sinceLaunch < 0f) {
            gatheredGlow * gathered
        } else {
            (gatheredGlow + (1f - gatheredGlow) * smooth(0f, 0.07f, x)) * settling
        },
        clearRadius = clearStart + (clearEnd - clearStart) *
            style.rimEasing((sinceLaunch - style.linger) / max(style.rimFade, 0.01f)),
        hairClearRadius = clearStart + (clearEnd - clearStart) *
            style.rimEasing((sinceLaunch - style.linger - style.hairlineLinger) / max(style.hairlineFade, 0.01f)),
        rim = style.rimStrength * smooth(0f, 0.1f, x) *
            (1f - smooth(0.9f, 1f, t / style.duration)),
        sparkle = smooth(0f, max(style.anticipation, 0.001f) * 0.35f, t),
        flying = max(sinceLaunch, 0f),
        launched = sinceLaunch > 0f,
    )
}

// ════════════════════════ 星屑粒子（wave_front.dart WaveParticle 直译） ════════════════════════

 class WaveParticle(index: Int, style: WaveStyle = WaveStyle) {
    private val i = (index + 1).toFloat()
    private fun scatter(step: Float) = (i * step) % 1f
    private val small = scatter(0.5497004779f)

    private val column = (scatter(0.7548776662f) * 2f - 1f) * 0.92f
    private val pace = 0.35f + 0.72f * sqrt(scatter(0.8191725134f))
    private val drift = 15f + 50f * scatter(0.6710436067f)
    private val sway = 3f + 11f * scatter(0.4142135624f)
    private val swayRate = 2.5f + 3.5f * scatter(0.7320508076f)
    private val twinkleRate = 8f + 12f * scatter(0.2360679775f)
    private val phase = scatter(0.6180339887f) * 2f * PI.toFloat()
    private val life = style.particleLife * (0.4f + 0.6f * scatter(0.6457513111f))
    /** 直径（逻辑像素） */
    val size = style.particleSize * (0.55f + 0.45f * small * small)
    private val brightness = 0.3f + 0.7f * scatter(0.6055512755f)
    private val hop = 0.16f + 0.14f * scatter(0.1231056256f)
    private val hopOffset = scatter(0.4721359550f)

    private val reach = style.particleReach
    private val flight = style.particleFlight
    private val gap = style.particleGap
    private val anticipation = style.anticipation
    private val gatherDots = style.gatherDots
    private val spread = style.particleSpread.coerceIn(0f, 1f)

    /**
     * 粒子位置。[upward]=true 进入波（源在屏底，粒子向上飞）；false 退出波
     * （源在屏顶，粒子向下飞）。
     */
    fun point(f: WaveFront, source: RectF, upward: Boolean): Offset =
        if (f.launched) outflow(f, source, upward) else inflow(f, source, upward)

    fun opacity(f: WaveFront): Float {
        val twinkle = 0.5f + 0.5f * sin(f.time * twinkleRate + phase)
        val glint = brightness * (0.7f + 0.3f * twinkle)
        if (!f.launched) {
            val hops = f.time / hop + hopOffset
            val along = hops - floor(hops)
            val hopping = smooth(0f, 0.25f, along) * (1f - smooth(0.55f, 1f, along))
            val ending = 1f - smooth(anticipation * 0.75f, anticipation, f.time)
            return f.sparkle * hopping * ending * glint * gatherDots
        }
        val burning = 1f - smooth(life * 0.55f, life, f.flying)
        return burning * glint
    }

    private fun hash(n: Float, salt: Float): Float {
        val v = sin(i * 12.9898f + n * 78.233f + salt * 37.719f) * 43758.5453f
        return v - floor(v)
    }

    private fun onSource(source: RectF, along: Float, out: Float, upward: Boolean): Offset =
        Offset(source.centerX() + along, source.centerY() + if (upward) -out else out)

    private fun inflow(f: WaveFront, source: RectF, upward: Boolean): Offset {
        val hops = f.time / hop + hopOffset
        val count = floor(hops)
        val along = hops - count
        val half = source.width() / 2f
        val face = source.height() / 2f
        val x = (hash(count, 1f) * 2f - 1f) * (half + 24f)
        val nearest = gap + flight
        val away = nearest + max(reach - nearest, 0f) * hash(count, 2f)
        val start = onSource(source, x, face + away, upward)
        val corner = min(source.width(), source.height()) / 2f
        val target = onSource(source, x.coerceIn(-half + corner, half - corner), face, upward)
        val dx = target.x - start.x
        val dy = target.y - start.y
        val len = max(hypot(dx, dy), 1f)
        val travelled = flight * along * along
        return Offset(start.x + dx / len * travelled, start.y + dy / len * travelled)
    }

    private fun outflow(f: WaveFront, source: RectF, upward: Boolean): Offset {
        val start = min(source.width(), source.height()) / 2f
        val widening = 1f + FAN * f.moved * pace * spread
        val swaying = sway * sin(swayRate * f.flying + phase) * min(f.flying / 0.25f, 1f)
        val x = column * source.width() / 2f * widening + swaying
        val height = (start + (f.radius - start) * pace * spread) *
            (1f - BOW * column * column) + drift * f.flying * spread
        // tilt 恒 0：波系坐标即屏幕坐标
        return Offset(f.origin.x + x, f.origin.y + if (upward) -height else height)
    }

    private companion object {
        const val FAN = 0.22f
        const val BOW = 0.3f
    }
}

// ════════════════════════ 调色板（fromScheme：主题色 HSL → OKLab） ════════════════════════

 class WavePalette(
    val lab: Array<FloatArray>,   // 7 色 OKLab [L, a, b]
    val ahead: FloatArray,
    val behind: FloatArray,
) {
    companion object {
        fun from(primary: Color, dark: Boolean): WavePalette {
            val (h, s0, _) = rgbToHsl(primary)
            val sat = (s0 * 0.62f).coerceIn(0.28f, 0.5f)
            val l = if (dark) 0.7f else 0.64f
            fun tone(shift: Float, sMul: Float, lightness: Float): Color = hslToRgb(
                ((h + shift) % 360f + 360f) % 360f,
                (sat * sMul).coerceIn(0f, 1f),
                lightness.coerceIn(0f, 1f),
            )
            val shifts = floatArrayOf(-30f, 14f, -8f, 32f, -18f, 6f, 24f)
            val sMuls = floatArrayOf(0.9f, 1f, 1.1f, 0.85f, 1f, 0.9f, 1.05f)
            val lights = floatArrayOf(
                l + 0.06f, l - 0.04f, l - 0.08f, l + 0.05f, l, l + 0.08f, l - 0.03f,
            )
            return WavePalette(
                lab = Array(7) { rgbToOklab(tone(shifts[it], sMuls[it], lights[it])) },
                ahead = rgbToOklab(tone(-22f, 0.8f, l + 0.12f)),
                behind = rgbToOklab(tone(20f, 1.05f, l - 0.12f)),
            )
        }
    }
}

private fun rgbToHsl(c: Color): FloatArray {
    val r = c.red
    val g = c.green
    val b = c.blue
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val l = (mx + mn) / 2f
    if (mx == mn) return floatArrayOf(0f, 0f, l)
    val d = mx - mn
    val s = if (l > 0.5f) d / (2f - mx - mn) else d / (mx + mn)
    val h = when (mx) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f))
        g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    } * 60f
    return floatArrayOf(h, s, l)
}

private fun hueToRgb(p: Float, q: Float, tIn: Float): Float {
    var t = tIn
    if (t < 0f) t += 1f
    if (t > 1f) t -= 1f
    return when {
        t < 1f / 6f -> p + (q - p) * 6f * t
        t < 1f / 2f -> q
        t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
        else -> p
    }
}

private fun hslToRgb(h: Float, s: Float, l: Float): Color {
    if (s == 0f) return Color(l, l, l)
    val q = if (l < 0.5f) l * (1 + s) else l + s - l * s
    val p = 2f * l - q
    val hr = h / 360f
    return Color(
        red = hueToRgb(p, q, hr + 1f / 3f),
        green = hueToRgb(p, q, hr),
        blue = hueToRgb(p, q, hr - 1f / 3f),
    )
}

/** sRGB → OKLab（band 着色器里混色用的色彩空间）。 */
private fun rgbToOklab(c: Color): FloatArray {
    fun lin(v: Float) = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    val lr = lin(c.red)
    val lg = lin(c.green)
    val lb = lin(c.blue)
    val l = (0.4122214708f * lr + 0.5363325363f * lg + 0.0514459929f * lb).pow(1f / 3f)
    val m = (0.2119034982f * lr + 0.6806995451f * lg + 0.1073969566f * lb).pow(1f / 3f)
    val s = (0.0883024619f * lr + 0.2817188376f * lg + 0.6299787005f * lb).pow(1f / 3f)
    return floatArrayOf(
        0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s,
        1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s,
        0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s,
    )
}

// ════════════════════════ AGSL 着色器（field + lens + band 合并单 pass） ════════════════════════
// 全程在逻辑像素空间计算（fragCoord×uInvK），采样快照时换回物理像素（×uK），
// 这样 dsh-go 的常量可原样照抄。简化项：ring/hold=0、tilt=0、边缘 lump 略去
// （恒定厚度+shimmer 呼吸）、三层递进模糊改为 5-tap 对角模糊。

private const val WAVE_SHADER_SRC = """
uniform float2 uSize;     // 逻辑尺寸
uniform float uK;         // 逻辑 → 物理
uniform float uInvK;      // 物理 → 逻辑
uniform float4 uFront;    // originX, originY, spine, radius
uniform float4 uShape;    // squash, time, swell, (tilt 恒 0)
uniform float4 uMotion;   // energy, gravity, glow, rim
uniform float4 uClear;    // clearRadius, hairClearRadius, cornerRadius, rimWidth
uniform float4 uLens;     // amplitude, lensWidth, aberration, blur
uniform float4 uBlurA;    // blurAhead, blurBehind
uniform float4 uBand;     // lead, tail, strength, rimSoftness
uniform float4 uHair;     // hairWidth, hairOpacity, hairWhite, coverZone
uniform float3 uP0; uniform float3 uP1; uniform float3 uP2; uniform float3 uP3;
uniform float3 uP4; uniform float3 uP5; uniform float3 uP6;
uniform float3 uAhead; uniform float3 uBehind;
uniform shader uSnapshot;

float smoothx(float a, float b, float x) {
    float t = clamp((x - a) / max(b - a, 1e-3), 0.0, 1.0);
    return t * t * (3.0 - 2.0 * t);
}

float3 paletteColor(float k) {
    if (k < 0.5) return uP0;
    if (k < 1.5) return uP1;
    if (k < 2.5) return uP2;
    if (k < 3.5) return uP3;
    if (k < 4.5) return uP4;
    if (k < 5.5) return uP5;
    return uP6;
}

float3 paletteAt(float u) {
    float x = fract(u) * 7.0;
    float i = min(floor(x), 6.0);
    float j = mod(i + 1.0, 7.0);
    float m = fract(x);
    m = m * m * (3.0 - 2.0 * m);
    return mix(paletteColor(i), paletteColor(j), m);
}

float3 oklabToSRGB(float3 c) {
    float l = c.x + 0.3963377774 * c.y + 0.2158037573 * c.z;
    float m = c.x - 0.1055613458 * c.y - 0.0638541728 * c.z;
    float s = c.x - 0.0894841775 * c.y - 1.2914855480 * c.z;
    l = l * l * l;
    m = m * m * m;
    s = s * s * s;
    float3 lin = clamp(float3(
        4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
        -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
    ), 0.0, 1.0);
    return mix(12.92 * lin, 1.055 * pow(lin, float3(1.0 / 2.4)) - 0.055,
        step(float3(0.0031308), lin));
}

float4 snapAt(float2 lp) {
    return uSnapshot.eval(clamp(lp, float2(0.5), uSize - 0.5) * uK);
}

// 中心+四角的 5-tap 模糊，半径 r（逻辑像素）
float4 snapBlur(float2 lp, float r) {
    if (r < 0.5) return snapAt(lp);
    float4 c = snapAt(lp);
    c += snapAt(lp + float2(r, r));
    c += snapAt(lp + float2(-r, r));
    c += snapAt(lp + float2(r, -r));
    c += snapAt(lp + float2(-r, -r));
    return c * 0.2;
}

vec4 main(float2 fragCoord) {
    float2 p = fragCoord * uInvK;                       // 逻辑像素
    float2 raw = p - uFront.xy;                         // tilt=0：波系坐标即屏幕坐标
    float spine = uFront.z;
    float radius = uFront.w;
    float squash = uShape.x;
    float time = uShape.y;
    float swell = uShape.z;
    float glow = uMotion.z;
    float rim = uMotion.w;
    float lead = uBand.x;
    float tail = uBand.y;
    float strength = uBand.z;
    float coverZone = uHair.w;

    // ---- 距离场（distortion_wave_field.glsl，vertical） ----
    float mx = raw.x * squash;
    float2 v = float2(max(abs(mx) - spine, 0.0), raw.y);
    float l = max(length(v), 1e-3);
    float2 grad = float2(v.x * sign(raw.x) * squash, v.y) / l;
    float g = max(length(grad), 1e-3);
    float2 n = grad / g;
    float s = mx * 0.0058;
    float bend = 0.62 * sin(s + time * 1.1) + 0.38 * sin(s * 2.1 - time * 1.5 + 1.7);
    float d = (l - radius) / g + swell * bend;

    // 波后远处且边缘衣已熄：直接透明
    if (d < -tail - coverZone && rim <= 0.0) return float4(0.0);

    // 快照透明度：波经过处交叉淡化（下方即新内容）
    float cover = smoothx(-coverZone, coverZone, d);

    // ---- 透镜（distortion_wave_lens.frag，仅旧屏一侧） ----
    float4 c = float4(0.0);
    if (cover > 0.001) {
        float energy = uMotion.x;
        float gravity = uMotion.y;
        float u = d / (uLens.y * (d > 0.0 ? 0.85 : 1.5));
        float lift = exp(-u * u);
        float r = max(length(raw), 1.0);
        float2 swollen = n * energy * uLens.x * lift;
        float2 inward = raw / r;
        float2 sp = p - swollen + inward * gravity * exp(-r / 900.0);
        float2 split = (swollen - inward * gravity * exp(-r / 240.0)) * uLens.z;
        float bScale = d > 0.0 ? uBlurA.x : uBlurA.y;
        float blurR = energy * uLens.w * exp(-d * d / (bScale * bScale));
        if (dot(split, split) < 0.0625) {
            c = snapBlur(sp, blurR);
        } else {
            float4 c0 = snapBlur(sp - split, blurR);
            float4 c1 = snapBlur(sp - split * 0.5, blurR);
            float4 c2 = snapBlur(sp, blurR);
            float4 c3 = snapBlur(sp + split * 0.5, blurR);
            float4 c4 = snapBlur(sp + split, blurR);
            float3 rgb = c0.rgb * float3(0.571, 0.0, 0.0)
                + c1.rgb * float3(0.343, 0.206, 0.0)
                + c2.rgb * float3(0.086, 0.588, 0.086)
                + c3.rgb * float3(0.0, 0.206, 0.343)
                + c4.rgb * float3(0.0, 0.0, 0.571);
            c = float4(rgb, (c0.a + c1.a + c2.a + c3.a + c4.a) * 0.2);
        }
    }

    // ---- 屏幕边缘（圆角矩形 SDF → inset/inside） ----
    float2 cc = p - uSize * 0.5;
    float cr = uClear.z;
    float2 dq = abs(cc) - (uSize * 0.5 - float2(cr));
    float edgeD = length(max(dq, float2(0.0))) + min(max(dq.x, dq.y), 0.0) - cr;
    float inset = max(-edgeD, 0.0);
    float inside = 1.0 - smoothstep(0.0, 0.75, edgeD);

    // ---- 色带（distortion_wave_band.frag） ----
    float along = raw.x * 0.0068;
    float lobes = 0.5 + 0.5 * sin(along * 1.3 + time * 1.4) * cos(along * 0.6 - time * 0.7 + 1.2);
    float bandA = 0.0;
    if (glow > 0.0 && d < lead) {
        if (d >= 0.0) {
            float k = 1.0 - d / lead;
            bandA = k * k * k * (k * (k * 6.0 - 15.0) + 10.0);
        } else {
            bandA = pow(1.0 - clamp(-d / (tail * mix(0.6, 1.3, lobes)), 0.0, 1.0), 2.3);
        }
        bandA *= glow * strength * mix(0.6, 1.0, exp(-inset / 140.0));
    }

    // ---- 边缘色衣 + 发丝线（简化：恒定厚度 + shimmer 呼吸） ----
    float rimA = 0.0;
    float hairA = 0.0;
    float shimmer = 0.5;
    if (rim > 0.0 && inside > 0.0 && inset < uClear.w * 2.2 + 1.0) {
        float reached = 1.0 - smoothx(-lead * 0.7, lead * 0.5, d);
        float hug = exp(-inset * inset / (uClear.w * uClear.w));
        float kept = smoothx(-uBand.w, uBand.w, d + (radius - uClear.x) / g);
        shimmer = 0.5 + 0.5 * sin(time * 3.4 - inset * 0.14);
        rimA = hug * reached * kept * rim * mix(1.0, 0.7 + 0.3 * shimmer, 0.6) * inside;
        if (uHair.x > 0.0) {
            float line = 1.0 - smoothstep(uHair.x * 0.5, uHair.x * 0.5 + 0.75, inset);
            float hairKept = smoothx(-uBand.w, uBand.w, d + (radius - uClear.y) / g);
            hairA = line * reached * hairKept * rim * uHair.y
                * mix(1.0, 0.55 + 0.45 * shimmer, 0.6) * inside;
        }
    }

    // ---- 调色（OKLab 混合 → sRGB） ----
    float flow = 0.62 + along * 0.2 + time * 0.13 + d * 0.0015
        + 0.05 * sin(raw.y * 0.009 + time);
    float3 lab = paletteAt(flow);
    lab = mix(lab, uAhead, 0.5 * exp(-((d - 30.0) / 50.0) * ((d - 30.0) / 50.0)));
    lab = mix(lab, uBehind, 0.5 * exp(-((d + 84.0) / 72.0) * ((d + 84.0) / 72.0)));
    lab.yz *= 1.22;
    lab = mix(lab, float3(0.99, 0.0, 0.0), 0.7 * exp(-((d + 8.0) / 26.0) * ((d + 8.0) / 26.0)));
    float around = atan(cc.y / uSize.y, cc.x / uSize.x);
    float3 rimLab = paletteAt(around / 6.2831853 + time * 0.27 + inset * 0.0012);
    rimLab.yz *= 1.1;
    lab = mix(lab, rimLab, rimA / (rimA + bandA + 1e-4));
    float3 bandRGB = oklabToSRGB(lab);
    float3 hairCol = mix(oklabToSRGB(rimLab), float3(1.0), uHair.z * (0.5 + 0.5 * shimmer));

    // ---- 合成（快照 under 色带 under 发丝线，预乘输出） ----
    float aBand = 1.0 - (1.0 - bandA) * (1.0 - rimA);
    float totalBand = 1.0 - (1.0 - aBand) * (1.0 - hairA);
    float outA = 1.0 - (1.0 - cover) * (1.0 - totalBand);
    if (outA <= 0.0005) return float4(0.0);
    float3 bandFinal = (bandRGB * aBand * (1.0 - hairA) + hairCol * hairA)
        / max(totalBand, 1e-4);
    float3 rgb = (c.rgb * cover * (1.0 - totalBand) + bandFinal * totalBand) / outA;
    float noise = fract(52.9829189 * fract(dot(p, float2(0.06711056, 0.00583715)))) - 0.5;
    return float4(
        clamp(rgb, 0.0, 1.0) * outA + noise * 0.008,
        clamp(outA + noise * 0.004, 0.0, 1.0));
}
"""

// ════════════════════════ 快照截屏（PixelCopy，API 26+） ════════════════════════

private suspend fun captureWindowOnce(window: Window): Bitmap? =
    suspendCancellableCoroutine<Bitmap?> { cont ->
        runCatching {
            val w = window.decorView.width
            val h = window.decorView.height
            if (w <= 0 || h <= 0) {
                cont.resumeWith(Result.success(null))
                return@suspendCancellableCoroutine
            }
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            PixelCopy.request(window, bmp, { result ->
                if (result == PixelCopy.SUCCESS) {
                    cont.resumeWith(Result.success(bmp))
                } else {
                    bmp.recycle()
                    cont.resumeWith(Result.success(null))
                }
            }, Handler(Looper.getMainLooper()))
        }.onFailure {
            cont.resumeWith(Result.success(null))
        }
    }

/** 截屏（失败自动重试一次——偶发 PixelCopy 失败是「进去/出来没动画」的一大来源）。 */
private suspend fun captureWindow(window: Window): Bitmap? =
    captureWindowOnce(window) ?: captureWindowOnce(window)

// ════════════════════════ 控制器与悬浮层 ════════════════════════

class WaveState(
    val snapshot: Bitmap,
    /** 波源（窗口物理像素）：进入=屏幕底部横条，退出=顶部横条 */
    val sourcePx: RectF,
    val palette: WavePalette,
    val startNanos: Long,
    /** 进入波（源在屏底、向上扫）还是退出波（源在屏顶、向下扫） */
    val upward: Boolean,
) {
    val durationSec: Float get() = WaveStyle.duration
}

/**
 * 波过渡控制器：悬浮层状态。
 * enter/exit 都走「截旧屏 → 挂悬浮层 → 切路由」同一路径；波源不跟入口按钮，
 * 而是 dsh-go waveDefaultSource 同款——进入波从屏幕底部近全宽横条出发
 * （Rect.fromLTWH(20, h-92, w-40, 58)，逻辑像素）向上扫过全屏；退出波从
 * 顶部镜像位置向下扫，TUI 从屏幕上缘开始被收走、揭开线退回底部。
 */
class WaveTransitionController {
    var state by mutableStateOf<WaveState?>(null)
        internal set

    /** 截屏/挂层进行中（防双击竞态：setup 期间的重复触发直接吞掉，第一次会完成）。 */
    private var preparing = false

    /** 进入 TUI：波从屏幕底部横条出发向上扫过全屏，揭开 TUI（dsh-go push 同款）。 */
    suspend fun enter(activity: Activity, palette: WavePalette, push: () -> Unit) =
        play(activity, palette, upward = true, navigate = push)

    /** 退出详情页：截详情屏 → pop → 波从屏幕顶部向下扫，详情页被收走露出设置页。
     *  前沿动态按 dsh-go 路由退场节奏（duration/returnSpeed，见 Overlay 退场分支）。 */
    suspend fun exit(activity: Activity, palette: WavePalette, pop: () -> Unit) =
        play(activity, palette, upward = false, navigate = pop)

    /**
     * 0.7.7：进入/退出动画 **100% 播放**。之前「进入动画播到一半点退出会像
     * 预测返回一样瞬间退掉、没有退出动画」的根因是旧代码在 state != null 时
     * 直接 finish()+pop() 跳过了波。现在统一为：上一个波还在播就先取消它
     * （悬浮层卸载）→ 等两帧确保截到干净画面（不带旧波残影）→ 截屏 →
     * 挂新波 → 切路由。任何时刻触发进入/退出都必然播一段波。
     */
    private suspend fun play(activity: Activity, palette: WavePalette, upward: Boolean, navigate: () -> Unit) {
        if (preparing) return
        preparing = true
        try {
            if (state != null) {
                // 旧波还在播（如进入动画中点退出）：立即取消，等卸载干净
                finish()
                withFrameNanos { }
                withFrameNanos { }
            }
            val bmp = captureWindow(activity.window)
            if (bmp == null) { navigate(); return }
            val w = activity.window.decorView.width.toFloat()
            val h = activity.window.decorView.height.toFloat()
            if (w <= 0f || h <= 0f) { navigate(); return }
            val k = w / 411f   // 物理 / 逻辑
            val src = if (upward) {
                // dsh-go waveDefaultSource(vertical)：Rect.fromLTWH(20, h-92, w-40, 58)（逻辑 px）
                RectF(20f * k, h - 92f * k, w - 20f * k, h - 34f * k)
            } else {
                // 进入波源（底部横条）的顶部镜像：TUI 从屏幕上缘开始被收走
                RectF(20f * k, 34f * k, w - 20f * k, 92f * k)
            }
            state = WaveState(bmp, src, palette, System.nanoTime(), upward)
            // 等一帧让悬浮层先就位盖住整屏（progress=0 时快照全屏不透明），
            // 再切路由——否则路由先动一帧会闪一下新页（用户报告的偶发无动画/闪变）
            withFrameNanos { }
            navigate()
        } finally {
            preparing = false
        }
    }

    internal fun finish() {
        state = null
    }
}

val LocalWaveTransition = staticCompositionLocalOf<WaveTransitionController> {
    error("WaveTransitionController not provided")
}

/**
 * 全屏波悬浮层：盖在 NavDisplay 之上，播完自动摘除。
 * 着色器全程在逻辑像素空间算（uInvK 缩放），dsh-go 常量原样可用。
 */
@Composable
fun WaveTransitionOverlay(controller: WaveTransitionController) {
    val st = controller.state ?: return
    // v5.3.0: 进/退场都从 progress=0 起步——先走聚拢形变期（画面鼓包），
    // 再发射扫屏。退场此前直接从 0.138 起步首帧即发射，形变过程缺失。
    var progress by remember(st) { mutableFloatStateOf(0f) }
    LaunchedEffect(st) {
        if (st.upward) {
            // 进场：dsh-go _RouteProgress 正向 = 线性，全程 duration(3.62s)
            while (true) {
                val p = (System.nanoTime() - st.startNanos) / (st.durationSec * 1e9f)
                if (p >= 1f) break
                if (p != progress) progress = p
                withFrameNanos { }
            }
            progress = 1f
        } else {
            // 退场（v5.3.0 补完整形变期）：
            //   阶段1 聚拢(anticipation 0.5s): progress 0→0.138, 画面由正常
            //          形变鼓包——与进场同款"形变过程"(用户反馈退场首帧直接
            //          发射、"没有形变的过程、动画不完整")
            //   阶段2 收回(exitSec): 原 xD 反解公式, progress 0.138→0.768
            //          τ   = elapsed/(duration/returnSpeed)
            //          xD  = clamp((duration·(1-e(τ)) - anticipation)/travel, 0, 1)
            //          xZ  = e.inverse(1 - e(xD))
            //          progress = (xZ·travel + anticipation)/duration
            // 总时长 anticipation + duration/returnSpeed = 0.5 + 3.62 = 4.12s
            val easing = WaveStyle.easing
            val gatherSec = WaveStyle.anticipation
            val exitSec = st.durationSec / WaveStyle.returnSpeed
            val totalSec = gatherSec + exitSec
            val endP = (WaveStyle.travel + WaveStyle.anticipation) / WaveStyle.duration
            while (true) {
                val elapsed = (System.nanoTime() - st.startNanos) / 1e9f
                if (elapsed >= totalSec) break
                val p = if (elapsed < gatherSec) {
                    // 聚拢期：线性走完形变段（waveFront 内 gathered 是 smoothstep）
                    (elapsed / gatherSec) * (WaveStyle.anticipation / st.durationSec)
                } else {
                    val tau = (elapsed - gatherSec) / exitSec
                    val xD = ((st.durationSec * (1f - easing(tau)) - WaveStyle.anticipation) /
                        WaveStyle.travel).coerceIn(0f, 1f)
                    (easing.inverse(1f - easing(xD)) * WaveStyle.travel +
                        WaveStyle.anticipation) / st.durationSec
                }
                if (p != progress) progress = p
                withFrameNanos { }
            }
            progress = endP
        }
        controller.finish()
    }
    val runtimeShader = remember {
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching { RuntimeShader(WAVE_SHADER_SRC) }.getOrNull()
        } else {
            null
        }
    }
    val inputShader = remember(st, runtimeShader) {
        if (runtimeShader != null) {
            BitmapShader(st.snapshot, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also {
                runtimeShader.setInputShader("uSnapshot", it)
            }
        } else {
            null
        }
    }
    val particles = remember(st) { Array(WaveStyle.particleCount) { WaveParticle(it) } }

    Canvas(Modifier.fillMaxSize()) {
        val k = size.width / 411f
        val invK = 1f / k
        val logicalW = size.width * invK
        val logicalH = size.height * invK
        val srcLogical = RectF(
            st.sourcePx.left * invK, st.sourcePx.top * invK,
            st.sourcePx.right * invK, st.sourcePx.bottom * invK,
        )
        val f = waveFront(progress, srcLogical, Size(logicalW, logicalH))

        if (runtimeShader != null && inputShader != null) {
            val sh = runtimeShader
            sh.setFloatUniform("uSize", logicalW, logicalH)
            sh.setFloatUniform("uK", k)
            sh.setFloatUniform("uInvK", invK)
            sh.setFloatUniform("uFront", f.origin.x, f.origin.y, f.spine, f.radius)
            sh.setFloatUniform("uShape", f.squash, f.time, f.swell, 0f)
            sh.setFloatUniform("uMotion", f.energy, f.gravity, f.glow, f.rim)
            sh.setFloatUniform("uClear", f.clearRadius, f.hairClearRadius, WaveStyle.cornerRadius, WaveStyle.rimWidth)
            sh.setFloatUniform("uLens", WaveStyle.amplitude, WaveStyle.lensWidth, WaveStyle.aberration, WaveStyle.blur)
            sh.setFloatUniform("uBlurA", WaveStyle.blurAhead, WaveStyle.blurBehind, 0f, 0f)
            sh.setFloatUniform("uBand", WaveStyle.lead, WaveStyle.tail, WaveStyle.strength, WaveStyle.rimSoftness)
            sh.setFloatUniform("uHair", WaveStyle.hairlineWidth, WaveStyle.hairlineOpacity, WaveStyle.hairlineWhite, COVER_ZONE)
            val pal = st.palette
            for (i in 0 until 7) {
                val c = pal.lab[i]
                sh.setFloatUniform("uP$i", c[0], c[1], c[2])
            }
            sh.setFloatUniform("uAhead", pal.ahead[0], pal.ahead[1], pal.ahead[2])
            sh.setFloatUniform("uBehind", pal.behind[0], pal.behind[1], pal.behind[2])
            drawRect(brush = ShaderBrush(sh))

            // 星屑（wave_front.dart WaveParticle 直译运动；0.7.8 加可见性处理）
            // 0.7.6 时代 TUI 底色固定近黑，白星屑天然显眼；0.7.7 TUI 整屏跟随
            // 主题色后，浅色主题下白点在浅底上几乎不可见（用户报告「没有粒子
            // 效果」——dsh-go 原版 TUI 恒深色底所以星屑始终可见）。
            // 修法：每颗粒子先画一圈柔和的暗晕（黑色低透明度、半径×2.2）再画
            // 白色核心——深色底上暗晕融入背景（不可察觉），浅色底上给白点衬出
            // 对比。运动/节奏/尺寸仍与 dsh-go 原版完全一致。
            for (i in particles.indices) {
                val pt = particles[i]
                val op = pt.opacity(f)
                if (op <= 0.02f) continue
                val pos = pt.point(f, srcLogical, st.upward)
                val cx = pos.x * k
                val cy = pos.y * k
                val r = pt.size * k * 0.5f
                if (op < 0.35f) {
                    // 较暗的粒子：暗晕弱到可忽略，只画核心（省一半 draw call）
                    drawCircle(
                        color = Color.White.copy(alpha = op.coerceIn(0f, 1f)),
                        radius = r,
                        center = Offset(cx, cy),
                    )
                } else {
                    drawCircle(
                        color = Color.Black.copy(alpha = (op * 0.16f).coerceIn(0f, 1f)),
                        radius = r * 2.2f,
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = op.coerceIn(0f, 1f)),
                        radius = r,
                        center = Offset(cx, cy),
                    )
                }
            }
        } else {
            // 兜底：快照整层随进度淡出（API<33 或着色器编译失败）。
            // 退场 progress 走 0.138→0.768，按区间归一化成 1→0 干净淡出
            val fade = if (st.upward) {
                1f - progress
            } else {
                val endP = (WaveStyle.travel + WaveStyle.anticipation) / WaveStyle.duration
                val startP = WaveStyle.anticipation / WaveStyle.duration
                (endP - progress) / (endP - startP)
            }
            drawImage(
                image = st.snapshot.asImageBitmap(),
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(st.snapshot.width, st.snapshot.height),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                alpha = fade.coerceIn(0f, 1f),
            )
        }
    }
}
