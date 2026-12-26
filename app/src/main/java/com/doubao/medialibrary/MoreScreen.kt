package com.doubao.medialibrary

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(modifier: Modifier = Modifier, onNavigate: (String) -> Unit) {
    Column(modifier.fillMaxSize()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface
            ),
            title = { Text("更多", fontWeight = FontWeight.Bold) }
        )
        Column(Modifier.verticalScroll(rememberScrollState())) {
            MoreRow("随机推荐", "随机抽取 20 部影片", Icons.Filled.Shuffle) { onNavigate("random") }
            HorizontalDivider(color = Color(0xFF262A31))
            MoreGroupTitle("演员与标签")
            MoreRow("女优", "按作品数排序", Icons.Filled.Female) { onNavigate("actors/female") }
            MoreRow("男优", "按作品数排序", Icons.Filled.Male) { onNavigate("actors/male") }
            MoreRow("全部演员", "含男女演员", Icons.Filled.Star) { onNavigate("actors/all") }
            MoreRow("标签", "按热度查看所有标签", Icons.Filled.Label) { onNavigate("genres") }
            HorizontalDivider(color = Color(0xFF262A31))
            MoreGroupTitle("我的收藏与列表")
            MoreRow("收藏", "已标记收藏的影片，可导出 CSV", Icons.Filled.Favorite) {
                onNavigate("filtered/favorite/${Uri.encode("我的收藏")}")
            }
            MoreRow("愿望单", "想看但库里还没有的影片", Icons.Filled.List) { onNavigate("wishlist") }
            MoreRow("我的片单", "自建片单", Icons.Filled.PlaylistPlay) { onNavigate("playlists") }
            HorizontalDivider(color = Color(0xFF262A31))
            MoreGroupTitle("筛选")
            MoreRow("有备注影片", "NFO 里写了备注的影片", Icons.Filled.EditNote) {
                onNavigate("filtered/note_yes/${Uri.encode("有备注影片")}")
            }
            MoreRow("无备注影片", "还没写备注的影片", Icons.Filled.Note) {
                onNavigate("filtered/note_no/${Uri.encode("无备注影片")}")
            }
            MoreRow("可更新LTX", "本地不是 LTX，LTX 站上有资源，可导出下载地址", Icons.Filled.Refresh) {
                onNavigate("filtered/ltx/${Uri.encode("可更新LTX")}")
            }
            MoreRow("待删除", "已标记删除的影片，可导出 CSV", Icons.Filled.Delete) {
                onNavigate("filtered/deleted/${Uri.encode("待删除")}")
            }
            MoreRow("已删除台账", "删除记录，可转入愿望单", Icons.Filled.History) {
                onNavigate("deleted_history?q=")
            }
            MoreRow("缺封面", "还没有封面的影片", Icons.Filled.Category) {
                onNavigate("filtered/missing_poster/${Uri.encode("缺封面")}")
            }
            MoreRow("缺NFO", "还没有 NFO 的影片", Icons.Filled.Category) {
                onNavigate("filtered/missing_nfo/${Uri.encode("缺NFO")}")
            }
            Spacer(Modifier.padding(12.dp))
        }
    }
}

@Composable
private fun MoreGroupTitle(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun MoreRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}