package com.zysher.ztv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * 应用信息页（v5.4.35 黑金动态重设计）：
 * - 整页纯黑底 + 缓慢流动的黑金极光/金尘动态背景（Canvas 轻量绘制）
 * - 顶部居中大圆角矩形应用图标（金色描边 + 柔光晕）
 * - 金色渐变「ZTV」标题、白色正文；
 * - 当前版本 / 版本号 / 包名 + 软件介绍（DeepSeek 全自动自主搭建，仅供逆向与调试学习，24 小时内自行删除）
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
    val gold = Color(0xFFF3CC7A)
    val goldDeep = Color(0xFFC8953A)
    val whiteSoft = Color.White.copy(alpha = 0.78f)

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
            .background(Color.Black),
    ) {
        GoldAuroraBackground(Modifier.matchParentSize())

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalImmersiveStatusHeight.current + 2.dp)
                .padding(horizontal = 24.dp)
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 返回按钮：纯黑页左上角，金色箭头
            Row(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable { exitWithWave() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Back,
                        contentDescription = "返回",
                        tint = gold,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // ---- 顶部居中：大圆角矩形应用图标 + 金色柔光 ----
            Box(
                Modifier.size(146.dp),
                contentAlignment = Alignment.Center,
            ) {
                val breathe by rememberInfiniteTransition(label = "aboutIconGlow")
                    .animateFloat(
                        initialValue = 0.72f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(2200, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "glow",
                    )
                Canvas(Modifier.matchParentSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0x66E8B45A).copy(alpha = 0.42f * breathe),
                                Color(0x22C8953A),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = size.minDimension / 2f,
                        ),
                        radius = size.minDimension / 2f,
                        center = center,
                    )
                }
                Box(
                    Modifier
                        .size(108.dp)
                        .clip(RoundedCornerShape(27.dp))
                        .background(Color(0xFF0D0B08))
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFFBE3AE),
                                    goldDeep,
                                    Color(0xFFF3CC7A),
                                    Color(0x66C8953A),
                                ),
                            ),
                            shape = RoundedCornerShape(27.dp),
                        )
                        .padding(5.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp)),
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

            Spacer(Modifier.height(18.dp))

            Text(
                text = "ZTV",
                style = TextStyle(
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 4.sp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFFE9B8),
                            Color(0xFFF3CC7A),
                            Color(0xFFD9A441),
                            Color(0xFFFFE3A6),
                        ),
                    ),
                ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "在线视频聚合播放",
                color = Color.White.copy(alpha = 0.58f),
                fontSize = 12.sp,
                letterSpacing = 2.sp,
            )

            Spacer(Modifier.height(28.dp))

            // ---- 版本信息卡（黑金半透 + 金色细描边）----
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xD90A0908))
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color(0x66F3CC7A),
                                Color(0x22F3CC7A),
                                Color(0x33C8953A),
                            ),
                        ),
                        shape = RoundedCornerShape(22.dp),
                    )
                    .padding(horizontal = 18.dp, vertical = 6.dp),
            ) {
                AboutInfoRow("当前版本", "v" + BuildConfig.VERSION_NAME, gold)
                GoldDivider()
                AboutInfoRow("版本号", BuildConfig.VERSION_CODE.toString(), Color.White)
                GoldDivider()
                AboutInfoRow("包名", context.packageName, Color.White)
            }

            Spacer(Modifier.height(18.dp))

            // ---- 软件介绍卡 ----
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xD90A0908))
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color(0x55F3CC7A),
                                Color(0x18F3CC7A),
                            ),
                        ),
                        shape = RoundedCornerShape(22.dp),
                    ),
            ) {
                Row(Modifier.fillMaxWidth().padding(18.dp)) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .height(112.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFFFBE3AE), goldDeep, Color(0x22D9A441)),
                                ),
                            ),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "关于本软件",
                            color = gold,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "本软件由 DeepSeek 全自动自主搭建、搜集数据而成，" +
                                "目的在于把网络上找到的公开接口整合到一个美观、顺手的界面里，" +
                                "供逆向分析与调试学习使用。\n\n" +
                                "全部内容来自第三方公开接口，本软件不存储、不分发任何媒体资源。" +
                                "如果你已经研究清楚，请在 24 小时内自行删除。",
                            color = whiteSoft,
                            fontSize = 13.5.sp,
                            lineHeight = 22.sp,
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = "仅供逆向与调试学习 · 请于 24 小时内自行删除",
                color = gold.copy(alpha = 0.62f),
                fontSize = 11.sp,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center,
            )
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
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 13.sp,
        )
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun GoldDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        Color(0x44F3CC7A),
                        Color(0x66F3CC7A),
                        Color(0x44F3CC7A),
                        Color.Transparent,
                    ),
                ),
            ),
    )
}

/**
 * 黑金动态背景：纯黑底上缓慢漂移的暖金极光 + 细微游动金尘。
 * 只画 2 层径向柔光 + 16 颗微尘，低开销；所有运动由单一 phase 驱动。
 */
@Composable
private fun GoldAuroraBackground(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "aboutGoldBg")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sweep",
    )
    Canvas(modifier) {
        drawRect(Color.Black)
        val w = size.width
        val h = size.height
        // 顶部流动暖金极光
        val cx1 = w * (0.18f + 0.64f * phase)
        val cy1 = h * (0.16f + 0.05f * sin(phase * 2f * PI).toFloat())
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x33F3CC7A),
                    Color(0x16C8953A),
                    Color.Transparent,
                ),
                center = Offset(cx1, cy1),
                radius = w * 0.92f,
            ),
            radius = w * 0.92f,
            center = Offset(cx1, cy1),
        )
        // 中下部反向流动的暗金柔光，与顶部形成呼吸层次
        val cx2 = w * (0.86f - 0.62f * phase)
        val cy2 = h * (0.62f + 0.07f * cos(phase * 2f * PI).toFloat())
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x2AD9A441),
                    Color(0x10F3CC7A),
                    Color.Transparent,
                ),
                center = Offset(cx2, cy2),
                radius = w * 0.78f,
            ),
            radius = w * 0.78f,
            center = Offset(cx2, cy2),
        )
        // 图标下方一条随呼吸明暗的金色光带（小心思：像金属反光扫过）
        val sweepX = w * (0.08f + 0.84f * sweep)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x22FFE7B0),
                    Color.Transparent,
                ),
                center = Offset(sweepX, h * 0.20f),
                radius = w * 0.34f,
            ),
            radius = w * 0.34f,
            center = Offset(sweepX, h * 0.20f),
        )
        // 16 颗缓慢浮动的金尘（确定性分布，避免随机数逐帧分配）
        val dust = 16
        for (i in 0 until dust) {
            val seed = i * 0.6180339f
            val px = w * ((seed + phase * (0.03f + 0.04f * (i % 3))) % 1f)
            val py = h * (((i * 0.371f) + phase * (0.025f + 0.018f * (i % 4))) % 1f)
            val twinkle = (0.45 + 0.55 * (0.5 + 0.5 * sin(phase * 2.0 * PI * (1.5 + i % 3) + i))).toFloat()
            drawCircle(
                color = Color(0xFFF3CC7A).copy(alpha = 0.10f + 0.16f * twinkle),
                radius = (0.8f + (i % 3) * 0.55f) * density,
                center = Offset(px, py),
            )
        }
    }
}
