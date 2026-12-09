package com.halotv.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun TextEntry(title: String, hint: String, initial: String, onDone: (String) -> Unit, onCancel: () -> Unit) {
    val c = LocalHalo.current
    var text by remember { mutableStateOf(initial) }
    val urlMode = hint.startsWith("http")
    val speak = rememberVoiceInput { spoken ->
        text = if (urlMode) (if (text == "https://") "" else text) + spokenToLink(spoken) else (text + (if (text.isEmpty()) "" else " ") + spoken)
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(80); runCatching { first.requestFocus() } }
    // Trap focus inside the dialog so the remote can't wander to the screen behind it.
    Box(Modifier.fillMaxSize().background(if (c.dark) Color(0xE6141129) else Color(0xD9EEEDF8))
        .focusProperties { exit = { FocusRequester.Cancel } }.focusGroup()) {
        Column(Modifier.align(Alignment.Center).width(460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(16.dp), strong = true).padding(14.dp)) {
                Eyebrow(title)
                Text(if (text.isEmpty()) hint else "$text▏", color = if (text.isEmpty()) c.faintText else c.text, fontSize = 14.sp,
                    fontWeight = FontWeight.Medium, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Speak", speak, icon = androidx.compose.material.icons.Icons.Outlined.Mic, compact = true, primary = true)
                PillButton("Clear", { text = "" }, compact = true, selected = true)
                PillButton("Cancel", onCancel, compact = true, selected = true)
            }
            OnScreenKeyboard(
                onKey = { text += it },
                onBackspace = { text = text.dropLast(1) },
                onDone = { onDone(text.trim()) },
                firstKey = first,
            )
        }
    }
}
