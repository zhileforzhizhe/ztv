package com.zysher.ztv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.ui.theme.ThemeMode

/** 设置 — FlClash ToolsView 复刻: 分组卡列表 (圆角26 / 行52 / 小节头13sp) */
@Composable
fun SettingsScreen(vm: AppViewModel, onBack: () -> Unit, onOpenAppearance: () -> Unit) {
    val context = LocalContext.current
    val search by vm.search.collectAsStateWithLifecycle()
    val theme by vm.themePrefs.collectAsStateWithLifecycle()

    fun versionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        FlPageHeader("设置", onBack = onBack)

        // ---- 外观 ----
        FlSectionHeader("外观", first = true)
        FlGroupCard {
            FlItemRow(
                icon = Icons.Filled.Star,
                title = "外观与主题",
                value = when (theme.mode) {
                    ThemeMode.SYSTEM -> "跟随系统"
                    ThemeMode.LIGHT -> "浅色"
                    ThemeMode.DARK -> "深色"
                } + if (theme.pureBlack) " · 纯黑" else "",
                chevron = true,
                onClick = onOpenAppearance,
            )
        }

        // ---- 数据 ----
        FlSectionHeader("数据")
        FlGroupCard {
            FlItemRow(
                icon = Icons.Filled.Delete,
                title = "清除搜索历史",
                value = "${search.history.size} 条",
                onClick = vm::clearHistory,
            )
        }

        // ---- 关于 ----
        FlSectionHeader("关于")
        FlGroupCard {
            FlItemRow(
                icon = Icons.Filled.Info,
                title = "版本",
                value = versionName(),
                divider = true,
            )
            FlItemRow(
                title = "包名",
                value = context.packageName,
                divider = true,
            )
            FlItemRow(
                title = "数据来源",
                value = "苹果CMS 聚合接口",
            )
        }

        Text(
            "ZTV 为个人学习用途的逆向工程演示客户端，" +
                "全部内容来自第三方公开接口，本应用不存储、不分发任何媒体资源。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 20.dp),
        )
        Spacer(Modifier.height(32.dp))
    }
}
