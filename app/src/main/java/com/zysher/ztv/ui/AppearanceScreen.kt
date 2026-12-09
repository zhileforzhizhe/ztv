package com.zysher.ztv.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.ui.theme.ColorStyle
import com.zysher.ztv.ui.theme.ThemePrefs
import com.zysher.ztv.ui.theme.ThemeMode

/**
 * 外观设置 — 参照 FlClash ThemeView:
 * 实时预览 / 外观模式 / 纯黑 / 主题色板(含动态取色) / 色彩风格 / 文字大小
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(vm: AppViewModel, onBack: () -> Unit) {
    val prefs by vm.themePrefs.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        TopAppBar(
            title = { Text("外观", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                androidx.compose.material3.IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                }
            },
        )

        // ---- 实时预览 (FlClash ThemeLivePreview) ----
        ThemePreviewCard(prefs)
        SectionSpacing()

        // ---- 外观模式 ----
        SettingCard(title = "外观模式") {
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                val modes = listOf(
                    ThemeMode.SYSTEM to "跟随系统",
                    ThemeMode.LIGHT to "浅色",
                    ThemeMode.DARK to "深色",
                )
                modes.forEachIndexed { i, (mode, label) ->
                    SegmentedButton(
                        selected = prefs.mode == mode,
                        onClick = { vm.updateTheme { it.copy(mode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                        label = { Text(label) },
                    )
                }
            }
        }
        SectionSpacing()

        // ---- 纯黑模式 ----
        SwitchCard(
            title = "纯黑模式",
            desc = "深色下使用纯黑背景（AMOLED 省电）",
            checked = prefs.pureBlack,
            onChecked = { v -> vm.updateTheme { it.copy(pureBlack = v) } },
        )
        SectionSpacing()

        // ---- 主题色 ----
        SettingCard(title = "主题色") {
            val pc = prefs.primaryColor
            Text(
                if (pc == null) "跟随系统（Material You 动态取色）"
                else "色板 · %06X".format(pc and 0xFFFFFF),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            ColorSwatches(
                selected = prefs.primaryColor,
                onSelect = { c -> vm.updateTheme { it.copy(primaryColor = c) } },
            )
        }
        SectionSpacing()

        // ---- 色彩风格 ----
        SettingCard(title = "色彩风格") {
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                val styles = listOf(ColorStyle.VIVID to "鲜艳", ColorStyle.SOFT to "柔和")
                styles.forEachIndexed { i, (style, label) ->
                    SegmentedButton(
                        selected = prefs.colorStyle == style,
                        onClick = { vm.updateTheme { it.copy(colorStyle = style) } },
                        shape = SegmentedButtonDefaults.itemShape(i, styles.size),
                        label = { Text(label) },
                    )
                }
            }
        }
        SectionSpacing()

        // ---- 文字大小 ----
        SettingCard(title = "文字大小") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("A", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = ThemePrefs.FONT_SCALES.indexOfFirst { it.first == prefs.fontScale }
                        .coerceAtLeast(0).toFloat(),
                    onValueChange = { idx ->
                        val i = idx.toInt().coerceIn(ThemePrefs.FONT_SCALES.indices)
                        vm.updateTheme { it.copy(fontScale = ThemePrefs.FONT_SCALES[i].first) }
                    },
                    steps = ThemePrefs.FONT_SCALES.size - 2,
                    valueRange = 0f..(ThemePrefs.FONT_SCALES.size - 1).toFloat(),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                )
                Text("A", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                "当前: " + (ThemePrefs.FONT_SCALES.firstOrNull { it.first == prefs.fontScale }?.second
                    ?: "标准"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp),
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}

/** FlClash ThemeLivePreview 的简化版: 当前配色下的迷你界面预览 */
@Composable
private fun ThemePreviewCard(prefs: ThemePrefs) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text("Z", color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("ZTV", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                Text(
                    when {
                        prefs.primaryColor == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                            "动态取色"
                        prefs.primaryColor == null -> "默认蓝"
                        else -> "#%06X".format(prefs.primaryColor and 0xFFFFFF)
                    } + " · " + when (prefs.mode) {
                        ThemeMode.SYSTEM -> "跟随系统"
                        ThemeMode.LIGHT -> "浅色"
                        ThemeMode.DARK -> "深色"
                    } + if (prefs.pureBlack) " · 纯黑" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        // 迷你界面: 卡片条 + 按钮 + 指示条
        Box(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .height(26.dp)
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text("主要按钮", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary)
            }
            Box(
                Modifier
                    .height(26.dp)
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("次要按钮", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** FlClash 色板: 跟随系统 + 8 色网格, 选中描边 */
@Composable
private fun ColorSwatches(selected: Long?, onSelect: (Long?) -> Unit) {
    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Swatch(
                color = if (dynamicAvailable) MaterialTheme.colorScheme.primary
                else ThemePrefs.DEFAULT_PRIMARY_COLOR.let { Color(it.toInt()) },
                label = if (dynamicAvailable) "动态" else "默认",
                selected = selected == null,
                onClick = { onSelect(null) },
                modifier = Modifier.weight(1f),
            )
            ThemePrefs.PALETTE.take(4).forEach { c ->
                Swatch(
                    color = Color(c.toInt()),
                    selected = selected == c,
                    onClick = { onSelect(c) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ThemePrefs.PALETTE.drop(4).forEach { c ->
                Swatch(
                    color = Color(c.toInt()),
                    selected = selected == c,
                    onClick = { onSelect(c) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Swatch(
    color: Color,
    label: String = "",
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(color)
                .then(
                    if (selected) Modifier.border(
                        3.dp, MaterialTheme.colorScheme.primary, CircleShape,
                    ) else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(color),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---- 通用卡片 ----

@Composable
fun SettingCard(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            content()
        }
    }
}

@Composable
fun SwitchCard(title: String, desc: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    SettingCard(title = title) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onChecked(!checked) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title)
                Text(
                    desc,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = checked, onCheckedChange = onChecked)
        }
    }
}

@Composable
fun SectionSpacing() {
    Spacer(Modifier.height(16.dp))
}
