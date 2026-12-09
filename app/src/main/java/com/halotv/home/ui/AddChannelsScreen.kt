package com.halotv.home.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.halotv.home.data.Channel
import com.halotv.home.data.ChannelDirectory
import com.halotv.home.home.LogoLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AddChannelsScreen(
    added: Set<String>,
    query: String,
    onSearch: () -> Unit,
    onOwnLink: () -> Unit,
    onToggle: (Channel) -> Unit,
    entryOpen: Boolean = false,
) {
    val c = LocalHalo.current
    val ctx = LocalContext.current
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(entryOpen) { if (!entryOpen) { kotlinx.coroutines.delay(120); runCatching { searchFocus.requestFocus() } } }
    var source by remember { mutableStateOf(ChannelDirectory.sources.first()) }
    val loaded by produceState<List<Channel>?>(null, source) { value = null; value = ChannelDirectory.load(ctx, source) }
    val q = query.trim()
    val results = remember(loaded, q) {
        loaded?.let { list ->
            (if (q.isEmpty()) list.asSequence() else list.asSequence().filter { it.name.contains(q, true) || it.group.contains(q, true) }).distinctBy { it.url }
                .take(120).toList()
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp)) {
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Tv, null, tint = c.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add channels", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            PillButton("Add my own link (m3u8 links)", onOwnLink, icon = Icons.Outlined.Add, compact = true, selected = true)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PillButton(if (q.isEmpty()) "Search" else "“$q”", onSearch, modifier = Modifier.focusRequester(searchFocus), icon = Icons.Outlined.Search, compact = true, primary = true)
            Spacer(Modifier.width(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ChannelDirectory.sources, key = { it.id }) { s ->
                    PillButton(s.title, { source = s }, compact = true, selected = s.id == source.id)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Free public streams from the iptv-org directory. They belong to third parties and Halo doesn't check them — some may be offline or region-locked.",
            color = c.faintText, fontSize = 9.sp, maxLines = 2)
        Spacer(Modifier.height(8.dp))

        when {
            results == null -> Text("Loading ${source.title}…", color = c.subText, fontSize = 12.sp, modifier = Modifier.padding(top = 20.dp))
            results.isEmpty() -> Text(
                if (loaded.isNullOrEmpty()) "Couldn't load this list. Check the internet connection and try again." else "No channels match “$q”.",
                color = c.subText, fontSize = 12.sp, modifier = Modifier.padding(top = 20.dp))
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                items(results, key = { it.url }) { ch -> ChannelRow(ch, ch.url in added) { onToggle(ch) } }
            }
        }
    }
}

@Composable
private fun ChannelRow(ch: Channel, added: Boolean, onClick: () -> Unit) {
    val c = LocalHalo.current
    val ctx = LocalContext.current
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    val logo by produceState<Bitmap?>(null, ch.logo) { value = withContext(Dispatchers.IO) { LogoLoader.bitmapBlocking(ctx, ch.logo, 160) } }
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (focused) c.accentSoft else c.glass, shape)
            .border(if (focused) 2.dp else 1.dp, if (focused) c.accent else c.glassBorder, shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 56.dp, height = 34.dp).clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
            val b = logo
            if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(3.dp))
            else Icon(Icons.Outlined.Tv, null, tint = Color(0xFF8C8EA0), modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(ch.name, color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (ch.group.isNotBlank()) Text(ch.group, color = c.faintText, fontSize = 9.sp, maxLines = 1)
        }
        if (added) {
            Icon(Icons.Filled.Check, null, tint = c.accent, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp))
            Text("Added", color = c.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        } else {
            Icon(Icons.Outlined.Add, null, tint = c.text, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp))
            Text("Add", color = c.text, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
