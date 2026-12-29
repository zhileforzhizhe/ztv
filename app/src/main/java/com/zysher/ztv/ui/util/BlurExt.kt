package com.zysher.ztv.ui.util

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.shader.isRenderEffectSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** KernelSU BlurExt.kt 同款：顶栏/底栏液态玻璃模糊 */
@Composable
fun rememberBlurBackdrop(enableBlur: Boolean): LayerBackdrop? {
    if (!enableBlur || !isRenderEffectSupported()) return null
    val surfaceColor = MiuixTheme.colorScheme.surface
    return rememberLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }
}

@Composable
fun BlurredBar(
    backdrop: LayerBackdrop?,
    blurActive: Boolean = true,
    /** 保留参数兼容调用点（v5.4.5 起顶栏完全透明，不再着色） */
    tint: Color? = null,
    content: @Composable () -> Unit,
) {
    // v5.4.24: 恢复玻璃模糊。v5.4.5 全透明改动原本只针对顶栏，但 BlurredBar
    // 是顶/底栏共用工具被一起掏空 → 关掉悬浮底栏后，非悬浮底栏在模糊开关
    // 开着时变成全透明(隔着内容看不清)，关模糊反而变不透明纯色。
    // 现在仅 BottomBar 调用：有 backdrop(模糊开且设备支持) → textureBlur
    // 液态玻璃底；无 backdrop → content 自己画不透明 surface。
    if (backdrop == null || !blurActive) {
        content()
        return
    }
    val surface = MiuixTheme.colorScheme.surface
    Box(
        Modifier.fillMaxWidth().textureBlur(
            backdrop = backdrop,
            shape = RectangleShape,
            blurRadius = 24f,
            colors = BlurColors(
                blendColors = listOf(
                    BlendColorEntry(color = surface.copy(alpha = 0.58f)),
                ),
            ),
        ),
    ) {
        content()
    }
}

/**
 * v5.4.8 推送页沉浸顶栏（回归 v5.4.5 全透明）：
 * v5.4.7 曾在此加 progressiveTextureBlur 渐变模糊带——用户实测在主题设置/
 * 声音设置/搜索历史/下载管理等推送页与背景形成**色块断层**（模糊带与
 * 透出的页面背景色不一致）。这些页面背景是静态渐变（无滚动内容穿过顶栏），
 * 模糊没有信息价值只有色差，全部回归全透明：
 * 只补 app 状态栏沉浸占位（系统状态栏已全局隐藏），标题直接浮在背景上。
 * backdrop/tint 参数保留只是兼容既有调用点签名，不再使用。
 * 渐变模糊带只保留在主屏 MainApp（那里才有滚动内容需要渐进虚化）。
 */
@Composable
fun TopImmersiveBar(
    backdrop: LayerBackdrop?,
    tint: Color? = null,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(LocalImmersiveStatusHeight.current))
        content()
    }
}

/**
 * v5.4.7 玻璃设置面板：替换纯白 Card——保持 miuix Card 原有圆角/内边距，
 * 容器换半透明玻璃底 + 发丝描边，莫奈渐变从面板后透出（"玻璃"而非"白板"）。
 * 面板后只有页面渐变背景（无滚动内容），半透明即达玻璃观感，
 * 不用 textureBlur（面板在 layerBackdrop 取样层内, blur 会自引用爆栈）。
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surface = MiuixTheme.colorScheme.surface
    val radius = CardDefaults.CornerRadius
    Card(
        modifier = modifier.border(
            0.75.dp,
            surface.copy(alpha = 0.42f),
            RoundedCornerShape(radius),
        ),
        colors = CardDefaults.defaultColors(
            color = surface.copy(alpha = 0.55f),
            contentColor = MiuixTheme.colorScheme.onSurface,
        ),
        content = content,
    )
}

/**
 * v5.4.2 液态玻璃筛选胶囊：浮在封面流上（榜单日/周榜、分类筛选）。
 * v5.4.4 性能重做：**去掉 textureBlur**——分类页 GlassPanel 里会有 20+ 个
 * chip 同时组合，每个独立模糊层 = GPU 每帧 20+ 次高斯模糊，1.5G 低端机
 * 直接卡死。改半透明底 + 细描边模拟玻璃（30dp 高的胶囊上 20f blur 与
 * 纯色肉眼几乎无差）。大容器 GlassPanel 保留 blur（单实例无负担）。
 * 选中态主色填充。点击自带震动反馈。
 */
@Composable
fun GlassChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
) {
    val shape = RoundedCornerShape(50)
    val surface = MiuixTheme.colorScheme.surface
    Box(
        Modifier
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(MiuixTheme.colorScheme.primary)
                } else {
                    Modifier
                        .background(surface.copy(0.66f))
                        .border(0.75.dp, surface.copy(0.40f), shape)
                },
            )
            .clickable {
                Haptics.tap()
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            label,
            color = if (selected) MiuixTheme.colorScheme.onPrimary
            else MiuixTheme.colorScheme.onSurface,
            fontSize = 13.sp,
        )
    }
}

/**
 * v5.4.2 大玻璃圆角容器（分类筛选器整块包裹）：与屏幕边缘留距不接触，
 * textureBlur 让容器后的封面流以高斯模糊透出（液态玻璃大矩形）；
 * 无 blur 支持回退半透明底。
 */
@Composable
fun GlassPanel(
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val surface = MiuixTheme.colorScheme.surface
    Box(
        modifier
            .clip(shape)
            .then(
                if (backdrop != null) {
                    Modifier.textureBlur(
                        backdrop = backdrop,
                        shape = shape,
                        blurRadius = 22f,
                        colors = BlurColors(
                            blendColors = listOf(
                                BlendColorEntry(color = surface.copy(0.55f)),
                            ),
                        ),
                    )
                } else {
                    Modifier.background(surface.copy(0.72f))
                },
            )
            .padding(12.dp),
    ) {
        content()
    }
}
