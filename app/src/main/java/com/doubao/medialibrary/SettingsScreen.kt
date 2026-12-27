package com.doubao.medialibrary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(modifier: Modifier = Modifier, onLogout: () -> Unit) {
    val context = LocalContext.current
    var profile by remember { mutableStateOf<Profile?>(null) }
    var error by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }

    val prefs = remember { context.getSharedPreferences("player_prefs", android.content.Context.MODE_PRIVATE) }
    var autoSubtitle by remember { mutableStateOf(prefs.getBoolean("auto_subtitle", true)) }
    var subtitleSize by remember { mutableStateOf(prefs.getFloat("subtitle_size", 18f)) }
    var subtitleTextColor by remember { mutableStateOf(SubtitleStylePrefs.getColor(prefs)) }
    var subtitleBgAlpha by remember { mutableStateOf(SubtitleStylePrefs.getBgAlpha(prefs)) }
    var subtitleFontFamily by remember { mutableStateOf(SubtitleStylePrefs.getFont(prefs)) }
    var subtitleFontWeight by remember { mutableStateOf(SubtitleStylePrefs.getWeight(prefs)) }
    var subtitleEdgeMode by remember { mutableStateOf(SubtitleStylePrefs.getEdge(prefs)) }

    // 从播放器返回设置页时，同步播放器里刚改过的字幕样式
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                autoSubtitle = prefs.getBoolean("auto_subtitle", true)
                subtitleSize = prefs.getFloat("subtitle_size", 18f)
                subtitleTextColor = SubtitleStylePrefs.getColor(prefs)
                subtitleBgAlpha = SubtitleStylePrefs.getBgAlpha(prefs)
                subtitleFontFamily = SubtitleStylePrefs.getFont(prefs)
                subtitleFontWeight = SubtitleStylePrefs.getWeight(prefs)
                subtitleEdgeMode = SubtitleStylePrefs.getEdge(prefs)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(tick) {
        error = ""
        try {
            profile = withContext(Dispatchers.IO) { ApiClient.getProfile() }
        } catch (e: Exception) {
            error = e.message ?: ""
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(AppColors.Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp)
    ) {
        Text(
            "设置",
            color = AppColors.TextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(start = 2.dp, top = 12.dp, bottom = 8.dp)
        )

        SectionTitle("服务器")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(AppColors.Surface2)
                .padding(14.dp)
        ) {
            SettingLine("服务器地址", ApiClient.baseUrl.ifBlank { "未设置" })
            SettingDivider()
            SettingLine("登录账号", ApiClient.savedUser(context).ifBlank { "—" })
            SettingDivider()
            SettingLine(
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
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { tick++ },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(11.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Surface3, contentColor = AppColors.TextPrimary)
            ) { Text("重新检测连接", fontSize = 13.sp) }
        }

        SectionTitle("播放与字幕")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(AppColors.Surface2)
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("自动加载外挂字幕", color = AppColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "播放时自动匹配同名字幕，找不到就选中文或唯一字幕",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                AppToggle(checked = autoSubtitle) {
                    autoSubtitle = it
                    prefs.edit().putBoolean("auto_subtitle", it).apply()
                }
            }
            SettingDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("字幕字号", color = AppColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("当前 ${subtitleSize.toInt()} 号", color = AppColors.TextSecondary, fontSize = 11.sp)
                }
                SizeStep("A-") {
                    subtitleSize = (subtitleSize - 2f).coerceAtLeast(12f)
                    prefs.edit().putFloat("subtitle_size", subtitleSize).apply()
                }
                Spacer(Modifier.width(8.dp))
                SizeStep("A+") {
                    subtitleSize = (subtitleSize + 2f).coerceAtMost(34f)
                    prefs.edit().putFloat("subtitle_size", subtitleSize).apply()
                }
            }
            SettingDivider()
            SubtitleStylePanel(
                textColor = subtitleTextColor,
                bgAlpha = subtitleBgAlpha,
                fontFamilyKey = subtitleFontFamily,
                fontWeight = subtitleFontWeight,
                edgeMode = subtitleEdgeMode,
                onChangeColor = {
                    subtitleTextColor = it
                    SubtitleStylePrefs.saveColor(prefs, it)
                },
                onChangeBgAlpha = {
                    subtitleBgAlpha = it
                    SubtitleStylePrefs.saveBgAlpha(prefs, it)
                },
                onChangeFontFamily = {
                    subtitleFontFamily = it
                    SubtitleStylePrefs.saveFont(prefs, it)
                },
                onChangeFontWeight = {
                    subtitleFontWeight = it
                    SubtitleStylePrefs.saveWeight(prefs, it)
                },
                onChangeEdgeMode = {
                    subtitleEdgeMode = it
                    SubtitleStylePrefs.saveEdge(prefs, it)
                }
            )
        }

        SectionTitle("关于")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(AppColors.Surface2)
                .padding(14.dp)
        ) {
            Text(
                "媒体库播放器 · 第一期界面版\n播放与字幕依赖 192.168.6.6 那台电脑开机；LTX 的可更新筛选与导出在「更多 / 首页筛选」里，字幕搜索在影片详情或播放器的字幕面板里。",
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 19.sp
            )
        }

        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .border(1.dp, AppColors.Danger.copy(alpha = 0.55f), RoundedCornerShape(13.dp))
                .clickable { onLogout() }
                .padding(vertical = 13.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("退出登录", color = AppColors.Danger, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SettingLine(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(label, color = AppColors.TextSecondary, fontSize = 11.sp)
        Text(value, color = AppColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun SettingDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Outline.copy(alpha = 0.55f)).padding(vertical = 4.dp))
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun AppToggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .width(46.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (checked) AppColors.Primary else AppColors.Surface3)
            .clickable { onChange(!checked) }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) AppColors.OnPrimary else AppColors.TextSecondary)
        )
    }
}

@Composable
private fun SizeStep(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = AppColors.Primary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(AppColors.Surface3)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}