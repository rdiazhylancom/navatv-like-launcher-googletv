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

    fun load(ctx: Context, url: String, into: ImageView, maxPx: Int) {
        into.tag = url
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
