package com.halotv.home.ui

import android.graphics.Bitmap
import android.net.Uri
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.halotv.home.data.Gallery
import com.halotv.home.data.GalleryImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun GalleryScreen(onPick: (Uri) -> Unit) {
    val c = LocalHalo.current
    val ctx = LocalContext.current
    val images by produceState<List<GalleryImage>?>(null) { value = withContext(Dispatchers.IO) { Gallery.list(ctx) } }
    val first = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(images?.size) { if (!images.isNullOrEmpty()) { kotlinx.coroutines.delay(120); runCatching { first.requestFocus() } } }
    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp)) {
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.PhotoLibrary, null, tint = c.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Pictures on this TV", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("OK — use as background  ·  Back — close", color = c.faintText, fontSize = 10.sp)
        }
        Spacer(Modifier.height(14.dp))
        val list = images
        when {
            list == null -> Text("Looking for pictures…", color = c.subText, fontSize = 12.sp)
            list.isEmpty() -> Text(
                "No pictures found on this TV yet. Put a picture in the Pictures or Download folder (for example with the Downloader app, USB storage, or Send Files to TV), then come back here. You can also use “From a web link” in Background.",
                color = c.subText, fontSize = 12.sp)
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(4), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(6.dp),
            ) { itemsIndexed(list, key = { _, it -> it.uri.toString() }) { i, img -> Thumb(img, if (i == 0) Modifier.focusRequester(first) else Modifier) { onPick(img.uri) } } }
        }
    }
}

@Composable
private fun Thumb(img: GalleryImage, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalHalo.current
    val ctx = LocalContext.current
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    val bmp by produceState<Bitmap?>(null, img.uri) { value = withContext(Dispatchers.IO) { Gallery.thumb(ctx, img.uri) } }
    Box(
        modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(shape).background(c.glassStrong, shape)
            .border(if (focused) 3.dp else 1.dp, if (focused) c.accent else c.glassBorder, shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
    ) {
        bmp?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}
