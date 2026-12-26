package com.doubao.medialibrary

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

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

@Composable
fun PlayerScreen(mediaId: Int, startIndex: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    var detail by remember { mutableStateOf<MediaDetail?>(null) }
    var loadError by remember { mutableStateOf("") }
    var playerError by remember { mutableStateOf("") }
    var subtitleOverride by remember { mutableStateOf<String?>(null) }
    var subtitleSize by remember { mutableStateOf(18f) }
    var prepared by remember { mutableStateOf(false) }
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    var currentVideoIndex by remember { mutableStateOf(startIndex) }
    var currentSubLabel by remember { mutableStateOf("自动字幕") }

    val prefs = remember { context.getSharedPreferences("player_prefs", Context.MODE_PRIVATE) }
    val exo = remember {
        ExoPlayer.Builder(context)
            .setRenderersFactory(
                DefaultRenderersFactory(context)
                    .setEnableDecoderFallback(true)
                    .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            )
            .build()
    }

    fun subLabelFor(d: MediaDetail, videoIdx: Int, override: String?): String {
        val v = d.videos.getOrNull(videoIdx) ?: return "无字幕"
        return when (override) {
            null -> v.subtitle?.name ?: if (d.subtitles.isEmpty()) "无字幕" else "关闭（未匹配）"
            "" -> "字幕关闭"
            else -> override
        }
    }

    fun buildItems(d: MediaDetail, override: String?): List<MediaItem> {
        return d.videos.map { v ->
            val chosen: SubtitleInfo? = when (override) {
                null -> v.subtitle ?: d.subtitles.firstOrNull { it.lang.startsWith("zh") }
                "" -> null
                else -> d.subtitles.firstOrNull { it.name == override }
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
                b.setSubtitleConfigurations(listOf(sb.build()))
            }
            b.build()
        }
    }

    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val hint = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FAILED ->
                        "解码失败（该手机可能不支持此编码，可试试「用其他播放器」）"
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        "网络连接失败，请检查服务器地址/网络，并确认 192.168.6.6 电脑已开机"
                    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "视频文件不存在或媒体源离线"
                    else -> error.errorCodeName
                }
                playerError = "播放失败：$hint"
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) playerError = ""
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

    LaunchedEffect(subtitleSize, playerView) {
        try {
            playerView?.subtitleView?.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSize)
        } catch (_: Exception) {
        }
    }

    fun switchSubtitle(next: String?) {
        val d = detail ?: return
        val pos = exo.currentPosition
        val idx = exo.currentMediaItemIndex.coerceAtLeast(0)
        val wasPlaying = exo.playWhenReady
        try {
            val items = buildItems(d, next)
            exo.setMediaItems(items, idx, pos)
            exo.prepare()
            exo.playWhenReady = wasPlaying
            subtitleOverride = next
            currentSubLabel = subLabelFor(d, idx, next)
        } catch (e: Exception) {
            playerError = "切换字幕失败：${e.message}"
        }
    }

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
                        useController = true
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
        }

        // 顶部操作栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .background(Color(0x88000000), RoundedCornerShape(20.dp))
                    .size(40.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = Color.White
                )
            }
            Spacer(Modifier.width(8.dp))
            val d = detail
            Text(
                text = d?.let { m ->
                    buildString {
                        append(m.code.ifBlank { m.shortName })
                        if (m.videos.size > 1) append("  第${currentVideoIndex + 1}/${m.videos.size}个")
                    }
                } ?: "",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .background(Color(0x66000000), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            if (d != null) {
                // 字幕字号
                TopPill("字-") { subtitleSize = (subtitleSize - 2f).coerceAtLeast(10f) }
                Spacer(Modifier.width(4.dp))
                TopPill("字+") { subtitleSize = (subtitleSize + 2f).coerceAtMost(40f) }
                Spacer(Modifier.width(4.dp))
                // 字幕切换：自动 -> 每个字幕 -> 关闭
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(Color(0xCC1E88E5), RoundedCornerShape(16.dp))
                        .clickable {
                            val modes: List<String?> = listOf<String?>(null) +
                                d.subtitles.map { it.name } + listOf("")
                            val cur = modes.indexOf(subtitleOverride)
                            val next = modes[(cur + 1) % modes.size]
                            switchSubtitle(next)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Filled.Subtitles,
                        contentDescription = "切换字幕",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        currentSubLabel.take(16),
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }
        }

        if (detail == null && loadError.isBlank()) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        }

        val fatal = loadError.ifBlank { if (detail == null) "" else playerError }
        if (fatal.isNotBlank()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xDD000000), RoundedCornerShape(12.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    fatal,
                    color = Color(0xFFFFCDD2),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (loadError.isBlank()) {
                        Button(onClick = {
                            playerError = ""
                            try {
                                exo.prepare()
                                exo.playWhenReady = true
                            } catch (_: Exception) {
                            }
                        }) { Text("重试") }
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
                        }) { Text("用其他播放器") }
                    }
                    Button(onClick = onBack) { Text("返回") }
                }
            }
        }
    }
}

@Composable
private fun TopPill(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(Color(0xAA000000), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}