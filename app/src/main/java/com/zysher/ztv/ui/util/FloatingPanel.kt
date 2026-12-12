package com.zysher.ztv.ui.util

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.composed
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlinx.coroutines.launch

/**
 * v5.4.9 悬浮玻璃面板（榜单/分类筛选器）；v5.4.10 增加反向模式。
 * 榜单（默认正向）：向下浏览内容→面板收出到屏外；回到顶部→面板回到视野。
 * 分类（反向，用户设计）：向下浏览内容→面板出现；回到顶部→面板消失。
 * 初始收起进度由 [initialHide] 决定（正向 0=显示，反向 1=隐藏）。
 *
 * 滚动停止时弹性吸附归位；320px 对应全行程。
 */
class FloatingPanelState(initialHide: Float = 0f) {
    /** 收起进度：0=悬浮显示 1=收出屏外 */
    val hide = Animatable(initialHide)
}

@Composable
fun rememberFloatingPanelState(initialHide: Float = 0f): FloatingPanelState =
    remember { FloatingPanelState(initialHide) }

/**
 * 挂在滚动内容祖先的 nestedScroll 连接：
 * 正向：内容向下滚（手指上滑 dy<0）→ 面板收起；向上滚（dy>0）→ 面板弹出。
 * 反向（reverse=true，分类页）：向下滚 → 面板出现；回到顶部方向 → 面板收起。
 */
fun Modifier.floatingPanelScroll(state: FloatingPanelState, reverse: Boolean = false): Modifier =
    composed {
        val scope = rememberCoroutineScope()
        this.nestedScroll(
            remember {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        val dy = available.y
                        if (dy != 0f) {
                            val delta = if (reverse) dy / 320f else -dy / 320f
                            scope.launch {
                                state.hide.snapTo((state.hide.value + delta).coerceIn(0f, 1f))
                            }
                        }
                        return Offset.Zero
                    }
                }
            },
        )
    }

/**
 * 滚动停止后的吸附归位（弹性）：
 * 正向：在顶部必显示；中途停止按 0.5 阈值收/放。
 * 反向：在顶部必隐藏（用户设计"往上看上面的时候消失"）；离开顶部即显示。
 */
@Composable
fun FloatingPanelSettle(
    state: FloatingPanelState,
    scrollInProgress: Boolean,
    atTop: Boolean,
    reversed: Boolean = false,
) {
    LaunchedEffect(scrollInProgress, atTop) {
        if (scrollInProgress) return@LaunchedEffect
        val v = state.hide.value
        val target = when {
            reversed -> if (atTop) 1f else 0f
            atTop -> 0f
            v < 0.5f -> 0f
            else -> 1f
        }
        if (v != target) {
            state.hide.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow))
        }
    }
}
