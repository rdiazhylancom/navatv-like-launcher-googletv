package com.halotv.home.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** Open-Meteo (free, no key): city search + current conditions. */
data class Place(val name: String, val region: String, val country: String, val lat: Double, val lon: Double) {
    val label get() = listOf(name, region.takeIf { it.isNotBlank() && it != name }, country).filterNotNull().filter { it.isNotBlank() }.joinToString(", ")
}

data class WeatherNow(val temp: Int, val high: Int, val low: Int, val code: Int, val night: Boolean, val fahrenheit: Boolean)

object Weather {
    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "HaloTV/2 (weather widget)")
        return c.inputStream.bufferedReader().use { it.readText() }
    }

    fun useFahrenheit(): Boolean = Locale.getDefault().country in setOf("US", "LR", "BS", "BZ", "KY", "PW")

    suspend fun search(q: String): List<Place> = withContext(Dispatchers.IO) {
        runCatching {
            val j = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=5&language=en&format=json&name=" + URLEncoder.encode(q.trim(), "UTF-8")))
            val a = j.optJSONArray("results") ?: return@runCatching emptyList()
            (0 until a.length()).map { a.getJSONObject(it) }.map {
                Place(it.optString("name"), it.optString("admin1"), it.optString("country"), it.getDouble("latitude"), it.getDouble("longitude"))
            }
        }.getOrDefault(emptyList())
    }

    suspend fun current(lat: Double, lon: Double): WeatherNow? = withContext(Dispatchers.IO) {
        runCatching {
            val f = useFahrenheit()
            val j = JSONObject(get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1" + if (f) "&temperature_unit=fahrenheit" else ""))
            val cur = j.getJSONObject("current"); val d = j.getJSONObject("daily")
            WeatherNow(
                Math.round(cur.getDouble("temperature_2m")).toInt(), Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)).toInt(),
                Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)).toInt(), cur.getInt("weather_code"), cur.optInt("is_day", 1) == 0, f,
            )
        }.getOrNull()
    }

    fun describe(code: Int) = when (code) {
        0 -> "Clear"; 1 -> "Mostly clear"; 2 -> "Partly cloudy"; 3 -> "Cloudy"; 45, 48 -> "Fog"
        in 51..57 -> "Drizzle"; in 61..67 -> "Rain"; in 71..77 -> "Snow"; in 80..82 -> "Showers"; 85, 86 -> "Snow showers"
        in 95..99 -> "Thunderstorm"; else -> "—"
    }
}
