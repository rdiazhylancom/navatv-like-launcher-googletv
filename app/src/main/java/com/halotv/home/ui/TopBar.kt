package com.halotv.home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Tab { HOME, STORE, SEARCH, SETTINGS }
enum class NetState(val label: String) { WIFI("Connected"), ETHERNET("Ethernet"), OFFLINE("Offline") }

@Composable
fun rememberNow(): Date {
    val now by produceState(Date()) {
        while (true) { value = Date(); delay(1000L - System.currentTimeMillis() % 1000L) }
    }
    return now
}

fun timeText(d: Date, h24: Boolean): String = SimpleDateFormat(if (h24) "HH:mm" else "h:mm", Locale.getDefault()).format(d)
fun shortDate(d: Date): String = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(d)
fun longDate(d: Date): String = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(d)

@Composable
fun HaloLogo(modifier: Modifier = Modifier) {
    val c = LocalHalo.current
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text("halo", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp)
        Spacer(Modifier.width(3.dp))
        Text("tv", color = c.accent, fontSize = 8.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 2.dp))
    }
}

@Composable
fun TopBar(current: Tab, net: NetState, clock24: Boolean, onTab: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalHalo.current
    val now = rememberNow()
    Box(modifier.fillMaxWidth()) {
        HaloLogo(Modifier.align(Alignment.CenterStart))
        Row(
            Modifier.align(Alignment.Center).glassSurface(RoundedCornerShape(50)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillButton("Home", { onTab(Tab.HOME) }, icon = Icons.Outlined.Home, compact = true, selected = current == Tab.HOME)
            PillButton("Store", { onTab(Tab.STORE) }, icon = Icons.Outlined.Storefront, compact = true, selected = current == Tab.STORE)
            PillButton("Search", { onTab(Tab.SEARCH) }, icon = Icons.Outlined.Search, compact = true, selected = current == Tab.SEARCH)
            PillButton("Settings", { onTab(Tab.SETTINGS) }, icon = Icons.Outlined.Tune, compact = true, selected = current == Tab.SETTINGS)
        }
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                when (net) { NetState.WIFI -> Icons.Filled.Wifi; NetState.ETHERNET -> Icons.Filled.SettingsEthernet; else -> Icons.Filled.WifiOff },
                null, tint = c.text, modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(shortDate(now), color = c.subText, fontSize = 11.sp)
            Spacer(Modifier.width(12.dp))
            Text(timeText(now, clock24), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
