package com.zysher.ztv.ui.util

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Date
import android.text.format.DateFormat

/**
 * v5.4.7 全局沉浸状态栏：
 * 系统状态栏被 MainActivity 隐藏（任何页面不再显示系统时间/电量），
 * 由 [AppStatusBar] 在应用根部自绘时间+电量（iOS 状态栏同款观感）。
 *
 * - [LocalImmersiveStatusHeight]：隐藏前捕获的真实状态栏高度（dp）。
 *   隐藏后 WindowInsets.statusBars 归零，所有原 statusBarsPadding() 的占位
 *   改读此值，布局与隐藏前完全一致。
 * - [TopFadeExtra]：顶部 iOS 式渐变模糊带在状态栏之下再延伸的高度。
 * - [AppStatusBarState.visible]：播放器全屏时置 false 隐藏自绘状态栏。
 */

/** 沉浸后顶栏占位高度（= 隐藏前真实状态栏高度） */
val LocalImmersiveStatusHeight = staticCompositionLocalOf { 30.dp }

/** 顶部渐变模糊带：状态栏之下再渐隐的距离 */
val TopFadeExtra = 36.dp

/** 自绘状态栏可见性（播放器全屏沉浸时隐藏） */
object AppStatusBarState {
    var visible by mutableStateOf(true)
}

/**
 * 自绘沉浸状态栏：左时间 · 右电量（自绘电池图标）。
 * 15s 轮询刷新（时间分钟粒度足够，电量变化不频繁）；
 * 背景透明——衬在页面顶部渐变模糊带/顶栏玻璃上。
 */
@Composable
fun AppStatusBar(
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    height: Dp? = null,
) {
    val context = LocalContext.current
    val statusH = LocalImmersiveStatusHeight.current
    val fg = MaterialTheme.colorScheme.onBackground

    var timeText by remember { mutableStateOf("") }
    var batteryPct by remember { mutableIntStateOf(100) }
    var charging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            timeText = DateFormat.getTimeFormat(context).format(Date())
            runCatching {
                context.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                )?.let { it ->
                    val level = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                    if (level >= 0 && scale > 0) {
                        batteryPct = (level * 100f / scale).toInt().coerceIn(0, 100)
                    }
                    val status = it.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                }
            }
            delay(15_000)
        }
    }

    if (centered) {
        // v5.4.30: 全屏播放器底部播放条正下方居中——时间与电量挨在一起
        Row(
            modifier
                .fillMaxWidth()
                .height(height ?: 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                timeText,
                color = fg,
                fontSize = 12.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            )
            Spacer(Modifier.width(8.dp))
            if (charging) {
                Text("⚡", color = fg, fontSize = 11.sp)
                Spacer(Modifier.width(2.dp))
            }
            Text(
                "$batteryPct%",
                color = fg,
                fontSize = 12.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            )
            Spacer(Modifier.width(4.dp))
            BatteryGlyph(
                level = batteryPct,
                tint = fg,
                modifier = Modifier.size(width = 20.dp, height = 10.dp),
            )
        }
    } else Row(
        modifier
            .fillMaxWidth()
            .height(height ?: statusH),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 时间（左，iOS 同位）
        Text(
            timeText,
            color = fg,
            fontSize = 14.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            modifier = Modifier.padding(start = 28.dp),
        )
        Spacer(Modifier.weight(1f))
        if (charging) {
            // 充电闪电
            Text("⚡", color = fg, fontSize = 13.sp)
            Spacer(Modifier.width(2.dp))
        }
        Text(
            "$batteryPct%",
            color = fg,
            fontSize = 13.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
        )
        Spacer(Modifier.width(5.dp))
        BatteryGlyph(
            level = batteryPct,
            tint = fg,
            modifier = Modifier
                .padding(end = 28.dp)
                .size(width = 23.dp, height = 12.dp),
        )
    }
}

/** 自绘电池图标：圆角外壳 + 电量填充 + 正极小帽（随电量真实变化） */
@Composable
private fun BatteryGlyph(level: Int, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.7.dp.toPx()
        val capW = w * 0.07f
        val bodyW = w - capW - stroke
        val r = CornerRadius(h * 0.32f)
        // 外壳
        drawRoundRect(
            color = tint,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(bodyW - stroke, h - stroke),
            cornerRadius = r,
            style = Stroke(stroke),
        )
        // 电量填充
        val inset = stroke * 1.5f
        val fillW = ((bodyW - inset * 2) * level / 100f).coerceAtLeast(0f)
        if (fillW > 0f) {
            drawRoundRect(
                color = tint,
                topLeft = Offset(inset, inset),
                size = Size(fillW, h - inset * 2),
                cornerRadius = CornerRadius(h * 0.18f),
            )
        }
        // 正极小帽
        drawRoundRect(
            color = tint,
            topLeft = Offset(bodyW + stroke * 0.4f, h * 0.26f),
            size = Size(capW, h * 0.48f),
            cornerRadius = CornerRadius(1f),
        )
    }
}
