package com.halotv.home.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.halotv.home.data.Channel
import com.halotv.home.data.Playlist
import com.halotv.home.data.TvApp

/** State shared between the View-based home screen and the Compose overlays. */
class HaloUi {
    var screen by mutableStateOf(Screen.HOME)
    var searchOpen by mutableStateOf(false)
    var settingsOpen by mutableStateOf(false)
    var playlistEntry by mutableStateOf(false)
    var query by mutableStateOf("")
    var launching by mutableStateOf<Pair<TvApp, SearchAction?>?>(null)
    var toast by mutableStateOf<String?>(null)
    var toastId by mutableIntStateOf(0)
    var weather by mutableStateOf<com.halotv.home.data.WeatherNow?>(null)
    var cityEntry by mutableStateOf(false)
    var homeSetup by mutableStateOf(false)
    var liveStart by mutableIntStateOf(0)

    // Published by the Compose side for the home screen to show.
    var homeApps by mutableStateOf<List<TvApp>>(emptyList())
    var channels by mutableStateOf(Playlist.demo)
    var playlistIsDemo by mutableStateOf(true)
    var dark by mutableStateOf(false)
    var background by mutableStateOf("default")

    val overlayActive: Boolean
        get() = screen != Screen.HOME || searchOpen || settingsOpen || playlistEntry || homeSetup || cityEntry || launching != null

    fun showToast(msg: String) { toast = msg; toastId++ }
    fun launch(app: TvApp) { launching = app to null }
    fun openSearch() { query = ""; searchOpen = true }
    fun closeAll() { searchOpen = false; settingsOpen = false; playlistEntry = false; launching = null; screen = Screen.HOME }
}
