package com.halotv.home.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.halotv.home.data.AppRepository
import com.halotv.home.data.Catalog
import com.halotv.home.data.Channel
import com.halotv.home.data.Playlist
import com.halotv.home.data.Prefs
import com.halotv.home.data.ThemeMode
import com.halotv.home.data.TvApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class Screen { HOME, STORE, LIVE, BACKGROUND, ADD_CHANNELS, GALLERY }

interface SystemActions {
    fun launch(app: TvApp)
    fun search(action: SearchAction)
    fun openSettings(action: String)
    fun netState(): NetState
    fun volume(): Pair<Int, Int>
    fun setVolume(v: Int)
    fun power()
    fun homeButtonEnabled(): Boolean
    fun openAccessibilitySettings()
    fun languageName(): String
    fun openPlayStore()
    fun pickBackground()
    fun importBackground(uri: android.net.Uri)
    val version: String
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HaloApp(
    repo: AppRepository,
    prefs: Prefs,
    sys: SystemActions,
    homeSignal: Int,
    resumeSignal: Int,
    playlistOverride: String?,
    ui: HaloUi,
) {
    val apps by repo.apps.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var screen by ui::screen
    var searchOpen by ui::searchOpen
    var settingsOpen by ui::settingsOpen
    var playlistEntry by ui::playlistEntry
    var addEntry by remember { mutableStateOf<String?>(null) }
    var addQuery by remember { mutableStateOf("") }
    var pendingUrl by remember { mutableStateOf("") }
    var query by ui::query
    var launching by ui::launching
    val toast by ui::toast
    val toastId by ui::toastId
    var hero by remember { mutableStateOf<TvApp?>(null) }
    var liveStart by ui::liveStart
    var volume by remember { mutableStateOf(sys.volume()) }
    val firstTile = remember { FocusRequester() }

    fun showToast(msg: String) = ui.showToast(msg)

    LaunchedEffect(playlistOverride) { if (!playlistOverride.isNullOrBlank()) prefs.updatePlaylist(playlistOverride) }

    // Home row: saved order, or a sensible default of streaming apps.
    val homeApps: List<TvApp> = remember(apps, prefs.homeApps, prefs.favorites) {
        val byPkg = apps.associateBy { it.pkg }
        val base = prefs.homeApps?.mapNotNull { byPkg[it] } ?: run {
            val media = apps.filter { it.category in setOf(Catalog.MOVIES, Catalog.VIDEO, Catalog.LIVE, Catalog.ANIME, Catalog.SPORTS, Catalog.MUSIC) }
            (if (media.size >= 4) media else apps).take(14)
        }
        if (prefs.homeApps != null) base else base.sortedBy { if (it.pkg in prefs.favorites) 0 else 1 }
    }
    val onHome = remember(homeApps) { homeApps.map { it.pkg }.toSet() }

    val allChannels: List<Channel> by produceState(Playlist.demo, prefs.playlistUrl) { value = Playlist.load(ctx, prefs.playlistUrl) }
    val channels = remember(allChannels, prefs.myChannels, prefs.hiddenChannels, prefs.channelOrder) {
        val visible = (allChannels + prefs.myChannels).distinctBy { it.url }.filter { it.url !in prefs.hiddenChannels }
        val order = prefs.channelOrder?.withIndex()?.associate { (i, u) -> u to i }
        val sorted = if (order == null) visible else visible.withIndex().sortedBy { (i, ch) -> order[ch.url] ?: (10_000 + i) }.map { it.value }
        sorted.mapIndexed { i, ch -> ch.copy(number = i + 1) }
    }
    val net by produceState(sys.netState()) { while (true) { value = sys.netState(); delay(5000) } }
    val hour by produceState(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        while (true) { value = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); delay(60_000) }
    }
    val dark = when (prefs.themeMode) { ThemeMode.AUTO -> hour !in 7..18; ThemeMode.LIGHT -> false; ThemeMode.DARK -> true } || com.halotv.home.data.Wallpaper.isPhoto(prefs.background)
    val colors = animateHalo(if (dark) DarkHalo else LightHalo)
    androidx.compose.runtime.SideEffect {
        ui.homeApps = homeApps; ui.channels = channels; ui.playlistIsDemo = prefs.playlistUrl.isBlank(); ui.dark = dark; ui.background = prefs.background
    }
    LaunchedEffect(prefs.weatherOn, prefs.weatherLat, prefs.weatherLon) {
        if (!prefs.weatherOn || prefs.weatherName.isBlank()) { ui.weather = null; return@LaunchedEffect }
        while (true) {
            com.halotv.home.data.Weather.current(prefs.weatherLat, prefs.weatherLon)?.let { ui.weather = it }
            delay(30 * 60_000L)
        }
    }
    LaunchedEffect(settingsOpen) { if (settingsOpen) volume = sys.volume() }

    // Home key: close everything and return focus to the first app.
    LaunchedEffect(homeSignal) {
        if (homeSignal == 0) return@LaunchedEffect
        ui.closeAll()
    }
    LaunchedEffect(resumeSignal) {
        launching = null; volume = sys.volume()
        if (!sys.homeButtonEnabled() && !prefs.homeSetupSeen && !ui.homeSetup) { delay(1200); if (!sys.homeButtonEnabled()) ui.homeSetup = true }
    }
    LaunchedEffect(launching) {
        val l = launching ?: return@LaunchedEffect
        delay(650)
        if (l.second == null) sys.launch(l.first) else sys.search(l.second!!)
        delay(4000); launching = null
    }
    LaunchedEffect(toastId) { if (ui.toast != null) { delay(2200); ui.toast = null } }

    BackHandler {
        when {
            ui.cityEntry -> ui.cityEntry = false
            ui.homeSetup -> { ui.homeSetup = false; prefs.markHomeSetupSeen() }
            addEntry != null -> addEntry = null
            launching != null -> launching = null
            playlistEntry -> playlistEntry = false
            settingsOpen -> settingsOpen = false
            searchOpen -> searchOpen = false
            screen != Screen.HOME -> screen = Screen.HOME
        }
    }

    fun onTab(t: Tab) = when (t) {
        Tab.HOME -> { screen = Screen.HOME }
        Tab.STORE -> { sys.openPlayStore() }
        Tab.SEARCH -> { query = ""; searchOpen = true }
        Tab.SETTINGS -> { volume = sys.volume(); settingsOpen = true }
    }

    CompositionLocalProvider(LocalHalo provides colors, androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides TvScrollSpec) {
        Box(
            Modifier.fillMaxSize().onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown && it.key == Key.Menu && screen != Screen.LIVE) {
                    settingsOpen = !settingsOpen; volume = sys.volume(); true
                } else if (it.type == KeyEventType.KeyDown && it.key == Key.Search) {
                    query = ""; searchOpen = true; true
                } else false
            },
        ) {
            Box(Modifier.fillMaxSize()) {
                if (screen != Screen.HOME) HaloBackground(dark = colors.dark, bg = prefs.background)
                Crossfade(screen, animationSpec = tween(220), label = "screen") { s ->
                    when (s) {
                        Screen.HOME -> if (false) HomeScreen(
                            apps = homeApps, heroProvider = { hero?.takeIf { h -> h.pkg in onHome } ?: homeApps.firstOrNull() }, favorites = prefs.favorites, region = prefs.region,
                            channels = channels, playlistIsDemo = prefs.playlistUrl.isBlank(), net = net, clock24 = prefs.clock24,
                            firstTile = firstTile, onTab = ::onTab,
                            onFocusApp = { hero = it },
                            onLaunch = { launching = it to null },
                            onToggleFavorite = {
                                prefs.toggleFavorite(it.pkg)
                                showToast(if (it.pkg in prefs.favorites) "“${it.label}” added to favorites" else "“${it.label}” removed from favorites")
                            },
                            onChannel = { liveStart = it; screen = Screen.LIVE },
                            onAddPlaylist = { playlistEntry = true },
                            onOpenStore = { screen = Screen.STORE },
                        )
                        Screen.STORE -> StoreScreen(
                            all = apps, onHome = onHome,
                            onToggle = { app ->
                                val cur = homeApps.map { it.pkg }
                                if (app.pkg in onHome) { prefs.setHome(cur - app.pkg); showToast("“${app.label}” removed from Home") }
                                else { prefs.setHome(cur + app.pkg); showToast("“${app.label}” is on Home") }
                            },
                            onFocusApp = { },
                            onGetMore = { sys.openPlayStore() },
                        )
                        Screen.BACKGROUND -> BackgroundScreen(
                            current = prefs.background,
                            onChoose = { key ->
                                val p = com.halotv.home.data.Wallpaper.photos.firstOrNull { "photo:${it.id}" == key }
                                if (p == null || com.halotv.home.data.Wallpaper.isCached(ctx, p)) prefs.saveBackground(key)
                                else scope.launch {
                                    showToast("Downloading “${p.title}”…")
                                    val ok = withContext(kotlinx.coroutines.Dispatchers.IO) { com.halotv.home.data.Wallpaper.download(ctx, p) }
                                    if (ok) prefs.saveBackground(key) else showToast("Couldn't download — check the internet connection")
                                }
                            },
                            onDownload = { true },
                            onPickDevice = { sys.pickBackground() },
                            onWebLink = { addEntry = "bgurl" },
                            entryOpen = addEntry != null,
                        )
                        Screen.ADD_CHANNELS -> {
                            val added = remember(prefs.myChannels) { prefs.myChannels.map { it.url }.toSet() }
                            AddChannelsScreen(
                                added = added, query = addQuery, entryOpen = addEntry != null,
                                onSearch = { addEntry = "query" },
                                onOwnLink = { addEntry = "own" },
                                onToggle = { ch ->
                                    if (ch.url in added) { prefs.removeMyChannel(ch.url); showToast("“${ch.name}” removed") }
                                    else {
                                        prefs.addChannels(listOf(ch)); showToast("“${ch.name}” added to Live TV")
                                        if (ch.logo.isBlank()) scope.launch { com.halotv.home.data.ChannelDirectory.findLogo(ctx, ch.name).takeIf { it.isNotBlank() }?.let { prefs.setLogo(ch.url, it) } }
                                        scope.launch { if (!com.halotv.home.data.ChannelDirectory.probe(ch)) showToast("“${ch.name}” didn't answer — it may be offline or region-locked") }
                                    }
                                },
                            )
                        }
                        Screen.GALLERY -> GalleryScreen(onPick = { uri -> sys.importBackground(uri); screen = Screen.BACKGROUND })
                        Screen.LIVE -> LiveTvScreen(channels, liveStart, onExit = { screen = Screen.HOME })
                    }
                }
            }

            AnimatedVisibility(
                settingsOpen, enter = fadeIn(tween(200)), exit = fadeOut(tween(160)),
            ) { Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (colors.dark) 0.25f else 0.06f))) }
            AnimatedVisibility(
                settingsOpen,
                enter = slideInHorizontally(tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(200)),
                exit = slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(160)),
                modifier = Modifier.align(Alignment.CenterEnd).padding(top = 18.dp, bottom = 18.dp, end = 22.dp),
            ) {
                QuickSettingsPanel(
                    net = net, region = prefs.region, language = sys.languageName(),
                    appearance = prefs.themeMode.label + if (prefs.themeMode == ThemeMode.AUTO) (if (dark) " · Night" else " · Day") else "",
                    homeButton = if (sys.homeButtonEnabled()) "On" else "Set up",
                    channelCount = channels.size, volume = volume.first, maxVolume = volume.second, clock24 = prefs.clock24,
                    version = sys.version,
                    onWifi = { sys.openSettings(android.provider.Settings.ACTION_WIFI_SETTINGS) },
                    onRegion = { prefs.cycleRegion() },
                    onLanguage = { sys.openSettings(android.provider.Settings.ACTION_LOCALE_SETTINGS) },
                    onAppearance = { prefs.cycleTheme(); showToast(prefs.themeMode.label) },
                    onHomeButton = { sys.openAccessibilitySettings() },
                    onScreensaver = { sys.openSettings(android.provider.Settings.ACTION_DREAM_SETTINGS) },
                    onPlaylist = { settingsOpen = false; screen = Screen.ADD_CHANNELS },
                    onSound = { sys.openSettings(android.provider.Settings.ACTION_SOUND_SETTINGS) },
                    onAbout = { showToast("Halo TV ${sys.version} · ${apps.size} apps") },
                    onPower = { sys.power() },
                    weatherLabel = if (prefs.weatherOn) "On · " + prefs.weatherName.substringBefore(',').ifBlank { "no city" } else "Off",
                    onWeather = { prefs.toggleWeather(); showToast(if (prefs.weatherOn) "Weather widget on" else "Weather widget off") },
                    onWeatherCity = { settingsOpen = false; ui.cityEntry = true },
                    onClock = { prefs.toggleClock(); showToast(if (prefs.clock24) "Clock: 24-hour" else "Clock: 12-hour (AM/PM)") },
                    onBackground = { settingsOpen = false; screen = Screen.BACKGROUND },
                    onMoreSettings = { settingsOpen = false; sys.openSettings(android.provider.Settings.ACTION_SETTINGS) },
                    onVolume = { sys.setVolume(it); volume = sys.volume() },
                )
            }

            AnimatedVisibility(searchOpen, enter = fadeIn(tween(180)), exit = fadeOut(tween(140))) {
                SearchScreen(
                    query = query, onQuery = { query = it }, apps = apps,
                    onAction = { a ->
                        when (a) {
                            is SearchAction.OpenApp -> launching = a.app to null
                            is SearchAction.InApp -> launching = a.app to a
                            else -> sys.search(a)
                        }
                    },
                    onClose = { searchOpen = false },
                )
            }

            when (addEntry) {
                "query" -> TextEntry("Search channels", "channel name or topic", addQuery, onDone = { addQuery = it; addEntry = null }, onCancel = { addEntry = null })
                "own" -> TextEntry("Add my own link (m3u8 links)", "https://… (.m3u8 stream or .m3u playlist)", "https://",
                    onDone = { url ->
                        addEntry = null
                        if (url.length > 8) scope.launch {
                            showToast("Checking link…")
                            val list = com.halotv.home.data.ChannelDirectory.fetchPlaylist(url)
                            if (list != null) { prefs.addChannels(list); showToast("Added ${list.size} channels from your playlist") }
                            else if (channels.any { it.url == url }) showToast("That stream is already in your Live TV row")
                            else { pendingUrl = url; addEntry = "name" }
                        }
                    }, onCancel = { addEntry = null })
                "name" -> TextEntry("Name this channel", "My channel", "",
                    onDone = { n ->
                        val host = runCatching { java.net.URI(pendingUrl).host }.getOrNull() ?: "My channel"
                        val nm = n.ifBlank { host }
                        prefs.addChannels(listOf(Channel(0, nm, "My channels", pendingUrl)))
                        showToast("Added to Live TV"); addEntry = null
                        scope.launch { com.halotv.home.data.ChannelDirectory.findLogo(ctx, nm).takeIf { it.isNotBlank() }?.let { prefs.setLogo(pendingUrl, it) } }
                    }, onCancel = { addEntry = null })
                "bgurl" -> TextEntry("Background picture link", "https://…/picture.jpg", "https://",
                    onDone = { url ->
                        addEntry = null
                        if (url.length > 8) scope.launch {
                            showToast("Downloading picture…")
                            val ok = withContext(kotlinx.coroutines.Dispatchers.IO) { com.halotv.home.data.Wallpaper.importUrl(ctx, url) }
                            if (ok) prefs.saveBackground("custom:" + System.currentTimeMillis()) else showToast("Couldn't use that link — it must point straight to a picture")
                        }
                    }, onCancel = { addEntry = null })
            }

            if (playlistEntry) {
                TextEntry(
                    title = "Live TV playlist (M3U link)", hint = "https://example.com/playlist.m3u",
                    initial = prefs.playlistUrl.ifBlank { "https://" },
                    onDone = { prefs.updatePlaylist(if (it == "https://") "" else it); playlistEntry = false; showToast("Playlist saved") },
                    onCancel = { playlistEntry = false },
                )
            }

            if (ui.cityEntry) TextEntry("Weather city", "type any city, e.g. Santo Domingo", "",
                onDone = { q ->
                    ui.cityEntry = false
                    if (q.isNotBlank()) scope.launch {
                        showToast("Searching “${q.trim()}”…")
                        val r = com.halotv.home.data.Weather.search(q)
                        if (r.isEmpty()) showToast("Couldn't find “${q.trim()}” — check the spelling and the internet connection")
                        else { prefs.setWeatherPlace(r.first()); if (!prefs.weatherOn) prefs.toggleWeather(); showToast("Weather: ${r.first().label}") }
                    }
                }, onCancel = { ui.cityEntry = false })

            if (ui.homeSetup) HomeSetup(
                onSetUp = { ui.homeSetup = false; prefs.markHomeSetupSeen(); sys.openAccessibilitySettings() },
                onLater = { ui.homeSetup = false; prefs.markHomeSetupSeen() },
            )

            AnimatedVisibility(
                toast != null,
                enter = fadeIn() + slideInVertically { -it }, exit = fadeOut() + slideOutVertically { -it },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp),
            ) {
                Row(
                    Modifier.glassSurface(RoundedCornerShape(50), strong = true)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.CheckCircle, null, tint = colors.accent, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(toast ?: "", color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            launching?.let { (app, action) ->
                LaunchSplash(app, if (action is SearchAction.InApp) "Searching “${action.query}”" else app.category)
            }
        }
    }
}

@Composable
private fun animateHalo(t: HaloColors): HaloColors {
    val spec = tween<Color>(700)
    @Composable fun a(c: Color, l: String) = animateColorAsState(c, spec, label = l).value
    return t.copy(
        text = a(t.text, "text"), subText = a(t.subText, "sub"), faintText = a(t.faintText, "faint"),
        glass = a(t.glass, "glass"), glassStrong = a(t.glassStrong, "gs"), glassBorder = a(t.glassBorder, "gb"),
        chip = a(t.chip, "chip"), accent = a(t.accent, "acc"), accentSoft = a(t.accentSoft, "accs"),
        primaryBtn = a(t.primaryBtn, "pb"), primaryBtnText = a(t.primaryBtnText, "pbt"), base = a(t.base, "base"),
    )
}
