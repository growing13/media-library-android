package com.doubao.medialibrary

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class PlayerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val mediaId = intent.getIntExtra("media_id", 0)
        val videoIndex = intent.getIntExtra("video_index", 0)
        setContent {
            MediaLibraryTheme {
                PlayerScreen(mediaId = mediaId, startIndex = videoIndex, onBack = { finish() })
            }
        }
    }
}

private val SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

private fun fmtTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}

private fun speedLabel(v: Float): String {
    return if (v == v.toInt().toFloat()) String.format("%.1fx", v) else "${v}x"
}

private fun fmtSeekDelta(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val m = total / 60
    val s = total % 60
    return if (m > 0) "${m}分${s.toString().padStart(2, '0')}秒" else "${s}秒"
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(mediaId: Int, startIndex: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("player_prefs", Context.MODE_PRIVATE) }

    var detail by remember { mutableStateOf<MediaDetail?>(null) }
    var loadError by remember { mutableStateOf("") }
    var playerError by remember { mutableStateOf("") }
    var subtitleOverride by remember { mutableStateOf<String?>(null) } // null=自动, ""=关闭, 其他=字幕名
    var subtitleSize by remember { mutableStateOf(prefs.getFloat("subtitle_size", 18f)) }
    var subtitleTextColor by remember { mutableStateOf(SubtitleStylePrefs.getColor(prefs)) }
    var subtitleBgAlpha by remember { mutableStateOf(SubtitleStylePrefs.getBgAlpha(prefs)) }
    var subtitleFontFamily by remember { mutableStateOf(SubtitleStylePrefs.getFont(prefs)) }
    var subtitleFontWeight by remember { mutableStateOf(SubtitleStylePrefs.getWeight(prefs)) }
    var subtitleEdgeMode by remember { mutableStateOf(SubtitleStylePrefs.getEdge(prefs)) }
    val autoSubtitle = remember { prefs.getBoolean("auto_subtitle", true) }
    var prepared by remember { mutableStateOf(false) }
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    var currentVideoIndex by remember { mutableStateOf(startIndex) }
    var currentSubLabel by remember { mutableStateOf("自动字幕") }

    // 控制层
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var sheetOpen by remember { mutableStateOf(false) }
    var sheetSearch by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1.0f) }
    var poke by remember { mutableStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }
    var hint by remember { mutableStateOf("") }
    var hintTick by remember { mutableStateOf(0) }
    var lastExitSwipeAt by remember { mutableStateOf(0L) }
    var lastBackAt by remember { mutableStateOf(0L) }
    var seekPreviewMs by remember { mutableStateOf<Long?>(null) }
    var seekDeltaMs by remember { mutableStateOf(0L) }

    fun showHint(msg: String) {
        hint = msg
        hintTick++
    }

    val exo = remember {
        ExoPlayer.Builder(context)
            .setRenderersFactory(
                DefaultRenderersFactory(context)
                    .setEnableDecoderFallback(true)
                    .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            )
            .build()
    }

    fun autoSubtitleOf(d: MediaDetail, videoIdx: Int) =
        d.videos.getOrNull(videoIdx)?.subtitle
            ?: d.subtitles.firstOrNull { it.lang.startsWith("zh") }
            ?: d.subtitles.singleOrNull()

    fun subLabelFor(d: MediaDetail, videoIdx: Int, override: String?): String {
        return when (override) {
            null -> {
                if (!autoSubtitle) "字幕关闭"
                else {
                    val v = d.videos.getOrNull(videoIdx)
                    val auto = v?.subtitle ?: d.subtitles.firstOrNull { it.lang.startsWith("zh") } ?: d.subtitles.singleOrNull()
                    auto?.name ?: "无字幕"
                }
            }
            "" -> "字幕关闭"
            else -> override
        }
    }

    fun buildItems(d: MediaDetail, override: String?): List<MediaItem> {
        return d.videos.mapIndexed { idx, v ->
            val chosen: SubtitleInfo? = when {
                override == "" -> null
                override != null -> d.subtitles.firstOrNull { it.name == override }
                !autoSubtitle -> null
                else -> autoSubtitleOf(d, idx)
            }
            val b = MediaItem.Builder()
                .setUri(ApiClient.absolute(v.streamUrl))
                .setMediaId(v.name)
            if (chosen != null) {
                val sb = MediaItem.SubtitleConfiguration.Builder(
                    Uri.parse(ApiClient.absolute(chosen.vttUrl))
                )
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setLanguage(chosen.lang.ifBlank { "zh" })
                    .setLabel(chosen.name)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                b.setSubtitleConfigurations(listOf(sb))
            }
            b.build()
        }
    }

    /** 强制选中文本轨：保证外挂字幕加载后自动显示，不用手点。 */
    @androidx.annotation.OptIn(UnstableApi::class)
    fun selectTextTrack() {
        try {
            val groups = exo.currentTracks.groups
            if (groups.none { it.type == C.TRACK_TYPE_TEXT }) return
            var params = exo.trackSelectionParameters
                .buildUpon()
                .setPreferredTextLanguage("zh")
                .setSelectUndeterminedTextLanguage(true)
                .build()
            for (g in groups) {
                if (g.type == C.TRACK_TYPE_TEXT && !g.isSelected) {
                    params = params.buildUpon()
                        .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0))
                        .build()
                }
            }
            exo.trackSelectionParameters = params
        } catch (_: Exception) {
        }
    }

    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val hintText = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FAILED ->
                        "解码失败（该手机可能不支持此编码，可试试「用其他播放器」）"
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        "网络连接失败，请检查服务器地址/网络，并确认 192.168.6.6 电脑已开机"
                    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "视频文件不存在或媒体源离线"
                    else -> error.errorCodeName
                }
                playerError = "播放失败：$hintText"
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    playerError = ""
                    selectTextTrack()
                }
            }

            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                if (exo.playbackState == Player.STATE_READY) selectTextTrack()
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                poke++
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val idx = exo.currentMediaItemIndex
                currentVideoIndex = idx
                detail?.let { d ->
                    currentSubLabel = subLabelFor(d, idx, subtitleOverride)
                }
            }
        }
        exo.addListener(listener)
        onDispose {
            try {
                val item = exo.currentMediaItem
                if (item != null && exo.currentPosition > 5000 && exo.duration > 0 &&
                    exo.currentPosition < exo.duration - 8000
                ) {
                    prefs.edit().putLong("pos_${mediaId}_${item.mediaId}", exo.currentPosition).apply()
                }
            } catch (_: Exception) {
            }
            exo.removeListener(listener)
            exo.release()
        }
    }

    LaunchedEffect(mediaId) {
        try {
            detail = withContext(Dispatchers.IO) { ApiClient.getMedia(mediaId) }
        } catch (e: Exception) {
            loadError = e.message ?: "加载失败"
        }
    }

    fun switchSubtitle(next: String?) {
        val d = detail ?: return
        val pos = exo.currentPosition
        val idx = exo.currentMediaItemIndex.coerceAtLeast(0)
        val wasPlaying = exo.playWhenReady
        try {
            val items = buildItems(d, next)
            exo.setMediaItems(items, idx.coerceIn(0, items.size - 1), pos)
            exo.prepare()
            exo.playWhenReady = wasPlaying
            subtitleOverride = next
            currentSubLabel = subLabelFor(d, idx.coerceIn(0, items.size - 1), next)
            prepared = true
            scope.launch {
                delay(400)
                selectTextTrack()
            }
        } catch (e: Exception) {
            playerError = "切换字幕失败：${e.message}"
        }
    }

    LaunchedEffect(detail) {
        val d = detail ?: return@LaunchedEffect
        if (!d.online) {
            loadError = "媒体源离线：请确认 192.168.6.6 那台电脑已开机，再返回重试。"
            return@LaunchedEffect
        }
        if (d.videos.isEmpty()) {
            loadError = "这个影片没有视频文件"
            return@LaunchedEffect
        }
        try {
            val items = buildItems(d, null)
            val idx = startIndex.coerceIn(0, items.size - 1)
            val videoName = d.videos.getOrNull(idx)?.name ?: ""
            val saved = prefs.getLong("pos_${mediaId}_$videoName", 0L)
            exo.setMediaItems(items, idx, if (saved > 5000) saved else 0L)
            exo.prepare()
            exo.playWhenReady = true
            currentVideoIndex = idx
            currentSubLabel = subLabelFor(d, idx, null)
            prepared = true
        } catch (e: Exception) {
            playerError = "播放器初始化失败：${e.message}"
        }
    }

    // 进度轮询
    LaunchedEffect(prepared) {
        while (true) {
            delay(if (controlsVisible && !sheetOpen) 250 else 700)
            try {
                positionMs = exo.currentPosition.coerceAtLeast(0L)
                durationMs = exo.duration.takeIf { it > 0L } ?: 0L
                isPlaying = exo.isPlaying
            } catch (_: Exception) {
            }
        }
    }

    // 每 5 秒保存播放进度
    LaunchedEffect(prepared, currentVideoIndex) {
        if (!prepared) return@LaunchedEffect
        while (true) {
            delay(5000)
            try {
                val item = exo.currentMediaItem ?: continue
                if (exo.currentPosition > 5000 && exo.duration > 0 &&
                    exo.currentPosition < exo.duration - 8000
                ) {
                    prefs.edit().putLong("pos_${mediaId}_${item.mediaId}", exo.currentPosition).apply()
                }
            } catch (_: Exception) {
            }
        }
    }

    // 字幕字号 / 字体 / 字重 / 描边 / 颜色 / 黑色底透明度
    LaunchedEffect(
        subtitleSize, subtitleTextColor, subtitleBgAlpha,
        subtitleFontFamily, subtitleFontWeight, subtitleEdgeMode, playerView
    ) {
        try {
            val v = playerView?.subtitleView ?: return@LaunchedEffect
            v.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSize)
            val alpha = subtitleBgAlpha.coerceIn(0, 100) * 255 / 100
            val bg = android.graphics.Color.argb(alpha, 0, 0, 0)
            val edge = resolveSubtitleEdge(subtitleEdgeMode, subtitleBgAlpha)
            val edgeType = when (edge) {
                "outline" -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
                "shadow" -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                else -> CaptionStyleCompat.EDGE_TYPE_NONE
            }
            val edgeColor = if (edge == "none") android.graphics.Color.TRANSPARENT else android.graphics.Color.BLACK
            v.setStyle(
                CaptionStyleCompat(
                    subtitleTextColor,
                    bg,
                    android.graphics.Color.TRANSPARENT,
                    edgeType,
                    edgeColor,
                    buildSubtitleTypeface(subtitleFontFamily, subtitleFontWeight)
                )
            )
        } catch (_: Exception) {
        }
    }

    // 控制层 3 秒自动隐藏（顶部+底部一起隐藏）
    LaunchedEffect(controlsVisible, isPlaying, sheetOpen, locked, poke) {
        if (controlsVisible && isPlaying && !sheetOpen) {
            delay(if (locked) 2200L else 3000L)
            controlsVisible = false
        }
    }

    // 提示条 2 秒消失
    LaunchedEffect(hintTick) {
        if (hint.isNotBlank()) {
            delay(2000)
            hint = ""
        }
    }

    fun onExitGesture() {
        if (locked) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastExitSwipeAt <= 2000L) {
            onBack()
        } else {
            lastExitSwipeAt = now
            showHint("再滑一次退出播放")
        }
    }

    fun attemptBack() {
        if (locked) {
            locked = false
            controlsVisible = true
            poke++
            showHint("已解锁")
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastBackAt <= 2000L) {
            onBack()
        } else {
            lastBackAt = now
            showHint("再按一次退出播放")
        }
    }

    fun seekRelative(deltaMs: Long, label: String? = null) {
        try {
            val dur = exo.duration.takeIf { it > 0L } ?: durationMs
            val raw = exo.currentPosition + deltaMs
            val target = if (dur > 0L) raw.coerceIn(0L, (dur - 1000L).coerceAtLeast(0L)) else raw.coerceAtLeast(0L)
            exo.seekTo(target)
            if (label != null) showHint(label)
        } catch (_: Exception) {
        }
        poke++
    }

    BackHandler { attemptBack() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (detail != null && loadError.isBlank()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exo
                        useController = false
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        setKeepContentOnPlayerReset(true)
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        playerView = this
                    }
                },
                update = { view ->
                    view.player = exo
                }
            )

            // 手势层：单击显隐控制层；左右边缘向内滑 = 退出（两次确认）
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(locked) {
                        detectTapGestures(onTap = {
                            if (locked) {
                                controlsVisible = true
                                poke++
                            } else {
                                controlsVisible = !controlsVisible
                                if (controlsVisible) poke++
                            }
                        })
                    }
                    .pointerInput(locked) {
                        val edgePx = 44.dp.toPx()
                        var viewW = 0f
                        var total = 0f
                        var isEdge = false
                        var startPos = 0L
                        var seekTarget: Long? = null
                        detectHorizontalDragGestures(
                            onDragStart = { off ->
                                viewW = size.width.toFloat()
                                total = 0f
                                isEdge = locked || off.x <= edgePx || off.x >= viewW - edgePx
                                startPos = try {
                                    exo.currentPosition.coerceAtLeast(0L)
                                } catch (_: Exception) {
                                    0L
                                }
                                seekTarget = null
                                seekPreviewMs = null
                                seekDeltaMs = 0L
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                total += dragAmount
                                change.consume()
                                if (!isEdge && !locked && viewW > 0f) {
                                    val dur = try {
                                        exo.duration
                                    } catch (_: Exception) {
                                        0L
                                    }
                                    if (dur > 0L) {
                                        // 横向滑过约一整屏宽度 ≈ 120 秒
                                        val delta = ((total / viewW) * 120000f).toLong()
                                        val target = (startPos + delta)
                                            .coerceIn(0L, (dur - 1000L).coerceAtLeast(0L))
                                        seekTarget = target
                                        seekPreviewMs = target
                                        seekDeltaMs = target - startPos
                                    }
                                }
                            },
                            onDragEnd = {
                                if (isEdge) {
                                    if (!locked && abs(total) > 64.dp.toPx()) {
                                        onExitGesture()
                                    }
                                } else if (!locked && abs(total) > 24.dp.toPx()) {
                                    val target = seekTarget
                                    if (target != null) {
                                        try {
                                            exo.seekTo(target)
                                        } catch (_: Exception) {
                                        }
                                        val delta = target - startPos
                                        if (delta >= 0L) showHint("快进 ${fmtSeekDelta(delta)}")
                                        else showHint("快退 ${fmtSeekDelta(-delta)}")
                                        poke++
                                    }
                                }
                                seekPreviewMs = null
                                seekDeltaMs = 0L
                            },
                            onDragCancel = {
                                seekPreviewMs = null
                                seekDeltaMs = 0L
                            }
                        )
                    }
            )
        }

        // ================= 左右滑动快进/快退预览 =================
        val previewTarget = seekPreviewMs
        if (previewTarget != null && !locked && detail != null && loadError.isBlank()) {
            val dlt = seekDeltaMs
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xDD000000))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (dlt >= 0L) Icons.Filled.FastForward else Icons.Filled.FastRewind,
                            contentDescription = null,
                            tint = AppColors.Primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (dlt >= 0L) "快进 +${fmtSeekDelta(dlt)}" else "快退 ${fmtSeekDelta(-dlt)}",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "目标 ${fmtTime(previewTarget)} / ${fmtTime(durationMs)}",
                        color = Color(0xFFB8C0CC),
                        fontSize = 12.sp
                    )
                }
            }
        }

        // ================= 顶部栏 =================
        if (controlsVisible && detail != null && loadError.isBlank()) {
            val d = detail!!
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color(0x55000000), Color.Transparent)))
            ) {
                if (locked) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xCC1A1F27))
                                .clickable {
                                    locked = false
                                    poke++
                                    showHint("已解锁")
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.LockOpen, contentDescription = "解锁", tint = AppColors.Primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("已锁定 · 点击解锁", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { attemptBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                d.code.ifBlank { d.shortName },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val v = d.videos.getOrNull(currentVideoIndex)
                            Text(
                                buildString {
                                    if (d.videos.size > 1) append("第${currentVideoIndex + 1}/${d.videos.size}个 · ")
                                    append(if (v?.isHevc == true) "HEVC 硬解" else "在线播放")
                                },
                                color = Color(0xFFB8C0CC),
                                fontSize = 11.sp
                            )
                        }
                        TopPill(icon = Icons.Filled.Subtitles, text = currentSubLabel.take(10)) {
                            sheetOpen = true
                            sheetSearch = false
                            poke++
                        }
                        Spacer(Modifier.width(6.dp))
                        TopPill(icon = Icons.Filled.FormatSize, text = "字号") {
                            val next = when {
                                subtitleSize < 16f -> 18f
                                subtitleSize < 20f -> 22f
                                subtitleSize < 24f -> 26f
                                else -> 14f
                            }
                            subtitleSize = next
                            prefs.edit().putFloat("subtitle_size", next).apply()
                            showHint("字幕字号 ${next.toInt()}")
                            poke++
                        }
                        Spacer(Modifier.width(6.dp))
                        TopPill(icon = Icons.Filled.Lock, text = "锁定") {
                            locked = true
                            controlsVisible = true
                            poke++
                        }
                    }
                }
            }

            // ================= 底部控制条 =================
            if (!locked) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA000000), Color(0xEE000000))))
                        .padding(horizontal = 14.dp)
                        .padding(top = 26.dp, bottom = 10.dp)
                ) {
                    val durMs = if (durationMs > 0L) durationMs else 1L
                    val sliderValue = if (dragging) dragValue else positionMs.coerceAtMost(durMs).toFloat()
                    Slider(
                        value = sliderValue.coerceIn(0f, durMs.toFloat()),
                        valueRange = 0f..durMs.toFloat(),
                        onValueChange = {
                            dragging = true
                            dragValue = it
                        },
                        onValueChangeFinished = {
                            try {
                                exo.seekTo(dragValue.toLong())
                            } catch (_: Exception) {
                            }
                            dragging = false
                            poke++
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = AppColors.Primary,
                            activeTrackColor = AppColors.Primary,
                            inactiveTrackColor = Color(0x55FFFFFF)
                        ),
                        modifier = Modifier.fillMaxWidth().height(28.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (dragging) fmtTime(dragValue.toLong()) else fmtTime(positionMs), color = Color.White, fontSize = 11.5.sp)
                        Spacer(Modifier.weight(1f))
                        Text(fmtTime(durationMs), color = Color(0xFFB8C0CC), fontSize = 11.5.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        RoundLabeledIcon(Icons.Filled.FastRewind, "3分") {
                            seekRelative(-180000L, "快退 3 分钟")
                        }
                        RoundIcon(Icons.Filled.Replay10) {
                            seekRelative(-10000L)
                        }
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(AppColors.Primary)
                                .clickable {
                                    try {
                                        if (exo.isPlaying) exo.pause() else exo.play()
                                    } catch (_: Exception) {
                                    }
                                    poke++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "暂停" else "播放",
                                tint = AppColors.OnPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        RoundIcon(Icons.Filled.Forward10) {
                            seekRelative(10000L)
                        }
                        RoundLabeledIcon(Icons.Filled.FastForward, "3分") {
                            seekRelative(180000L, "快进 3 分钟")
                        }
                        BottomPill(speedLabel(speed)) {
                            val idx = SPEEDS.indexOfFirst { abs(it - speed) < 0.01f }
                            val next = SPEEDS[(idx + 1).mod(SPEEDS.size)]
                            speed = next
                            try {
                                exo.setPlaybackSpeed(next)
                            } catch (_: Exception) {
                            }
                            poke++
                        }
                        BottomPill("字幕") {
                            sheetOpen = true
                            sheetSearch = false
                            poke++
                        }
                    }
                }
            }
        }

        // 加载中
        if (detail == null && loadError.isBlank()) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = AppColors.Primary)
        }

        val fatal = loadError.ifBlank { if (detail == null) "" else playerError }
        if (fatal.isNotBlank()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xE61A1F27))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    fatal,
                    color = Color(0xFFFFCDD2),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (loadError.isBlank()) {
                        Button(
                            onClick = {
                                playerError = ""
                                try {
                                    exo.prepare()
                                    exo.playWhenReady = true
                                } catch (_: Exception) {
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary, contentColor = AppColors.OnPrimary)
                        ) { Text("重试") }
                    }
                    val streamUrl = detail?.videos?.getOrNull(currentVideoIndex)?.streamUrl
                    if (streamUrl != null) {
                        OutlinedButton(onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(ApiClient.absolute(streamUrl)), "video/*")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(Intent.createChooser(intent, "用其他播放器打开"))
                            } catch (_: Exception) {
                            }
                        }) { Text("用其他播放器", color = AppColors.TextPrimary) }
                    }
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Surface3, contentColor = AppColors.TextPrimary)
                    ) { Text("返回") }
                }
            }
        }

        // 退出确认提示条
        if (hint.isNotBlank()) {
            val isExitHint = hint.contains("退出")
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (controlsVisible && !locked) 150.dp else 70.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xE61A1F27))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isExitHint) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = AppColors.Primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Column {
                    Text(hint, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    if (isExitHint) {
                        Text("2 秒内有效", color = AppColors.TextSecondary, fontSize = 10.5.sp)
                    }
                }
            }
        }
    }

    // ================= 字幕面板 =================
    val d = detail
    if (sheetOpen && d != null) {
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false; poke++ },
            containerColor = AppColors.Surface,
            contentColor = AppColors.TextPrimary
        ) {
            if (sheetSearch) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("搜索新字幕", color = AppColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "保存后立即切换 · 第 ${currentVideoIndex + 1} 个视频",
                                color = AppColors.TextSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        Text(
                            "返回列表",
                            color = AppColors.Primary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { sheetSearch = false }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(AppColors.Surface2)
                                .clickable { sheetOpen = false; poke++ },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "关闭", tint = AppColors.TextSecondary, modifier = Modifier.size(17.dp))
                        }
                    }
                    SubtitleSearchContent(
                        initialCode = d.code.ifBlank { d.title },
                        mediaId = mediaId,
                        videoIndex = currentVideoIndex,
                        onSaved = { filename ->
                            scope.launch {
                                try {
                                    val d2 = withContext(Dispatchers.IO) { ApiClient.getMedia(mediaId) }
                                    detail = d2
                                    sheetOpen = false
                                    sheetSearch = false
                                    if (filename.isNotBlank()) {
                                        switchSubtitle(filename)
                                        showHint("已切换字幕：$filename")
                                    }
                                } catch (e: Exception) {
                                    Toast.makeText(context, e.message ?: "刷新字幕失败", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 26.dp)
                ) {
                    Text("字幕", color = AppColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "当前：$currentSubLabel",
                        color = AppColors.TextSecondary,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // 字号
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.Surface2)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("字幕字号", color = AppColors.TextPrimary, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                        Text(
                            "A-",
                            color = AppColors.Primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppColors.Surface3)
                                .clickable {
                                    subtitleSize = (subtitleSize - 2f).coerceAtLeast(12f)
                                    prefs.edit().putFloat("subtitle_size", subtitleSize).apply()
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        )
                        Text(
                            "${subtitleSize.toInt()}",
                            color = AppColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                        Text(
                            "A+",
                            color = AppColors.Primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppColors.Surface3)
                                .clickable {
                                    subtitleSize = (subtitleSize + 2f).coerceAtMost(34f)
                                    prefs.edit().putFloat("subtitle_size", subtitleSize).apply()
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))

                    // 字幕样式：字体颜色 / 黑色底透明度
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.Surface2)
                            .padding(12.dp)
                    ) {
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
                    Spacer(Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AppColors.Surface2)
                    ) {
                        SheetOption(
                            title = if (autoSubtitle) "自动字幕（匹配：${autoSubtitleOf(d, currentVideoIndex)?.name ?: "无"}）" else "自动字幕（设置里已关闭）",
                            selected = subtitleOverride == null,
                            accent = false,
                            onClick = {
                                sheetOpen = false
                                switchSubtitle(null)
                                poke++
                            }
                        )
                        SheetDivider()
                        SheetOption(
                            title = "关闭字幕",
                            selected = subtitleOverride == "",
                            accent = false,
                            onClick = {
                                sheetOpen = false
                                switchSubtitle("")
                                poke++
                            }
                        )
                        d.subtitles.forEach { s ->
                            SheetDivider()
                            SheetOption(
                                title = s.name + if (s.lang.isNotBlank()) "  ·  ${s.lang}" else "",
                                selected = subtitleOverride == s.name,
                                accent = false,
                                onClick = {
                                    sheetOpen = false
                                    switchSubtitle(s.name)
                                    poke++
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AppColors.Primary.copy(alpha = 0.13f))
                            .border(1.dp, AppColors.Primary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .clickable {
                                sheetSearch = true
                            }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Subtitles, contentDescription = null, tint = AppColors.Primary, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("搜索新字幕…", color = AppColors.Primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("迅雷字幕源 · 可预览 · 保存到影视库并自动切换", color = AppColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        // 面板打开时不自动隐藏控制层
        LaunchedEffect(sheetOpen) { if (sheetOpen) controlsVisible = true }
    }
}

@Composable
private fun TopPill(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x99000000))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(0x33FFFFFF))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun RoundLabeledIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(0x33FFFFFF))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(15.dp))
            Text(
                label,
                color = Color.White,
                fontSize = 8.5.sp,
                lineHeight = 9.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun BottomPill(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x44FFFFFF))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun SheetOption(title: String, selected: Boolean, accent: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = if (selected) AppColors.Primary else AppColors.TextPrimary,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = "当前", tint = AppColors.Primary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SheetDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 14.dp)
            .height(1.dp)
            .background(AppColors.Outline.copy(alpha = 0.55f))
    )
}