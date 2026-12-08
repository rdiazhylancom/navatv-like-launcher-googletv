package com.halotv.home.ui

import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Switches for on-device performance testing, set via adb, e.g.
 * adb shell am start -S -n com.halotv.home/.MainActivity --ez perf_wallpaper false
 * Every switch defaults to on; a normal launch (or Home press) uses the defaults.
 */
object PerfFlags {
    var wallpaper by mutableStateOf(true)
    var hero by mutableStateOf(true)
    var tileScale by mutableStateOf(true)
    var glass by mutableStateOf(true)
    var liveRow by mutableStateOf(true)

    fun read(i: Intent?) {
        if (i == null || i.extras?.keySet()?.any { it.startsWith("perf_") } != true) return
        wallpaper = i.getBooleanExtra("perf_wallpaper", true)
        hero = i.getBooleanExtra("perf_hero", true)
        tileScale = i.getBooleanExtra("perf_tilescale", true)
        glass = i.getBooleanExtra("perf_glass", true)
        liveRow = i.getBooleanExtra("perf_liverow", true)
    }
}
