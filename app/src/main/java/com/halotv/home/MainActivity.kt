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
import androidx.activity.compose.setContent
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = AppRepository(applicationContext)
        prefs = Prefs(applicationContext)
        repo.pendingRefresh = { lifecycleScope.launch { repo.refresh() } }
        repo.register()
        lifecycleScope.launch { repo.refresh() }
        readExtras(intent)
        setContent {
            HaloApp(repo, prefs, this, homeSignal.intValue, resumeSignal.intValue, playlistOverride.value)
        }
        // The wallpaper covers the whole screen; skip the window background fill (less overdraw).
        window.setBackgroundDrawable(null)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readExtras(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME) || intent.getBooleanExtra(EXTRA_FROM_HOME_KEY, false) || intent.action == Intent.ACTION_MAIN) {
            homeSignal.intValue++
        }
    }

    override fun onResume() {
        super.onResume()
        HomeKeyService.ensureEnabled(this)
        resumeSignal.intValue++
        lifecycleScope.launch { repo.refresh() }
    }

    override fun onDestroy() { repo.unregister(); super.onDestroy() }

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
            openSettings(Settings.ACTION_SETTINGS)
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

    override fun openAccessibilitySettings() = openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    override fun languageName(): String = Locale.getDefault().getDisplayLanguage(Locale.getDefault()).replaceFirstChar { it.uppercase() }

    private fun safeStart(i: Intent, quiet: Boolean = false): Boolean = try {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); true
    } catch (e: Exception) {
        if (!quiet) toast("Couldn't open that"); false
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    companion object { const val EXTRA_FROM_HOME_KEY = "fromHomeKey" }
}
