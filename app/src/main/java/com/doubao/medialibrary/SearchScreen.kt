package com.doubao.medialibrary

import android.content.Context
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

private const val SEARCH_PREFS = "search_prefs"
private const val KEY_RECENT = "recent_queries"

private fun loadRecentQueries(context: Context): List<String> {
    val raw = context.getSharedPreferences(SEARCH_PREFS, Context.MODE_PRIVATE)
        .getString(KEY_RECENT, "[]") ?: "[]"
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun saveRecentQueries(context: Context, list: List<String>) {
    val arr = JSONArray()
    list.forEach { arr.put(it) }
    context.getSharedPreferences(SEARCH_PREFS, Context.MODE_PRIVATE).edit()
        .putString(KEY_RECENT, arr.toString())
        .apply()
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SearchScreen(
    state: LibraryUiState,
    gridState: LazyGridState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    autoFocus: Boolean,
    onAutoFocusConsumed: () -> Unit,
    onOpen: (Int) -> Unit,
    onLogout: () -> Unit,
    onOpenDeletedHistory: (String) -> Unit,
    onOpenWishlist: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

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
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var refreshTick by remember { mutableStateOf(0) }
    var focused by remember { mutableStateOf(false) }
    var recent by remember { mutableStateOf(loadRecentQueries(context)) }

    fun rememberQuery(raw: String) {
        val q = raw.trim()
        if (q.isBlank()) return
        val next = (listOf(q) + recent.filterNot { it.equals(q, ignoreCase = true) }).take(10)
        recent = next
        saveRecentQueries(context, next)
    }

    fun clearRecent() {
        recent = emptyList()
        saveRecentQueries(context, emptyList())
    }

    if (autoFocus) {
        LaunchedEffect(autoFocus) {
            delay(180)
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
            keyboard?.show()
            onAutoFocusConsumed()
        }
    }

    LaunchedEffect(refreshTick) {
        try {
            profile = withContext(Dispatchers.IO) { ApiClient.getProfile() }
        } catch (e: Exception) {
            if (e is ApiException && e.code == 401) onLogout()
        }
    }

    val reqKey = "$selectedLib|$filter|${query.trim()}|$sort"
    LaunchedEffect(reqKey, refreshTick) {
        if (query.isBlank()) {
            loading = false
            error = ""
            state.items = emptyList()
            state.page = 1
            state.pages = 1
            state.total = 0
            state.deletedMatches = emptyList()
            state.wishMatches = emptyList()
            state.notFoundCode = ""
            state.itemsKey = ""
            return@LaunchedEffect
        }
        delay(350)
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
        if (query.isBlank() || loading || loadingMore || page >= pages) return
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
        // 标题
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp)
        ) {
            Text(
                "搜索",
                color = AppColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                "番号 · 标题 · 演员 · 标签 · 备注",
                color = AppColors.TextSecondary,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        // 搜索框
        BasicTextField(
            value = state.query,
            onValueChange = { state.query = it },
            singleLine = true,
            textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 14.5.sp),
            cursorBrush = SolidColor(AppColors.Primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                rememberQuery(state.query)
                focusManager.clearFocus()
            }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { focused = it.isFocused },
            decorationBox = { inner ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(AppColors.Surface2)
                        .border(
                            1.5.dp,
                            if (focused) AppColors.Primary else AppColors.Outline,
                            RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = if (focused) AppColors.Primary else AppColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(9.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                "搜索番号、标题、演员、标签、备注…",
                                color = AppColors.TextSecondary,
                                fontSize = 13.5.sp
                            )
                        }
                        inner()
                    }
                    if (query.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(21.dp)
                                .clip(CircleShape)
                                .background(AppColors.Surface3)
                                .clickable { state.query = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "清除",
                                tint = AppColors.TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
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

        if (query.isBlank()) {
            // 空输入：最近搜索 + 提示
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                if (recent.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("最近搜索", color = AppColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "清空",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { clearRecent() }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recent.take(8).forEach { q ->
                            PillChip(text = q, selected = false, onClick = { state.query = q }, small = true)
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(AppColors.Surface2),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = AppColors.TextSecondary.copy(alpha = 0.8f),
                            modifier = Modifier.size(27.dp)
                        )
                    }
                    Text(
                        "搜索影片",
                        color = AppColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    Text(
                        "输入番号、标题、演员、标签或备注开始搜索",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 5.dp)
                    )
                    Text(
                        "例如：SSIS-766、三上悠亚、中文字幕",
                        color = AppColors.TextSecondary.copy(alpha = 0.75f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        } else {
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
                Text("共 $total 部", color = AppColors.TextSecondary, fontSize = 12.sp)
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
                onOpen = { id ->
                    rememberQuery(state.query)
                    focusManager.clearFocus()
                    onOpen(id)
                },
                onRetry = { refreshTick++ },
                onLoadMore = { loadMore() },
                modifier = Modifier.weight(1f),
                gridState = gridState,
                listState = listState,
                header = header
            )
        }
    }
}