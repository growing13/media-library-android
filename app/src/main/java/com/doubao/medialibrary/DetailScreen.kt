package com.doubao.medialibrary

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun copyToClipboard(context: Context, label: String, text: String) {
    try {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "已复制$label", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "复制失败：${e.message}", Toast.LENGTH_SHORT).show()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    mediaId: Int,
    onBack: () -> Unit,
    onOpenMedia: (Int) -> Unit = {},
    onOpenActor: (String) -> Unit = {},
    onOpenGenre: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<MediaDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    var showNoteDialog by remember { mutableStateOf(false) }
    var noteDraft by remember { mutableStateOf("") }
    var showGenresDialog by remember { mutableStateOf(false) }
    var genresDraft by remember { mutableStateOf("") }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var playlistChecks by remember { mutableStateOf<Map<Int, Boolean>>(emptyMap()) }

    fun reload() { tick++ }

    LaunchedEffect(mediaId, tick) {
        loading = detail == null
        error = ""
        try {
            val d = withContext(Dispatchers.IO) { ApiClient.getMedia(mediaId) }
            detail = d
        } catch (e: Exception) {
            error = e.message ?: "加载失败"
        } finally {
            loading = false
        }
    }

    fun runAction(successMsg: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
                Toast.makeText(context, successMsg, Toast.LENGTH_SHORT).show()
                tick++
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "操作失败", Toast.LENGTH_LONG).show()
            } finally {
                busy = false
            }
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
            val d = detail
            when {
                loading && d == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error.isNotBlank() && d == null -> Column(
                    Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("加载失败：$error", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { tick++ }) { Text("重试") }
                }
                d != null -> {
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
                                RemoteImage(url = img, modifier = Modifier.fillMaxSize())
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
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
                                if (d.ltxUpdate) {
                                    Spacer(Modifier.width(6.dp))
                                    Tag("可更新LTX", Color(0xFF16A34A))
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val isFav = d.status == "favorite"
                                OutlinedButton(
                                    onClick = {
                                        val target = if (isFav) null else "favorite"
                                        runAction(if (isFav) "已取消收藏" else "已收藏") {
                                            ApiClient.setStatus(d.name, target)
                                        }
                                    },
                                    enabled = !busy,
                                    contentPadding = { androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp) }
                                ) {
                                    Icon(
                                        if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = null,
                                        tint = if (isFav) Color(0xFFFF6B6B) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isFav) "已收藏" else "收藏", fontSize = 12.sp)
                                }
                                val isDel = d.status == "deleted"
                                OutlinedButton(
                                    onClick = {
                                        val target = if (isDel) null else "deleted"
                                        runAction(if (isDel) "已取消待删除标记" else "已标记为待删除") {
                                            ApiClient.setStatus(d.name, target)
                                        }
                                    },
                                    enabled = !busy,
                                    contentPadding = { androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp) }
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = null,
                                        tint = if (isDel) Color(0xFFFFB74D) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isDel) "待删除" else "标记删除", fontSize = 12.sp)
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        playlistChecks = d.playlists.associate { it.id to it.checked }
                                        showPlaylistDialog = true
                                    },
                                    enabled = !busy,
                                    contentPadding = { androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp) }
                                ) {
                                    Icon(Icons.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("加入片单", fontSize = 12.sp)
                                }
                                val inPl = d.playlists.filter { it.checked }
                                if (inPl.isNotEmpty()) {
                                    Text(
                                        "已在：" + inPl.joinToString("、") { it.name },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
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

                            Spacer(Modifier.height(10.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "备注",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = {
                                            noteDraft = d.note
                                            showNoteDialog = true
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(2.dp))
                                            Text("编辑", fontSize = 12.sp)
                                        }
                                    }
                                    Text(
                                        d.note.ifBlank { "暂无备注" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (d.note.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "标签",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    genresDraft = d.genres.joinToString("、")
                                    showGenresDialog = true
                                }) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("编辑标签", fontSize = 12.sp)
                                }
                            }
                            if (d.genres.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    d.genres.forEach { g ->
                                        Text(
                                            g,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .background(Color(0xFF1E2A3A), RoundedCornerShape(12.dp))
                                                .clickable { onOpenGenre(g) }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            } else {
                                Text("暂无标签", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            if (d.actors.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    d.actors.forEach { a ->
                                        Text(
                                            a.name + if (a.role.isNotBlank()) "（${a.role}）" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier
                                                .background(Color(0xFF1E2A3A), RoundedCornerShape(12.dp))
                                                .clickable { onOpenActor(a.name) }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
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
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    copyToClipboard(context, "视频地址", ApiClient.absolute(v.streamUrl))
                                                },
                                                contentPadding = { androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("复制视频地址", fontSize = 12.sp)
                                            }
                                            val subUrl = v.subtitle?.srtUrl ?: d.subtitles.firstOrNull()?.srtUrl
                                            if (subUrl != null && d.subtitles.isNotEmpty()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        copyToClipboard(context, "字幕地址", ApiClient.absolute(subUrl))
                                                    },
                                                    contentPadding = { androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp) },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Filled.Subtitles, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("复制字幕地址", fontSize = 12.sp)
                                                }
                                            }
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            "• ${s.name}" + (if (s.lang.isNotBlank()) "  [${s.lang}]" else ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        IconButton(
                                            onClick = { copyToClipboard(context, "字幕地址", ApiClient.absolute(s.srtUrl)) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "复制字幕地址", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(28.dp))
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("编辑备注") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder = { Text("写点备注…") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showNoteDialog = false
                    val d = detail ?: return@TextButton
                    runAction("备注已保存") { ApiClient.saveNote(d.name, noteDraft.trim()) }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text("取消") } }
        )
    }

    if (showGenresDialog) {
        AlertDialog(
            onDismissRequest = { showGenresDialog = false },
            title = { Text("编辑标签") },
            text = {
                Column {
                    OutlinedTextField(
                        value = genresDraft,
                        onValueChange = { genresDraft = it },
                        placeholder = { Text("多个标签用顿号、逗号或空格分隔") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "会备份并改写该影片的 NFO 文件",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showGenresDialog = false
                    val d = detail ?: return@TextButton
                    val list = genresDraft.split(Regex("[,，、;；\\s]+"))
                        .map { it.trim() }.filter { it.isNotBlank() }.distinct()
                    runAction("标签已保存") { ApiClient.saveGenres(d.name, list) }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showGenresDialog = false }) { Text("取消") } }
        )
    }

    if (showPlaylistDialog) {
        val d = detail
        AlertDialog(
            onDismissRequest = { showPlaylistDialog = false },
            title = { Text("加入片单") },
            text = {
                if (d == null || d.playlists.isEmpty()) {
                    Text("还没有片单，请先到「更多 → 我的片单」新建。")
                } else {
                    Column {
                        d.playlists.forEach { p ->
                            val checked = playlistChecks[p.id] ?: p.checked
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { playlistChecks = playlistChecks + (p.id to !checked) }
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { playlistChecks = playlistChecks + (p.id to it) }
                                )
                                Text(p.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showPlaylistDialog = false
                    if (d == null) return@TextButton
                    runAction("片单已更新") {
                        d.playlists.forEach { p ->
                            val want = playlistChecks[p.id] ?: p.checked
                            if (want != p.checked) {
                                if (want) ApiClient.addToPlaylist(p.id, d.name)
                                else ApiClient.removeFromPlaylistByMedia(p.id, d.name)
                            }
                        }
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showPlaylistDialog = false }) { Text("取消") } }
        )
    }
}