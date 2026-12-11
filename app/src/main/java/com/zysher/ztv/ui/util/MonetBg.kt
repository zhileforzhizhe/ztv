package com.zysher.ztv.ui.util

import androidx.compose.animation.animateColorAsState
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
 * 全页莫奈渐变背景：对角两色，换封面 1500ms 柔和过渡（v5.0.3）。
 * 首页轮播换封面时颜色已预取入缓存，动画与翻页同步开始——不会因取色
 * 网络延迟出现「先没色后突变」。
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
        tween(1500),
        label = "monetTop",
    )
    val bottomColor by animateColorAsState(
        if (pair != null) {
            Color(Monet.boostForGradient(b, dark))
                .copy(alpha = if (dark) 0.28f else 0.32f)
        } else Color.Transparent,
        tween(1500),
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
 * 当 TopAppBar 底色。颜色变化 1500ms 与背景同步柔和过渡。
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
        tween(1500),
        label = "monetBar",
    ).value
}
