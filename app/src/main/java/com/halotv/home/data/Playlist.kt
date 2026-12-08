package com.halotv.home.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@androidx.compose.runtime.Immutable
data class Channel(val number: Int, val name: String, val group: String, val url: String)

object Playlist {
    /** Openly licensed test streams, used until you add your own M3U playlist. */
    val demo = listOf(
        Channel(1, "Big Buck Bunny", "Demo", "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"),
        Channel(2, "Tears of Steel", "Demo", "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8"),
        Channel(3, "Sintel", "Demo", "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8"),
    )

    suspend fun load(url: String): List<Channel> = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext demo
        runCatching {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000; conn.readTimeout = 15000
            conn.setRequestProperty("User-Agent", "HaloTV/1.0")
            conn.inputStream.bufferedReader().use { parse(it.readText()) }
        }.getOrDefault(emptyList()).ifEmpty { demo }
    }

    fun parse(text: String): List<Channel> {
        val out = ArrayList<Channel>()
        var name: String? = null
        var group = ""
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF", true) -> {
                    name = line.substringAfterLast(',').trim().ifEmpty { null }
                        ?: Regex("tvg-name=\"([^\"]*)\"").find(line)?.groupValues?.get(1)
                    group = Regex("group-title=\"([^\"]*)\"").find(line)?.groupValues?.get(1) ?: ""
                }
                line.isNotEmpty() && !line.startsWith("#") -> {
                    out += Channel(out.size + 1, name ?: "Channel ${out.size + 1}", group, line)
                    name = null; group = ""
                }
            }
        }
        return out
    }
}
