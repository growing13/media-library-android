package com.doubao.medialibrary

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilteredListScreen(
    filter: String,
    title: String,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<MediaSummary>>(emptyList()) }
    var page by remember { mutableStateOf(1) }
    var pages by remember { mutableStateOf(1) }
    var total by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    var listMode by rememberSaveable { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var exportMsg by remember { mutableStateOf("") }

    val canExport = filter == "ltx" || filter == "favorite" || filter == "deleted"

    LaunchedEffect(filter, tick) {
        loading = true
        error = ""
        try {
            val p = withContext(Dispatchers.IO) { ApiClient.getLibrary("", "", filter, 1) }
            items = p.items
            page = p.page
            pages = p.pages
            total = p.total
        } catch (e: Exception) {
            if (e is ApiException && e.code == 401) onLogout()
            else error = e.message ?: "加载失败"
        } finally {
            loading = false
        }
    }

    fun loadMore() {
        if (loading || loadingMore || page >= pages) return
        loadingMore = true
        scope.launch {
            try {
                val p = withContext(Dispatchers.IO) { ApiClient.getLibrary("", "", filter, page + 1) }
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

    fun startExport() {
        if (exporting) return
        exporting = true
        exportMsg = ""
        scope.launch {
            try {
                if (filter == "ltx") {
                    exportMsg = "正在检查下载地址…"
                    val prep = withContext(Dispatchers.IO) { ApiClient.prepareLtxExport() }
                    val needed = prep.optInt("needed", 0)
                    if (needed > 0) {
                        for (i in 0 until 240) {
                            delay(1500)
                            val st = withContext(Dispatchers.IO) { ApiClient.getLtxStatus() }
                            val links = st.optJSONObject("links")
                            val running = links?.optBoolean("running", false) ?: false
                            val done = links?.optInt("done", 0) ?: 0
                            val total = links?.optInt("total", 0) ?: 0
                            if (running) {
                                exportMsg = "正在获取下载地址 $done/$total…"
                                continue
                            }
                            val err = links?.optString("error") ?: ""
                            if (err.isNotBlank()) exportMsg = "⚠ $err，将导出已获取的部分"
                            break
                        }
                    }
                    exportMsg = "正在生成并下载 CSV…"
                    val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    val saved = withContext(Dispatchers.IO) {
                        ApiClient.downloadCsv(context, "/export/ltx", "可更新LTX下载地址_$ts.csv")
                    }
                    exportMsg = "已保存到：$saved"
                    Toast.makeText(context, "CSV 已保存到手机下载目录", Toast.LENGTH_LONG).show()
                } else {
                    val filename = if (filter == "favorite") "我的收藏.csv" else "标记删除.csv"
                    exportMsg = "正在生成并下载 CSV…"
                    val saved = withContext(Dispatchers.IO) {
                        ApiClient.downloadCsv(context, "/export/$filter", filename)
                    }
                    exportMsg = "已保存到：$saved"
                    Toast.makeText(context, "CSV 已保存到手机下载目录", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                exportMsg = "导出失败：${e.message ?: "未知错误"}"
            } finally {
                exporting = false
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
                        "$title · $total",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (canExport) {
                        if (exporting) {
                            Box(Modifier.padding(12.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        } else {
                            IconButton(onClick = { startExport() }) {
                                Icon(Icons.Filled.Download, contentDescription = "导出 CSV")
                            }
                        }
                    }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
        ) {
            if (exportMsg.isNotBlank()) {
                Text(
                    exportMsg,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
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
                onRetry = { tick++ },
                onLoadMore = { loadMore() },
                modifier = Modifier.weight(1f)
            )
        }
    }
}