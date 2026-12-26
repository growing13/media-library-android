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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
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
import androidx.compose.ui.draw.clip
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActorDetailScreen(
    actorName: String,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<ActorDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }

    LaunchedEffect(actorName, tick) {
        loading = detail == null
        error = ""
        try {
            detail = withContext(Dispatchers.IO) { ApiClient.getActor(actorName, 1) }
        } catch (e: Exception) {
            error = e.message ?: "加载失败"
        } finally {
            loading = false
        }
    }

    fun loadMore() {
        val d = detail ?: return
        if (loading || loadingMore || d.page >= d.pages) return
        loadingMore = true
        scope.launch {
            try {
                val next = withContext(Dispatchers.IO) { ApiClient.getActor(actorName, d.page + 1) }
                detail = next.copy(
                    items = d.items + next.items,
                    page = next.page,
                    pages = next.pages
                )
            } catch (_: Exception) {
            } finally {
                loadingMore = false
            }
        }
    }

    fun toggleFavorite() {
        val d = detail ?: return
        if (busy) return
        busy = true
        val target = !d.isFavorite
        scope.launch {
            try {
                withContext(Dispatchers.IO) { ApiClient.setActorFavorite(d.name, target) }
                detail = d.copy(isFavorite = target)
                Toast.makeText(context, if (target) "已收藏演员" else "已取消收藏", Toast.LENGTH_SHORT).show()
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
                    Text(actorName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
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
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { tick++ }) { Text("重试") }
                }
                d != null -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(span = { GridItemSpan(2) }) {
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(104.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF1B1D22)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (d.avatarUrl.isNotBlank()) {
                                        RemoteImage(
                                            url = d.avatarUrl,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Text(d.name.take(1), fontSize = 34.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(d.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val gLabel = when (d.gender) {
                                            "female" -> "女优"
                                            "male" -> "男优"
                                            else -> "演员"
                                        }
                                        Tag(gLabel, Color(0xFF37474F))
                                        Spacer(Modifier.width(6.dp))
                                        Tag("${d.libraryCount} 部", Color(0xFF1565C0))
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { toggleFavorite() },
                                        enabled = !busy,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            if (d.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                            contentDescription = null,
                                            tint = if (d.isFavorite) Color(0xFFFF6B6B) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (d.isFavorite) "已收藏" else "收藏演员", fontSize = 12.sp)
                                    }
                                }
                            }

                            val info = d.info
                            if (!info.isEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        val lines = mutableListOf<String>()
                                        if (info.birthDate.isNotBlank()) lines.add("出生日期：${info.birthDate}")
                                        if (info.birthplace.isNotBlank()) lines.add("出生地：${info.birthplace}")
                                        if (info.height.isNotBlank()) lines.add("身高：${info.height}")
                                        if (info.bloodType.isNotBlank()) lines.add("血型：${info.bloodType}")
                                        val m = buildString {
                                            if (info.bust.isNotBlank()) append("B${info.bust} ")
                                            if (info.waist.isNotBlank()) append("W${info.waist} ")
                                            if (info.hip.isNotBlank()) append("H${info.hip} ")
                                            if (info.cup.isNotBlank()) append("${info.cup}罩杯")
                                        }.trim()
                                        if (m.isNotBlank()) lines.add("三围：$m")
                                        if (info.aliases.isNotEmpty()) lines.add("别名：${info.aliases.joinToString("、")}")
                                        lines.forEach { line ->
                                            Text(
                                                line,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(vertical = 1.dp)
                                            )
                                        }
                                        if (info.summary.isNotBlank()) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                info.summary,
                                                style = MaterialTheme.typography.bodySmall,
                                                lineHeight = 18.sp
                                            )
                                        }
                                    }
                                }
                            }

                            if (d.deletedItems.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "已删除台账中还有 ${d.deletedItems.size} 部",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                d.deletedItems.take(6).forEach { h ->
                                    Text(
                                        "• ${h.code.ifBlank { h.folderName }}  ${h.title}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text(
                                "参演影片（${d.libraryCount}）",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                    itemsIndexed(d.items) { index, item ->
                        if (index >= d.items.size - 6 && d.page < d.pages && !loadingMore) {
                            LaunchedEffect(index, d.page) { loadMore() }
                        }
                        MediaGridCard(item = item, onClick = { if (item.id > 0) onOpen(item.id) })
                    }
                    if (loadingMore) {
                        item(span = { GridItemSpan(2) }) {
                            Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}