package com.zysher.ztv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.zysher.ztv.R

/**
 * 启动遮罩（prelook SplashScreen 同款结构）。
 *
 * 冷启动时 starting window（清单 AppTheme → splash_window layer-list）显示的
 * 就是同一个 logo 矢量（splash_logo.xml 深色 / splash_logo_light.xml 浅色），
 * starting window 与 Compose 遮罩像素级重合，交接无跳变。
 * 退场由 App 根部做慢速淡出（600ms EaseOutCubic）。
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
        )
    }
}
