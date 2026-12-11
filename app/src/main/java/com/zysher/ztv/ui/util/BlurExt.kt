package com.zysher.ztv.ui.util

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop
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
    /** v5.0.3: 顶栏跟随莫奈背景着色——玻璃模糊层上再叠一层主色，顶栏随背景渐变 */
    tint: Color? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = if (blurActive && backdrop != null) {
            Modifier.textureBlur(
                backdrop = backdrop,
                shape = RectangleShape,
                blurRadius = 25f,
                colors = BlurColors(
                    blendColors = listOf(
                        BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(0.87f)),
                    ),
                ),
            )
        } else {
            Modifier
        },
    ) {
        // 玻璃上叠莫奈主色（半透明）：玻璃质感保留，颜色跟随背景渐变
        if (tint != null && blurActive && backdrop != null) {
            Box(Modifier.matchParentSize().background(tint))
        }
        content()
    }
}

/**
 * v5.4.2 液态玻璃筛选胶囊：浮在封面流上（榜单日/周榜、分类筛选），
 * textureBlur 取样封面流做高斯模糊——按钮背景透出模糊的封面流；
 * 无 blur 支持的设备回退半透明底色（仍可读）。选中态主色填充。
 */
@Composable
fun GlassChip(
    backdrop: LayerBackdrop?,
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
                when {
                    selected -> Modifier.background(MiuixTheme.colorScheme.primary)
                    backdrop != null -> Modifier.textureBlur(
                        backdrop = backdrop,
                        shape = shape,
                        blurRadius = 20f,
                        colors = BlurColors(
                            blendColors = listOf(
                                BlendColorEntry(color = surface.copy(0.58f)),
                            ),
                        ),
                    )
                    else -> Modifier.background(surface.copy(0.80f))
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
