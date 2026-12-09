package com.halotv.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** First-run card, shown once per profile, that walks the user through turning on Halo's Home button helper. */
@Composable
fun HomeSetup(onSetUp: () -> Unit, onLater: () -> Unit) {
    val fr = FocusRequester()
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(560.dp).background(Color(0xFF16181C), RoundedCornerShape(24.dp)).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Make Halo your Home screen", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("One quick step per profile so the Home button always returns here:", color = Color(0xFFB8BCC4), fontSize = 14.sp)
            Text("1  Choose “Set up” below.", color = Color.White, fontSize = 14.sp)
            Text("2  In Accessibility, open “Halo TV Home button”.", color = Color.White, fontSize = 14.sp)
            Text("3  Turn it on and press OK to confirm.", color = Color.White, fontSize = 14.sp)
            Text("Each profile on this TV needs this once.", color = Color(0xFF8A8F98), fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SetupBtn("Set up", true, Modifier.focusRequester(fr), onSetUp)
                SetupBtn("Not now", false, Modifier, onLater)
            }
        }
    }
}

@Composable
private fun SetupBtn(text: String, primary: Boolean, mod: Modifier, onClick: () -> Unit) {
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    Box(
        mod.clip50().background(if (focused) Color.White else if (primary) Color(0xFF3B6FF0) else Color(0xFF2A2D33))
            .border(2.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(50))
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 26.dp, vertical = 12.dp),
    ) { Text(text, color = if (focused) Color.Black else Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
}

private fun Modifier.clip50(): Modifier = this.clip(RoundedCornerShape(50))
