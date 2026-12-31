package com.zysher.ztv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zysher.ztv.BuildConfig
import com.zysher.ztv.ui.fx.LocalWaveTransition
import com.zysher.ztv.ui.fx.WavePalette
import com.zysher.ztv.ui.theme.isInDarkTheme
import com.zysher.ztv.ui.util.LocalImmersiveStatusHeight
import com.zysher.ztv.ui.util.monetWaveColor
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 应用信息页（v5.4.37 构成主义 · 黑金 × 朱砂红）：
 * - 纯黑底 + 构成主义几何动态构图：朱砂红斜切光束、金环刻度、轨道几何体
 * - 所有动效只由同一个 0→1 线性 phase 驱动，且全部函数以 2π/整圈为周期，
 *   或让光束在首尾完全移出屏幕——phase 回到 0 时与 1 的状态严格重合，无缝复位循环
 * - 顶部居中大圆角应用图标 + 黑金描边 + 朱砂红错位硬投影
 * - 白/金文字、朱砂红点题条、版本信息与软件介绍
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val wave = LocalWaveTransition.current
    val scope = rememberCoroutineScope()
    val dark = isInDarkTheme()
    val waveBase = monetWaveColor(MiuixTheme.colorScheme.primary)
    val wavePalette = remember(dark, waveBase) {
        WavePalette.from(waveBase, dark)
    }
    val gold = Color(0xFFD9A441)
    val goldLight = Color(0xFFF3D18A)
    val goldDeep = Color(0xFFA87A2A)
    val cinnabar = Color(0xFFC63A2F)
    val cinnabarDeep = Color(0xFF8F231B)
    val cream = Color(0xFFF0E7D6)
    val ink = Color(0xFF060505)
    val statusH = LocalImmersiveStatusHeight.current
    val density = LocalDensity.current
    val ringCyPx = with(density) { (statusH + 126.dp).toPx() }

    fun exitWithWave() {
        com.zysher.ztv.ui.util.Haptics.tap()
        val activity = context as? android.app.Activity
        if (activity != null) {
            scope.launch { wave.exit(activity, wavePalette) { onBack() } }
        } else {
            onBack()
        }
    }
    BackHandler { exitWithWave() }

    Box(
        Modifier
            .fillMaxSize()
            .background(ink),
    ) {
        ConstructivistBackdrop(Modifier.matchParentSize(), ringCyPx)

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = statusH + 2.dp)
                .padding(horizontal = 22.dp)
                .padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 返回按钮：构成主义方形描边按钮
            Row(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF0C0A08))
                        .border(1.dp, gold.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                        .clickable { exitWithWave() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Back,
                        contentDescription = "返回",
                        tint = goldLight,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // ---- 顶部居中：大圆角应用图标 + 朱砂红错位硬投影 + 黑金描边 ----
            Box(
                Modifier.size(150.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(116.dp)
                        .offset(x = 7.dp, y = 7.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(cinnabar.copy(alpha = 0.92f)),
                )
                Box(
                    Modifier
                        .size(116.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(Color(0xFF0B0907))
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(goldLight, gold, goldDeep, goldLight),
                            ),
                            shape = RoundedCornerShape(25.dp),
                        )
                        .padding(4.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(21.dp)),
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                android.widget.ImageView(ctx).apply {
                                    setImageResource(com.zysher.ztv.R.mipmap.ic_launcher)
                                    scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // ---- 标题：朱砂红竖块 + 金色 ZTV ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(7.dp)
                        .height(42.dp)
                        .background(cinnabar),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "ZTV",
                    style = TextStyle(
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 7.sp,
                        color = goldLight,
                    ),
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Box(
                        Modifier
                            .width(26.dp)
                            .height(3.dp)
                            .background(gold),
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .width(15.dp)
                            .height(3.dp)
                            .background(cinnabar),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "在线视频聚合播放器",
                color = cream.copy(alpha = 0.62f),
                fontSize = 12.sp,
                letterSpacing = 3.sp,
            )

            Spacer(Modifier.height(24.dp))

            // 构成主义分隔：朱砂红短块 + 金色长线（硬边、无渐变圆角）
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .width(46.dp)
                        .height(4.dp)
                        .background(cinnabar),
                )
                Spacer(Modifier.width(5.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(gold.copy(alpha = 0.55f)),
                )
                Spacer(Modifier.width(5.dp))
                Box(
                    Modifier
                        .size(6.dp)
                        .background(gold),
                )
            }

            Spacer(Modifier.height(18.dp))

            // ---- 版本信息卡：硬边直角 + 顶部红金色块条 ----
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xF20C0A08))
                    .border(1.dp, gold.copy(alpha = 0.38f), RoundedCornerShape(3.dp)),
            ) {
                Row(Modifier.fillMaxWidth().height(4.dp)) {
                    Box(
                        Modifier
                            .weight(0.30f)
                            .height(4.dp)
                            .background(cinnabar),
                    )
                    Box(
                        Modifier
                            .weight(0.70f)
                            .height(4.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(gold, goldDeep),
                                ),
                            ),
                    )
                }
                Column(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                    AboutInfoRow("当前版本", "v" + BuildConfig.VERSION_NAME, goldLight)
                    ConstructDivider(gold)
                    AboutInfoRow("版本号", BuildConfig.VERSION_CODE.toString(), cream)
                    ConstructDivider(gold)
                    AboutInfoRow("包名", context.packageName, cream)
                }
            }

            Spacer(Modifier.height(16.dp))

            // ---- 软件介绍卡：朱砂红侧条 + 右上角构成主义三角 ----
            Box(Modifier.fillMaxWidth()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xF20C0A08))
                        .border(1.dp, gold.copy(alpha = 0.32f), RoundedCornerShape(3.dp)),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(18.dp),
                    ) {
                        Box(
                            Modifier
                                .width(4.dp)
                                .height(126.dp)
                                .background(cinnabar),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(7.dp)
                                        .background(gold),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "关于本软件",
                                    color = goldLight,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "本软件由 DeepSeek 全自动自主搭建、搜集数据而成，" +
                                    "目的在于把网络上找到的公开接口整合到一个美观、顺手的界面里，" +
                                    "供研究分析与调试学习使用。\n\n" +
                                    "全部内容来自第三方公开接口，本软件不存储、不分发任何媒体资源。" +
                                    "如果你已经研究清楚，请在 24 小时内自行删除。",
                                color = cream.copy(alpha = 0.80f),
                                fontSize = 13.5.sp,
                                lineHeight = 22.sp,
                            )
                        }
                    }
                }
                // 右上角朱砂红切角
                Canvas(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(26.dp),
                ) {
                    val p = Path().apply {
                        moveTo(size.width, 0f)
                        lineTo(size.width, size.height)
                        lineTo(0f, 0f)
                        close()
                    }
                    drawPath(p, cinnabar.copy(alpha = 0.88f))
                }
            }

            Spacer(Modifier.height(22.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(14.dp)
                        .height(2.dp)
                        .background(cinnabar),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "仅供研究与调试学习 · 请于 24 小时内自行删除",
                    color = gold.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .width(14.dp)
                        .height(2.dp)
                        .background(gold.copy(alpha = 0.6f)),
                )
            }
        }
    }
}

@Composable
private fun AboutInfoRow(label: String, value: String, valueColor: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Color(0xFFF0E7D6).copy(alpha = 0.56f),
            fontSize = 12.sp,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun ConstructDivider(gold: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(gold.copy(alpha = 0.16f)),
    )
}

/**
 * 构成主义几何动态背景（黑 / 金 / 朱砂红）。
 * 所有运动严格以 phase 1.0 为周期：
 * - 旋转弧线/轨道小几何体：整圈 360° 回到原位
 * - 朱砂红斜切光束：phase=0 在屏幕左侧外，phase=1 在右侧外，首尾都不可见
 * 因此 Restart 时不会出现倒带或跳帧，视觉上是连续复位循环。
 */
@Composable
private fun ConstructivistBackdrop(modifier: Modifier = Modifier, ringCyPx: Float) {
    val phase by rememberInfiniteTransition(label = "constructivistPhase").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val gold = Color(0xFFD9A441)
        val goldLight = Color(0xFFF3D18A)
        val red = Color(0xFFC63A2F)
        val twoPi = 2f * PI.toFloat()

        drawRect(Color(0xFF060505))

        // ---- 静态构成：斜向细网格 + 顶部红色切角 ----
        val grid = gold.copy(alpha = 0.10f)
        drawLine(grid, Offset(0f, h * 0.335f), Offset(w, h * 0.255f), strokeWidth = 1.dp.toPx())
        drawLine(grid, Offset(0f, h * 0.355f), Offset(w * 0.72f, h * 0.292f), strokeWidth = 0.7.dp.toPx())
        drawLine(grid, Offset(w * 0.18f, 0f), Offset(w * 0.06f, h), strokeWidth = 0.7.dp.toPx())
        val corner = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.24f, 0f)
            lineTo(0f, h * 0.10f)
            close()
        }
        drawPath(corner, red.copy(alpha = 0.72f))
        val cornerGold = Path().apply {
            moveTo(w * 0.27f, 0f)
            lineTo(w * 0.285f, 0f)
            lineTo(0f, h * 0.115f)
            lineTo(0f, h * 0.106f)
            close()
        }
        drawPath(cornerGold, gold.copy(alpha = 0.55f))

        // ---- 朱砂红斜切光束：从左外滑到右外，首尾均在画外 ----
        val beamX = w * (-0.55f + 2.1f * phase)
        val beamW = w * 0.15f
        val skew = w * 0.18f
        val botY = h * 0.58f
        val beam = Path().apply {
            moveTo(beamX + skew, 0f)
            lineTo(beamX + skew + beamW, 0f)
            lineTo(beamX + beamW, botY)
            lineTo(beamX, botY)
            close()
        }
        drawPath(
            beam,
            Brush.verticalGradient(
                colors = listOf(red.copy(alpha = 0.20f), red.copy(alpha = 0.02f)),
                startY = 0f,
                endY = botY,
            ),
        )
        drawLine(
            red.copy(alpha = 0.55f),
            Offset(beamX + skew, 0f),
            Offset(beamX, botY),
            strokeWidth = 1.dp.toPx(),
        )

        // ---- 图标外圈：旋转金色刻度弧 + 朱砂红短弧 ----
        val rc = Offset(w * 0.5f, ringCyPx)
        val ringR = 93.dp.toPx()
        drawArc(
            color = gold.copy(alpha = 0.72f),
            startAngle = phase * 360f - 118f,
            sweepAngle = 248f,
            useCenter = false,
            topLeft = Offset(rc.x - ringR, rc.y - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
        )
        val redR = 81.dp.toPx()
        drawArc(
            color = red.copy(alpha = 0.92f),
            startAngle = -phase * 360f + 24f,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = Offset(rc.x - redR, rc.y - redR),
            size = Size(redR * 2f, redR * 2f),
            style = Stroke(width = 3.dp.toPx()),
        )

        // ---- 轨道上的三枚构成主义几何体：整圈公转 + 自转 ----
        for (i in 0 until 3) {
            val ang = phase * twoPi + i * (twoPi / 3f)
            val orbit = 112.dp.toPx() + (i % 2) * 7.dp.toPx()
            val cx = rc.x + cos(ang) * orbit
            val cy = rc.y + sin(ang) * orbit
            val sz = (5f + (i % 2) * 2f).dp.toPx()
            rotate(degrees = phase * 360f + i * 45f, pivot = Offset(cx, cy)) {
                when (i) {
                    0 -> drawRect(
                        color = red,
                        topLeft = Offset(cx - sz / 2f, cy - sz / 2f),
                        size = Size(sz, sz),
                    )
                    1 -> drawRect(
                        color = goldLight.copy(alpha = 0.9f),
                        topLeft = Offset(cx - sz * 0.42f, cy - sz * 0.42f),
                        size = Size(sz * 0.84f, sz * 0.84f),
                    )
                    else -> drawCircle(
                        color = gold.copy(alpha = 0.9f),
                        radius = sz * 0.34f,
                        center = Offset(cx, cy),
                    )
                }
            }
        }

        // ---- 底部构成线条（静态）：黑金 + 朱砂红斜切平行线 ----
        val baseY = h * 0.86f
        drawLine(
            gold.copy(alpha = 0.22f),
            Offset(0f, baseY),
            Offset(w * 0.58f, baseY - h * 0.035f),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            red.copy(alpha = 0.26f),
            Offset(w * 0.22f, baseY + h * 0.03f),
            Offset(w, baseY - h * 0.055f),
            strokeWidth = 1.5.dp.toPx(),
        )
        drawLine(
            gold.copy(alpha = 0.12f),
            Offset(0f, baseY + h * 0.075f),
            Offset(w * 0.40f, baseY + h * 0.05f),
            strokeWidth = 1.dp.toPx(),
        )
    }
}
