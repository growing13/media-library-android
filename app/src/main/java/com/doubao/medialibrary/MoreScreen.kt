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
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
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

@Composable
fun MoreScreen(modifier: Modifier = Modifier, onNavigate: (String) -> Unit) {
    val ltx = listOf(
        MoreEntry("可更新LTX", "本地不是 LTX，LTX 站上有资源，可导出下载地址", Icons.Filled.Refresh, AppColors.Green) {
            onNavigate("filtered/ltx/${Uri.encode("可更新LTX")}")
        }
    )
    val filters = listOf(
        MoreEntry("有备注影片", "NFO 里写了备注的影片", Icons.Filled.EditNote, AppColors.Primary) {
            onNavigate("filtered/note_yes/${Uri.encode("有备注影片")}")
        },
        MoreEntry("无备注影片", "还没写备注的影片", Icons.Filled.Note, AppColors.Blue) {
            onNavigate("filtered/note_no/${Uri.encode("无备注影片")}")
        },
        MoreEntry("缺封面", "还没有封面的影片", Icons.Filled.Category, Color(0xFFF97316)) {
            onNavigate("filtered/missing_poster/${Uri.encode("缺封面")}")
        },
        MoreEntry("缺NFO", "还没有 NFO 的影片", Icons.Filled.Note, Color(0xFF8B5CF6)) {
            onNavigate("filtered/missing_nfo/${Uri.encode("缺NFO")}")
        }
    )
    val tools = listOf(
        MoreEntry("随机推荐", "随机抽取 20 部影片", Icons.Filled.Shuffle, AppColors.Green) {
            onNavigate("random")
        }
    )
    Column(
        modifier
            .fillMaxSize()
            .background(AppColors.Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp)
    ) {
        Text(
            "更多",
            color = AppColors.TextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(start = 2.dp, top = 12.dp, bottom = 8.dp)
        )
        MoreGroup("LTX 与筛选", ltx)
        MoreGroup("影片状态", filters)
        MoreGroup("工具", tools)
        Spacer(Modifier.height(24.dp))
    }
}

private data class MoreEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit
)

@Composable
private fun MoreGroup(title: String, entries: List<MoreEntry>) {
    SectionTitle(title)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.Surface2)
    ) {
        entries.forEachIndexed { idx, e ->
            if (idx > 0) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 62.dp)
                        .height(1.dp)
                        .background(AppColors.Outline.copy(alpha = 0.6f))
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { e.onClick() }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(e.tint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(e.icon, contentDescription = null, tint = e.tint, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.title, color = AppColors.TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        e.subtitle,
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}