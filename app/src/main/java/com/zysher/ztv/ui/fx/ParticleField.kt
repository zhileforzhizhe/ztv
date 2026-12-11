package com.zysher.ztv.ui.fx

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

private class Particle(
    var x: Float, // 归一化 0..1（横向）
    var y: Float, // 归一化 0..1（纵向）
    var vx: Float, // 归一化速度/秒
    var vy: Float, // 上浮为负
    var radius: Float, // px
    var phase: Float, // 透明度呼吸相位
    var blinkSpeed: Float, // 呼吸速度
)

/**
 * 轻量柔光粒子场（v5.1.0）：缓慢上浮漂移 + 透明度呼吸的柔光圆点。
 *
 * 弱机安全设计：
 * - 粒子 remember 一次，draw 内原位更新——零每帧分配；
 * - 帧驱动走 produceState + withFrameNanos，Canvas 只在 draw 阶段读帧号，
 *   每帧仅重绘不重组；
 * - 默认 16 粒、单色低透明度，覆盖在背景上无性能感。
 */
@Composable
fun ParticleField(
    modifier: Modifier = Modifier,
    count: Int = 16,
    color: Color = Color.White,
) {
    val density = LocalDensity.current
    val baseRadius = with(density) { 2.dp.toPx() }
    val particles = remember(count) {
        val rnd = Random(System.nanoTime())
        List(count) {
            Particle(
                x = rnd.nextFloat(),
                y = rnd.nextFloat(),
                vx = (rnd.nextFloat() - 0.5f) * 0.012f,
                vy = -(0.008f + rnd.nextFloat() * 0.02f),
                radius = baseRadius * (0.6f + rnd.nextFloat() * 1.3f),
                phase = rnd.nextFloat() * (Math.PI * 2).toFloat(),
                blinkSpeed = 0.5f + rnd.nextFloat() * 1.1f,
            )
        }
    }
    val frameNanos by produceState(0L) {
        while (true) withFrameNanos { value = it }
    }
    var lastNanos by remember { mutableStateOf(0L) }
    Canvas(modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        // 首帧 dt=0；异常大 dt（卡顿恢复）夹到 50ms 防跳变
        val dt = if (lastNanos == 0L) 0f
        else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastNanos = frameNanos
        val t = frameNanos / 1_000_000_000f
        particles.forEach { p ->
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (p.y < -0.05f) p.y = 1.05f
            if (p.x < -0.05f) p.x = 1.05f
            if (p.x > 1.05f) p.x = -0.05f
            // 呼吸透明度: 0.06 ~ 0.22
            val alpha = 0.06f + 0.16f * (0.5f + 0.5f * sin(p.phase + t * p.blinkSpeed))
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = p.radius,
                center = Offset(p.x * size.width, p.y * size.height),
            )
        }
    }
}
