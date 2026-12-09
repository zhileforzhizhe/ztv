package com.zysher.ztv.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val ZtvBlue = Color(0xFF4E7AC7)
private val ZtvBlueDark = Color(0xFF9CC0F5)
private val Teal = Color(0xFF2E9E8F)

@Composable
fun ZtvTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(
            primary = ZtvBlueDark,
            secondary = Color(0xFF7FA8E0),
            tertiary = Color(0xFF6BC9BB),
            surface = Color(0xFF151A21),
            background = Color(0xFF10141B),
        )
        else -> lightColorScheme(
            primary = ZtvBlue,
            secondary = Color(0xFF3D5F94),
            tertiary = Teal,
        )
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content,
    )
}
