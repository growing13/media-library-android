package com.doubao.medialibrary

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(modifier: Modifier = Modifier, onLogout: () -> Unit) {
    val context = LocalContext.current
    var profile by remember { mutableStateOf<Profile?>(null) }
    var error by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }

    LaunchedEffect(tick) {
        error = ""
        try {
            profile = withContext(Dispatchers.IO) { ApiClient.getProfile() }
        } catch (e: Exception) {
            error = e.message ?: ""
        }
    }

    Column(modifier.fillMaxSize()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface
            ),
            title = { Text("设置", fontWeight = FontWeight.Bold) }
        )
        Column(Modifier.padding(16.dp)) {
            InfoBlock(
                "服务器地址",
                ApiClient.baseUrl.ifBlank { "未设置" }
            )
            Spacer(Modifier.height(12.dp))
            InfoBlock(
                "登录账号",
                ApiClient.savedUser(context).ifBlank { "—" }
            )
            Spacer(Modifier.height(12.dp))
            InfoBlock(
                "连接状态",
                when {
                    error.isNotBlank() -> "连接失败：$error"
                    profile != null -> buildString {
                        append("正常 · 共 ${profile!!.total} 部")
                        append(if (profile!!.mediaOnline) " · 媒体电脑在线" else " · 媒体电脑离线（192.168.6.6 未开机）")
                    }
                    else -> "检测中…"
                }
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    // 重新检测
                    tick++
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("重新检测连接") }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth()
            ) { Text("退出登录", color = Color(0xFFFF6B6B)) }
            Spacer(Modifier.height(24.dp))
            Text(
                "说明：播放与字幕依赖 192.168.6.6 那台电脑开机；\nLTX 可更新筛选与导出、设置类功能保留在网页版或在后续版本加入。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun InfoBlock(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}