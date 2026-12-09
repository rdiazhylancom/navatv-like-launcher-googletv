package com.halotv.home

import android.app.SearchManager
import android.content.ComponentName
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.ComposeView
import com.halotv.home.home.HomeView
import com.halotv.home.ui.HaloUi
import com.halotv.home.ui.Screen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.halotv.home.data.AppRepository
import com.halotv.home.data.Prefs
import com.halotv.home.data.TvApp
import com.halotv.home.ui.HaloApp
import com.halotv.home.ui.NetState
import com.halotv.home.ui.SearchAction
import com.halotv.home.ui.SystemActions
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity(), SystemActions {
    private lateinit var repo: AppRepository
    private lateinit var prefs: Prefs
    private val homeSignal = mutableIntStateOf(0)
    private val resumeSignal = mutableIntStateOf(0)
    private val playlistOverride = mutableStateOf<String?>(null)

    override val version: String get() = BuildConfig.VERSION_NAME

    private val pickImage = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            ui.showToast("Setting your background…")
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.halotv.home.data.Wallpaper.importCustom(applicationContext, uri) }
            if (ok) prefs.saveBackground("custom:" + System.currentTimeMillis()) else ui.showToast("Couldn't use that picture")
        }
    }

    private val askGallery = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) ui.screen = Screen.GALLERY else ui.showToast("Allow access to pictures to browse them — or use “From a web link”")
    }

    override fun pickBackground() {
        // Google TV has no file-picker app (it only shows a system "no app" toast), so always use Halo's own picture browser.
        run {
            val perm = if (android.os.Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_IMAGES else android.Manifest.permission.READ_EXTERNAL_STORAGE
            if (checkSelfPermission(perm) == android.content.pm.PackageManager.PERMISSION_GRANTED) ui.screen = Screen.GALLERY
            else askGallery.launch(perm)
        }
    }

    override fun importBackground(uri: android.net.Uri) {
        lifecycleScope.launch {
            ui.showToast("Setting your background…")
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.halotv.home.data.Wallpaper.importCustom(applicationContext, uri) }
            if (ok) prefs.saveBackground("custom:" + System.currentTimeMillis()) else ui.showToast("Couldn't use that picture")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (kidsHandOff(intent)) { finish(); return }
        repo = AppRepository(applicationContext)
        prefs = Prefs(applicationContext)
        repo.pendingRefresh = { lifecycleScope.launch { repo.refresh() } }
        repo.register()
        lifecycleScope.launch { repo.refresh() }
        readExtras(intent)
        homeView = HomeView(this, ui, homeCallbacks)
        composeView = ComposeView(this).apply {
            setContent { HaloApp(repo, prefs, this@MainActivity, homeSignal.intValue, resumeSignal.intValue, playlistOverride.value, ui) }
        }
        val root = FrameLayout(this).apply { clipChildren = false }
        root.addView(homeView, FrameLayout.LayoutParams(-1, -1))
        root.addView(composeView, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        bindHome()
        // The wallpaper covers the whole screen; skip the window background fill (less overdraw).
        window.setBackgroundDrawable(null)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (kidsHandOff(intent)) { moveTaskToBack(true); return }
        readExtras(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME) || intent.getBooleanExtra(EXTRA_FROM_HOME_KEY, false) || intent.action == Intent.ACTION_MAIN) {
            homeSignal.intValue++
            ui.closeAll()
            homeView.post { homeView.focusFirst() }
        }
    }

    /** On a Google kids profile, Home belongs to Google TV's own Kids screen: pass the Home intent on to it. */
    private fun kidsHandOff(i: Intent?): Boolean {
        if (i == null || !i.hasCategory(Intent.CATEGORY_HOME) || !com.halotv.home.data.Profile.isKids(this)) return false
        for (pkg in HomeKeyService.STOCK_LAUNCHERS) {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { startActivity(home) }.isSuccess) return true
        }
        return false
    }

    override fun onResume() {
        super.onResume()
        HomeKeyService.ensureEnabled(this)
        resumeSignal.intValue++
        lifecycleScope.launch { repo.refresh() }
    }

    private lateinit var homeView: HomeView
    private lateinit var composeView: ComposeView
    private val ui = HaloUi()

    private val homeCallbacks = object : HomeView.Callbacks {
        override fun openSearch() = ui.openSearch()
        override fun openSettings() { ui.settingsOpen = true }
        override fun openPlayStore() = this@MainActivity.openPlayStore()
        override fun openEditHome() { ui.screen = Screen.STORE }
        override fun launch(app: TvApp) = ui.launch(app)
        override fun toggleFavorite(app: TvApp) {
            prefs.toggleFavorite(app.pkg)
            ui.showToast(if (app.pkg in prefs.favorites) "“${app.label}” added to favorites" else "“${app.label}” removed from favorites")
        }
        override fun openWeather() { ui.cityEntry = true }
        override fun isFavorite(app: TvApp) = app.pkg in prefs.favorites
        override fun openChannel(index: Int) { ui.liveStart = index; ui.screen = Screen.LIVE }
        override fun addPlaylist() { ui.screen = Screen.ADD_CHANNELS }
        override fun saveChannelOrder(urls: List<String>, quiet: Boolean) { prefs.saveChannelOrder(urls); if (!quiet) ui.showToast("Channel order saved") }
        override fun profileName(): String = com.halotv.home.data.Profile.activeName(this@MainActivity)

        override fun openProfiles() {
            // Google TV's own profile picker. Allow the stock launcher to show for a moment (the Home helper would otherwise bounce it).
            HomeKeyService.allowStockUntil = System.currentTimeMillis() + 4_000
            HomeKeyService.instance?.watchStock()
            val chooser = "com.google.android.apps.tv.launcherx"
            val tries = listOf(
                Intent().setClassName(chooser, "$chooser.profile.chooser.ProfileChooserActivity"),
                Intent("com.google.android.gms.account.ProfilePickerDelegation").setPackage(chooser),
                Intent("com.google.android.gms.account.ProfilePickerDelegation"),
                Intent(Settings.ACTION_SYNC_SETTINGS),
            )
            if (tries.none { safeStart(it, quiet = true) }) ui.showToast("Couldn't open the profile switcher")
        }

        override fun saveOrder(pkgs: List<String>) { prefs.setHome(pkgs); ui.showToast("App order saved") }
        override fun hideChannel(ch: com.halotv.home.data.Channel) { if (prefs.myChannels.any { it.url == ch.url }) prefs.removeMyChannel(ch.url) else prefs.hideChannel(ch.url); ui.showToast("Removed “${ch.name}” · hold OK on “Add channels” to bring them back") }
        override fun restoreChannels() {
            if (prefs.hiddenChannels.isEmpty()) ui.showToast("No removed channels to bring back")
            else { prefs.restoreChannels(); ui.showToast("Removed channels restored") }
        }
        override fun region() = prefs.region
        override fun clock24() = prefs.clock24
    }

    /** Feeds the view-based home screen and hands focus between it and the Compose overlays. */
    private fun bindHome() {
        com.halotv.home.data.Profile.onPhoto = { runOnUiThread { homeView.refreshTexts() } }
        com.halotv.home.data.Profile.onChanged = {
            runOnUiThread { prefs.reload(); homeView.refreshTexts(); ui.showToast("Profile: " + com.halotv.home.data.Profile.activeName(this)) }
        }
        lifecycleScope.launch { snapshotFlow { ui.homeApps }.collect { homeView.setApps(it) } }
        lifecycleScope.launch { snapshotFlow { ui.channels to ui.playlistIsDemo }.collect { (ch, demo) -> homeView.setChannels(ch, demo) } }
        lifecycleScope.launch { snapshotFlow { ui.dark to ui.background }.distinctUntilChanged().collect { (d, _) -> homeView.applyTheme(d) } }
        lifecycleScope.launch { snapshotFlow { prefs.region to prefs.clock24 }.collect { homeView.refreshTexts() } }
        lifecycleScope.launch { snapshotFlow { Triple(prefs.weatherOn, prefs.weatherName, ui.weather) }.collect { (on, n, w) -> homeView.setWeather(on, n, w) } }
        // Keep the Compose layer out of measure/draw while nothing is on it (after exit animations finish).
        lifecycleScope.launch {
            snapshotFlow { ui.overlayActive || ui.toast != null }.distinctUntilChanged().collectLatest { busy ->
                if (busy) composeView.visibility = View.VISIBLE
                else { delay(450); composeView.visibility = View.GONE }
            }
        }
        lifecycleScope.launch {
            snapshotFlow { ui.overlayActive to (ui.screen == Screen.HOME) }.collect { (active, onHome) ->
                homeView.visibility = if (onHome) View.VISIBLE else View.INVISIBLE
                if (active) {
                    homeView.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    composeView.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                    composeView.isFocusable = true
                    composeView.requestFocus()
                } else {
                    composeView.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    composeView.clearFocus()
                    homeView.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                    homeView.post { homeView.restoreFocus() }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && ui.screen != Screen.LIVE) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_SETTINGS -> { ui.settingsOpen = !ui.settingsOpen; return true }
                KeyEvent.KEYCODE_SEARCH -> { ui.openSearch(); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() { if (::repo.isInitialized) repo.unregister(); super.onDestroy() }

    private fun readExtras(i: Intent?) {
        com.halotv.home.ui.PerfFlags.read(i)
        i?.getStringExtra("playlist")?.let { playlistOverride.value = it }
    }

    // ---- SystemActions ----
    override fun launch(app: TvApp) {
        if (app.pkg in HomeKeyService.STOCK_LAUNCHERS) HomeKeyService.allowStockUntil = System.currentTimeMillis() + 10 * 60_000
        safeStart(app.launchIntent)
    }

    override fun search(action: SearchAction) {
        when (action) {
            is SearchAction.InApp -> {
                val q = action.query
                val tries = listOf(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q))).setPackage(action.app.pkg),
                    Intent(Intent.ACTION_SEARCH).setPackage(action.app.pkg).putExtra(SearchManager.QUERY, q),
                    action.app.launchIntent,
                )
                tries.firstOrNull { safeStart(it, quiet = true) } ?: toast("Couldn't open ${action.app.label}")
            }
            is SearchAction.Web -> {
                val ok = safeStart(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, action.query), quiet = true) ||
                    safeStart(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(action.query))), quiet = true)
                if (!ok) toast("No browser is installed")
            }
            is SearchAction.Play -> {
                safeStart(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(action.query) + "&c=apps")))
            }
            is SearchAction.OpenApp -> launch(action.app)
        }
    }

    override fun openSettings(action: String) {
        if (!safeStart(Intent(action), quiet = true)) safeStart(Intent(Settings.ACTION_SETTINGS))
    }

    override fun netState(): NetState {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return NetState.OFFLINE
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return NetState.OFFLINE
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetState.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetState.WIFI
            else -> NetState.OFFLINE
        }
    }

    override fun volume(): Pair<Int, Int> {
        val am = getSystemService(AudioManager::class.java)
        return am.getStreamVolume(AudioManager.STREAM_MUSIC) to am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    }

    override fun setVolume(v: Int) {
        runCatching { getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_MUSIC, v, AudioManager.FLAG_SHOW_UI) }
    }

    override fun power() {
        val svc = HomeKeyService.instance
        if (svc == null || !svc.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)) {
            ui.showToast("Hold the remote's power button to turn off")
        }
    }

    override fun homeButtonEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = ComponentName(this, HomeKeyService::class.java).flattenToString()
        return enabled.split(':').any { it.equals(me, true) || it.equals(ComponentName(this, HomeKeyService::class.java).flattenToShortString(), true) }
    }

    override fun openPlayStore() {
        val pm = packageManager
        val i = pm.getLeanbackLaunchIntentForPackage("com.android.vending") ?: pm.getLaunchIntentForPackage("com.android.vending")
        if (i == null || !safeStart(i, quiet = true)) safeStart(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=apps&c=apps")))
    }

    override fun openAccessibilitySettings() {
        // With WRITE_SECURE_SETTINGS we can switch the helper on ourselves; only fall back to the system page without it.
        HomeKeyService.ensureEnabled(this)
        if (homeButtonEnabled()) ui.showToast("Home button helper is on") else openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    override fun languageName(): String = Locale.getDefault().getDisplayLanguage(Locale.getDefault()).replaceFirstChar { it.uppercase() }

    private fun safeStart(i: Intent, quiet: Boolean = false): Boolean = try {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); true
    } catch (e: Exception) {
        if (!quiet) toast("Couldn't open that"); false
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    companion object { const val EXTRA_FROM_HOME_KEY = "fromHomeKey" }
}
