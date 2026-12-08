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
import java.util.Calendar

enum class Screen { HOME, STORE, LIVE }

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
) {
    val apps by repo.apps.collectAsState()
    var screen by remember { mutableStateOf(Screen.HOME) }
    var searchOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var playlistEntry by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var launching by remember { mutableStateOf<Pair<TvApp, SearchAction?>?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var toastId by remember { mutableIntStateOf(0) }
    var hero by remember { mutableStateOf<TvApp?>(null) }
    var liveStart by remember { mutableIntStateOf(0) }
    var volume by remember { mutableStateOf(sys.volume()) }
    val firstTile = remember { FocusRequester() }

    fun showToast(msg: String) { toast = msg; toastId++ }

    LaunchedEffect(playlistOverride) { if (!playlistOverride.isNullOrBlank()) prefs.updatePlaylist(playlistOverride) }

    // Home row: saved order, or a sensible default of streaming apps.
    val homeApps: List<TvApp> = remember(apps, prefs.homeApps, prefs.favorites) {
        val byPkg = apps.associateBy { it.pkg }
        val base = prefs.homeApps?.mapNotNull { byPkg[it] } ?: run {
            val media = apps.filter { it.category in setOf(Catalog.MOVIES, Catalog.VIDEO, Catalog.LIVE, Catalog.ANIME, Catalog.SPORTS, Catalog.MUSIC) }
            (if (media.size >= 4) media else apps).take(14)
        }
        base.sortedBy { if (it.pkg in prefs.favorites) 0 else 1 }
    }
    val onHome = remember(homeApps) { homeApps.map { it.pkg }.toSet() }

    val channels: List<Channel> by produceState(Playlist.demo, prefs.playlistUrl) { value = Playlist.load(prefs.playlistUrl) }
    val net by produceState(sys.netState()) { while (true) { value = sys.netState(); delay(5000) } }
    val hour by produceState(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        while (true) { value = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); delay(60_000) }
    }
    val dark = when (prefs.themeMode) { ThemeMode.AUTO -> hour !in 7..18; ThemeMode.LIGHT -> false; ThemeMode.DARK -> true }
    val colors = animateHalo(if (dark) DarkHalo else LightHalo)

    // Home key: close everything and return focus to the first app.
    LaunchedEffect(homeSignal) {
        if (homeSignal == 0) return@LaunchedEffect
        searchOpen = false; settingsOpen = false; playlistEntry = false; launching = null; screen = Screen.HOME
        delay(80); runCatching { firstTile.requestFocus() }
    }
    LaunchedEffect(resumeSignal) {
        launching = null; volume = sys.volume()
        if (!sys.homeButtonEnabled()) { delay(1500); showToast("Home button helper is off · Settings → Home button to turn it on") }
    }
    LaunchedEffect(homeApps.isNotEmpty(), screen) {
        if (homeApps.isNotEmpty() && screen == Screen.HOME && !searchOpen && !settingsOpen) { delay(60); runCatching { firstTile.requestFocus() } }
    }
    LaunchedEffect(launching) {
        val l = launching ?: return@LaunchedEffect
        delay(650)
        if (l.second == null) sys.launch(l.first) else sys.search(l.second!!)
        delay(4000); launching = null
    }
    LaunchedEffect(toastId) { if (toast != null) { delay(2200); toast = null } }

    BackHandler {
        when {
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
                if (PerfFlags.wallpaper) HaloBackground(dark = colors.dark)
                else Box(Modifier.fillMaxSize().background(colors.base))
                Crossfade(screen, animationSpec = tween(220), label = "screen") { s ->
                    when (s) {
                        Screen.HOME -> HomeScreen(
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
                    onPlaylist = { settingsOpen = false; playlistEntry = true },
                    onSound = { sys.openSettings(android.provider.Settings.ACTION_SOUND_SETTINGS) },
                    onAbout = { showToast("Halo TV ${sys.version} · ${apps.size} apps") },
                    onPower = { sys.power() },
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

            if (playlistEntry) {
                TextEntry(
                    title = "Live TV playlist (M3U link)", hint = "https://example.com/playlist.m3u",
                    initial = prefs.playlistUrl.ifBlank { "https://" },
                    onDone = { prefs.updatePlaylist(if (it == "https://") "" else it); playlistEntry = false; showToast("Playlist saved") },
                    onCancel = { playlistEntry = false },
                )
            }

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
