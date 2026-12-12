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
 * v5.4.9 悬浮玻璃面板（榜单/分类筛选器）：
 * 用户需求——面板不再固定压在内容上方占位，改为悬浮层：
 *  - 封面流从状态栏下开始（内容铺满，滚动时从面板底下穿过）
 *  - 向下滑动内容 → 面板收出到屏幕外；向上滑动 → 面板回到视野
 *  - 滚动停止时吸附归位：在顶部或收起进度 <0.5 → 显示，否则收起
 *
 * 用法：
 *  1. val panelState = rememberFloatingPanelState()
 *  2. 滚动内容祖先挂 Modifier.floatingPanelScroll(panelState)
 *  3. 面板容器 graphicsLayer { translationY = statusH - hideProgress * (panelH + 24.dp) }
 *  4. FloatingPanelSettle(panelState, scrollInProgress, atTop) 滚动停止吸附
 */
class FloatingPanelState {
    /** 收起进度：0=悬浮显示 1=收出屏外 */
    val hide = Animatable(0f)
}

@Composable
fun rememberFloatingPanelState(): FloatingPanelState = remember { FloatingPanelState() }

/**
 * 挂在滚动内容祖先的 nestedScroll 连接：
 * 内容向下滚（手指上滑 dy<0）→ 面板收起；向上滚（dy>0）→ 面板弹出。
 * 320px 对应全行程，拖约 1/4 屏即完成收/放，跟手感接近 iOS 导航栏。
 */
fun Modifier.floatingPanelScroll(state: FloatingPanelState): Modifier = composed {
    val scope = rememberCoroutineScope()
    this.nestedScroll(
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    val dy = available.y
                    if (dy != 0f) {
                        scope.launch {
                            state.hide.snapTo((state.hide.value - dy / 320f).coerceIn(0f, 1f))
                        }
                    }
                    return Offset.Zero
                }
            }
        },
    )
}

/** 滚动停止后的吸附归位：在顶部必显示；中途停止按 0.5 阈值收/放（弹性） */
@Composable
fun FloatingPanelSettle(
    state: FloatingPanelState,
    scrollInProgress: Boolean,
    atTop: Boolean,
) {
    LaunchedEffect(scrollInProgress, atTop) {
        if (scrollInProgress) return@LaunchedEffect
        val v = state.hide.value
        val target = when {
            atTop -> 0f
            v < 0.5f -> 0f
            else -> 1f
        }
        if (v != target) {
            state.hide.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow))
        }
    }
}
