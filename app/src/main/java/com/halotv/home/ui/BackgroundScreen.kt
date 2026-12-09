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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.halotv.home.data.Wallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class BgItem(val key: String, val title: String, val sub: String, val needsDownload: Boolean = false, val device: Boolean = false, val web: Boolean = false)

@Composable
fun BackgroundScreen(current: String, onChoose: (String) -> Unit, onDownload: suspend (String) -> Boolean, onPickDevice: () -> Unit, onWebLink: () -> Unit, entryOpen: Boolean = false) {
    val c = LocalHalo.current
    val ctx = LocalContext.current
    val first = remember { FocusRequester() }
    LaunchedEffect(entryOpen) { if (!entryOpen) { delay(100); runCatching { first.requestFocus() } } }

    val items = remember {
        buildList {
            add(BgItem("default", "Halo", "Default"))
            add(BgItem("black", "Pure black", "OLED friendly"))
            Wallpaper.art.forEach { add(BgItem("art:${it.id}", it.title, "Built in")) }
            Wallpaper.photos.forEach { add(BgItem("photo:${it.id}", it.title, it.credit, needsDownload = true)) }
            add(BgItem("custom", "Pictures on this TV…", "Your own picture", device = true))
            add(BgItem("web", "From a web link…", "Paste an image link", web = true))
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp)) {
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Wallpaper, null, tint = c.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Background", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("OK — use this background  ·  Back — close", color = c.faintText, fontSize = 10.sp)
        }
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 40.dp, top = 6.dp, start = 6.dp, end = 6.dp),
        ) {
            items(items, key = { it.key }) { item ->
                val selected = if (item.device) current.startsWith("custom:") else item.key == current
                val key = if (item.device && current.startsWith("custom:")) current else item.key
                val thumb by produceState<Bitmap?>(null, key, current) { value = withContext(Dispatchers.IO) { if (item.device) Wallpaper.thumb(ctx, if (current.startsWith("custom:")) current else "none") else Wallpaper.thumb(ctx, item.key) } }
                BgCard(item, selected, thumb, Modifier.then(if (item.key == "default") Modifier.focusRequester(first) else Modifier)) {
                    when {
                        item.device -> onPickDevice()
                        item.web -> onWebLink()
                        else -> onChoose(item.key)
                    }
                }
            }
        }
    }
}

@Composable
private fun BgCard(item: BgItem, selected: Boolean, thumb: Bitmap?, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalHalo.current
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(shape)
            .background(c.glassStrong, shape)
            .border(if (focused) 3.dp else 1.dp, if (focused) c.accent else c.glassBorder, shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
    ) {
        if (thumb == null && !item.device && !item.web) Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF14141C), Color(0xFF2E2E42)))))
        if (thumb != null) Image(thumb.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else if (item.device || item.web) Icon(Icons.Outlined.FolderOpen, null, tint = c.subText, modifier = Modifier.align(Alignment.Center).size(28.dp))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)), startY = 120f)))
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text(item.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(item.sub, color = Color.White.copy(alpha = 0.7f), fontSize = 8.sp, maxLines = 1)
        }
        if (selected) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(20.dp).background(c.accent, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}
