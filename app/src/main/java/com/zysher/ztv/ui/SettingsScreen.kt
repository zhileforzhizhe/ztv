package com.zysher.ztv.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zysher.ztv.AppViewModel
import com.zysher.ztv.ui.theme.ThemeMode
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference

/**
 * 设置 — KSU SettingPagerMiuix 结构复刻:
 * Scaffold + GlassTopAppBar + LazyColumn + Card 分组 + Preference 组件
 */
@Composable
fun SettingsScreen(vm: AppViewModel, onOpenAppearance: () -> Unit) {
    val context = LocalContext.current
    val search by vm.search.collectAsStateWithLifecycle()
    val theme by vm.themePrefs.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()

    fun versionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    Scaffold(
        topBar = {
            GlassTopAppBar(
                title = "设置",
                backdrop = null,
                scrollBehavior = scrollBehavior,
            )
        },
        popupHost = { },
    ) { innerPadding ->
        LazyColumn(
            Modifier
                .fillMaxWidth()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = innerPadding,
        ) {
            item {
                // ---- 界面 ----
                Card(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "外观与主题",
                        summary = (
                            when (theme.mode) {
                                ThemeMode.SYSTEM -> "跟随系统"
                                ThemeMode.LIGHT -> "浅色"
                                ThemeMode.DARK -> "深色"
                            }
                            ) + if (theme.pureBlack) " · 纯黑" else "",
                        onClick = onOpenAppearance,
                    )
                }

                // ---- 数据 ----
                Card(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "清除搜索历史",
                        summary = "${search.history.size} 条记录",
                        onClick = vm::clearHistory,
                    )
                }

                // ---- 关于 ----
                Card(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "版本",
                        summary = versionName(),
                    )
                    ArrowPreference(
                        title = "包名",
                        summary = context.packageName,
                    )
                    ArrowPreference(
                        title = "数据来源",
                        summary = "苹果CMS 聚合接口",
                    )
                }

                Text(
                    "ZTV 为个人学习用途的逆向工程演示客户端，" +
                        "全部内容来自第三方公开接口，本应用不存储、不分发任何媒体资源。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 20.dp),
                )
                Spacer(Modifier.height(96.dp))
            }
        }
    }
}
