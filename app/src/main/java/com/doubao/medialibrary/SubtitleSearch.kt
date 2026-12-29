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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun subtitleLangLabel(lang: String): String {
    return when {
        lang.startsWith("zh-CN") -> "简体中文"
        lang.startsWith("zh-TW") -> "繁体中文"
        lang.startsWith("zh") -> "中文"
        lang.startsWith("en") -> "英文"
        lang.startsWith("ja") -> "日文"
        lang.isBlank() -> "未知语言"
        else -> lang
    }
}

/**
 * 字幕搜索面板：按番号搜索迅雷字幕源 → 预览 → 保存到影视库 / 下载到本地。
 * 后端代理见 /api/app/subtitle/search|preview|save。
 */
@Composable
fun SubtitleSearchContent(
    initialCode: String,
    mediaId: Int,
    videoIndex: Int = 0,
    onSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
    autoSearch: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialCode) }
    var searchedCode by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<SubSearchItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var busyId by remember { mutableStateOf("") }
    var previewItem by remember { mutableStateOf<SubSearchItem?>(null) }
    var preview by remember { mutableStateOf<SubPreview?>(null) }
    var previewLoading by remember { mutableStateOf(false) }

    fun doSearch(code: String) {
        val c = code.trim()
        if (c.isBlank()) {
            error = "请先填写番号"
            return
        }
        loading = true
        error = ""
        searched = true
        preview = null
        previewItem = null
        scope.launch {
            try {
                val list = withContext(Dispatchers.IO) { ApiClient.searchSubtitles(c) }
                items = list
                searchedCode = c
            } catch (e: Exception) {
                items = emptyList()
                error = e.message ?: "搜索失败"
            } finally {
                loading = false
            }
        }
    }

    fun openPreview(item: SubSearchItem) {
        previewItem = item
        preview = null
        previewLoading = true
        scope.launch {
            try {
                preview = withContext(Dispatchers.IO) { ApiClient.previewSubtitle(item.id) }
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "预览失败", Toast.LENGTH_LONG).show()
                previewItem = null
            } finally {
                previewLoading = false
            }
        }
    }

    fun saveToLibrary(item: SubSearchItem) {
        if (busyId.isNotBlank()) return
        busyId = item.id
        scope.launch {
            try {
                val resp = withContext(Dispatchers.IO) {
                    ApiClient.saveSubtitleToLibrary(mediaId, item.id, videoIndex)
                }
                val fn = resp.optString("filename")
                val bak = resp.optString("backup")
                val msg = if (bak.isNotBlank()) "已保存到影视库并标记为中文字幕：$fn（原字幕已备份 .bak）"
                else "已保存到影视库并标记为中文字幕：$fn"
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                onSaved(fn)
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "保存失败", Toast.LENGTH_LONG).show()
            } finally {
                busyId = ""
            }
        }
    }

    fun downloadLocal(item: SubSearchItem) {
        if (busyId.isNotBlank()) return
        busyId = item.id
        scope.launch {
            try {
                val pv = withContext(Dispatchers.IO) {
                    if (preview != null && previewItem?.id == item.id) preview!!
                    else ApiClient.previewSubtitle(item.id)
                }
                val base = item.fileName.substringBeforeLast('.', item.fileName.ifBlank { item.name })
                val ext = pv.ext.ifBlank { item.ext }.ifBlank { "srt" }
                val fname = "$base.$ext"
                val mime = if (ext == "vtt") "text/vtt" else "application/x-subrip"
                val loc = withContext(Dispatchers.IO) {
                    ApiClient.saveTextToDownloads(context, fname, pv.text, mime)
                }
                Toast.makeText(context, "已下载到：$loc", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "下载失败", Toast.LENGTH_LONG).show()
            } finally {
                busyId = ""
            }
        }
    }

    LaunchedEffect(initialCode) {
        if (autoSearch && initialCode.isNotBlank() && !searched && !loading) {
            doSearch(initialCode)
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        val pvItem = previewItem
        if (pvItem != null) {
            // ---------- 预览 ----------
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "← 返回列表",
                    color = AppColors.Primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { previewItem = null; preview = null }
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                )
            }
            Text(
                preview?.name ?: pvItem.fileName,
                color = AppColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val p = preview
            if (p != null) {
                Text(
                    "${subtitleLangLabel(p.lang.ifBlank { pvItem.lang })} · ${p.ext.uppercase()} · ${formatSize(p.size)} · ${p.encoding}",
                    color = AppColors.TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 3.dp, bottom = 10.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 340.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF080B0F))
                        .padding(12.dp)
                ) {
                    Text(
                        p.text,
                        color = Color(0xFFE5E7EB),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { saveToLibrary(pvItem) },
                        enabled = busyId != pvItem.id,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary, contentColor = AppColors.OnPrimary),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        Text(if (busyId == pvItem.id) "保存中…" else "保存到影视库", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = { downloadLocal(pvItem) },
                        enabled = busyId != pvItem.id,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        Text(if (busyId == pvItem.id) "处理中…" else "下载到本地", color = AppColors.TextPrimary, fontSize = 13.sp)
                    }
                }
            } else {
                Box(
                    Modifier.fillMaxWidth().height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (previewLoading) CircularProgressIndicator(color = AppColors.Primary)
                }
            }
        } else {
            // ---------- 搜索框 ----------
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(AppColors.Primary),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppColors.Surface2)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = AppColors.TextSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.weight(1f)) {
                                if (query.isEmpty()) {
                                    Text("输入番号，如 SSIS-001", color = AppColors.TextSecondary, fontSize = 13.sp)
                                }
                                inner()
                            }
                            if (query.isNotEmpty()) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "清空",
                                    tint = AppColors.TextSecondary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { query = "" }
                                )
                            }
                        }
                    }
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { doSearch(query) },
                    enabled = !loading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary, contentColor = AppColors.OnPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text("搜索", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            Text(
                "字幕来源：迅雷字幕（需要 NAS 能访问外网）。保存时会写成和视频同名的字幕，已有的先备份为 .bak。",
                color = AppColors.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
            if (error.isNotBlank()) {
                Text(
                    error,
                    color = AppColors.Danger,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            when {
                loading -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AppColors.Primary)
                }
                searched && items.isEmpty() && error.isBlank() -> Text(
                    "没有找到匹配「$searchedCode」的字幕，可以换个写法试试（例如去掉中间的横杠或换成大写）。",
                    color = AppColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 16.dp)
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (items.isNotEmpty()) {
                        Text(
                            "共 ${items.size} 条结果 · 已按中文 / SRT 优先排序",
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    items.forEach { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(AppColors.Surface2)
                                .padding(12.dp)
                        ) {
                            Text(
                                item.name.ifBlank { item.fileName },
                                color = AppColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 5.dp)
                            ) {
                                Tag(subtitleLangLabel(item.lang), AppColors.Surface3)
                                Spacer(Modifier.width(6.dp))
                                Tag(item.ext.uppercase().ifBlank { "SRT" }, AppColors.Surface3)
                                if (item.ext.lowercase() in listOf("ass", "ssa")) {
                                    Spacer(Modifier.width(6.dp))
                                    Text("保存时自动转 VTT", color = AppColors.TextSecondary, fontSize = 10.5.sp)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmallAction("预览", primary = false, enabled = busyId.isBlank()) { openPreview(item) }
                                SmallAction(if (busyId == item.id) "保存中…" else "保存到影视库", primary = true, enabled = busyId.isBlank()) {
                                    saveToLibrary(item)
                                }
                                SmallAction("下载到本地", primary = false, enabled = busyId.isBlank()) { downloadLocal(item) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallAction(text: String, primary: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val bg = if (primary) AppColors.Primary else AppColors.Surface3
    val fg = if (primary) AppColors.OnPrimary else AppColors.TextPrimary
    Text(
        text,
        color = if (enabled) fg else fg.copy(alpha = 0.45f),
        fontSize = 12.sp,
        fontWeight = if (primary) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (enabled) bg else bg.copy(alpha = 0.6f))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp)
    )
}