package com.zysher.ztv.ui.util

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.composed
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlinx.coroutines.launch

/**
 * v5.4.9 悬浮玻璃面板（榜单/分类筛选器）。
 * v5.4.11 收放逻辑定案（用户实测两轮后指定）：
 * **松手后只看最后一次滑动方向，完全收/完全出**——
 * 不看滑了多少（比例跟随仅限拖动过程）、不看是否到顶、无 0.5 阈值。
 * 只要最后一次滑动朝"隐藏方向"，松手就整面板收出屏外；
 * 反方向滑一下才回来。杜绝"收一半又滑回来"。
 *
 * 榜单（正向）：向下浏览(dy<0)→收起；向顶滚动(dy>0)→出现。
 * 分类（反向 reverse=true，用户设计）：向顶滚动(dy>0)→收起；向下浏览(dy<0)→出现。
 * 初始收起进度由 [initialHide] 决定（正向 0=显示，反向 1=隐藏）。
 */
class FloatingPanelState(initialHide: Float = 0f) {
    /** 收起进度：0=悬浮显示 1=收出屏外 */
    val hide = Animatable(initialHide)

    /** 最近一次滚动手势方向（dy 符号）：负=向下浏览 正=向顶滚动 0=尚无手势 */
    @Volatile
    var lastDirection: Float = 0f
}

@Composable
fun rememberFloatingPanelState(initialHide: Float = 0f): FloatingPanelState =
    remember { FloatingPanelState(initialHide) }

/**
 * 挂在滚动内容祖先的 nestedScroll 连接：
 * 拖动/抛掷期间面板按滚动量比例跟随（320px 全行程），
 * 同时记录手势方向供松手判定。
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
                            state.lastDirection = dy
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
 * 滚动停止后的归位（v5.4.11 方向判定版）：
 * 按最后一次滑动方向完全收/完全出（弹性归位）。
 * 未发生过滚动（初始）不动。无阈值、无 atTop 强制——
 * 用户实测反馈"收一半又滑回来"即旧 atTop/阈值逻辑所致。
 */
@Composable
fun FloatingPanelSettle(
    state: FloatingPanelState,
    scrollInProgress: Boolean,
    reverse: Boolean = false,
) {
    LaunchedEffect(scrollInProgress) {
        if (scrollInProgress) return@LaunchedEffect
        val dir = state.lastDirection
        if (dir == 0f) return@LaunchedEffect // 尚无手势，保持初始状态
        // 朝隐藏方向：正向=向下浏览(dy<0)；反向=向顶滚动(dy>0)
        val hiding = (dir < 0f) != reverse
        val target = if (hiding) 1f else 0f
        if (state.hide.value != target) {
            state.hide.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow))
        }
    }
}
