package com.halotv.home.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

/** Tiny, dependency-free logo loader: 2 background threads, small memory cache, disk cache, downsampled decode. */
object LogoLoader {
    private val pool = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())
    private val mem = object : LruCache<String, Bitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Bitmap for compose lists (blocking; call from a background dispatcher). */
    fun bitmapBlocking(ctx: Context, url: String, maxPx: Int): Bitmap? {
        if (url.isBlank()) return null
        if (url.startsWith("demo:")) return demo(url)
        if (url.startsWith("initial:")) return initial(url)
        mem.get(url)?.let { return it }
        val bmp = runCatching { fetch(ctx.applicationContext, url, maxPx) }.getOrNull() ?: return null
        mem.put(url, bmp); return bmp
    }

    /** Placeholder badge with the channel's initials, for channels that have no logo. */
    private fun initial(url: String): Bitmap = mem.get(url) ?: run {
        val s = 160
        val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(b)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.color = 0x33FFFFFF; cv.drawCircle(s / 2f, s / 2f, s / 2f - 2, p)
        p.color = 0xFFFFFFFF.toInt(); p.textSize = s * 0.42f; p.textAlign = android.graphics.Paint.Align.CENTER; p.typeface = android.graphics.Typeface.DEFAULT_BOLD
        cv.drawText(url.removePrefix("initial:"), s / 2f, s / 2f + s * 0.15f, p)
        mem.put(url, b); b
    }

    /** Built-in logos for the demo channels: a coloured badge with an emoji, drawn once. */
    private fun demo(url: String): Bitmap = mem.get(url) ?: run {
        val (glyph, c1, c2) = when (url.removePrefix("demo:")) {
            "bunny" -> Triple("\uD83D\uDC30", 0xFF3DDC97.toInt(), 0xFF1B8A5A.toInt())
            "robot" -> Triple("\uD83E\uDD16", 0xFF63B3FF.toInt(), 0xFF2D5BD6.toInt())
            else -> Triple("\uD83D\uDC09", 0xFFFF8A5B.toInt(), 0xFFC2410C.toInt())
        }
        val s = 160
        val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(b)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.LinearGradient(0f, 0f, s.toFloat(), s.toFloat(), c1, c2, android.graphics.Shader.TileMode.CLAMP)
        cv.drawCircle(s / 2f, s / 2f, s / 2f - 2, p)
        p.shader = null; p.textSize = s * 0.56f; p.textAlign = android.graphics.Paint.Align.CENTER
        cv.drawText(glyph, s / 2f, s / 2f + s * 0.2f, p)
        mem.put(url, b); b
    }

    fun load(ctx: Context, url: String, into: ImageView, maxPx: Int) {
        into.tag = url
        if (url.startsWith("demo:")) { into.setImageBitmap(demo(url)); return }
        if (url.startsWith("initial:")) { into.setImageBitmap(initial(url)); return }
        if (url.isBlank()) { into.setImageDrawable(null); return }
        mem.get(url)?.let { into.setImageBitmap(it); return }
        into.setImageDrawable(null)
        val app = ctx.applicationContext
        pool.execute {
            val bmp = runCatching { fetch(app, url, maxPx) }.getOrNull() ?: return@execute
            mem.put(url, bmp)
            main.post { if (into.tag == url) into.setImageBitmap(bmp) }
        }
    }

    private fun fetch(ctx: Context, url: String, maxPx: Int): Bitmap? {
        val dir = File(ctx.cacheDir, "logos").apply { mkdirs() }
        val f = File(dir, sha(url))
        if (!f.exists() || f.length() == 0L) {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 6000; c.readTimeout = 8000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) HaloTV/2")
            c.instanceFollowRedirects = true
            c.inputStream.use { input -> f.outputStream().use { input.copyTo(it) } }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxPx && bounds.outHeight / (sample * 2) >= maxPx / 2) sample *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun sha(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
