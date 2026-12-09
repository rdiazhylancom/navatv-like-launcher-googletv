package com.halotv.home.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import kotlin.math.PI
import kotlin.math.sin

/**
 * Static wallpaper, rendered once into a small bitmap and shown as a single scaled image,
 * so the GPU only blits one texture per frame instead of re-filling full-screen gradients.
 */
@Composable
fun HaloBackground(dark: Boolean, bg: String = "default", modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val bmp = remember(dark, bg) { com.halotv.home.data.Wallpaper.bitmap(ctx, bg, dark).asImageBitmap() }
    Image(
        bmp, null,
        contentScale = ContentScale.FillBounds,
        filterQuality = FilterQuality.Low,
        modifier = modifier.fillMaxSize().graphicsLayer(),
    )
}

fun renderWallpaper(dark: Boolean, w: Int, h: Int): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val base = (if (dark) DarkHalo.base else LightHalo.base).toArgb()
    val tint = (if (dark) Color(0xFF050505) else Color(0xFFDDEFC4)).toArgb()
    val bloom = if (dark) Color(0xFF1A1A1C) else Color(0xFFE9F5C9)
    val second = if (dark) Color(0xFF101011) else Color(0xFFE6E1FF)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = LinearGradient(0f, h * 0.2f, w.toFloat(), h * 0.4f, base, tint, Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    p.shader = RadialGradient(w * 0.82f, h * 0.2f, w * 0.55f, bloom.copy(alpha = 0.85f).toArgb(), 0, Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    p.shader = RadialGradient(w * 0.1f, h * 0.95f, w * 0.45f, second.copy(alpha = 0.7f).toArgb(), 0, Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    p.shader = null
    p.style = Paint.Style.STROKE
    p.strokeWidth = 1.3f
    p.color = (if (dark) Color.White.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.55f)).toArgb()
    for (i in 0 until 5) {
        val path = Path()
        val amp = h * (0.18f + 0.05f * i)
        val y0 = h * (0.25f + 0.13f * i)
        for (s in 0..64) {
            val k = s / 64f
            val y = y0 + amp * sin((k * 1.6f + i * 0.21f) * 2f * PI.toFloat()) * (0.4f + 0.6f * k)
            if (s == 0) path.moveTo(w * k, y) else path.lineTo(w * k, y)
        }
        c.drawPath(path, p)
    }
    return bmp
}
