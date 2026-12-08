package com.halotv.home.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.halotv.home.data.Catalog
import com.halotv.home.data.TvApp
import kotlinx.coroutines.delay

@Composable
fun StoreScreen(
    all: List<TvApp>,
    onHome: Set<String>,
    onToggle: (TvApp) -> Unit,
    onFocusApp: (TvApp) -> Unit,
    onGetMore: () -> Unit = {},
) {
    val c = LocalHalo.current
    var focused by remember { mutableStateOf(all.firstOrNull()) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(60); runCatching { first.requestFocus() } }

    val groups = remember(all) {
        all.groupBy { it.category }.toList().sortedBy { (k, _) -> Catalog.categoryOrder.indexOf(k).let { if (it < 0) 99 else it } }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 48.dp)) {
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Storefront, null, tint = c.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Choose apps for Home", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Text("${all.size} installed", color = c.faintText, fontSize = 10.sp)
            Spacer(Modifier.weight(1f))
            Text("OK — add or remove  ·  Back — close", color = c.faintText, fontSize = 10.sp)
            Spacer(Modifier.width(12.dp))
            PillButton("Get more on Google Play", onGetMore, compact = true, selected = true)
        }
        Spacer(Modifier.height(22.dp))

        AnimatedContent(
            targetState = focused,
            contentKey = { it?.pkg },
            transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(90)) },
            label = "storeHero",
        ) { app ->
            Row(Modifier.height(118.dp), verticalAlignment = Alignment.CenterVertically) {
                if (app != null) {
                    val shape = RoundedCornerShape(26.dp)
                    Image(app.icon, null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(108.dp).shadow(8.dp, shape).clip(shape))
                    Spacer(Modifier.width(22.dp))
                    Column {
                        Eyebrow(app.category)
                        Spacer(Modifier.height(4.dp))
                        Text(app.label, color = c.text, fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.height(4.dp))
                        Text(app.description, color = c.subText, fontSize = 12.sp, maxLines = 1)
                        Spacer(Modifier.height(10.dp))
                        val on = app.pkg in onHome
                        Row(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(if (on) c.accent else Color.Transparent)
                                .border(1.dp, if (on) c.accent else c.subText.copy(alpha = 0.4f), RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(if (on) Icons.Filled.Check else Icons.Outlined.Add, null, tint = if (on) Color.White else c.text, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (on) "On Home" else "Add to Home", color = if (on) Color.White else c.text, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        groups.forEachIndexed { gi, (cat, list) ->
            SectionLabel(cat, "${list.size}")
            LazyRow(
                contentPadding = PaddingValues(vertical = 12.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(list, key = { _, a -> a.pkg }) { i, app ->
                    AppTile(
                        app, 62.dp,
                        onClick = { onToggle(app) },
                        onFocused = { focused = app; onFocusApp(app) },
                        checked = app.pkg in onHome,
                        modifier = if (gi == 0 && i == 0) Modifier.focusRequester(first) else Modifier,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(40.dp))
    }
}
