package com.zysher.ztv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zysher.ztv.BuildConfig
import com.zysher.ztv.ui.fx.LocalWaveTransition
import com.zysher.ztv.ui.fx.WavePalette
import com.zysher.ztv.ui.theme.LocalEnableBlur
import com.zysher.ztv.ui.theme.isInDarkTheme
import com.zysher.ztv.ui.util.TopImmersiveBar
import com.zysher.ztv.ui.util.monetActive
import com.zysher.ztv.ui.util.monetBarTint
import com.zysher.ztv.ui.util.monetBarSolid
import com.zysher.ztv.ui.util.monetGradient
import com.zysher.ztv.ui.util.monetWaveColor
import com.zysher.ztv.ui.util.rememberBlurBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import com.zysher.ztv.ui.util.GlassCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 应用信息页（v5.0.3）：设置页「当前版本 / 包名」点进来的详情页。
 * 进/出都走扭曲波过渡（WaveTransition，dsh-go 同款）：进入 = 波从屏幕
 * 底部横条向上扫开详情页；返回 = 波从屏幕顶部向下把详情页收走。
 * 低版本（AGSL 不可用）自动降级为快照淡出，路由切换不受影响。
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val wave = LocalWaveTransition.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val monetOn = monetActive()
    val barTint = monetBarTint()

    // 波调色板：v5.0.4 取莫奈背景色（无取色回退主题主色），过场与页面背景同源
    val dark = isInDarkTheme()
    val waveBase = monetWaveColor(MiuixTheme.colorScheme.primary)
    val wavePalette = remember(dark, waveBase) {
        WavePalette.from(waveBase, dark)
    }

    // 退出 = 反向波收走本页（返回键/顶栏返回同路径）
    fun exitWithWave() {
        // v5.4.7: 退出应用信息页震感（进出成对）
        com.zysher.ztv.ui.util.Haptics.tap()
        val activity = context as? android.app.Activity
        if (activity != null) {
            scope.launch { wave.exit(activity, wavePalette) { onBack() } }
        } else {
            onBack()
        }
    }
    BackHandler { exitWithWave() }

    // v5.4.4 残影修复: 根容器补实底（containerColor=Transparent 后半透明渐变下无实底,
    // 推入页透出 MainApp 页面 = 用户看到的"上一页残影"）
    Box(
        Modifier
            .fillMaxSize()
            .background(top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.background),
    ) {
        // v5.4.2: 渐变画在 Scaffold 后 + 顶栏纯透明（颜色统一）
        Box(Modifier.matchParentSize().monetGradient())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopImmersiveBar(backdrop, tint = if (monetOn) barTint else null) {
                    TopAppBar(
                        color = Color.Transparent,
                        title = "应用信息",
                        navigationIcon = {
                            MiuixIconButton(onClick = {
                                com.zysher.ztv.ui.util.Haptics.tap()
                                exitWithWave()
                            }) {
                                MiuixIcon(imageVector = MiuixIcons.Back, contentDescription = "返回")
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            popupHost = { },
        ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                    .padding(top = innerPadding.calculateTopPadding())
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .padding(horizontal = 12.dp),
            ) {
                Spacer(Modifier.height(12.dp))

                // ---- 应用卡：名称 + 一句话 ----
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                    ) {
                        Text(
                            "ZTV",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "在线视频聚合播放",
                            style = MaterialTheme.typography.bodySmall,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                    }
                }

                // ---- 版本信息卡 ----
                GlassCard(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "当前版本",
                        summary = "v" + BuildConfig.VERSION_NAME,
                    )
                    ArrowPreference(
                        title = "版本号",
                        summary = BuildConfig.VERSION_CODE.toString(),
                    )
                    ArrowPreference(
                        title = "包名",
                        summary = context.packageName,
                    )
                }

                // ---- 个人主页卡 ----
                GlassCard(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                ) {
                    ArrowPreference(
                        title = "个人主页",
                        summary = "zhileforzhizhe.github.io",
                        onClick = {
                            com.zysher.ztv.ui.util.Haptics.tap()
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse("https://zhileforzhizhe.github.io"),
                                    ),
                                )
                            }
                        },
                    )
                }

                Text(
                    "ZTV · 在线视频聚合播放。" +
                        "全部内容来自第三方公开接口，本应用不存储、不分发任何媒体资源。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                )
            }
        }
        }
    }
    }

