package com.halotv.home.home

import android.graphics.*
import android.graphics.drawable.Drawable

/** Hand-drawn weather icons (no image assets), mapped from WMO weather codes. */
class WeatherIcon(private val code: Int, private val night: Boolean) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cloudPath = Path()

    override fun draw(c: Canvas) {
        val s = minOf(bounds.width(), bounds.height()).toFloat()
        c.save(); c.translate(bounds.left + (bounds.width() - s) / 2f, bounds.top + (bounds.height() - s) / 2f); c.scale(s / 100f, s / 100f)
        when (code) {
            0, 1 -> body(c, 50f, 50f, 1f)
            2 -> { body(c, 38f, 38f, 0.7f); cloud(c, 8f, 18f, 1f, false) }
            3 -> cloud(c, 0f, 0f, 1.1f, false)
            45, 48 -> { cloud(c, 0f, -10f, 1f, false); for (i in 0..2) line(c, 24f + i * 4f, 70f + i * 9f, 76f - i * 4f, 70f + i * 9f, 0xFFB8C4D6.toInt(), 5f) }
            in 51..57 -> { cloud(c, 0f, -8f, 1f, false); for (i in 0..2) line(c, 34f + i * 16f, 70f, 31f + i * 16f, 80f, 0xFF7FB8FF.toInt(), 4f) }
            in 61..67, in 80..82 -> { cloud(c, 0f, -8f, 1f, true); for (i in 0..2) line(c, 34f + i * 16f, 68f, 28f + i * 16f, 86f, 0xFF4DA3FF.toInt(), 5f) }
            in 71..77, 85, 86 -> { cloud(c, 0f, -8f, 1f, false); for (i in 0..2) dot(c, 34f + i * 16f, 76f + (i % 2) * 7f, 4.5f, 0xFFFFFFFF.toInt()) }
            in 95..99 -> { cloud(c, 0f, -10f, 1f, true); bolt(c) }
            else -> cloud(c, 0f, 0f, 1.1f, false)
        }
        c.restore()
    }

    private fun body(c: Canvas, cx: Float, cy: Float, k: Float) {
        if (night) {
            val m = Path().apply { addCircle(cx, cy, 24f * k, Path.Direction.CW) }
            val cut = Path().apply { addCircle(cx + 12f * k, cy - 8f * k, 21f * k, Path.Direction.CW) }
            m.op(cut, Path.Op.DIFFERENCE)
            p.style = Paint.Style.FILL; p.shader = LinearGradient(cx - 20f, cy - 20f, cx + 20f, cy + 20f, 0xFFFFF3C4.toInt(), 0xFFE4C76B.toInt(), Shader.TileMode.CLAMP)
            c.drawPath(m, p); p.shader = null
            dot(c, cx + 22f * k, cy - 22f * k, 2.2f, 0xFFFFF3C4.toInt()); dot(c, cx + 30f * k, cy - 6f * k, 1.6f, 0xFFFFF3C4.toInt())
        } else {
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                line(c, cx + Math.cos(a).toFloat() * 31f * k, cy + Math.sin(a).toFloat() * 31f * k, cx + Math.cos(a).toFloat() * 41f * k, cy + Math.sin(a).toFloat() * 41f * k, 0xFFFFC53D.toInt(), 5f * k)
            }
            p.style = Paint.Style.FILL; p.shader = RadialGradient(cx - 6f, cy - 8f, 30f * k, 0xFFFFE27A.toInt(), 0xFFFF9F1C.toInt(), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, 22f * k, p); p.shader = null
        }
    }

    private fun cloud(c: Canvas, dx: Float, dy: Float, k: Float, dark: Boolean) {
        c.save(); c.translate(dx, dy)
        cloudPath.rewind()
        cloudPath.addCircle(36f, 56f, 15f * k, Path.Direction.CW); cloudPath.addCircle(54f, 46f, 20f * k, Path.Direction.CW)
        cloudPath.addCircle(72f, 58f, 14f * k, Path.Direction.CW)
        cloudPath.addRoundRect(RectF(30f - 6f * (k - 1f), 56f, 78f + 6f * (k - 1f), 72f * 1f + 3f * (k - 1f)), 8f, 8f, Path.Direction.CW)
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 30f, 0f, 76f, if (dark) 0xFFB5C0D3.toInt() else 0xFFFFFFFF.toInt(), if (dark) 0xFF7C8AA3.toInt() else 0xFFC3CEDF.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(cloudPath, p); p.shader = null; c.restore()
    }

    private fun line(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, w: Float) {
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = w; p.color = color; c.drawLine(x1, y1, x2, y2, p); p.style = Paint.Style.FILL
    }

    private fun dot(c: Canvas, x: Float, y: Float, r: Float, color: Int) { p.style = Paint.Style.FILL; p.color = color; c.drawCircle(x, y, r, p) }

    private fun bolt(c: Canvas) {
        val b = Path().apply { moveTo(54f, 58f); lineTo(40f, 80f); lineTo(51f, 80f); lineTo(46f, 96f); lineTo(66f, 70f); lineTo(54f, 70f); lineTo(60f, 58f); close() }
        p.style = Paint.Style.FILL; p.color = 0xFFFFC53D.toInt(); c.drawPath(b, p)
    }

    override fun setAlpha(a: Int) { p.alpha = a }
    override fun setColorFilter(f: ColorFilter?) { p.colorFilter = f }
    @Suppress("DEPRECATION") override fun getOpacity() = PixelFormat.TRANSLUCENT
}
