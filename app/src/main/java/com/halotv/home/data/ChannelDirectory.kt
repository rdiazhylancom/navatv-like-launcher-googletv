package com.halotv.home.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A browsable list of free public channels (iptv-org playlists). Streams are third-party public links; Halo does not host or vouch for them. */
data class DirSource(val id: String, val title: String, val url: String)

object ChannelDirectory {
    private const val BASE = "https://iptv-org.github.io/iptv"
    private fun c(code: String, name: String) = DirSource("c-$code", name, "$BASE/countries/$code.m3u")
    private fun k(cat: String, name: String) = DirSource("k-$cat", name, "$BASE/categories/$cat.m3u")

    val sources = listOf(
        c("do", "Dominican Rep."), c("us", "United States"), c("pr", "Puerto Rico"), c("mx", "Mexico"), c("es", "Spain"),
        c("co", "Colombia"), c("ar", "Argentina"), c("ve", "Venezuela"), c("cl", "Chile"), c("pe", "Peru"),
        c("br", "Brazil"), c("ca", "Canada"), c("uk", "United Kingdom"), c("fr", "France"), c("it", "Italy"), c("de", "Germany"),
        k("news", "News"), k("sports", "Sports"), k("movies", "Movies"), k("kids", "Kids"), k("music", "Music"),
        k("entertainment", "Entertainment"), k("documentary", "Documentary"), k("religious", "Religious"),
        DirSource("all", "Everything", "$BASE/index.m3u"),
    )

    /** Loads a source (cached on disk for 12 hours; falls back to a stale copy if offline). */
    suspend fun load(ctx: Context, src: DirSource): List<Channel> = withContext(Dispatchers.IO) {
        val f = File(File(ctx.cacheDir, "iptv").apply { mkdirs() }, "${src.id}.m3u")
        val fresh = f.exists() && System.currentTimeMillis() - f.lastModified() < 12 * 3600_000L
        if (!fresh) runCatching {
            val conn = URL(src.url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000; conn.readTimeout = 30_000
            conn.setRequestProperty("User-Agent", "HaloTV/2 (channel browser)")
            val tmp = File(f.path + ".part")
            conn.inputStream.use { i -> tmp.outputStream().use { i.copyTo(it) } }
            if (tmp.length() > 0) tmp.renameTo(f)
        }
        if (!f.exists()) emptyList()
        else runCatching { Playlist.parse(f.readText()).filter { !it.group.contains("XXX", true) && it.url.startsWith("http") } }.getOrDefault(emptyList())
    }

    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")

    /** Finds a logo for a channel name by matching it against the directory (blank if none). */
    suspend fun findLogo(ctx: Context, name: String): String {
        val n = norm(name)
        if (n.length < 3) return ""
        val all = load(ctx, sources.last())
        val withLogo = all.asSequence().filter { it.logo.isNotBlank() }
        return (withLogo.firstOrNull { norm(it.name) == n }
            ?: withLogo.firstOrNull { val m = norm(it.name); m.length >= 4 && n.length >= 4 && (m.startsWith(n) || n.startsWith(m)) })?.logo ?: ""
    }

    /** Quick check that a stream answers (HLS playlists must start with #EXTM3U). */
    suspend fun probe(ch: Channel): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(ch.url).openConnection() as HttpURLConnection
            c.connectTimeout = 6000; c.readTimeout = 6000
            c.setRequestProperty("User-Agent", ch.headers["User-Agent"] ?: "Mozilla/5.0 (Linux; Android 14) HaloTV")
            ch.headers["Referer"]?.let { c.setRequestProperty("Referer", it) }
            if (c.responseCode !in 200..299) return@runCatching false
            if (ch.url.contains(".m3u8", true)) c.inputStream.bufferedReader().use { r -> r.readLine()?.trim()?.startsWith("#EXTM3U") == true }
            else true
        }.getOrDefault(false)
    }

    /** For "Add my own link": a playlist adds all its channels, anything else becomes one channel. Returns null when it's a single stream. */
    suspend fun fetchPlaylist(url: String): List<Channel>? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 12_000
            c.setRequestProperty("User-Agent", "HaloTV/2")
            val head = c.inputStream.bufferedReader().use { r -> CharArray(1_500_000).let { b -> String(b, 0, r.read(b).coerceAtLeast(0)) } }
            if (head.contains("#EXTINF", true) && !head.contains("#EXT-X-", true)) Playlist.parse(head).take(500).ifEmpty { null } else null
        }.getOrNull()
    }
}
