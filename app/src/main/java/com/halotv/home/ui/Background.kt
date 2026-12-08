package com.halotv.home.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Original "aurora" wallpaper: a soft base gradient tinted by the focused app's colour,
 * two drifting colour blooms and slow, flowing hairlines.
 */
@Composable
fun HaloBackground(tint: Color, dark: Boolean, animate: Boolean, modifier: Modifier = Modifier) {
    val t by animateColorAsState(tint, tween(1100), label = "tint")
    val inf = rememberInfiniteTransition(label = "bg")
    val phase by inf.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(if (animate) 24000 else 1_000_000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val drift by inf.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(if (animate) 13000 else 1_000_000), RepeatMode.Reverse),
        label = "drift",
    )

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val base = if (dark) DarkHalo.base else LightHalo.base
        val tinted = if (dark) lerp(base, t, 0.38f) else lerp(Color.White, t, 0.42f)
        val bloom = if (dark) lerp(Color(0xFF2B2160), t, 0.55f) else lerp(Color.White, t, 0.62f)
        val second = if (dark) Color(0xFF3B2468) else Color(0xFFE6E1FF)

        drawRect(Brush.linearGradient(listOf(base, lerp(base, tinted, 0.55f), tinted), Offset(0f, h * 0.2f), Offset(w, h * 0.4f)))
        drawRect(
            Brush.radialGradient(
                listOf(bloom.copy(alpha = if (dark) 0.75f else 0.9f), Color.Transparent),
                center = Offset(w * (0.78f + 0.06f * drift), h * (0.18f + 0.08f * drift)),
                radius = w * 0.55f,
            )
        )
        drawRect(
            Brush.radialGradient(
                listOf(second.copy(alpha = if (dark) 0.55f else 0.7f), Color.Transparent),
                center = Offset(w * (0.12f - 0.05f * drift), h * (0.95f - 0.1f * drift)),
                radius = w * 0.45f,
            )
        )
        // Flowing hairlines
        val lineColor = if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.55f)
        val stroke = Stroke(width = 1.4f * density)
        for (i in 0 until 5) {
            val p = Path()
            val off = i * 0.21f
            val amp = h * (0.18f + 0.05f * i)
            val y0 = h * (0.25f + 0.13f * i)
            val steps = 48
            for (s in 0..steps) {
                val x = w * s / steps
                val k = s.toFloat() / steps
                val y = y0 + amp * sin((k * 1.6f + phase + off) * 2f * PI.toFloat()) * (0.4f + 0.6f * k)
                if (s == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            drawPath(p, lineColor, style = stroke)
        }
    }
}
