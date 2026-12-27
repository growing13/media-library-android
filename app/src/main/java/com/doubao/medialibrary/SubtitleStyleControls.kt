package com.doubao.medialibrary

import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** 字幕字体 / 字重 / 描边 / 颜色 / 背景透明度设置，播放器面板和设置页共用同一套存储键。 */
object SubtitleStylePrefs {
    const val KEY_COLOR = "subtitle_text_color"
    const val KEY_BG_ALPHA = "subtitle_bg_alpha"
    const val KEY_FONT = "subtitle_font_family"
    const val KEY_WEIGHT = "subtitle_font_weight"
    const val KEY_EDGE = "subtitle_edge_mode"

    const val DEFAULT_COLOR = -1 // 0xFFFFFFFF 不透明白色
    const val DEFAULT_BG_ALPHA = 100
    const val DEFAULT_FONT = "default"
    const val DEFAULT_WEIGHT = 400
    const val DEFAULT_EDGE = "auto"

    fun getColor(prefs: SharedPreferences): Int = prefs.getInt(KEY_COLOR, DEFAULT_COLOR)
    fun getBgAlpha(prefs: SharedPreferences): Int = prefs.getInt(KEY_BG_ALPHA, DEFAULT_BG_ALPHA).coerceIn(0, 100)
    fun getFont(prefs: SharedPreferences): String = prefs.getString(KEY_FONT, DEFAULT_FONT) ?: DEFAULT_FONT
    fun getWeight(prefs: SharedPreferences): Int = prefs.getInt(KEY_WEIGHT, DEFAULT_WEIGHT).coerceIn(100, 900)
    fun getEdge(prefs: SharedPreferences): String = prefs.getString(KEY_EDGE, DEFAULT_EDGE) ?: DEFAULT_EDGE

    fun saveColor(prefs: SharedPreferences, color: Int) {
        prefs.edit().putInt(KEY_COLOR, color).apply()
    }
    fun saveBgAlpha(prefs: SharedPreferences, alpha: Int) {
        prefs.edit().putInt(KEY_BG_ALPHA, alpha.coerceIn(0, 100)).apply()
    }
    fun saveFont(prefs: SharedPreferences, font: String) {
        prefs.edit().putString(KEY_FONT, font).apply()
    }
    fun saveWeight(prefs: SharedPreferences, weight: Int) {
        prefs.edit().putInt(KEY_WEIGHT, weight.coerceIn(100, 900)).apply()
    }
    fun saveEdge(prefs: SharedPreferences, edge: String) {
        prefs.edit().putString(KEY_EDGE, edge).apply()
    }
}

val SUBTITLE_PRESET_COLORS = listOf(
    0xFFFFFFFF.toInt(), // 白
    0xFFFFF1D6.toInt(), // 暖白
    0xFFFFE082.toInt(), // 淡黄
    0xFFB9F6CA.toInt(), // 浅绿
    0xFFA7F3F0.toInt(), // 浅青
    0xFFB3E5FC.toInt(), // 浅蓝
    0xFFFFC1D9.toInt(), // 粉
    0xFFFFCC80.toInt()  // 橙
)

val SUBTITLE_FONT_OPTIONS = listOf(
    "default" to "系统默认",
    "serif" to "衬线体",
    "monospace" to "等宽体",
    "condensed" to "紧凑体"
)

val SUBTITLE_WEIGHT_OPTIONS = listOf(
    300 to "细",
    400 to "常规",
    500 to "中等",
    700 to "粗"
)

val SUBTITLE_EDGE_OPTIONS = listOf(
    "auto" to "自动",
    "none" to "关闭",
    "outline" to "描边",
    "shadow" to "阴影"
)

private val BG_ALPHA_PRESETS = listOf(0, 25, 50, 75, 100)

private fun colorRed(c: Int) = (c shr 16) and 0xFF
private fun colorGreen(c: Int) = (c shr 8) and 0xFF
private fun colorBlue(c: Int) = c and 0xFF
private fun makeColor(r: Int, g: Int, b: Int) =
    (0xFF shl 24) or ((r.coerceIn(0, 255)) shl 16) or ((g.coerceIn(0, 255)) shl 8) or b.coerceIn(0, 255)

/** 把字体选项和字重组合成 Media3 SubtitleView 可用的 Typeface。 */
fun buildSubtitleTypeface(fontKey: String, weight: Int): Typeface {
    val family = when (fontKey) {
        "serif" -> "serif"
        "monospace" -> "monospace"
        "condensed" -> "sans-serif-condensed"
        else -> "sans-serif"
    }
    val w = weight.coerceIn(100, 900)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Typeface.create(family, w, false)
    } else {
        when {
            w <= 300 -> Typeface.create(if (family == "sans-serif") "sans-serif-light" else family, Typeface.NORMAL)
            w >= 600 -> Typeface.create(family, Typeface.BOLD)
            w >= 500 -> Typeface.create(if (family == "sans-serif") "sans-serif-medium" else family, Typeface.NORMAL)
            else -> Typeface.create(family, Typeface.NORMAL)
        }
    }
}

/** 计算实际描边模式：auto 在高不透明度黑底时关闭，透明度低时改用黑色阴影。 */
fun resolveSubtitleEdge(edgeMode: String, bgAlpha: Int): String {
    return when (edgeMode) {
        "none", "outline", "shadow" -> edgeMode
        else -> if (bgAlpha >= 70) "none" else "shadow"
    }
}

@Composable
fun SubtitleStylePanel(
    textColor: Int,
    bgAlpha: Int,
    fontFamilyKey: String,
    fontWeight: Int,
    edgeMode: String,
    onChangeColor: (Int) -> Unit,
    onChangeBgAlpha: (Int) -> Unit,
    onChangeFontFamily: (String) -> Unit,
    onChangeFontWeight: (Int) -> Unit,
    onChangeEdgeMode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var customOpen by remember { mutableStateOf(false) }
    val alpha = bgAlpha.coerceIn(0, 100)
    val previewFamily = when (fontFamilyKey) {
        "serif" -> FontFamily.Serif
        "monospace" -> FontFamily.Monospace
        else -> FontFamily.SansSerif
    }
    val previewWeight = when (fontWeight) {
        300 -> FontWeight.Light
        500 -> FontWeight.Medium
        700 -> FontWeight.Bold
        else -> FontWeight.Normal
    }
    val resolvedEdge = resolveSubtitleEdge(edgeMode, alpha)
    val previewShadow = if (resolvedEdge == "none") {
        null
    } else {
        Shadow(
            color = Color.Black,
            offset = androidx.compose.ui.geometry.Offset(0f, 1f),
            blurRadius = if (resolvedEdge == "outline") 3f else 6f
        )
    }

    Column(modifier.fillMaxWidth()) {
        // 实时预览
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF2A3340), Color(0xFF111820)))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "字幕预览：夜色渐深，故事开始了",
                color = Color(textColor),
                fontSize = 17.sp,
                fontFamily = previewFamily,
                fontWeight = previewWeight,
                style = TextStyle(shadow = previewShadow),
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = alpha / 100f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Spacer(Modifier.height(12.dp))

        // 字体
        Text("字体", color = AppColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SUBTITLE_FONT_OPTIONS.forEach { (key, label) ->
                PillChip(text = label, selected = fontFamilyKey == key, onClick = { onChangeFontFamily(key) }, small = true)
            }
        }

        Spacer(Modifier.height(10.dp))

        // 字重
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("字重", color = AppColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                SUBTITLE_WEIGHT_OPTIONS.firstOrNull { it.first == fontWeight }?.second ?: "常规",
                color = AppColors.TextSecondary,
                fontSize = 11.5.sp
            )
        }
        Spacer(Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SUBTITLE_WEIGHT_OPTIONS.forEach { (weight, label) ->
                PillChip(text = label, selected = fontWeight == weight, onClick = { onChangeFontWeight(weight) }, small = true)
            }
        }

        Spacer(Modifier.height(10.dp))

        // 描边 / 阴影
        Text("描边 / 阴影", color = AppColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SUBTITLE_EDGE_OPTIONS.forEach { (key, label) ->
                PillChip(text = label, selected = edgeMode == key, onClick = { onChangeEdgeMode(key) }, small = true)
            }
        }
        Text(
            "自动：黑底不透明度 ≥70% 时不加描边，低于 70% 时用黑色阴影；描边比阴影更粗",
            color = AppColors.TextSecondary,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            modifier = Modifier.padding(top = 5.dp)
        )

        Spacer(Modifier.height(12.dp))

        // 字体颜色
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("字体颜色", color = AppColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                if (customOpen) "收起自定义" else "自定义颜色",
                color = AppColors.Primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .clickable { customOpen = !customOpen }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SUBTITLE_PRESET_COLORS.forEach { c ->
                val selected = c == textColor
                val lum = 0.299 * colorRed(c) + 0.587 * colorGreen(c) + 0.114 * colorBlue(c)
                Box(
                    modifier = Modifier
                        .size(31.dp)
                        .clip(CircleShape)
                        .background(Color(c))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) AppColors.Primary else Color(0x66FFFFFF),
                            shape = CircleShape
                        )
                        .clickable { onChangeColor(c) },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "已选颜色",
                            tint = if (lum > 150) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (customOpen) {
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.Surface3)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                RgbRow("R", colorRed(textColor), Color(0xFFEF4444)) { v -> onChangeColor(makeColor(v, colorGreen(textColor), colorBlue(textColor))) }
                RgbRow("G", colorGreen(textColor), Color(0xFF22C55E)) { v -> onChangeColor(makeColor(colorRed(textColor), v, colorBlue(textColor))) }
                RgbRow("B", colorBlue(textColor), Color(0xFF3B82F6)) { v -> onChangeColor(makeColor(colorRed(textColor), colorGreen(textColor), v)) }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("黑色底透明度", color = AppColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("$alpha%", color = AppColors.Primary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = alpha.toFloat(),
            onValueChange = { onChangeBgAlpha(it.roundToInt().coerceIn(0, 100)) },
            valueRange = 0f..100f,
            steps = 19,
            colors = SliderDefaults.colors(
                thumbColor = AppColors.Primary,
                activeTrackColor = AppColors.Primary,
                inactiveTrackColor = Color(0x55FFFFFF)
            ),
            modifier = Modifier.fillMaxWidth().height(30.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BG_ALPHA_PRESETS.forEach { p ->
                PillChip(text = "$p%", selected = alpha == p, onClick = { onChangeBgAlpha(p) }, small = true)
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "背景越透明，越依赖描边/阴影保证可读性",
                color = AppColors.TextSecondary,
                fontSize = 10.5.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                "恢复默认",
                color = AppColors.TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .clickable {
                        onChangeColor(SubtitleStylePrefs.DEFAULT_COLOR)
                        onChangeBgAlpha(SubtitleStylePrefs.DEFAULT_BG_ALPHA)
                        onChangeFontFamily(SubtitleStylePrefs.DEFAULT_FONT)
                        onChangeFontWeight(SubtitleStylePrefs.DEFAULT_WEIGHT)
                        onChangeEdgeMode(SubtitleStylePrefs.DEFAULT_EDGE)
                        customOpen = false
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun RgbRow(label: String, value: Int, tint: Color, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = tint, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(14.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint,
                inactiveTrackColor = Color(0x44FFFFFF)
            ),
            modifier = Modifier.weight(1f).height(26.dp)
        )
        Text("$value", color = AppColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.width(30.dp).padding(start = 6.dp))
    }
}