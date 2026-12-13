package com.zysher.ztv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zysher.ztv.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 启动遮罩（v5.0.2 与应用图标同步: 渐变圆底 + 播放三角）。
 *
 * 冷启动时 starting window（清单 AppTheme → splash_window layer-list）显示的
 * 就是同一个矢量（splash_logo.xml 深色 / splash_logo_light.xml 浅色, 108×140
 * 画布: 上部图标下部文字预留区），starting window 与 Compose 遮罩像素级重合，
 * 交接无跳变；"ZTV" 名称只在 Compose 层绘制——逐字渐入上浮（轻回弹），落定后
 * 高光带在粉紫渐变上循环流过。退场由 App 根部做慢速淡出（300ms EaseOutCubic）。
 */
@Composable
fun SplashScreen(dark: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (dark) Color(0xFF18181C) else Color(0xFFF2F2F6)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(
                if (dark) R.drawable.splash_logo else R.drawable.splash_logo_light,
            ),
            contentDescription = null,
            modifier = Modifier.size(108.dp, 140.dp),
        )
        ZtvWordmark(
            modifier = Modifier
                .align(Alignment.Center)
                // v5.4.16: 图标整体缩 0.85 后圆底边上移 4.5dp, 文字同步上移保持原间距
                .offset(y = 49.5.dp),
        )
    }
}

/** "ZTV" 逐字渐入 + 上浮(轻回弹), 落定后高光带在粉紫渐变上循环流过 */
@Composable
private fun ZtvWordmark(modifier: Modifier = Modifier) {
    // 流光相位: 高光带从左到右循环扫过(LinearEasing 无级变速感)
    val transition = rememberInfiniteTransition(label = "wordmark")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(durationMillis = 2400, easing = LinearEasing),
        ),
        label = "sweep",
    )
    val pink = Color(0xFFFB7299)
    val purple = Color(0xFF7A5AF8)
    val shine = Color(0xFFFFD3E7)
    val brush = remember(sweep) {
        val head = -0.35f + sweep * 1.7f
        val tail = head - 0.5f
        fun p(v: Float) = v.coerceIn(0f, 1f)
        Brush.linearGradient(
            colorStops = arrayOf(
                0f to purple,
                p(tail) to purple,
                p((tail + head) / 2f) to shine,
                p(head) to pink,
                1f to pink,
            ),
        )
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        "ZTV".forEachIndexed { i, ch ->
            val alpha = remember { Animatable(0f) }
            val rise = remember { Animatable(1f) }
            LaunchedEffect(Unit) {
                delay(i * 60L)
                launch {
                    alpha.animateTo(
                        1f,
                        tween(280, easing = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)),
                    )
                }
                rise.animateTo(
                    0f,
                    tween(340, easing = CubicBezierEasing(0.22f, 1.3f, 0.36f, 1f)),
                )
            }
            Text(
                text = ch.toString(),
                style = TextStyle(
                    brush = brush,
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                ),
                modifier = Modifier.graphicsLayer {
                    this.alpha = alpha.value
                    translationY = rise.value * 10.dp.toPx()
                },
            )
        }
    }
}
