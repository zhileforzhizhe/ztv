package com.zysher.ztv.ui.util

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.zysher.ztv.ZtvPrefs
import com.zysher.ztv.ui.theme.isInDarkTheme
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentHashMap
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 全局莫奈背景（v5.0.3）：首页轮播取色提升为全局单例，
 * 五个主 tab + 所有推入页共用同一组渐变色，跨页视觉连续。
 *
 * - pairFlow：当前取色两色（ARGB），null = 无（渐隐回透明）
 * - cache：封面 url → 两色，跨页/跨次组合复用，弱机不重算
 * - 首页负责驱动（预取全部轮播封面入缓存，翻页瞬间写 pairFlow），
 *   其余页面只读。
 *
 * v5.1.0 新增全局开关（ZtvPrefs.monetBg，设置页「莫奈背景渐变」）：
 * 关闭后各页渐变 / 顶栏着色 / 波过场取色全部回退无色状态（各自 3.5s
 * 渐隐，无硬切）；播放页 MonetBackdrop 为独立实现，不受此开关影响。
 *
 * 取色/归一化复用 Monet.twoColors / Monet.boostForGradient。
 */
object MonetBg {
    val pairFlow = MutableStateFlow<Pair<Int, Int>?>(null)
    val cache = ConcurrentHashMap<String, Pair<Int, Int>>()

    fun set(pair: Pair<Int, Int>?) {
        pairFlow.value = pair
    }
}

/** v5.1.0: 背景渐变总开关（设置页「莫奈背景渐变」；播放页独立渐变不受控） */
@Composable
fun monetEnabled(): Boolean = ZtvPrefs.monetBgFlow.collectAsState().value

/** 取色存在与否（顶栏无玻璃时回退 surface 用）；v5.1.0 受全局开关控制 */
@Composable
fun monetActive(): Boolean =
    monetEnabled() && MonetBg.pairFlow.collectAsState().value != null

/**
 * 全页莫奈渐变背景：对角两色，换封面 3500ms 匀速过渡（v5.0.4）。
 * 首页轮播换封面时颜色已预取入缓存，动画与翻页同步开始——不会因取色
 * 网络延迟出现「先没色后突变」。v5.0.4 把 1500ms 提到 3500ms 并改匀速
 * （LinearEasing）：时长拉长 + 起止无加速减速，颜色变化肉眼无感。
 * v5.1.0: 开关关闭时颜色渐隐回透明（同一 3.5s 匀速，开关也无感）。
 */
@Composable
fun Modifier.monetGradient(): Modifier {
    val dark = isInDarkTheme()
    val enabled = monetEnabled()
    val pair by MonetBg.pairFlow.collectAsState()
    val (a, b) = pair ?: (0 to 0)
    val topColor by animateColorAsState(
        if (enabled && pair != null) {
            Color(Monet.boostForGradient(a, dark))
                .copy(alpha = if (dark) 0.45f else 0.50f)
        } else Color.Transparent,
        tween(3500, easing = LinearEasing),
        label = "monetTop",
    )
    val bottomColor by animateColorAsState(
        if (enabled && pair != null) {
            Color(Monet.boostForGradient(b, dark))
                .copy(alpha = if (dark) 0.28f else 0.32f)
        } else Color.Transparent,
        tween(3500, easing = LinearEasing),
        label = "monetBottom",
    )
    return drawBehind {
        drawRect(
            Brush.linearGradient(
                listOf(topColor, bottomColor),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height),
            ),
        )
    }
}

/**
 * 顶栏跟随莫奈背景着色（v5.0.3）：主色（pairA）boost 后的半透明动画色。
 * BlurredBar 玻璃层上叠这层色 → 顶栏跟随背景渐变；无玻璃页面把它直接
 * 当 TopAppBar 底色。颜色变化 3500ms 匀速与背景同步（v5.0.4 无感换色）。
 * v5.1.0: 开关关闭时渐隐回透明（顶栏回退主题 surface）。
 */
@Composable
fun monetBarTint(): Color {
    val dark = isInDarkTheme()
    val enabled = monetEnabled()
    val pair by MonetBg.pairFlow.collectAsState()
    val (a, _) = pair ?: (0 to 0)
    return animateColorAsState(
        if (enabled && pair != null) {
            Color(Monet.boostForGradient(a, dark))
                .copy(alpha = if (dark) 0.50f else 0.55f)
        } else Color.Transparent,
        tween(3500, easing = LinearEasing),
        label = "monetBar",
    ).value
}

/**
 * v5.2.0: 无玻璃顶栏底色（背景融合版，重设计）。
 * v5.1.0 首版只是 tint 与 surface 合成——顶栏仍是一块独立"色块"浮在
 * 渐变背景上，用户反馈"还是不好看"。本版让顶栏底色 == 页面渐变在顶栏
 * 区域的渲染色（同 boost 变换、同 alpha、同 background 底、同 3500ms
 * 匀速过渡）——顶栏与背景完全融合、边界消失，只留标题文字，iOS 大标题
 * 同款观感。取色为空/开关关闭时回退主题 background。
 * 有玻璃（blur 活跃）设备不走这——玻璃层 BlendColor 自带质感。
 */
@Composable
fun monetBarSolid(): Color {
    val dark = isInDarkTheme()
    val enabled = monetEnabled()
    val pair by MonetBg.pairFlow.collectAsState()
    val bg = MiuixTheme.colorScheme.background
    val blended = if (enabled && pair != null) {
        val (a, _) = pair ?: (0 to 0)
        val tint = Color(Monet.boostForGradient(a, dark))
        // 与 monetGradient 顶部完全同款 alpha——顶栏渲染色 == 背景顶部渲染色
        val alpha = if (dark) 0.45f else 0.50f
        Color(
            red = tint.red * alpha + bg.red * (1 - alpha),
            green = tint.green * alpha + bg.green * (1 - alpha),
            blue = tint.blue * alpha + bg.blue * (1 - alpha),
            alpha = 1f,
        )
    } else {
        bg
    }
    return animateColorAsState(
        blended,
        tween(3500, easing = LinearEasing),
        label = "monetBarSolid",
    ).value
}

/**
 * 波浪过渡主题色（v5.0.4）：取莫奈背景 pairA boost 后的原色——与全局背景
 * 同源同变换，无取色时回退 [fallback]（调用点传主题主色）。About 波过场
 * 的色板由此取色，过场色与页面背景浑然一体。
 * v5.1.0: 背景渐变开关关闭时同样回退 fallback。
 */
@Composable
fun monetWaveColor(fallback: Color): Color {
    if (!monetEnabled()) return fallback
    val dark = isInDarkTheme()
    val pair by MonetBg.pairFlow.collectAsState()
    val a = pair?.first ?: return fallback
    return Color(Monet.boostForGradient(a, dark))
}
