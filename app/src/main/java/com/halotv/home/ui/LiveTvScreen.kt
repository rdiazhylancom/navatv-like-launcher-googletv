package com.halotv.home.ui

import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.halotv.home.data.Channel
import kotlinx.coroutines.delay

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun LiveTvScreen(channels: List<Channel>, startIndex: Int, onExit: () -> Unit) {
    val ctx = LocalContext.current
    var index by remember { mutableIntStateOf(startIndex.coerceIn(0, (channels.size - 1).coerceAtLeast(0))) }
    var overlay by remember { mutableIntStateOf(0) } // bump to show overlays
    var showInfo by remember { mutableStateOf(true) }
    var showNumber by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(true) }
    var buffering by remember { mutableStateOf(true) }
    val focus = remember { FocusRequester() }

    val player = remember {
        ExoPlayer.Builder(ctx).build().apply {
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) { buffering = state == Player.STATE_BUFFERING }
                override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying || playWhenReady }
            })
        }
    }
    DisposableEffect(Unit) { onDispose { player.release() } }

    LaunchedEffect(index) {
        channels.getOrNull(index)?.let {
            if (it.url.startsWith("web:")) { player.stop(); return@let }
            val http = DefaultHttpDataSource.Factory()
                .setUserAgent(it.headers["User-Agent"] ?: "Mozilla/5.0 (Linux; Android 14) HaloTV")
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(8000).setReadTimeoutMs(10000)
                .setDefaultRequestProperties(it.headers.filterKeys { k -> k != "User-Agent" })
            val src = DefaultMediaSourceFactory(ctx).setDataSourceFactory(http).createMediaSource(MediaItem.fromUri(it.url))
            player.setMediaSource(src); player.prepare(); player.playWhenReady = true
        }
        showNumber = true; delay(2200); showNumber = false
    }
    LaunchedEffect(overlay, index) { showInfo = true; delay(4500); showInfo = false }
    val isWeb = channels.getOrNull(index)?.url?.startsWith("web:") == true
    LaunchedEffect(isWeb) { if (!isWeb) { delay(50); runCatching { focus.requestFocus() } } }

    val ch = channels.getOrNull(index)
    if (ch != null && ch.url.startsWith("web:")) {
        WebChannel(ch.url.removePrefix("web:"), onExit,
            onNext = { index = (index + 1) % channels.size },
            onPrev = { index = (index - 1 + channels.size) % channels.size })
        return
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .focusRequester(focus)
            .onKeyEvent {
                if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (it.key) {
                    Key.DirectionUp, Key.ChannelUp -> { index = (index + 1) % channels.size; true }
                    Key.DirectionDown, Key.ChannelDown -> { index = (index - 1 + channels.size) % channels.size; true }
                    Key.DirectionCenter, Key.Enter, Key.MediaPlayPause -> {
                        player.playWhenReady = !player.playWhenReady; playing = player.playWhenReady; overlay++; true
                    }
                    Key.Back, Key.Escape -> { onExit(); true }
                    else -> { overlay++; false }
                }
            }
            .focusable(),
    ) {
        AndroidView(
            factory = { c ->
                PlayerView(c).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    this.player = player
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        if (buffering) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.align(Alignment.Center).size(28.dp))

        AnimatedVisibility(showInfo, enter = fadeIn(tween(300)) + slideInVertically { -it / 3 }, exit = fadeOut(tween(500)),
            modifier = Modifier.align(Alignment.TopStart).padding(start = 48.dp, top = 36.dp)) {
            Column(
                Modifier.background(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), radius = 600f)).padding(8.dp),
            ) {
                val group = ch?.group?.takeIf { it.isNotBlank() }
                Text(("Channel ${ch?.number ?: 0}" + (group?.let { " · $it" } ?: "")).uppercase(),
                    color = Color(0xFF9C9AFF), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Text(ch?.name ?: "No channels", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("${index + 1} of ${channels.size}", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
            }
        }

        AnimatedVisibility(showNumber, enter = fadeIn(tween(200)) + scaleIn(tween(350), initialScale = 0.85f), exit = fadeOut(tween(600)),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 56.dp)) {
            Text(
                "%02d".format(ch?.number ?: 0),
                style = TextStyle(
                    brush = Brush.linearGradient(listOf(Color(0xFF8E8BFF), Color(0xFFFFA9C8))),
                    fontSize = 130.sp, fontWeight = FontWeight.Bold, letterSpacing = (-4).sp,
                ),
            )
        }

        AnimatedVisibility(showInfo, enter = fadeIn() + slideInVertically { it }, exit = fadeOut(tween(500)) + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 48.dp, vertical = 28.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .background(Color(0xFF1C1838).copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(30.dp).border(2.dp, Color(0xFF8E8BFF), CircleShape).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, tint = Ink, modifier = Modifier.size(15.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(if (playing) "Live" else "Paused", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("↑ ↓ channels  ·  OK pause  ·  Back exit", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
                Spacer(Modifier.weight(1f))
                Text("${ch?.number ?: 0}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
