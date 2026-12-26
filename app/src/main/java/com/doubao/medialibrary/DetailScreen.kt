package com.doubao.medialibrary

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(mediaId: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    var detail by remember { mutableStateOf<MediaDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }

    LaunchedEffect(mediaId, tick) {
        loading = true
        error = ""
        try {
            detail = withContext(Dispatchers.IO) { ApiClient.getMedia(mediaId) }
        } catch (e: Exception) {
            error = e.message ?: "加载失败"
        } finally {
            loading = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Text(
                        detail?.let { it.code.ifBlank { it.shortName } } ?: "详情",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { pad ->
        Box(
            Modifier
                .padding(pad)
                .fillMaxSize()
        ) {
            when {
                loading && detail == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error.isNotBlank() && detail == null -> Column(
                    Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("加载失败：$error", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { tick++ }) { Text("重试") }
                }
                detail != null -> {
                    val d = detail!!
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        val img = d.fanartUrl.ifBlank { d.posterUrl }
                        if (img.isNotBlank()) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .background(Color(0xFF1B1D22))
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(ApiClient.absolute(img))
                                        .addHeader("Cookie", ApiClient.cookie)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(70.dp)
                                        .align(Alignment.BottomCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color(0xFF101114))
                                            )
                                        )
                                )
                            }
                        }

                        Column(Modifier.padding(horizontal = 14.dp)) {
                            Text(
                                d.title.ifBlank { d.shortName },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Tag(d.libLabel.ifBlank { d.libId }, Color(0xFF3A3F47))
                                if (d.code.isNotBlank()) {
                                    Spacer(Modifier.width(6.dp))
                                    Tag(d.code, Color(0xFFB71C1C))
                                }
                                if (d.date.isNotBlank()) {
                                    Spacer(Modifier.width(6.dp))
                                    Tag(d.date, Color(0xFF37474F))
                                }
                                if (d.hasSubtitle) {
                                    Spacer(Modifier.width(6.dp))
                                    Tag("有字幕", Color(0xFF1565C0))
                                }
                            }

                            if (!d.online) {
                                Spacer(Modifier.height(12.dp))
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF4A1C1C)),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "媒体源当前离线：请确认 192.168.6.6 那台电脑已开机。列表信息来自缓存，播放会失败。",
                                        color = Color(0xFFFFCDD2),
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (d.actors.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    d.actors.joinToString(" / ") { a ->
                                        if (a.role.isNotBlank()) "${a.name}（${a.role}）" else a.name
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (d.genres.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    d.genres.joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (d.note.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    d.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(16.dp))
                            Text(
                                "视频文件（${d.videos.size}）",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(6.dp))

                            if (d.videos.isEmpty()) {
                                Text(
                                    "没有可播放的视频文件",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            d.videos.forEachIndexed { index, v ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(
                                            v.name,
                                            fontWeight = FontWeight.Medium,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (v.isHevc) Tag("HEVC", Color(0xFF2E7D32))
                                            if (v.codec.isNotBlank()) Tag(v.codec.uppercase(), Color(0xFF37474F))
                                            if (v.ext.isNotBlank()) Tag(v.ext.uppercase(), Color(0xFF455A64))
                                            val sz = formatSize(v.size)
                                            if (sz.isNotBlank()) {
                                                Text(
                                                    sz,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Filled.Subtitles,
                                                contentDescription = null,
                                                tint = if (v.subtitleName.isNotBlank()) Color(0xFF58A6FF) else Color(0xFF6B7078),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                if (v.subtitleName.isNotBlank()) "自动字幕：${v.subtitleName}"
                                                else if (d.subtitles.isNotEmpty()) "未匹配到同名外挂字幕（文件夹内有 ${d.subtitles.size} 个字幕可选）"
                                                else "无外挂字幕",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Button(
                                            onClick = {
                                                val intent = Intent(context, PlayerActivity::class.java)
                                                    .putExtra("media_id", mediaId)
                                                    .putExtra("video_index", index)
                                                context.startActivity(intent)
                                            },
                                            enabled = d.online,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("播放")
                                        }
                                    }
                                }
                            }

                            if (d.subtitles.isNotEmpty()) {
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    "文件夹内字幕（${d.subtitles.size}）",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(Modifier.height(4.dp))
                                d.subtitles.forEach { s ->
                                    Text(
                                        "• ${s.name}" + (if (s.lang.isNotBlank()) "  [${s.lang}]" else ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 1.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(28.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tag(text: String, bg: Color) {
    Text(
        text,
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(bg, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}