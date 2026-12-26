package com.doubao.medialibrary

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FILTERS = listOf(
    "" to "全部筛选",
    "has_sub" to "有字幕",
    "ltx" to "可更新LTX",
    "favorite" to "我的收藏",
    "deleted" to "待删除",
    "note_yes" to "有备注",
    "note_no" to "无备注",
    "missing_poster" to "缺封面",
    "missing_nfo" to "缺NFO"
)

private val SORTS = listOf(
    "mtime_desc" to "添加时间 ↓",
    "mtime_asc" to "添加时间 ↑",
    "date_desc" to "发行日期 ↓",
    "date_asc" to "发行日期 ↑",
    "age_asc" to "演员年龄 ↑",
    "age_desc" to "演员年龄 ↓"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    onOpen: (Int) -> Unit,
    onLogout: () -> Unit,
    onOpenDeletedHistory: (String) -> Unit,
    onOpenWishlist: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<Profile?>(null) }
    var selectedLib by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("mtime_desc") }
    var listMode by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<MediaSummary>>(emptyList()) }
    var page by remember { mutableStateOf(1) }
    var pages by remember { mutableStateOf(1) }
    var total by remember { mutableStateOf(0) }
    var deletedMatches by remember { mutableStateOf<List<DeletedHistoryItem>>(emptyList()) }
    var wishMatches by remember { mutableStateOf<List<WishItem>>(emptyList()) }
    var notFoundCode by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var refreshTick by remember { mutableStateOf(0) }

    LaunchedEffect(refreshTick) {
        try {
            profile = withContext(Dispatchers.IO) { ApiClient.getProfile() }
        } catch (e: Exception) {
            if (e is ApiException && e.code == 401) onLogout()
        }
    }

    LaunchedEffect(selectedLib, filter, query, sort, refreshTick) {
        if (query.isNotBlank()) delay(350)
        loading = true
        error = ""
        try {
            val p = withContext(Dispatchers.IO) {
                ApiClient.getLibrary(selectedLib, query.trim(), filter, 1, sort = sort)
            }
            items = p.items
            page = p.page
            pages = p.pages
            total = p.total
            deletedMatches = p.deletedMatches
            wishMatches = p.wishMatches
            notFoundCode = p.notFoundCode
        } catch (e: Exception) {
            if (e is ApiException && e.code == 401) {
                onLogout()
            } else {
                error = e.message ?: "加载失败"
            }
        } finally {
            loading = false
        }
    }

    fun loadMore() {
        if (loading || loadingMore || page >= pages) return
        loadingMore = true
        scope.launch {
            try {
                val p = withContext(Dispatchers.IO) {
                    ApiClient.getLibrary(selectedLib, query.trim(), filter, page + 1, sort = sort)
                }
                items = items + p.items
                page = p.page
                pages = p.pages
                total = p.total
            } catch (_: Exception) {
            } finally {
                loadingMore = false
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface
            ),
            title = {
                Text(
                    buildString {
                        append("媒体库")
                        profile?.let { append(" · ${it.total} 部") }
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            actions = {
                IconButton(onClick = { refreshTick++ }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                }
                IconButton(onClick = onLogout) {
                    Icon(Icons.Filled.ExitToApp, contentDescription = "退出登录")
                }
            }
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotBlank()) {
                    TextButton(onClick = { query = "" }) { Text("清除") }
                }
            },
            placeholder = { Text("搜索番号、标题、演员、标签、备注…") },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedLib.isEmpty(),
                    onClick = { selectedLib = "" },
                    label = { Text("全部") }
                )
            }
            profile?.libraries?.forEach { lib ->
                item {
                    FilterChip(
                        selected = selectedLib == lib.id,
                        onClick = { selectedLib = if (selectedLib == lib.id) "" else lib.id },
                        label = { Text("${lib.label} ${lib.count}") }
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FILTERS.forEach { (key, label) ->
                FilterChip(
                    selected = filter == key,
                    onClick = { filter = key },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                OutlinedButton(onClick = { sortMenu = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Icon(Icons.Filled.Sort, contentDescription = null, modifier = Modifier.width(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        SORTS.firstOrNull { it.first == sort }?.second ?: "排序",
                        fontSize = 12.sp
                    )
                }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    SORTS.forEach { (key, label) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    label,
                                    fontWeight = if (sort == key) FontWeight.Bold else FontWeight.Normal,
                                    color = if (sort == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                sort = key
                                sortMenu = false
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { listMode = !listMode }) {
                Icon(
                    if (listMode) Icons.Filled.GridView else Icons.Filled.ViewList,
                    contentDescription = if (listMode) "切换卡片视图" else "切换列表视图"
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "共 $total 部",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val header: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth()) {
                if (notFoundCode.isNotBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF3A2A12)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "未收录：$notFoundCode",
                                color = Color(0xFFFFD54F),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            ApiClient.addWish(notFoundCode, "", emptyList(), "")
                                        }
                                        Toast.makeText(context, "已加入愿望单", Toast.LENGTH_SHORT).show()
                                        notFoundCode = ""
                                    } catch (e: Exception) {
                                        Toast.makeText(context, e.message ?: "加入失败", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }) { Text("加入愿望单") }
                        }
                    }
                }
                if (deletedMatches.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onOpenDeletedHistory(query.trim()) }
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text(
                                "已删除台账中有 ${deletedMatches.size} 条匹配（点击查看）",
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            deletedMatches.take(3).forEach { d ->
                                Text(
                                    "${d.code.ifBlank { d.num }}  ${d.title.ifBlank { d.folderName }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
                if (wishMatches.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onOpenWishlist() }
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text(
                                "愿望单中有 ${wishMatches.size} 条匹配（点击查看）",
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            wishMatches.take(3).forEach { w ->
                                Text(
                                    "${w.code.ifBlank { w.title }}  ${w.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        PagedMediaContent(
            items = items,
            page = page,
            pages = pages,
            loading = loading,
            loadingMore = loadingMore,
            error = error,
            listMode = listMode,
            onOpen = onOpen,
            onRetry = { refreshTick++ },
            onLoadMore = { loadMore() },
            modifier = Modifier.weight(1f),
            header = header
        )
    }
}