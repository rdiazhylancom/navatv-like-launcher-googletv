package com.halotv.home.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithCache
import kotlin.math.PI
import kotlin.math.sin

/**
 * Static wallpaper: soft gradient, two colour blooms and a few hairlines.
 * Drawn once and cached; it never animates, so focus moves don't redraw it.
 */
@Composable
fun HaloBackground(dark: Boolean, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val base = if (dark) DarkHalo.base else LightHalo.base
            val tint = if (dark) Color(0xFF3A2D6E) else Color(0xFFDDEFC4)
            val bloom = if (dark) Color(0xFF4A3384) else Color(0xFFE9F5C9)
            val second = if (dark) Color(0xFF2E2158) else Color(0xFFE6E1FF)
            val baseBrush = Brush.linearGradient(listOf(base, tint), Offset(0f, h * 0.2f), Offset(w, h * 0.4f))
            val bloomBrush = Brush.radialGradient(listOf(bloom.copy(alpha = 0.85f), Color.Transparent), Offset(w * 0.82f, h * 0.2f), w * 0.55f)
            val secondBrush = Brush.radialGradient(listOf(second.copy(alpha = 0.7f), Color.Transparent), Offset(w * 0.1f, h * 0.95f), w * 0.45f)
            val lineColor = if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.55f)
            val stroke = Stroke(width = 1.4f * density)
            val paths = (0 until 5).map { i ->
                Path().apply {
                    val amp = h * (0.18f + 0.05f * i)
                    val y0 = h * (0.25f + 0.13f * i)
                    for (s in 0..48) {
                        val k = s / 48f
                        val y = y0 + amp * sin((k * 1.6f + i * 0.21f) * 2f * PI.toFloat()) * (0.4f + 0.6f * k)
                        if (s == 0) moveTo(w * k, y) else lineTo(w * k, y)
                    }
                }
            }
            onDrawBehind {
                drawRect(baseBrush)
                drawRect(bloomBrush)
                drawRect(secondBrush)
                paths.forEach { drawPath(it, lineColor, style = stroke) }
            }
        }
    )
}
