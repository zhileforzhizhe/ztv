package com.zysher.ztv.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.zysher.ztv.data.VideoItem

/** 海报卡片（网格内自适应宽度）——按压 0.96 缩放，松手弹回（连贯手感） */
@Composable
fun PosterCard(item: VideoItem, modifier: Modifier = Modifier, onClick: (VideoItem) -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = 900f,
        ),
        label = "posterScale",
    )
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(interactionSource = interaction, indication = null) {
                com.zysher.ztv.ui.util.Haptics.tap()
                onClick(item)
            },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = item.pic,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.remarks.isNotBlank()) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(
                        item.remarks,
                        color = Color.White,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            item.name,
            // 片名加大一档+中等字重(全软件字偏小的主诉点); 直读 miuix 色板显式色防桥接问题
            color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

/** 视频网格（自动加载更多） */
@Composable
fun VideoGrid(
    items: List<VideoItem>,
    modifier: Modifier = Modifier,
    onLoadMore: (() -> Unit)? = null,
    bottomPadding: Dp = 104.dp,
    onClick: (VideoItem) -> Unit,
) {
    val state: LazyGridState = rememberLazyGridState()
    if (onLoadMore != null) {
        val shouldLoadMore by remember {
            derivedStateOf {
                val info = state.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                info.totalItemsCount > 0 && last >= info.totalItemsCount - 8
            }
        }
        LaunchedEffect(shouldLoadMore) {
            if (shouldLoadMore) onLoadMore()
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = state,
        modifier = modifier.fillMaxSize(),
        // 底部留出底栏空间, 内容从玻璃下透出
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = bottomPadding),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(items) { _, v ->
            PosterCard(v, onClick = onClick)
        }
    }
}

/**
 * 奈飞式 Hero 横幅: 大图 + 渐变遮罩 + 大标题 + 播放按钮。
 * 渐变尾部渐隐到页面底色，与下方列表无缝衔接（奈飞首页招牌排版）。
 * v5.0.4: 标题升一档 headlineMedium（奈飞招牌大字）；封面模糊已移除。
 */
@Composable
fun HeroBanner(item: VideoItem, onPlay: (VideoItem) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(380.dp)
            .clickable {
                com.zysher.ztv.ui.util.Haptics.tap()
                onPlay(item)
            },
    ) {
        coil.compose.AsyncImage(
            model = item.pic,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // 双层渐变: 底部压黑保文字可读 + 尾部渐隐到页面底色
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.55f to Color.Black.copy(alpha = 0.25f),
                        0.8f to Color.Black.copy(alpha = 0.6f),
                        1f to Color.Black.copy(alpha = 0.86f),
                    ),
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(
                item.name,
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.remarks.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    item.remarks,
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(14.dp))
            // 播放按钮: 纯白底黑字胶囊（奈飞同款高对比）
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .clickable { onPlay(item) }
                    .padding(horizontal = 20.dp, vertical = 9.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "播放",
                    color = Color.Black,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** 首页推荐分区（标题主色竖条 + 横滑海报） */@Composable
fun SectionRow(title: String, items: List<VideoItem>, onClick: (VideoItem) -> Unit) {
    Column {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(width = 4.dp, height = 16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                title,
                color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        // 分区片单平铺 3 列（不再左右滑: 横滑已被主页 tab 切换占用）
        items.chunked(3).forEach { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { v ->
                    PosterCard(v, Modifier.weight(1f), onClick)
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 「继续观看」横滑卡（奈飞式断点续播入口：海报 + 底部进度条 + 集数角标） */
@Composable
fun ContinueWatchingRow(
    entries: List<com.zysher.ztv.history.WatchHistory.Entry>,
    onResume: (com.zysher.ztv.history.WatchHistory.Entry) -> Unit,
) {
    Column {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(width = 4.dp, height = 16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "继续观看",
                color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(entries.size, key = { entries[it].vodId }) { i ->
                val e = entries[i]
                Column(
                    Modifier
                        .width(110.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onResume(e) },
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.7f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        coil.compose.AsyncImage(
                            model = e.pic,
                            contentDescription = e.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        // 集数角标（左上）
                        Box(
                            Modifier
                                .align(Alignment.TopStart)
                                .padding(5.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                        ) {
                            Text(
                                e.epName.ifBlank { "第${e.epIndex + 1}集" },
                                color = Color.White,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        // 续播播放钮（中央）
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .size(30.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("▶", color = Color.White, fontSize = 12.sp)
                        }
                        // 底部断点进度条
                        if (e.durationMs > 0) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(Color.Black.copy(alpha = 0.35f)),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(
                                            (e.positionMs.toFloat() / e.durationMs).coerceIn(0.03f, 1f),
                                        )
                                        .fillMaxSize()
                                        .background(Color.White),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        e.title,
                        color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
}

/**
 * 奈飞 TOP 10 横滑（v5.0.4）：榜单前十名改为奈飞招牌的「大描边数字叠竖
 * 海报」横滑——红底 TOP 10 徽章做区头，每项是超粗描边大数字 + 竖海报，
 * 海报压住数字右缘（数字藏在海报后，奈飞 Top 10 同款排版）。
 */
@Composable
fun TopTenRow(items: List<VideoItem>, onClick: (VideoItem) -> Unit) {
    Column {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 奈飞红 TOP 10 徽章（两行小字堆叠）
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFE50914))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "TOP",
                        color = Color.White,
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        "10",
                        color = Color.White,
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "榜单前十名",
                color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(items.size) { i ->
                TopTenCard(rank = i + 1, item = items[i], onClick = onClick)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** TOP 10 单项：超粗描边大数字（底层实心=页面底色 + 顶层灰描边）+ 竖海报叠右缘 */
@Composable
private fun TopTenCard(rank: Int, item: VideoItem, onClick: (VideoItem) -> Unit) {
    val strokeW = with(LocalDensity.current) { 2.5.dp.toPx() }
    // 数字「镂刻」感：实心=页面底色，描边=灰（深浅主题各自成立）
    val numFill = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.background
    val numStroke = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground.copy(alpha = 0.45f)
    val numberStyle = TextStyle(
        fontSize = 80.sp,
        fontWeight = FontWeight.Black,
    )
    Box(
        Modifier
            .width(164.dp)
            .clickable {
                com.zysher.ztv.ui.util.Haptics.tap()
                onClick(item)
            },
    ) {
        // 大数字（底部对齐，海报盖住其右缘）
        Box(Modifier.align(Alignment.BottomStart)) {
            Text(
                rank.toString(),
                style = numberStyle,
                color = numFill,
            )
            Text(
                rank.toString(),
                style = numberStyle.copy(
                    drawStyle = Stroke(width = strokeW, join = StrokeJoin.Round),
                ),
                color = numStroke,
            )
        }
        // 竖海报（右缘，压在数字之上）
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .width(96.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.7f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                coil.compose.AsyncImage(
                    model = item.pic,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (item.remarks.isNotBlank()) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            item.remarks,
                            color = Color.White,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
fun ErrorBox(msg: String, modifier: Modifier = Modifier, onRetry: () -> Unit) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                msg,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRetry) { Text("重试") }
        }
    }
}

@Composable
fun EmptyBox(msg: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(msg, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---- 加载骨架 (shimmer) ----

/** 闪烁占位块 */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(12.dp)) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -1.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "shimmerX",
    )
    val c1 = MaterialTheme.colorScheme.surfaceVariant
    val c2 = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(c1, c2, c1),
                    start = Offset(x * 400f, 0f),
                    end = Offset((x + 1f) * 400f, 260f),
                ),
            ),
    )
}

@Composable
private fun ShimmerPosterCard(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        ShimmerBox(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f),
        )
        Spacer(Modifier.height(6.dp))
        ShimmerBox(
            Modifier
                .width(72.dp)
                .height(12.dp),
            RoundedCornerShape(4.dp),
        )
    }
}

/** 首页加载骨架: 标题条 + 一行海报 */
@Composable
fun ShimmerSection() {
    Column {
        ShimmerBox(
            Modifier
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .size(width = 120.dp, height = 18.dp),
        )
        Row(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            repeat(3) {
                ShimmerPosterCard(Modifier.width(106.dp))
            }
        }
    }
}

/** 网格页加载骨架: 3x3 海报 */
@Composable
fun ShimmerGrid() {
    Column(
        Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(3) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(3) {
                    ShimmerPosterCard(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * 奈飞式 Hero 轮播横幅: 精选片 6s 自动轮播(v5.0.3 减速, 原 4s), 可手动滑动打断。
 * onPageChanged: 当前页变化上报(首页整页莫奈背景跟随当前轮播封面取色)。
 * v5.0.4: 指示点改奈飞短横条（当前页宽条、其余窄条）；封面模糊已移除。
 */
@Composable
fun HeroCarousel(
    items: List<VideoItem>,
    onOpenDetail: (VideoItem) -> Unit,
    onPageChanged: (Int) -> Unit = {},
) {
    val pagerState = rememberPagerState { items.size }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { onPageChanged(it) }
    }
    LaunchedEffect(items.size) {
        if (items.size < 2) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(6000)
            if (!pagerState.isScrollInProgress) {
                runCatching {
                    pagerState.animateScrollToPage((pagerState.currentPage + 1) % items.size)
                }
            }
        }
    }
    Box {
        HorizontalPager(state = pagerState) { page ->
            HeroBanner(items[page], onOpenDetail)
        }
        if (items.size > 1) {
            // 奈飞短横条指示器（右下角）
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(items.size) { i ->
                    Box(
                        Modifier
                            .size(
                                width = if (pagerState.currentPage == i) 16.dp else 6.dp,
                                height = 3.dp,
                            )
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(
                                if (pagerState.currentPage == i) Color.White
                                else Color.White.copy(alpha = 0.45f),
                            ),
                    )
                }
            }
        }
    }
}
