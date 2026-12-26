package com.doubao.medialibrary

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(playlistId: Int, onBack: () -> Unit, onOpen: (Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var playlist by remember { mutableStateOf<PlaylistInfo?>(null) }
    var items by remember { mutableStateOf<List<PlaylistFilm>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<PlaylistFilm?>(null) }

    LaunchedEffect(playlistId, tick) {
        loading = playlist == null
        error = ""
        try {
            val (info, films) = withContext(Dispatchers.IO) { ApiClient.getPlaylist(playlistId) }
            playlist = info
            items = films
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
                        playlist?.name ?: "片单",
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
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error.isNotBlank() && playlist == null -> Column(
                    Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("加载失败：$error", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { tick++ }) { Text("重试") }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                            playlist?.description?.takeIf { it.isNotBlank() }?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                            }
                            Text(
                                "共 ${items.size} 部" + if (items.any { it.missing }) " · 缺失 ${items.count { it.missing }}" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (items.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
                                Text("片单还是空的：到影片详情页点「加入片单」", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    items(items, key = { it.playlistItemId }) { film ->
                        val m = film.media
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !film.missing && m.id > 0) { onOpen(m.id) }
                        ) {
                            Row(
                                Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PosterBox(
                                    url = if (film.missing) "" else m.posterUrl,
                                    code = if (film.missing) "缺失" else m.code,
                                    modifier = Modifier
                                        .width(60.dp)
                                        .height(84.dp)
                                        .background(Color(0xFF1B1D22), RoundedCornerShape(6.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            m.code.ifBlank { m.libLabel },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (film.missing) {
                                            Spacer(Modifier.width(6.dp))
                                            Tag("缺失", Color(0xFFB71C1C))
                                        }
                                    }
                                    Text(
                                        m.shortName.ifBlank { m.title },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                    if (m.libLabel.isNotBlank()) {
                                        Text(
                                            m.libLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = { pendingRemove = film }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "从片单移除",
                                        tint = Color(0xFFFF8A80)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRemove?.let { film ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text("从片单移除") },
            text = {
                Text("确定把「${film.media.code.ifBlank { film.media.title }}」从这个片单移除吗？（不会删除影片）")
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingRemove = null
                    if (busy) return@TextButton
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { ApiClient.removePlaylistItem(film.playlistItemId) }
                            Toast.makeText(context, "已从片单移除", Toast.LENGTH_SHORT).show()
                            tick++
                        } catch (e: Exception) {
                            Toast.makeText(context, e.message ?: "失败", Toast.LENGTH_SHORT).show()
                        } finally {
                            busy = false
                        }
                    }
                }) { Text("移除", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { pendingRemove = null }) { Text("取消") } }
        )
    }
}