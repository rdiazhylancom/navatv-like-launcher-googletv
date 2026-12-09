package com.halotv.home.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@androidx.compose.runtime.Immutable
data class Channel(
    val number: Int,
    val name: String,
    val group: String,
    val url: String,
    val logo: String = "",
    val headers: Map<String, String> = emptyMap(),
)

object Playlist {

    /** Openly licensed test streams, the last-resort fallback. */
    val demo = listOf(
        Channel(1, "Big Buck Bunny", "Demo", "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8", "demo:bunny"),
        Channel(2, "Tears of Steel", "Demo", "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8", "demo:robot"),
        Channel(3, "Sintel", "Demo", "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8", "demo:dragon"),
    )

    suspend fun load(context: Context, url: String): List<Channel> = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext demo
        runCatching {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000; conn.readTimeout = 15000
            conn.setRequestProperty("User-Agent", "HaloTV/2")
            conn.inputStream.bufferedReader().use { parse(it.readText()) }
        }.getOrDefault(emptyList()).ifEmpty { demo }
    }

    fun parse(text: String): List<Channel> {
        val out = ArrayList<Channel>()
        var name: String? = null
        var group = ""
        var logo = ""
        val headers = HashMap<String, String>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF", true) -> {
                    name = line.substringAfterLast(',').trim().ifEmpty { null }
                        ?: Regex("tvg-name=\"([^\"]*)\"").find(line)?.groupValues?.get(1)
                    group = Regex("group-title=\"([^\"]*)\"").find(line)?.groupValues?.get(1) ?: ""
                    logo = Regex("tvg-logo=\"([^\"]*)\"").find(line)?.groupValues?.get(1) ?: ""
                    headers.clear()
                }
                line.startsWith("#EXTVLCOPT:http-referrer=", true) -> headers["Referer"] = line.substringAfter('=')
                line.startsWith("#EXTVLCOPT:http-user-agent=", true) -> headers["User-Agent"] = line.substringAfter('=')
                line.isNotEmpty() && !line.startsWith("#") -> {
                    val clean = (name ?: "Channel ${out.size + 1}")
                        .replace(Regex("\\s*\\((\\d{3,4}[pi]|Dominican Republic)\\)"), "")
                        .replace(Regex("\\s*\\[[^]]*]"), "").trim()
                    out += Channel(out.size + 1, clean, group.substringBefore(';'), line, logo, HashMap(headers))
                    name = null; group = ""; logo = ""; headers.clear()
                }
            }
        }
        return out
    }
}
