package com.doubao.medialibrary

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    var showSubSearch by remember { mutableStateOf(false) }
    var subVideoIndex by remember { mutableStateOf(0) }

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

    Box(Modifier.fillMaxSize().background(AppColors.Bg)) {
        val d = detail
        when {
            loading && d == null -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = AppColors.Primary)
            error.isNotBlank() && d == null -> Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("加载失败：$error", color = AppColors.Danger)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { tick++ },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary, contentColor = AppColors.OnPrimary)
                ) { Text("重试") }
            }
            d != null -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // ================= 顶部大图 + 海报 + 标题 =================
                    val img = d.fanartUrl.ifBlank { d.posterUrl }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .background(AppColors.Surface2)
                    ) {
                        if (img.isNotBlank()) {
                            RemoteImage(url = img, modifier = Modifier.fillMaxSize())
                        }
                        if (d.hasZhSubtitle) {
                            ZhSubtitleCornerBadge(
                                Modifier
                                    .align(Alignment.TopStart)
                                    .padding(top = 54.dp)
                                    .width(60.dp)
                                    .height(60.dp)
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x33000000), Color(0x88000000), AppColors.Bg)
                                    )
                                )
                        )
                        // 呼吸感留白的顶部返回
                        Box(
                            modifier = Modifier
                                .padding(start = 12.dp, top = 12.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0x77000000))
                                .clickable { onBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                Modifier
                                    .width(104.dp)
                                    .height(156.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                            ) {
                                PosterBox(url = d.posterUrl, code = d.code, modifier = Modifier.fillMaxSize()) {
                                    if (d.hasZhSubtitle) {
                                        ZhSubtitleCornerBadge(Modifier.matchParentSize())
                                    }
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    d.title.ifBlank { d.shortName },
                                    color = AppColors.TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (d.code.isNotBlank()) {
                                    Text(
                                        d.code,
                                        color = AppColors.Primary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (d.date.isNotBlank()) Tag(d.date, AppColors.Surface3)
                                    Tag(d.libLabel.ifBlank { d.libId }, AppColors.Surface3)
                                    if (d.hasZhSubtitle) Tag("中文字幕", AppColors.Blue)
                                    else if (d.hasSubtitle) Tag("有字幕", AppColors.Blue.copy(alpha = 0.75f))
                                    if (d.ltxUpdate) Tag("可更新LTX", AppColors.Green)
                                }
                            }
                        }
                    }

                    Column(Modifier.padding(horizontal = 14.dp)) {
                        // ================= 操作按钮排 =================
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        ) {
                            Button(
                                onClick = {
                                    val intent = Intent(context, PlayerActivity::class.java)
                                        .putExtra("media_id", mediaId)
                                        .putExtra("video_index", 0)
                                    context.startActivity(intent)
                                },
                                enabled = d.online && d.videos.isNotEmpty(),
                                modifier = Modifier.weight(1f).height(46.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppColors.Primary,
                                    contentColor = AppColors.OnPrimary,
                                    disabledContainerColor = AppColors.Surface3,
                                    disabledContentColor = AppColors.TextSecondary
                                ),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("播放", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                            val isFav = d.status == "favorite"
                            ActionCircle(
                                icon = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                label = if (isFav) "已收藏" else "收藏",
                                tint = if (isFav) AppColors.Primary else AppColors.TextPrimary,
                                active = isFav,
                                enabled = !busy
                            ) {
                                val target = if (isFav) null else "favorite"
                                runAction(if (isFav) "已取消收藏" else "已收藏") { ApiClient.setStatus(d.name, target) }
                            }
                            val isDel = d.status == "deleted"
                            ActionCircle(
                                icon = Icons.Filled.Delete,
                                label = if (isDel) "待删除" else "待删",
                                tint = if (isDel) AppColors.Danger else AppColors.TextPrimary,
                                active = isDel,
                                enabled = !busy
                            ) {
                                val target = if (isDel) null else "deleted"
                                runAction(if (isDel) "已取消待删除标记" else "已标记为待删除") { ApiClient.setStatus(d.name, target) }
                            }
                            ActionCircle(
                                icon = Icons.Filled.PlaylistAdd,
                                label = "片单",
                                tint = AppColors.TextPrimary,
                                active = d.playlists.any { it.checked },
                                enabled = !busy
                            ) {
                                playlistChecks = d.playlists.associate { it.id to it.checked }
                                showPlaylistDialog = true
                            }
                            ActionCircle(
                                icon = Icons.Filled.Subtitles,
                                label = "字幕",
                                tint = AppColors.TextPrimary,
                                active = false,
                                enabled = true
                            ) {
                                subVideoIndex = 0
                                showSubSearch = true
                            }
                        }
                        val inPl = d.playlists.filter { it.checked }
                        if (inPl.isNotEmpty()) {
                            Text(
                                "已在片单：" + inPl.joinToString("、") { it.name },
                                color = AppColors.TextSecondary,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(top = 8.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!d.online) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "媒体源当前离线：请确认 192.168.6.6 那台电脑已开机。列表信息来自缓存，播放会失败。",
                                color = Color(0xFFFFCDD2),
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF4A1C1C))
                                    .padding(12.dp)
                            )
                        }

                        // ================= 演员 =================
                        if (d.actors.isNotEmpty()) {
                            SectionTitle("演员")
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                d.actors.forEach { a ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(64.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onOpenActor(a.name) }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(CircleShape)
                                                .background(AppColors.Surface3)
                                                .border(1.dp, AppColors.Primary.copy(alpha = 0.45f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                a.name.take(1),
                                                color = AppColors.Primary,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            a.name,
                                            color = AppColors.TextPrimary,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(top = 5.dp)
                                        )
                                        if (a.role.isNotBlank()) {
                                            Text(
                                                a.role,
                                                color = AppColors.TextSecondary,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // ================= 文件与字幕 =================
                        SectionTitle("文件与字幕（${d.videos.size}）", trailing = {
                            Text(
                                "搜索字幕",
                                color = AppColors.Primary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { subVideoIndex = 0; showSubSearch = true }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        })
                        if (d.videos.isEmpty()) {
                            Text("没有可播放的视频文件", color = AppColors.TextSecondary, fontSize = 13.sp)
                        }
                        d.videos.forEachIndexed { index, v ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AppColors.Surface2)
                                    .padding(13.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        v.name,
                                        color = AppColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (d.videos.size > 1) {
                                        Spacer(Modifier.width(6.dp))
                                        Tag("第${index + 1}个", AppColors.Surface3)
                                    }
                                }
                                Spacer(Modifier.height(7.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (v.isHevc) Tag("HEVC", AppColors.Blue.copy(alpha = 0.8f))
                                    if (v.codec.isNotBlank()) Tag(v.codec.uppercase(), AppColors.Surface3)
                                    if (v.ext.isNotBlank()) Tag(v.ext.uppercase(), AppColors.Surface3)
                                    val sz = formatSize(v.size)
                                    if (sz.isNotBlank()) {
                                        Text(sz, color = AppColors.TextSecondary, fontSize = 11.sp)
                                    }
                                }
                                Spacer(Modifier.height(9.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (v.subtitleName.isNotBlank()) AppColors.Green else AppColors.TextSecondary.copy(alpha = 0.5f))
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (v.subtitleName.isNotBlank()) "已自动匹配字幕：${v.subtitleName}"
                                        else if (d.subtitles.isNotEmpty()) "未匹配到合适字幕（文件夹内有 ${d.subtitles.size} 个字幕可选）"
                                        else "无外挂字幕，可点右侧「搜索字幕」在线找",
                                        style = androidx.compose.ui.text.TextStyle(
                                            color = if (v.subtitleName.isNotBlank()) AppColors.TextPrimary else AppColors.TextSecondary,
                                            fontSize = 11.5.sp
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(Modifier.height(11.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            val intent = Intent(context, PlayerActivity::class.java)
                                                .putExtra("media_id", mediaId)
                                                .putExtra("video_index", index)
                                            context.startActivity(intent)
                                        },
                                        enabled = d.online,
                                        modifier = Modifier.weight(1f).height(38.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AppColors.Primary,
                                            contentColor = AppColors.OnPrimary,
                                            disabledContainerColor = AppColors.Surface3,
                                            disabledContentColor = AppColors.TextSecondary
                                        ),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("播放本集", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            subVideoIndex = index
                                            showSubSearch = true
                                        },
                                        modifier = Modifier.weight(1f).height(38.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Icon(Icons.Filled.Subtitles, contentDescription = null, tint = AppColors.TextPrimary, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("搜索字幕", color = AppColors.TextPrimary, fontSize = 12.5.sp)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .clickable { copyToClipboard(context, "视频地址", ApiClient.absolute(v.streamUrl)) }
                                            .padding(vertical = 3.dp)
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = AppColors.TextSecondary, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("复制视频地址", color = AppColors.TextSecondary, fontSize = 11.5.sp)
                                    }
                                    val subUrl = v.subtitle?.srtUrl ?: d.subtitles.firstOrNull()?.srtUrl
                                    if (subUrl != null && d.subtitles.isNotEmpty()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .clickable { copyToClipboard(context, "字幕地址", ApiClient.absolute(subUrl)) }
                                                .padding(vertical = 3.dp)
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = AppColors.TextSecondary, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("复制字幕地址", color = AppColors.TextSecondary, fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // ================= 备注 =================
                        SectionTitle("备注", trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { noteDraft = d.note; showNoteDialog = true }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, tint = AppColors.Primary, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("编辑", color = AppColors.Primary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        })
                        Text(
                            d.note.ifBlank { "暂无备注，点右上角「编辑」写一条" },
                            color = if (d.note.isBlank()) AppColors.TextSecondary else AppColors.TextPrimary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppColors.Surface2)
                                .padding(12.dp)
                        )

                        // ================= 标签 =================
                        SectionTitle("标签", trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { genresDraft = d.genres.joinToString("、"); showGenresDialog = true }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, tint = AppColors.Primary, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("编辑标签", color = AppColors.Primary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        })
                        if (d.genres.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                d.genres.forEach { g ->
                                    Text(
                                        g,
                                        color = AppColors.Primary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(AppColors.Primary.copy(alpha = 0.13f))
                                            .clickable { onOpenGenre(g) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        } else {
                            Text("暂无标签", color = AppColors.TextSecondary, fontSize = 13.sp)
                        }

                        // ================= 文件夹内字幕 =================
                        if (d.subtitles.isNotEmpty()) {
                            SectionTitle("文件夹内字幕（${d.subtitles.size}）")
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AppColors.Surface2)
                            ) {
                                d.subtitles.forEachIndexed { idx, s ->
                                    if (idx > 0) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp)
                                                .height(1.dp)
                                                .background(AppColors.Outline.copy(alpha = 0.6f))
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                    ) {
                                        Icon(Icons.Filled.Subtitles, contentDescription = null, tint = AppColors.TextSecondary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            s.name + (if (s.lang.isNotBlank()) "  ·  ${s.lang}" else ""),
                                            color = AppColors.TextPrimary,
                                            fontSize = 12.5.sp,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { copyToClipboard(context, "字幕地址", ApiClient.absolute(s.srtUrl)) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "复制字幕地址", tint = AppColors.TextSecondary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(34.dp))
                    }
                }
            }
        }
    }

    // ================= 字幕搜索抽屉 =================
    if (showSubSearch && detail != null) {
        val d = detail!!
        ModalBottomSheet(
            onDismissRequest = { showSubSearch = false },
            containerColor = AppColors.Surface,
            contentColor = AppColors.TextPrimary
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("搜索字幕", color = AppColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "保存到第 ${subVideoIndex + 1} 个视频 · ${d.code.ifBlank { d.name }}",
                            color = AppColors.TextSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(AppColors.Surface2)
                            .clickable { showSubSearch = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = AppColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
                SubtitleSearchContent(
                    initialCode = d.code.ifBlank { d.title },
                    mediaId = mediaId,
                    videoIndex = subVideoIndex,
                    onSaved = { filename ->
                        tick++
                        if (filename.isNotBlank()) {
                            Toast.makeText(context, "已保存并刷新：$filename", Toast.LENGTH_SHORT).show()
                        }
                        showSubSearch = false
                    }
                )
            }
        }
    }

    // ================= 备注弹窗 =================
    if (showNoteDialog) {
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            containerColor = AppColors.Surface,
            title = { Text("编辑备注", color = AppColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder = { Text("写点备注…", color = AppColors.TextSecondary) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "备注、收藏、待删除会同步到同番号的其它版本",
                    color = AppColors.TextSecondary,
                    fontSize = 11.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showNoteDialog = false
                    val d = detail ?: return@TextButton
                    runAction("备注已保存") { ApiClient.saveNote(d.name, noteDraft.trim()) }
                }) { Text("保存", color = AppColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text("取消", color = AppColors.TextSecondary) } }
        )
    }

    // ================= 标签弹窗 =================
    if (showGenresDialog) {
        AlertDialog(
            onDismissRequest = { showGenresDialog = false },
            containerColor = AppColors.Surface,
            title = { Text("编辑标签", color = AppColors.TextPrimary) },
            text = {
                Column {
                    OutlinedTextField(
                        value = genresDraft,
                        onValueChange = { genresDraft = it },
                        placeholder = { Text("多个标签用顿号、逗号或空格分隔", color = AppColors.TextSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "会备份并改写该影片的 NFO 文件；备注会同步到同番号的其它版本",
                        color = AppColors.TextSecondary,
                        fontSize = 11.5.sp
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
                }) { Text("保存", color = AppColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showGenresDialog = false }) { Text("取消", color = AppColors.TextSecondary) } }
        )
    }

    // ================= 片单弹窗 =================
    if (showPlaylistDialog) {
        val d = detail
        AlertDialog(
            onDismissRequest = { showPlaylistDialog = false },
            containerColor = AppColors.Surface,
            title = { Text("加入片单", color = AppColors.TextPrimary) },
            text = {
                if (d == null || d.playlists.isEmpty()) {
                    Text("还没有片单，请先到「发现 → 片单」新建。", color = AppColors.TextSecondary)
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
                                Text(p.name, color = AppColors.TextPrimary)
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
                }) { Text("保存", color = AppColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showPlaylistDialog = false }) { Text("取消", color = AppColors.TextSecondary) } }
        )
    }
}

@Composable
private fun ActionCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(44.dp)
            .clickable(enabled = enabled) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (active) AppColors.Primary.copy(alpha = 0.16f) else AppColors.Surface2)
                .border(1.dp, if (active) AppColors.Primary.copy(alpha = 0.55f) else AppColors.Outline, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = if (enabled) tint else tint.copy(alpha = 0.4f), modifier = Modifier.size(19.dp))
        }
        Text(label, color = AppColors.TextSecondary, fontSize = 9.5.sp, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
    }
}