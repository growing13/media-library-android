package com.doubao.medialibrary

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class DiscoverEntry(
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector,
    val tint: Color
)

@Composable
fun DiscoverScreen(modifier: Modifier = Modifier, onNavigate: (String) -> Unit) {
    val browse = listOf(
        DiscoverEntry("演员", "浏览演员与收藏", "actors/all", Icons.Filled.Person, Color(0xFFF2B544)),
        DiscoverEntry("标签", "按类型找片", "genres", Icons.Filled.Label, Color(0xFF3B82F6)),
        DiscoverEntry("片单", "我的合集", "playlists", Icons.Filled.PlaylistPlay, Color(0xFFF97316)),
        DiscoverEntry("随机播放", "换一批手气", "random", Icons.Filled.Shuffle, Color(0xFF22C55E))
    )
    val records = listOf(
        DiscoverEntry("收藏", "我喜欢的影片", "filtered/favorite/${Uri.encode("我的收藏")}", Icons.Filled.Favorite, Color(0xFFEF4444)),
        DiscoverEntry("待删除", "即将移除的影片", "filtered/deleted/${Uri.encode("待删除")}", Icons.Filled.Delete, Color(0xFFF59E0B)),
        DiscoverEntry("已删除台账", "曾经的影片", "deleted_history?q=", Icons.Filled.History, Color(0xFF8B5CF6)),
        DiscoverEntry("愿望单", "想看的未入库影片", "wishlist", Icons.Filled.Star, Color(0xFF06B6D4))
    )
    Column(
        modifier
            .fillMaxSize()
            .background(AppColors.Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp)
    ) {
        Text(
            "发现",
            color = AppColors.TextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(start = 2.dp, top = 12.dp, bottom = 2.dp)
        )
        Text(
            "按演员、标签、片单找片，或管理你的观影记录",
            color = AppColors.TextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 2.dp, bottom = 8.dp)
        )

        SectionTitle("浏览")
        browse.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { e ->
                    DiscoverCard(e, Modifier.weight(1f)) { onNavigate(e.route) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        SectionTitle("我的记录")
        records.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { e ->
                    DiscoverCard(e, Modifier.weight(1f)) { onNavigate(e.route) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun DiscoverCard(e: DiscoverEntry, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.Surface2)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(e.tint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(e.icon, contentDescription = null, tint = e.tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, color = AppColors.TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(e.subtitle, color = AppColors.TextSecondary, fontSize = 10.5.sp, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
        }
    }
}