package com.halotv.home.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import com.halotv.home.data.Channel
import com.halotv.home.data.TvApp

@Composable
fun HomeScreen(
    apps: List<TvApp>,
    heroProvider: () -> TvApp?,
    favorites: Set<String>,
    region: String,
    channels: List<Channel>,
    playlistIsDemo: Boolean,
    net: NetState,
    clock24: Boolean,
    firstTile: FocusRequester,
    onTab: (Tab) -> Unit,
    onFocusApp: (TvApp) -> Unit,
    onLaunch: (TvApp) -> Unit,
    onToggleFavorite: (TvApp) -> Unit,
    onChannel: (Int) -> Unit,
    onAddPlaylist: () -> Unit,
    onOpenStore: () -> Unit,
) {
    val c = LocalHalo.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 48.dp),
    ) {
        Spacer(Modifier.height(22.dp))
        TopBar(Tab.HOME, net, clock24, onTab)
        Spacer(Modifier.height(30.dp))

        if (PerfFlags.hero) HeroSection(heroProvider, favorites, region, onLaunch, onToggleFavorite)
        else Spacer(Modifier.height(188.dp))

        Spacer(Modifier.height(22.dp))
        SectionLabel("Apps", region)
        LazyRow(
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(start = 0.dp),
        ) {
            itemsIndexed(apps, key = { _, a -> a.pkg }) { i, app ->
                AppTile(
                    app, 70.dp,
                    onClick = { onLaunch(app) },
                    onFocused = { onFocusApp(app) },
                    modifier = if (i == 0) Modifier.focusRequester(firstTile) else Modifier,
                )
            }
            item(key = "__add") { AddTile(onOpenStore) }
        }

        if (PerfFlags.liveRow) LiveRow(channels, playlistIsDemo, onChannel, onAddPlaylist)
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun LiveRow(channels: List<Channel>, playlistIsDemo: Boolean, onChannel: (Int) -> Unit, onAddPlaylist: () -> Unit) {
    Column {
        Spacer(Modifier.height(10.dp))
        SectionLabel("Live TV", if (playlistIsDemo) "${channels.size} · Demo" else "${channels.size} · IPTV")
        LazyRow(
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(channels, key = { i, ch -> "$i-${ch.url}" }) { i, ch ->
                ChannelCard(ch, i) { onChannel(i) }
            }
            item(key = "__pl") { ChannelCard(null, channels.size, onAddPlaylist) }
        }
    }
}

@Composable
private fun AddTile(onClick: () -> Unit) {
    val c = LocalHalo.current
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.12f else 1f, Bouncy, label = "add")
    val shape = RoundedCornerShape(17.dp)
    Column(
        Modifier.clickable(interactionSource = src, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.padding(5.dp).size(70.dp)
                .clip(shape).background(if (focused) c.accent else c.glass, shape).border(1.dp, c.glassBorder, shape),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(Icons.Outlined.Add, null, tint = if (focused) Color.White else c.subText, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text("Add apps", color = c.subText, fontSize = 11.sp)
    }
}

@Composable
fun ChannelCard(ch: Channel?, index: Int, onClick: () -> Unit) {
    val c = LocalHalo.current
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, Bouncy, label = "ch")
    val (a, b) = ChannelGradients[index % ChannelGradients.size]
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(150.dp, 84.dp)
            .clip(shape)
            .background(if (ch == null) Brush.linearGradient(listOf(c.glassStrong, c.glass)) else Brush.linearGradient(listOf(a, b)))
            .border(if (focused) 3.dp else 1.dp, if (focused) c.accent else Color.White.copy(alpha = 0.5f), shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(10.dp),
    ) {
        if (ch == null) {
            Text("+  Add your playlist", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Center))
        } else {
            Text("${ch.number}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopStart))
            Column(Modifier.align(Alignment.BottomStart)) {
                Text(ch.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (ch.group.isNotBlank()) Text(ch.group, color = Color.White.copy(alpha = 0.8f), fontSize = 9.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun HeroSection(
    heroProvider: () -> TvApp?,
    favorites: Set<String>,
    region: String,
    onLaunch: (TvApp) -> Unit,
    onToggleFavorite: (TvApp) -> Unit,
) {
    val c = LocalHalo.current
    val target = heroProvider()
    // Let the focus ring move instantly; the hero catches up once focus settles.
    val hero by androidx.compose.runtime.produceState(target, target) { kotlinx.coroutines.delay(110); value = target }
    Box(Modifier.fillMaxWidth().height(188.dp)) {
        Column(Modifier.align(Alignment.TopStart).fillMaxWidth(0.58f)) {
            val app = hero
            Eyebrow(if (app != null) "Featured · ${app.category}" else "Welcome")
            Spacer(Modifier.height(6.dp))
            Text(app?.label ?: "Halo TV", color = c.text, fontSize = 38.sp, fontWeight = FontWeight.Bold, maxLines = 1, letterSpacing = (-0.5).sp)
            Spacer(Modifier.height(4.dp))
            Text(if (app != null) "$region  •  TV app" else "Your TV, calm and simple", color = c.subText, fontSize = 11.sp)
            Spacer(Modifier.height(7.dp))
            Text(app?.description ?: "Add apps to build your row.", color = c.subText, fontSize = 12.sp, maxLines = 2)
        }
        Row(Modifier.align(Alignment.BottomStart), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Open", { hero?.let(onLaunch) }, icon = Icons.Filled.PlayArrow, primary = true)
            val fav = hero?.pkg in favorites
            PillButton(
                if (fav) "In favorites" else "Add to favorites",
                { hero?.let(onToggleFavorite) },
                icon = if (fav) Icons.Filled.Star else Icons.Outlined.StarBorder,
            )
        }
        hero?.let { app ->
            Image(app.icon, null, contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 36.dp).size(150.dp).clip(RoundedCornerShape(36.dp)))
        }
    }
}
