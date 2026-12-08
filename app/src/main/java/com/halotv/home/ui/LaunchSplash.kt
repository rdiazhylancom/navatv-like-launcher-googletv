package com.halotv.home.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.halotv.home.data.TvApp

/** Full-screen, app-tinted "opening" card shown for a beat before handing off to the app. */
@Composable
fun LaunchSplash(app: TvApp, subtitle: String) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(app.pkg) { a.animateTo(1f, tween(420)) }
    val light = lerp(app.color, Color.White, 0.55f)
    val mid = lerp(app.color, Color.White, 0.25f)
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = a.value }
            .background(Brush.linearGradient(listOf(light, mid, app.color), Offset.Zero, Offset(2200f, 1400f))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer { val s = 0.9f + 0.1f * a.value; scaleX = s; scaleY = s },
        ) {
            val shape = RoundedCornerShape(22.dp)
            Image(app.icon, null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(84.dp).shadow(24.dp, shape).clip(shape))
            Spacer(Modifier.height(14.dp))
            Text(app.label, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(color = Color.White, strokeWidth = 1.6.dp, modifier = Modifier.size(16.dp))
        }
    }
}
