package com.halotv.home.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import com.halotv.home.ui.renderWallpaper
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A free-to-use photo that is downloaded once on first use and cached on the device. */
data class WallpaperPhoto(val id: String, val title: String, val url: String, val credit: String)

/** Generated (offline, instant) wallpapers: id, title, base, bloom1, bloom2. */
data class WallpaperArt(val id: String, val title: String, val base: Int, val a: Int, val b: Int)

/**
 * Wallpaper choices are stored as a string: "default", "black", "art:<id>", "photo:<id>", "custom:<stamp>".
 * Everything is decoded once to a screen-sized RGB_565 bitmap, so the home screen stays a single static texture.
 */
object Wallpaper {
    val art = listOf(
        WallpaperArt("aurora", "Aurora", 0xFF020807.toInt(), 0xFF0E7C66.toInt(), 0xFF3B2A8C.toInt()),
        WallpaperArt("sunset", "Sunset", 0xFF0B0714.toInt(), 0xFFD9552B.toInt(), 0xFF6A1F7A.toInt()),
        WallpaperArt("ocean", "Deep Ocean", 0xFF02060E.toInt(), 0xFF0B6E99.toInt(), 0xFF0B2E6B.toInt()),
        WallpaperArt("ember", "Ember", 0xFF0A0505.toInt(), 0xFFB3261E.toInt(), 0xFF7A3B0A.toInt()),
        WallpaperArt("violet", "Violet Night", 0xFF06040F.toInt(), 0xFF6D3BD6.toInt(), 0xFF1E3FA8.toInt()),
    )

    val photos: List<WallpaperPhoto> = PHOTO_LIST

    fun isPhoto(bg: String) = bg.startsWith("photo:") || bg.startsWith("custom:")

    private fun dir(ctx: Context) = File(ctx.filesDir, "wallpapers" + Profile.suffix(ctx)).apply { mkdirs() }
    fun photoFile(ctx: Context, id: String) = File(dir(ctx), "$id.jpg")
    fun isCached(ctx: Context, p: WallpaperPhoto) = photoFile(ctx, p.id).let { it.exists() && it.length() > 0 }

    /** Bitmap for the current choice (falls back to the default look if a file is missing). */
    fun bitmap(ctx: Context, bg: String, dark: Boolean): Bitmap = runCatching {
        when {
            bg == "black" -> solid(Color.BLACK)
            bg.startsWith("art:") -> art.firstOrNull { it.id == bg.removePrefix("art:") }?.let { drawArt(it) } ?: renderWallpaper(dark, 960, 540)
            bg.startsWith("photo:") -> fromFile(photoFile(ctx, bg.removePrefix("photo:")))
            bg.startsWith("custom:") -> fromFile(photoFile(ctx, "custom"))
            else -> renderWallpaper(dark, 960, 540)
        }
    }.getOrNull() ?: renderWallpaper(dark, 960, 540)

    /** Small preview for the picker. */
    fun thumb(ctx: Context, bg: String): Bitmap? = runCatching {
        when {
            bg == "black" -> solid(Color.BLACK, 160, 90)
            bg.startsWith("art:") -> art.firstOrNull { it.id == bg.removePrefix("art:") }?.let { drawArt(it, 320, 180) }
            bg.startsWith("photo:") -> bg.removePrefix("photo:").let { id ->
                val f = photoFile(ctx, id)
                if (f.exists()) fromFile(f, maxW = 480, scrim = false) else photos.firstOrNull { it.id == id }?.let { remoteThumb(ctx, it) }
            }
            bg.startsWith("custom:") -> fromFile(photoFile(ctx, "custom"), maxW = 480, scrim = false)
            else -> renderWallpaper(true, 320, 180)
        }
    }.getOrNull()

    private val thumbLock = Any()
    @Volatile private var thumbCooldownUntil = 0L

    /** Small preview of a not-yet-downloaded photo (fetched one at a time, politely, and cached). */
    private fun remoteThumb(ctx: Context, p: WallpaperPhoto): Bitmap? = runCatching {
        val f = File(File(ctx.cacheDir, "wpthumbs").apply { mkdirs() }, "${p.id}.jpg")
        synchronized(thumbLock) {
            if ((!f.exists() || f.length() == 0L) && System.currentTimeMillis() > thumbCooldownUntil) {
                val c = URL(p.url.replace("/1920px-", "/400px-")).openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 12_000
                c.setRequestProperty("User-Agent", "HaloTV/2.7 (Android TV launcher; wallpaper preview)")
                if (c.responseCode == 200 && c.contentType?.startsWith("image/") == true) c.inputStream.use { i -> f.outputStream().use { i.copyTo(it) } }
                else thumbCooldownUntil = System.currentTimeMillis() + 10 * 60_000L // rate-limited: stop asking for a while
                c.disconnect()
                Thread.sleep(2500)
            }
        }
        if (f.exists() && f.length() > 0) fromFile(f, maxW = 480, scrim = false) else null
    }.getOrNull()

    /** Downloads a catalog photo (blocking; call off the main thread). */
    fun download(ctx: Context, p: WallpaperPhoto): Boolean = runCatching {
        val out = photoFile(ctx, p.id); val tmp = File(out.path + ".part")
        val c = URL(p.url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 20_000; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "HaloTV/2.5 (Android TV launcher; wallpaper fetch)")
        if (c.responseCode != 200 || c.contentType?.startsWith("image/") != true) { c.disconnect(); return false }
        c.inputStream.use { i -> tmp.outputStream().use { i.copyTo(it) } }
        val ok = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(tmp.path, it) }.outWidth > 0
        if (ok) tmp.renameTo(out) else { tmp.delete(); false }
    }.getOrDefault(false)

    /** Copies a picked image into app storage, scaled to at most 1920x1080 (centre-cropped to 16:9). */
    fun importCustom(ctx: Context, uri: Uri): Boolean = runCatching {
        val cr = ctx.contentResolver
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, b) }
        var s = 1
        while (b.outWidth / (s * 2) >= 1920 && b.outHeight / (s * 2) >= 1080) s *= 2
        val src = cr.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) }!!
        val tw = 1920; val th = 1080
        val scale = maxOf(tw / src.width.toFloat(), th / src.height.toFloat())
        val sw = (tw / scale).toInt().coerceAtMost(src.width); val sh = (th / scale).toInt().coerceAtMost(src.height)
        val crop = Bitmap.createBitmap(src, (src.width - sw) / 2, (src.height - sh) / 2, sw, sh)
        val out = Bitmap.createScaledBitmap(crop, minOf(tw, sw.coerceAtLeast(1) * 2).coerceAtMost(tw), minOf(th, sh * 2).coerceAtMost(th), true)
        photoFile(ctx, "custom").outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        true
    }.getOrDefault(false)

    /** Downloads a picture from a web link and sets it as the custom background. */
    fun importUrl(ctx: Context, url: String): Boolean = runCatching {
        val tmp = File(ctx.cacheDir, "bg-download.tmp")
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 20_000; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "HaloTV/2.7 (Android TV launcher; wallpaper fetch)")
        if (c.responseCode != 200) return false
        c.inputStream.use { i -> tmp.outputStream().use { i.copyTo(it) } }
        val ok = importCustom(ctx, Uri.fromFile(tmp)); tmp.delete(); ok
    }.getOrDefault(false)

    // ---- drawing ----

    private fun solid(color: Int, w: Int = 16, h: Int = 9) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    private fun drawArt(a: WallpaperArt, w: Int = 960, h: Int = 540): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(a.base)
        p.shader = RadialGradient(w * 0.78f, h * 0.22f, w * 0.62f, withAlpha(a.a, 0.85f), 0, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = RadialGradient(w * 0.12f, h * 0.92f, w * 0.55f, withAlpha(a.b, 0.75f), 0, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = RadialGradient(w * 0.45f, h * 0.55f, w * 0.4f, withAlpha(a.a, 0.18f), 0, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        return bmp
    }

    private fun withAlpha(color: Int, f: Float) = (color and 0x00FFFFFF) or ((f * 255).toInt() shl 24)

    private fun cropTo169(src: Bitmap): Bitmap {
        val targetH = (src.width * 9f / 16f).toInt()
        val out = if (src.height > targetH + 2) Bitmap.createBitmap(src, 0, (src.height - targetH) / 2, src.width, targetH) else src
        return if (out.isMutable && out.config == Bitmap.Config.RGB_565) out else out.copy(Bitmap.Config.RGB_565, true)
    }

    private fun fromFile(f: File, maxW: Int = 1920, scrim: Boolean = true): Bitmap {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, b)
        var s = 1
        while (b.outWidth / (s * 2) >= maxW) s *= 2
        val raw = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply {
            inSampleSize = s; inPreferredConfig = Bitmap.Config.RGB_565; inMutable = true
        })!!
        val bmp = cropTo169(raw)
        if (scrim) {
            // Darken so the white text stays readable on any photo.
            val c = Canvas(bmp); val p = Paint()
            p.shader = LinearGradient(0f, 0f, 0f, bmp.height.toFloat(), intArrayOf(0x66000000, 0x33000000, 0x99000000.toInt()), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), p)
        }
        return bmp
    }
}
