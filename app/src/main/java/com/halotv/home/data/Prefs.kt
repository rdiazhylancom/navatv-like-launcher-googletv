package com.halotv.home.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ThemeMode(val label: String) { AUTO("Auto"), LIGHT("Light"), DARK("Dark") }

class Prefs(private val context: Context) {
    private var sp = context.getSharedPreferences(Profile.file(context), Context.MODE_PRIVATE)

    var homeApps by mutableStateOf(sp.getString("home", null)?.split(',')?.filter { it.isNotBlank() })
        private set
    var favorites by mutableStateOf(sp.getStringSet("favs", emptySet())!!.toSet())
        private set
    var themeMode by mutableStateOf(ThemeMode.entries[sp.getInt("theme", 0).coerceIn(0, 2)])
        private set
    var region by mutableStateOf(sp.getString("region", "United States")!!)
        private set
    var playlistUrl by mutableStateOf(sp.getString("playlist", "")!!)
        private set
    var clock24 by mutableStateOf(sp.getBoolean("clock24", false))
        private set
    var hiddenChannels by mutableStateOf(sp.getStringSet("hiddenCh", emptySet())!!.toSet())
        private set
    var channelOrder by mutableStateOf(sp.getString("chOrder", null)?.split('\n')?.filter { it.isNotBlank() })
        private set
    var background by mutableStateOf(sp.getString("bg", "default")!!)
        private set
    var myChannels by mutableStateOf(loadMy())
        private set
    var homeSetupSeen by mutableStateOf(sp.getBoolean("homeSetupSeen", false))
    fun markHomeSetupSeen() { homeSetupSeen = true; sp.edit().putBoolean("homeSetupSeen", true).apply() }
    var weatherOn by mutableStateOf(sp.getBoolean("weatherOn", true))
    var weatherName by mutableStateOf(sp.getString("weatherName", "")!!)
    var weatherLat by mutableStateOf(sp.getFloat("weatherLat", 0f).toDouble())
    var weatherLon by mutableStateOf(sp.getFloat("weatherLon", 0f).toDouble())
    fun toggleWeather() { weatherOn = !weatherOn; sp.edit().putBoolean("weatherOn", weatherOn).apply() }
    fun setWeatherPlace(pl: Place) {
        weatherName = pl.label; weatherLat = pl.lat; weatherLon = pl.lon
        sp.edit().putString("weatherName", weatherName).putFloat("weatherLat", pl.lat.toFloat()).putFloat("weatherLon", pl.lon.toFloat()).apply()
    }
    var reduceMotion by mutableStateOf(sp.getBoolean("reduceMotion", false))
        private set

    /** The active Google TV profile changed: load that profile's own settings. */
    fun reload() {
        sp = context.getSharedPreferences(Profile.file(context), Context.MODE_PRIVATE)
        homeApps = sp.getString("home", null)?.split(',')?.filter { it.isNotBlank() }
        favorites = sp.getStringSet("favs", emptySet())!!.toSet()
        themeMode = ThemeMode.entries[sp.getInt("theme", 0).coerceIn(0, 2)]
        region = sp.getString("region", "United States")!!
        playlistUrl = sp.getString("playlist", "")!!
        clock24 = sp.getBoolean("clock24", false)
        hiddenChannels = sp.getStringSet("hiddenCh", emptySet())!!.toSet()
        channelOrder = sp.getString("chOrder", null)?.split('\n')?.filter { it.isNotBlank() }
        background = sp.getString("bg", "default")!!
        myChannels = loadMy()
        homeSetupSeen = sp.getBoolean("homeSetupSeen", false)
        weatherOn = sp.getBoolean("weatherOn", true)
        weatherName = sp.getString("weatherName", "")!!
        weatherLat = sp.getFloat("weatherLat", 0f).toDouble()
        weatherLon = sp.getFloat("weatherLon", 0f).toDouble()
        reduceMotion = sp.getBoolean("reduceMotion", false)
    }

    fun setHome(list: List<String>) { homeApps = list; sp.edit().putString("home", list.joinToString(",")).apply() }
    /** Favoriting pins the app to the front and remembers where it was; unfavoriting puts it back there. */
    fun toggleFavorite(pkg: String) {
        val orig = (sp.getStringSet("favOrig", emptySet()) ?: emptySet()).associate { it.substringBefore('|') to it.substringAfter('|').toInt() }.toMutableMap()
        val order = homeApps
        if (pkg in favorites) {
            favorites = favorites - pkg
            val idx = orig.remove(pkg)
            if (order != null && pkg in order) {
                val rest = order - pkg
                // Other favorites stay pinned in front of it.
                val pinned = rest.count { it in favorites }
                setHome(rest.toMutableList().apply { add((idx ?: size).coerceIn(pinned, size), pkg) })
            }
        } else {
            favorites = favorites + pkg
            if (order != null) {
                val at = order.indexOf(pkg)
                if (at >= 0) orig[pkg] = at
                setHome(listOf(pkg) + (order - pkg))
            }
        }
        sp.edit().putStringSet("favs", favorites).putStringSet("favOrig", orig.map { "${it.key}|${it.value}" }.toSet()).apply()
    }
    fun cycleTheme() { themeMode = ThemeMode.entries[(themeMode.ordinal + 1) % 3]; sp.edit().putInt("theme", themeMode.ordinal).apply() }
    fun cycleRegion() {
        val i = (REGIONS.indexOf(region) + 1) % REGIONS.size
        region = REGIONS[i]; sp.edit().putString("region", region).apply()
    }
    fun updatePlaylist(url: String) { playlistUrl = url; sp.edit().putString("playlist", url).apply() }
    fun hideChannel(url: String) { hiddenChannels = hiddenChannels + url; sp.edit().putStringSet("hiddenCh", hiddenChannels).apply() }
    fun restoreChannels() { hiddenChannels = emptySet(); sp.edit().remove("hiddenCh").apply() }
    fun saveChannelOrder(urls: List<String>) { channelOrder = urls; sp.edit().putString("chOrder", urls.joinToString("\n")).apply() }
    fun saveBackground(v: String) { background = v; sp.edit().putString("bg", v).apply() }
    private fun loadMy(): List<Channel> = runCatching {
        val a = org.json.JSONArray(sp.getString("my", "[]"))
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            val h = o.optJSONObject("h")
            Channel(0, o.getString("n"), o.optString("g"), o.getString("u"), o.optString("l"),
                h?.keys()?.asSequence()?.associateWith { k -> h.getString(k) } ?: emptyMap())
        }
    }.getOrDefault(emptyList())

    private fun saveMy() {
        val a = org.json.JSONArray()
        myChannels.forEach { a.put(org.json.JSONObject().put("n", it.name).put("g", it.group).put("u", it.url).put("l", it.logo).put("h", org.json.JSONObject(it.headers))) }
        sp.edit().putString("my", a.toString()).apply()
    }

    fun addChannels(list: List<Channel>) {
        val incoming = list.map { it.url }.toSet()
        myChannels = myChannels.filter { it.url !in incoming } + list.distinctBy { it.url }
        hiddenChannels = hiddenChannels - list.map { it.url }.toSet()
        sp.edit().putStringSet("hiddenCh", hiddenChannels).apply()
        saveMy()
    }

    fun setLogo(url: String, logo: String) { myChannels = myChannels.map { if (it.url == url) it.copy(logo = logo) else it }; saveMy() }

    fun removeMyChannel(url: String) { myChannels = myChannels.filter { it.url != url }; saveMy() }

    fun toggleClock() { clock24 = !clock24; sp.edit().putBoolean("clock24", clock24).apply() }
    fun toggleMotion() { reduceMotion = !reduceMotion; sp.edit().putBoolean("reduceMotion", reduceMotion).apply() }

    companion object {
        val REGIONS = listOf("United States", "United Kingdom", "Canada", "Mexico", "Spain", "Germany", "France", "Brazil", "Australia")
    }
}
