package com.doubao.medialibrary

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FILTERS = listOf(
    "" to "全部",
    "has_sub" to "有字幕",
    "ltx" to "可更新LTX",
    "favorite" to "收藏",
    "deleted" to "待删除",
    "note_yes" to "有备注",
    "note_no" to "无备注",
    "missing_poster" to "缺封面",
    "missing_nfo" to "缺NFO"
)

private val SORTS = listOf(
    "mtime_desc" to "最近添加",
    "mtime_asc" to "最早添加",
    "date_desc" to "发行日期 ↓",
    "date_asc" to "发行日期 ↑",
    "age_asc" to "演员年龄 ↑",
    "age_desc" to "演员年龄 ↓"
)

/** 影视库页面状态：放在 AppRoot 持有，进详情页/切底部 tab 再回来都不丢。 */
class LibraryUiState {
    var selectedLib by mutableStateOf("")
    var query by mutableStateOf("")
    var filter by mutableStateOf("")
    var sort by mutableStateOf("mtime_desc")
    var listMode by mutableStateOf(false)
    var items by mutableStateOf<List<MediaSummary>>(emptyList())
    var page by mutableStateOf(1)
    var pages by mutableStateOf(1)
    var total by mutableStateOf(0)
    var deletedMatches by mutableStateOf<List<DeletedHistoryItem>>(emptyList())
    var wishMatches by mutableStateOf<List<WishItem>>(emptyList())
    var notFoundCode by mutableStateOf("")
    var itemsKey by mutableStateOf("")
}

@Composable
fun LibraryScreen(
    state: LibraryUiState,
    gridState: LazyGridState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    onOpen: (Int) -> Unit,
    onLogout: () -> Unit,
    onOpenDeletedHistory: (String) -> Unit,
    onOpenWishlist: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<Profile?>(null) }
    val selectedLib = state.selectedLib
    val query = state.query
    val filter = state.filter
    val sort = state.sort
    val listMode = state.listMode
    val items = state.items
    val page = state.page
    val pages = state.pages
    val total = state.total
    val deletedMatches = state.deletedMatches
    val wishMatches = state.wishMatches
    val notFoundCode = state.notFoundCode
    var sortMenu by remember { mutableStateOf(false) }
    // 首次进入还没有列表数据时直接显示加载圈，避免先闪一下“没有找到影片”
    var loading by remember { mutableStateOf(state.items.isEmpty()) }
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

    val reqKey = "$selectedLib|$filter|${query.trim()}|$sort"
    LaunchedEffect(reqKey, refreshTick) {
        if (query.isNotBlank()) delay(350)
        // 只有筛选条件真的变了才清空旧列表并回到顶部；从详情返回（同一个 key）保留列表和位置
        val sameKey = state.itemsKey == reqKey
        if (!sameKey) {
            state.items = emptyList()
            state.page = 1
            state.pages = 1
            state.total = 0
            state.deletedMatches = emptyList()
            state.wishMatches = emptyList()
            state.notFoundCode = ""
        }
        loading = true
        error = ""
        try {
            val p = withContext(Dispatchers.IO) {
                ApiClient.getLibrary(selectedLib, query.trim(), filter, 1, sort = sort)
            }
            state.items = p.items
            state.page = p.page
            state.pages = p.pages
            state.total = p.total
            state.deletedMatches = p.deletedMatches
            state.wishMatches = p.wishMatches
            state.notFoundCode = p.notFoundCode
            state.itemsKey = reqKey
            // 新筛选的结果回来后回到顶部。放到独立 scope 里执行：
            // 不能在 LaunchedEffect 里直接 await scrollToItem——首次进入时列表还没挂载，会一直挂起导致请求都发不出去。
            if (!sameKey && p.items.isNotEmpty()) {
                scope.launch {
                    try {
                        if (state.listMode) listState.scrollToItem(0) else gridState.scrollToItem(0)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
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
                    ApiClient.getLibrary(
                        state.selectedLib, state.query.trim(), state.filter,
                        state.page + 1, sort = state.sort
                    )
                }
                state.items = state.items + p.items
                state.page = p.page
                state.pages = p.pages
                state.total = p.total
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                loadingMore = false
            }
        }
    }

    Column(modifier.fillMaxSize().background(AppColors.Bg)) {
        // 顶部标题
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "媒体库",
                    color = AppColors.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                val sub = profile?.let { p ->
                    "共 ${p.total} 部 · " + (if (p.mediaOnline) "媒体电脑在线" else "媒体电脑离线")
                } ?: "加载中…"
                Text(sub, color = AppColors.TextSecondary, fontSize = 11.5.sp)
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.Surface2)
                    .clickable { refreshTick++ },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = AppColors.TextSecondary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.Surface2)
                    .clickable { onLogout() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.ExitToApp, contentDescription = "退出登录", tint = AppColors.TextSecondary, modifier = Modifier.size(20.dp))
            }
        }

        // 搜索框
        BasicTextField(
            value = query,
            onValueChange = { state.query = it },
            singleLine = true,
            textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 14.sp),
            cursorBrush = SolidColor(AppColors.Primary),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            decorationBox = { inner ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(AppColors.Surface2)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = AppColors.TextSecondary, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("搜索番号、标题、演员、标签、备注…", color = AppColors.TextSecondary, fontSize = 13.sp)
                        }
                        inner()
                    }
                    if (query.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "清除",
                            color = AppColors.Primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { state.query = "" }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        )

        // 媒体分类
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                PillChip(text = "全部", selected = selectedLib.isEmpty(), onClick = { state.selectedLib = "" })
            }
            profile?.libraries?.forEach { lib ->
                item {
                    PillChip(
                        text = "${lib.label} ${lib.count}",
                        selected = selectedLib == lib.id,
                        onClick = { state.selectedLib = if (selectedLib == lib.id) "" else lib.id }
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // 筛选
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FILTERS.forEach { (key, label) ->
                PillChip(text = label, selected = filter == key, onClick = { state.filter = key }, small = true)
            }
        }

        Spacer(Modifier.height(6.dp))

        // 排序 / 视图 / 总数
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(AppColors.Surface2)
                        .clickable { sortMenu = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Sort, contentDescription = null, tint = AppColors.Primary, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        SORTS.firstOrNull { it.first == sort }?.second ?: "排序",
                        color = AppColors.TextPrimary,
                        fontSize = 12.sp
                    )
                }
                DropdownMenu(
                    expanded = sortMenu,
                    onDismissRequest = { sortMenu = false }
                ) {
                    SORTS.forEach { (key, label) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    label,
                                    fontSize = 13.sp,
                                    fontWeight = if (sort == key) FontWeight.Bold else FontWeight.Normal,
                                    color = if (sort == key) AppColors.Primary else AppColors.TextPrimary
                                )
                            },
                            onClick = {
                                state.sort = key
                                sortMenu = false
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(AppColors.Surface2)
                    .clickable { state.listMode = !state.listMode },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (listMode) Icons.Filled.GridView else Icons.Filled.ViewList,
                    contentDescription = if (listMode) "切换海报墙" else "切换列表视图",
                    tint = AppColors.TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "共 $total 部",
                color = AppColors.TextSecondary,
                fontSize = 12.sp
            )
        }

        val header: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth()) {
                if (notFoundCode.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.Primary.copy(alpha = 0.12f))
                            .border(1.dp, AppColors.Primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "库里没有：$notFoundCode",
                            color = AppColors.Primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        ApiClient.addWish(notFoundCode, "", emptyList(), "")
                                    }
                                    Toast.makeText(context, "已加入愿望单", Toast.LENGTH_SHORT).show()
                                    state.notFoundCode = ""
                                } catch (e: Exception) {
                                    Toast.makeText(context, e.message ?: "加入失败", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }) { Text("加入愿望单", color = AppColors.Primary, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                if (deletedMatches.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.Surface2)
                            .clickable { onOpenDeletedHistory(query.trim()) }
                            .padding(12.dp)
                    ) {
                        Text(
                            "已删除台账中有 ${deletedMatches.size} 条匹配 · 点击查看",
                            color = AppColors.Primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                        deletedMatches.take(3).forEach { d ->
                            Text(
                                "${d.code.ifBlank { d.num }}  ${d.title.ifBlank { d.folderName }}",
                                color = AppColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
                if (wishMatches.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.Surface2)
                            .clickable { onOpenWishlist() }
                            .padding(12.dp)
                    ) {
                        Text(
                            "愿望单中有 ${wishMatches.size} 条匹配 · 点击查看",
                            color = AppColors.Blue,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                        wishMatches.take(3).forEach { w ->
                            Text(
                                "${w.code.ifBlank { w.title }}  ${w.title}",
                                color = AppColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
                if (notFoundCode.isNotBlank() || deletedMatches.isNotEmpty() || wishMatches.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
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
            gridState = gridState,
            listState = listState,
            header = header
        )
    }
}