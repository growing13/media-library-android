package com.doubao.medialibrary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest

/** 全 App 统一配色：深色影院风 + 琥珀金主色 */
object AppColors {
    val Bg = Color(0xFF0E1116)
    val Surface = Color(0xFF141922)
    val Surface2 = Color(0xFF1A1F27)
    val Surface3 = Color(0xFF232A35)
    val Primary = Color(0xFFF2B544)
    val OnPrimary = Color(0xFF1A1200)
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFF9AA4B2)
    val Green = Color(0xFF22C55E)
    val Blue = Color(0xFF3B82F6)
    val Danger = Color(0xFFEF4444)
    val Outline = Color(0xFF2A3340)
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0) return ""
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1 -> String.format("%.2f GB", gb)
        mb >= 1 -> String.format("%.0f MB", mb)
        else -> String.format("%.0f KB", kb)
    }
}

@Composable
fun Tag(text: String, bg: Color) {
    Text(
        text,
        color = Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(bg, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    )
}

@Composable
fun RemoteImage(
    url: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center
) {
    val context = LocalContext.current
    if (url.isBlank()) return
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(ApiClient.absolute(url))
            .addHeader("Cookie", ApiClient.cookie)
            .crossfade(true)
            .build(),
        contentDescription = null,
        contentScale = contentScale,
        alignment = alignment,
        modifier = modifier
    )
}

@Composable
fun PosterBox(
    url: String,
    code: String,
    modifier: Modifier = Modifier,
    imageAlignment: Alignment = Alignment.Center,
    overlay: @Composable BoxScope.() -> Unit = {}
) {
    Box(
        modifier = modifier
            .background(AppColors.Surface2)
    ) {
        if (url.isNotBlank()) {
            RemoteImage(url = url, modifier = Modifier.fillMaxSize(), alignment = imageAlignment)
        } else {
            Text(
                code.ifBlank { "无封面" },
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(8.dp)
            )
        }
        overlay()
    }
}

/** 胶囊筛选/分类按钮 */
@Composable
fun PillChip(text: String, selected: Boolean, onClick: () -> Unit, small: Boolean = false) {
    val bg = if (selected) AppColors.Primary else AppColors.Surface2
    val fg = if (selected) AppColors.OnPrimary else AppColors.TextSecondary
    Text(
        text,
        color = fg,
        fontSize = if (small) 12.sp else 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(if (small) 9.dp else 20.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = if (small) 11.dp else 14.dp, vertical = if (small) 6.dp else 8.dp)
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(15.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(AppColors.Primary)
        )
        Spacer(Modifier.width(8.dp))
        Text(text, color = AppColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** 左上角斜角「中文字幕」角标：高度为封面 20%，斜带与字幕标签同色。放在已裁切圆角的封面 Box 内使用。 */
@Composable
fun ZhSubtitleCornerBadge(modifier: Modifier = Modifier, compact: Boolean = false) {
    BoxWithConstraints(modifier) {
        val h = maxHeight * 0.20f
        if (h <= 0.dp) return@BoxWithConstraints
        val w = h * 2.83f
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (h - w) * 0.5f, y = 0.dp)
                .graphicsLayer {
                    rotationZ = -45f
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .width(w)
                .height(h)
                .background(Color(0xF0336BE0)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (compact) "中字" else "中文字幕",
                color = Color.White,
                fontSize = (h.value * if (compact) 0.34f else 0.30f).sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun MediaGridCard(item: MediaSummary, onClick: () -> Unit, posterRadius: Dp = 10.dp) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(posterRadius))
                .background(AppColors.Surface2)
        ) {
            PosterBox(
                url = item.posterUrl,
                code = item.code,
                modifier = Modifier.fillMaxSize(),
                // 横图兜底时靠右裁切，和网页端 object-position: 100% 50% 一致
                imageAlignment = Alignment.CenterEnd
            ) {
                // 底部渐变，保证角标可读
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                )
                // 左上角：中文字幕斜标（优先于普通“字”角标，不占右下角）
                if (item.hasZhSubtitle) {
                    ZhSubtitleCornerBadge(Modifier.matchParentSize())
                }
                // 左下角：绿色底白字「可更新LTX」（只由服务端按勾选分类返回 ltx_update）
                if (item.ltxUpdate) {
                    Text(
                        "可更新LTX",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .background(AppColors.Green, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                // 右下角：小标记
                val corner = when {
                    item.videoCount > 1 -> "多P"
                    item.hasSubtitle && !item.hasZhSubtitle -> "字"
                    else -> ""
                }
                if (corner.isNotBlank()) {
                    Text(
                        corner,
                        color = Color(0xFFE5E7EB),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .background(Color(0xAA000000), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.5.dp)
                    )
                }
                if (item.status == "favorite") {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = "已收藏",
                        tint = AppColors.Primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(16.dp)
                            .background(Color(0x88000000), RoundedCornerShape(8.dp))
                            .padding(2.dp)
                    )
                }
                if (item.status == "deleted") {
                    Text(
                        "待删",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(AppColors.Danger, RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.5.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            item.code.ifBlank { item.shortName.ifBlank { item.libLabel } },
            color = AppColors.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Text(
            item.shortName.ifBlank { item.title },
            color = AppColors.TextSecondary,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
        )
    }
}

@Composable
fun MediaRow(item: MediaSummary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.Surface2)
            .clickable { onClick() }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PosterBox(
            url = item.posterUrl,
            code = item.code,
            modifier = Modifier
                .width(62.dp)
                .height(90.dp)
                .clip(RoundedCornerShape(8.dp)),
            imageAlignment = Alignment.CenterEnd
        ) {
            if (item.hasZhSubtitle) {
                ZhSubtitleCornerBadge(Modifier.matchParentSize(), compact = true)
            }
            if (item.ltxUpdate) {
                Text(
                    "可更新LTX",
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(3.dp)
                        .background(AppColors.Green, RoundedCornerShape(3.dp))
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.code.ifBlank { item.libLabel },
                    color = AppColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (item.status == "favorite") {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Filled.Star, contentDescription = null, tint = AppColors.Primary, modifier = Modifier.size(14.dp))
                }
                if (item.status == "deleted") {
                    Spacer(Modifier.width(4.dp))
                    Tag("待删", AppColors.Danger)
                }
                if (item.hasZhSubtitle) {
                    Spacer(Modifier.width(4.dp))
                    Tag("中文字幕", AppColors.Blue)
                } else if (item.hasSubtitle) {
                    Spacer(Modifier.width(4.dp))
                    Tag("字幕", AppColors.Blue)
                }
                if (item.videoCount > 1) {
                    Spacer(Modifier.width(4.dp))
                    Tag("${item.videoCount}P", AppColors.Surface3)
                }
            }
            Text(
                item.shortName.ifBlank { item.title },
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp)
            )
            if (item.actors.isNotEmpty()) {
                Text(
                    item.actors.joinToString(" / "),
                    color = AppColors.TextSecondary.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            if (item.note.isNotBlank()) {
                Text(
                    "备注 · ${item.note}",
                    color = AppColors.Primary.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}

@Composable
fun PagedMediaContent(
    items: List<MediaSummary>,
    page: Int,
    pages: Int,
    loading: Boolean,
    loadingMore: Boolean,
    error: String,
    listMode: Boolean,
    onOpen: (Int) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    listState: LazyListState = rememberLazyListState(),
    header: (@Composable () -> Unit)? = null
) {
    when {
        loading && items.isEmpty() -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AppColors.Primary)
            }
        }
        error.isNotBlank() && items.isEmpty() -> {
            Column(
                modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("加载失败：$error", color = AppColors.Danger)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary, contentColor = AppColors.OnPrimary)
                ) { Text("重试") }
            }
        }
        items.isEmpty() && !loading -> {
            Column(
                modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                header?.invoke()
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = AppColors.TextSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.padding(top = 48.dp).size(42.dp)
                )
                Text(
                    "没有找到影片",
                    color = AppColors.TextSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
        else -> {
            if (listMode) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = modifier.fillMaxSize()
                ) {
                    if (header != null) item { header() }
                    items(items, key = { it.id * 1000 + it.status.hashCode() % 1000 }) { item ->
                        MediaRow(item = item, onClick = { onOpen(item.id) })
                    }
                    if (page < pages) {
                        item {
                            LaunchedEffect(page) { onLoadMore() }
                            Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = AppColors.Primary)
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = modifier.fillMaxSize()
                ) {
                    if (header != null) {
                        item(span = { GridItemSpan(3) }) { header() }
                    }
                    itemsIndexed(items, key = { _, it -> it.id * 1000 + it.status.hashCode() % 1000 }) { index, item ->
                        if (index >= items.size - 6 && page < pages && !loadingMore) {
                            LaunchedEffect(index, page) { onLoadMore() }
                        }
                        MediaGridCard(item = item, onClick = { onOpen(item.id) })
                    }
                    if (loadingMore) {
                        item(span = { GridItemSpan(3) }) {
                            Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = AppColors.Primary)
                            }
                        }
                    }
                }
            }
        }
    }
}