package com.zysher.ztv.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * FlClash (prism_ui) 设计系统复刻 — 版式令牌全部取自其源码:
 * - Dock: 高 62 / 边距 21 / 内边 4, 药丸形, iOS 软阴影, 滑动透镜
 * - 分组卡: 圆角 26 (AppCorner.listGroup)
 * - 行: 水平 16 / 标题距 16 / 最小高 44 + 垂直 15.5, 分隔线缩进
 * - 小节头: 13sp onSurfaceVariant, 上距 35 (listSectionGap) / 下距 6
 */

// ---- 浮动液态玻璃 Dock (FlClash NavigationDock) ----

data class FlDockItem(val label: String, val icon: ImageVector)

@Composable
fun FlDock(
    items: List<FlDockItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isLight = scheme.background.luminance() > 0.5f
    val shape = RoundedCornerShape(50)

    BoxWithConstraints(
        modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 21.dp, top = 8.dp),
    ) {
        val cellW = maxWidth / items.size
        // 滑动透镜: FlClash _Lens — light: secondary tone90 α0.85, dark: 沉底深色
        val lensX by animateDpAsState(
            targetValue = cellW * selected + 4.dp,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
            label = "lensX",
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(62.dp)
                // iOS 软阴影 (dockShadows: blur24/α0.08 + blur3/α0.04, 暗色×3)
                .shadow(
                    elevation = 14.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (isLight) 0.10f else 0.30f),
                    spotColor = Color.Black.copy(alpha = if (isLight) 0.13f else 0.40f),
                )
                .clip(shape)
                // 玻璃底: 垂直渐变模拟厚度 (真 RenderEffect 模糊曾在该设备崩溃, 用分层透明替代)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            scheme.surface.copy(alpha = if (isLight) 0.96f else 0.94f),
                            scheme.surface.copy(alpha = if (isLight) 0.86f else 0.88f),
                        ),
                    ),
                )
                .border(0.75.dp, scheme.onSurface.copy(alpha = 0.07f), shape),
        ) {
            // 顶部玻璃高光 (specular highlight)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isLight) 0.22f else 0.07f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            // 透镜药丸 (barPadding 4)
            Box(
                Modifier
                    .offset(x = lensX)
                    .padding(vertical = 4.dp)
                    .width(cellW - 8.dp)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(
                        if (isLight) scheme.secondaryContainer.copy(alpha = 0.85f)
                        else scheme.onSurface.copy(alpha = 0.09f),
                    ),
            )
            // 目标项
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, it ->
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelect(i) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            it.icon,
                            contentDescription = it.label,
                            modifier = Modifier.size(24.dp),
                            tint = if (i == selected) scheme.onSurface else scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            it.label,
                            fontSize = 11.sp,
                            lineHeight = 12.sp,
                            maxLines = 1,
                            color = if (i == selected) scheme.onSurface else scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// ---- 页面标题 (FlClash ScaffoldBar: title3 左对齐, tonal 圆返回钮) ----

/** Tab 页大标题行 */
@Composable
fun FlTitleBar(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        action?.invoke()
    }
}

/** 二级页标题行: tonal 圆形返回按钮 + 标题 */
@Composable
fun FlPageHeader(title: String, onBack: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            FilledTonalIconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.ArrowBack,
                    contentDescription = "返回",
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Text(
            title,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = if (onBack != null) 14.dp else 8.dp),
        )
    }
}

// ---- iOS 风格分组列表 (FlClash generateSection / ListRow) ----

/** 小节头: 13sp onSurfaceVariant, 上距 listSectionGap(35), 下距 6 */
@Composable
fun FlSectionHeader(title: String, modifier: Modifier = Modifier, first: Boolean = false) {
    Text(
        title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(
            start = 32.dp,
            end = 32.dp,
            top = if (first) 10.dp else 24.dp,
            bottom = 6.dp,
        ),
    )
}

/** 分组卡: 圆角 26 (AppCorner.listGroup), surfaceContainer */
@Composable
fun FlGroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
        content = content,
    )
}

/** 列表行 (FlClash ListRow): leading 图标 onSurfaceVariant / 标题 / 尾部值 + chevron */
@Composable
fun FlItemRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = Color.Unspecified,
    subtitle: String? = null,
    value: String? = null,
    chevron: Boolean = false,
    divider: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Column(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 16.dp)
                .heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = if (iconTint == Color.Unspecified) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        iconTint
                    },
                )
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (value != null) {
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            trailing?.invoke(this)
            if (chevron) {
                Icon(
                    Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .size(22.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (divider) {
            HorizontalDivider(
                Modifier.padding(start = if (icon != null) 56.dp else 16.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )
        }
    }
}
