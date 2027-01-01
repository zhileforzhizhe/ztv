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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
 * 应用信息页（v5.4.38 iOS 极简风 · 纯黑 × 暖金）：
 * - 纯黑底 + 极克制的暖金环境光晕（缓慢呼吸、位置做周期小幅漂移），无多余装饰
 * - iOS 分组卡片风格：大圆角、细描边、发丝分割线、充足留白
 * - 背景动效全部由同一 0→1 线性 phase 驱动，位置与亮度均为 sin/cos(2π·phase)
 *   的周期函数，phase 回到 0 与 1 时严格重合，复位循环无缝
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val wave = LocalWaveTransition.current
    val scope = rememberCoroutineScope()
    val dark = isInDarkTheme()
    val waveBase = monetWaveColor(MiuixTheme.colorScheme.primary)
    val wavePalette = remember(dark, waveBase) {
        WavePalette.from(waveBase, dark)
    }
    val gold = Color(0xFFD9B26A)
    val goldLight = Color(0xFFF2D9A4)
    val goldDeep = Color(0xFFB8893C)
    val textMain = Color(0xFFF2EEE6)
    val textSub = Color(0xFF9C958A)
    val cardBg = Color(0xD9141210)
    val hairline = Color(0xFFD9B26A).copy(alpha = 0.13f)
    val statusH = LocalImmersiveStatusHeight.current
    val density = LocalDensity.current
    val glowCyPx = with(density) { (statusH + 92.dp).toPx() }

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
        GoldAmbientBackdrop(Modifier.matchParentSize(), glowCyPx)

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = statusH + 4.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 38.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // iOS 风格：无边框纯箭头返回，保留 44dp 触控热区
            Row(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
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

            Spacer(Modifier.height(2.dp))

            // ---- 顶部居中大图标：iOS 圆角矩形 + 细金边 ----
            Box(
                Modifier
                    .size(118.dp)
                    .clip(RoundedCornerShape(27.dp))
                    .background(Color(0xFF0E0C0A))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                goldLight.copy(alpha = 0.80f),
                                gold.copy(alpha = 0.48f),
                                goldDeep.copy(alpha = 0.72f),
                            ),
                        ),
                        shape = RoundedCornerShape(27.dp),
                    )
                    .padding(4.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(23.dp)),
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

            Spacer(Modifier.height(20.dp))

            Text(
                text = "ZTV",
                color = goldLight,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "在线视频聚合播放器",
                color = textSub,
                fontSize = 13.sp,
                letterSpacing = 1.2.sp,
            )

            Spacer(Modifier.height(32.dp))

            // ---- 版本信息卡：iOS 分组列表 ----
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardBg)
                    .border(0.8.dp, Color(0xFFD9B26A).copy(alpha = 0.16f), RoundedCornerShape(20.dp)),
            ) {
                AboutInfoRow("当前版本", "v" + BuildConfig.VERSION_NAME, goldLight)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp)
                        .height(0.7.dp)
                        .background(hairline),
                )
                AboutInfoRow("版本号", BuildConfig.VERSION_CODE.toString(), textMain)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp)
                        .height(0.7.dp)
                        .background(hairline),
                )
                AboutInfoRow("包名", context.packageName, textMain, valueSize = 13.5f)
            }

            Spacer(Modifier.height(24.dp))

            // ---- 关于本软件：分组标题 + 内容卡 ----
            Text(
                text = "关于本软件",
                color = gold.copy(alpha = 0.78f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, bottom = 8.dp),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardBg)
                    .border(0.8.dp, Color(0xFFD9B26A).copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 17.dp),
            ) {
                Text(
                    text = "本软件由 DeepSeek 全自动自主搭建、搜集数据而成，" +
                        "目的在于把网络上找到的公开接口整合到一个美观、顺手的界面里，" +
                        "供研究分析与调试学习使用。\n\n" +
                        "全部内容来自第三方公开接口，本软件不存储、不分发任何媒体资源。" +
                        "如果你已经研究清楚，请在 24 小时内自行删除。",
                    color = textMain.copy(alpha = 0.82f),
                    fontSize = 14.sp,
                    lineHeight = 23.sp,
                )
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = "仅供研究与调试学习 · 请于 24 小时内自行删除",
                color = textSub.copy(alpha = 0.78f),
                fontSize = 11.5.sp,
                letterSpacing = 0.5.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AboutInfoRow(
    label: String,
    value: String,
    valueColor: Color,
    valueSize: Float = 14.5f,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Color(0xFFF2EEE6),
            fontSize = 15.sp,
        )
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(14.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = valueSize.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
        )
    }
}

/**
 * 纯黑 + 暖金环境光背景（iOS 极简）。
 * 动效全部是 sin/cos(2π·phase) 的周期函数：亮度呼吸与位置微漂移在
 * phase=1 时与 phase=0 完全一致，无限循环复位无任何跳变。
 */
@Composable
private fun GoldAmbientBackdrop(modifier: Modifier = Modifier, glowCyPx: Float) {
    val phase by rememberInfiniteTransition(label = "aboutAmbient").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val twoPi = 2f * PI.toFloat()
        val p = phase * twoPi
        val warm = Color(0xFFE3BC70)
        val warmDeep = Color(0xFFB8893C)

        drawRect(Color.Black)

        // 顶部图标背后的一团暖金柔光：缓慢呼吸 + 轻微游移
        val breath = 0.88f + 0.12f * sin(p)
        val cx1 = w * 0.5f + sin(p) * w * 0.025f
        val cy1 = glowCyPx + cos(p) * h * 0.010f
        val r1 = w * 0.86f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    warm.copy(alpha = 0.15f * breath),
                    warmDeep.copy(alpha = 0.045f * breath),
                    Color.Transparent,
                ),
                center = Offset(cx1, cy1),
                radius = r1,
            ),
            radius = r1,
            center = Offset(cx1, cy1),
        )

        // 下半屏极淡的第二层暖光，与顶部形成纵深，不抢内容
        val cx2 = w * (0.84f + 0.04f * cos(p))
        val cy2 = h * (0.74f + 0.03f * sin(p))
        val r2 = w * 0.72f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    warmDeep.copy(alpha = 0.060f),
                    Color.Transparent,
                ),
                center = Offset(cx2, cy2),
                radius = r2,
            ),
            radius = r2,
            center = Offset(cx2, cy2),
        )

        // 左下角一点极淡回光，让纯黑不至于死板
        val cx3 = w * (0.10f + 0.03f * sin(p + 1.6f))
        val cy3 = h * (0.92f + 0.02f * cos(p))
        val r3 = w * 0.58f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    warm.copy(alpha = 0.035f),
                    Color.Transparent,
                ),
                center = Offset(cx3, cy3),
                radius = r3,
            ),
            radius = r3,
            center = Offset(cx3, cy3),
        )
    }
}
