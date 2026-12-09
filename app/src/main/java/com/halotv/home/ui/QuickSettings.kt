package com.halotv.home.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

data class QsTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun QuickSettingsPanel(
    net: NetState,
    region: String,
    language: String,
    appearance: String,
    homeButton: String,
    channelCount: Int,
    volume: Int,
    maxVolume: Int,
    clock24: Boolean,
    version: String,
    onWifi: () -> Unit,
    onRegion: () -> Unit,
    onLanguage: () -> Unit,
    onAppearance: () -> Unit,
    onHomeButton: () -> Unit,
    onScreensaver: () -> Unit,
    onPlaylist: () -> Unit,
    onSound: () -> Unit,
    onAbout: () -> Unit,
    onBackground: () -> Unit,
    onPower: () -> Unit,
    onMoreSettings: () -> Unit,
    onClock: () -> Unit,
    weatherLabel: String,
    onWeather: () -> Unit,
    onWeatherCity: () -> Unit,
    onVolume: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalHalo.current
    val now = rememberNow()
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { first.requestFocus() } }

    val tiles = listOf(
        QsTile("Wi‑Fi", net.label, Icons.Outlined.Wifi, active = net != NetState.OFFLINE, onClick = onWifi),
        QsTile("Region", region, Icons.Outlined.Place, onClick = onRegion),
        QsTile("Language", language, Icons.Outlined.Language, onClick = onLanguage),
        QsTile("Appearance", appearance, Icons.Outlined.Contrast, onClick = onAppearance),
        QsTile("Home button", homeButton, Icons.Outlined.Home, onClick = onHomeButton),
        QsTile("Screensaver", "System", Icons.Outlined.NightsStay, onClick = onScreensaver),
        QsTile("Channels", "$channelCount channels", Icons.AutoMirrored.Outlined.List, onClick = onPlaylist),
        QsTile("Sound", "HDMI — TV", Icons.Outlined.Speaker, onClick = onSound),
        QsTile("About", "Halo TV $version", Icons.Outlined.Info, onClick = onAbout),
        QsTile("Power", "Turn off", Icons.Outlined.PowerSettingsNew, onClick = onPower),
        QsTile("Clock", if (clock24) "24-hour (military)" else "12-hour (AM/PM)", Icons.Outlined.Schedule, onClick = onClock),
        QsTile("Weather", weatherLabel, Icons.Outlined.Cloud, onClick = onWeather),
        QsTile("Weather city", "Search any city", Icons.Outlined.Place, onClick = onWeatherCity),
        QsTile("Background", "Wallpaper", Icons.Outlined.Wallpaper, onClick = onBackground),
    )

    Column(
        modifier
            .width(250.dp)
            .fillMaxHeight()
            .background(if (c.dark) Color(0xFF161618) else Color(0xFFF6F5FB), RoundedCornerShape(22.dp))
            .border(1.dp, c.glassBorder, RoundedCornerShape(22.dp))
            .padding(14.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(timeText(now, clock24), color = c.text, fontSize = 24.sp, fontWeight = FontWeight.Medium)
        Text(longDate(now), color = c.subText, fontSize = 10.sp)
        Spacer(Modifier.height(10.dp))
        tiles.chunked(2).forEachIndexed { ri, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                pair.forEachIndexed { ci, t ->
                    Tile(t, (if (pair.size == 1) Modifier.fillMaxWidth() else Modifier.weight(1f)).then(if (ri == 0 && ci == 0) Modifier.focusRequester(first) else Modifier))
                }
            }
            Spacer(Modifier.height(5.dp))
        }
        Spacer(Modifier.height(2.dp))
        VolumeRow(volume, maxVolume, onVolume)
        Spacer(Modifier.height(7.dp))
        Tile(QsTile("More settings", "Google TV settings", Icons.Outlined.Settings, onClick = onMoreSettings), Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("halo tv · $version", color = c.faintText, fontSize = 9.sp)
            Spacer(Modifier.weight(1f))
            Text("Back to close", color = c.faintText, fontSize = 9.sp)
        }
    }
}

@Composable
private fun Tile(t: QsTile, modifier: Modifier) {
    val c = LocalHalo.current
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, Bouncy, label = "qs")
    val bg by animateColorAsState(
        when {
            t.active -> c.accent
            else -> if (c.dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.7f)
        }, label = "qsbg",
    )
    val fg = if (t.active) Color.White else c.text
    val sub = if (t.active) Color.White.copy(alpha = 0.8f) else c.faintText
    val shape = RoundedCornerShape(12.dp)
    // Only fire after a real OK/Enter press began on this tile (guards against stray key-ups / repeats while moving focus).
    val armed = remember { booleanArrayOf(false) }
    if (!focused) armed[0] = false
    Column(
        modifier
            .onPreviewKeyEvent {
                if (it.key == Key.DirectionCenter || it.key == Key.Enter || it.key == Key.NumPadEnter) {
                    if (it.type == KeyEventType.KeyDown && it.nativeKeyEvent.repeatCount == 0) armed[0] = true
                    else if (it.type == KeyEventType.KeyUp && !armed[0]) return@onPreviewKeyEvent true
                }
                false
            }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .height(45.dp)
            .clip(shape)
            .background(bg, shape)
            .border(if (focused) 2.dp else 1.dp, if (focused) c.accent else c.glassBorder, shape)
            .clickable(interactionSource = src, indication = null, onClick = { if (armed[0]) { armed[0] = false; t.onClick() } })
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(t.icon, null, tint = fg, modifier = Modifier.size(11.dp))
        Spacer(Modifier.height(2.dp))
        Text(t.title, color = fg, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(t.subtitle, color = sub, fontSize = 8.sp, lineHeight = 11.sp, maxLines = 1)
    }
}

@Composable
private fun VolumeRow(volume: Int, max: Int, onVolume: (Int) -> Unit) {
    val c = LocalHalo.current
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    val frac by animateFloatAsState(if (max > 0) volume.toFloat() / max else 0f, label = "vol")
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().height(36.dp)
            .clip(shape)
            .background(if (c.dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.7f), shape)
            .border(if (focused) 2.dp else 1.dp, if (focused) c.accent else c.glassBorder, shape)
            .onKeyEvent {
                if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (it.key) {
                    Key.DirectionLeft -> { onVolume((volume - 1).coerceAtLeast(0)); true }
                    Key.DirectionRight -> { onVolume((volume + 1).coerceAtMost(max)); true }
                    else -> false
                }
            }
            .focusable(interactionSource = src)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Outlined.VolumeUp, null, tint = c.text, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(50)).background(c.text.copy(alpha = 0.12f))) {
            Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(50)).background(if (focused) c.accent else c.text))
        }
        Spacer(Modifier.width(10.dp))
        Text("$volume", color = c.text, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}
