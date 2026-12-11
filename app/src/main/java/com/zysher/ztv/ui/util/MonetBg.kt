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
import com.zysher.ztv.ui.theme.isInDarkTheme
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * 全局莫奈背景（v5.0.3）：首页轮播取色提升为全局单例，
 * 五个主 tab + 所有推入页共用同一组渐变色，跨页视觉连续。
 *
 * - pairFlow：当前取色两色（ARGB），null = 无（渐隐回透明）
 * - cache：封面 url → 两色，跨页/跨次组合复用，弱机不重算
 * - 首页负责驱动（预取全部轮播封面入缓存，翻页瞬间写 pairFlow），
 *   其余页面只读。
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

/** 取色存在与否（顶栏无玻璃时回退 surface 用） */
@Composable
fun monetActive(): Boolean = MonetBg.pairFlow.collectAsState().value != null

/**
 * 全页莫奈渐变背景：对角两色，换封面 3500ms 匀速过渡（v5.0.4）。
 * 首页轮播换封面时颜色已预取入缓存，动画与翻页同步开始——不会因取色
 * 网络延迟出现「先没色后突变」。v5.0.4 把 1500ms 提到 3500ms 并改匀速
 * （LinearEasing）：时长拉长 + 起止无加速减速，颜色变化肉眼无感。
 */
@Composable
fun Modifier.monetGradient(): Modifier {
    val dark = isInDarkTheme()
    val pair by MonetBg.pairFlow.collectAsState()
    val (a, b) = pair ?: (0 to 0)
    val topColor by animateColorAsState(
        if (pair != null) {
            Color(Monet.boostForGradient(a, dark))
                .copy(alpha = if (dark) 0.45f else 0.50f)
        } else Color.Transparent,
        tween(3500, easing = LinearEasing),
        label = "monetTop",
    )
    val bottomColor by animateColorAsState(
        if (pair != null) {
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
 */
@Composable
fun monetBarTint(): Color {
    val dark = isInDarkTheme()
    val pair by MonetBg.pairFlow.collectAsState()
    val (a, _) = pair ?: (0 to 0)
    return animateColorAsState(
        if (pair != null) {
            Color(Monet.boostForGradient(a, dark))
                .copy(alpha = if (dark) 0.50f else 0.55f)
        } else Color.Transparent,
        tween(3500, easing = LinearEasing),
        label = "monetBar",
    ).value
}

/**
 * 波浪过渡主题色（v5.0.4）：取莫奈背景 pairA boost 后的原色——与全局背景
 * 同源同变换，无取色时回退 [fallback]（调用点传主题主色）。About 波过场
 * 的色板由此取色，过场色与页面背景浑然一体。
 */
@Composable
fun monetWaveColor(fallback: Color): Color {
    val dark = isInDarkTheme()
    val pair by MonetBg.pairFlow.collectAsState()
    val a = pair?.first ?: return fallback
    return Color(Monet.boostForGradient(a, dark))
}
