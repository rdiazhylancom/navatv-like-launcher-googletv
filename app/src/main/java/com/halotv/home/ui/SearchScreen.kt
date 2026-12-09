package com.halotv.home.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.outlined.Mic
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
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.halotv.home.data.TvApp
import kotlinx.coroutines.delay

sealed interface SearchAction {
    data class OpenApp(val app: TvApp) : SearchAction
    data class InApp(val app: TvApp, val query: String) : SearchAction
    data class Web(val query: String) : SearchAction
    data class Play(val query: String) : SearchAction
}

@Composable
fun SearchScreen(
    query: String,
    onQuery: (String) -> Unit,
    apps: List<TvApp>,
    onAction: (SearchAction) -> Unit,
    onClose: () -> Unit,
) {
    val c = LocalHalo.current
    val firstKey = remember { FocusRequester() }
    val firstResult = remember { FocusRequester() }
    val speak = rememberVoiceInput { onQuery(it) }
    LaunchedEffect(Unit) { delay(80); runCatching { firstKey.requestFocus() } }

    val q = query.trim()
    val results = remember(q, apps) {
        if (q.isEmpty()) emptyList()
        else apps.filter { it.label.contains(q, ignoreCase = true) }
            .sortedBy { if (it.label.startsWith(q, true)) 0 else 1 }
            .take(4)
    }
    val youtube = apps.firstOrNull { it.pkg == "com.google.android.youtube.tv" }

    Box(Modifier.fillMaxSize().background(if (c.dark) Color(0xE6141129) else Color(0xD9EEEDF8))) {
        Column(
            Modifier.align(Alignment.Center).width(440.dp).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Search field
            Row(
                Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(50), strong = true).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, tint = c.text, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    if (query.isEmpty()) "Search apps, or anything" else query + "▏",
                    color = if (query.isEmpty()) c.faintText else c.text, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1,
                )
                PillButton("Speak", speak, icon = androidx.compose.material.icons.Icons.Outlined.Mic, compact = true, primary = true)
                Spacer(Modifier.width(6.dp))
                PillButton("Back", onClose, compact = true, selected = true)
            }

            if (q.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(16.dp), strong = true).padding(vertical = 8.dp)) {
                    Eyebrow("Results · ${results.size}", Modifier.padding(start = 14.dp, bottom = 4.dp))
                    results.forEachIndexed { i, app ->
                        ResultRow(
                            title = highlight(app.label, q, c.accent),
                            subtitle = "App · ${app.category}",
                            image = app.icon, tint = app.color,
                            onClick = { onAction(SearchAction.OpenApp(app)) },
                            modifier = if (i == 0) Modifier.focusRequester(firstResult) else Modifier,
                        )
                    }
                    if (youtube != null) {
                        ResultRow(
                            title = buildAnnotatedString { append("Search “$q” in ${youtube.label}") },
                            subtitle = "Search inside the app", image = youtube.icon, tint = youtube.color,
                            onClick = { onAction(SearchAction.InApp(youtube, q)) },
                            modifier = if (results.isEmpty()) Modifier.focusRequester(firstResult) else Modifier,
                        )
                    }
                    ResultRow(
                        title = buildAnnotatedString { append("Search the web for “$q”") },
                        subtitle = "Opens in the browser", vector = Icons.Outlined.Language, tint = Color(0xFF63C3E6),
                        onClick = { onAction(SearchAction.Web(q)) },
                        modifier = if (results.isEmpty() && youtube == null) Modifier.focusRequester(firstResult) else Modifier,
                    )
                    ResultRow(
                        title = buildAnnotatedString { append("Find “$q” on Google Play") },
                        subtitle = "Get new apps", vector = Icons.Outlined.Shop, tint = Color(0xFF7ED6A1),
                        onClick = { onAction(SearchAction.Play(q)) },
                    )
                }
            }

            OnScreenKeyboard(
                onKey = { onQuery(query + it) },
                onBackspace = { if (query.isNotEmpty()) onQuery(query.dropLast(1)) },
                onDone = { if (q.isNotEmpty()) runCatching { firstResult.requestFocus() } else onClose() },
                firstKey = firstKey,
            )
        }
    }
}

private fun highlight(label: String, q: String, color: Color) = buildAnnotatedString {
    val i = label.indexOf(q, ignoreCase = true)
    if (i < 0) { append(label); return@buildAnnotatedString }
    append(label.substring(0, i))
    withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(label.substring(i, i + q.length)) }
    append(label.substring(i + q.length))
}

@Composable
private fun ResultRow(
    title: androidx.compose.ui.text.AnnotatedString,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    image: ImageBitmap? = null,
    vector: ImageVector? = null,
    tint: Color = Color.Gray,
) {
    val c = LocalHalo.current
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 6.dp)
            .clip(shape)
            .background(if (focused) c.accentSoft else Color.Transparent, shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val iconShape = RoundedCornerShape(8.dp)
        if (image != null) {
            Image(image, null, contentScale = ContentScale.Crop, modifier = Modifier.size(width = 44.dp, height = 28.dp).clip(iconShape))
        } else if (vector != null) {
            Box(
                Modifier.size(width = 44.dp, height = 28.dp).clip(iconShape).background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.7f)))),
                contentAlignment = Alignment.Center,
            ) { Icon(vector, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(subtitle, color = c.faintText, fontSize = 10.sp, maxLines = 1)
        }
        Spacer(Modifier.height(1.dp))
    }
}
