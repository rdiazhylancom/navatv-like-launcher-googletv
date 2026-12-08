package com.halotv.home.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

class AppRepository(private val context: Context) {
    private val pm: PackageManager = context.packageManager
    private val _apps = MutableStateFlow<List<TvApp>>(emptyList())
    val apps: StateFlow<List<TvApp>> = _apps
    private val cache = HashMap<String, TvApp>()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            i?.data?.schemeSpecificPart?.let { cache.remove(it) }
            pendingRefresh?.invoke()
        }
    }
    var pendingRefresh: (() -> Unit)? = null

    fun register() {
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, f, Context.RECEIVER_EXPORTED)
        else context.registerReceiver(receiver, f)
    }

    fun unregister() = runCatching { context.unregisterReceiver(receiver) }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, Pair<ResolveInfo, Boolean>>()
        val tv = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0)
        tv.forEach { found[it.activityInfo.packageName] = it to true }
        val phone = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        phone.forEach { if (!found.containsKey(it.activityInfo.packageName)) found[it.activityInfo.packageName] = it to false }
        found.remove(context.packageName)

        val list = found.map { (pkg, pair) ->
            cache.getOrPut(pkg) { build(pkg, pair.first, pair.second) }
        }.sortedWith(compareBy<TvApp>({ it.rank }, { it.label.lowercase() }))
        _apps.value = list
    }

    private fun build(pkg: String, ri: ResolveInfo, leanback: Boolean): TvApp {
        val label = ri.loadLabel(pm).toString()
        val drawable = runCatching { ri.activityInfo.loadIcon(pm) }.getOrElse { pm.defaultActivityIcon }
        val bmp = renderIcon(drawable, 192)
        val palette = Palette.from(bmp).maximumColorCount(16).generate()
        val c = palette.vibrantSwatch?.rgb ?: palette.dominantSwatch?.rgb ?: 0xFF7A7DF0.toInt()
        val entry = Catalog.entry(pkg)
        val category = entry?.category ?: categoryOf(ri.activityInfo.applicationInfo)
        val intent = (if (leanback) pm.getLeanbackLaunchIntentForPackage(pkg) else null)
            ?: pm.getLaunchIntentForPackage(pkg)
            ?: Intent(Intent.ACTION_MAIN).setClassName(pkg, ri.activityInfo.name)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return TvApp(
            pkg = pkg,
            label = label,
            icon = bmp.asImageBitmap(),
            color = Color(c),
            category = category,
            description = entry?.description ?: defaultDescription(category),
            rank = entry?.rank ?: if (leanback) 50 else 70,
            launchIntent = intent,
        )
    }

    private fun categoryOf(ai: ApplicationInfo): String = when (ai.category) {
        ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> Catalog.VIDEO
        ApplicationInfo.CATEGORY_AUDIO -> Catalog.MUSIC
        ApplicationInfo.CATEGORY_GAME -> Catalog.GAMES
        ApplicationInfo.CATEGORY_PRODUCTIVITY, ApplicationInfo.CATEGORY_NEWS -> Catalog.TOOLS
        else -> if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0) Catalog.TOOLS else Catalog.OTHER
    }

    private fun defaultDescription(category: String) = when (category) {
        Catalog.VIDEO -> "Videos and channels on your TV."
        Catalog.MUSIC -> "Music and audio on your TV."
        Catalog.GAMES -> "Games for your TV."
        Catalog.TOOLS -> "Tools and settings for your TV."
        else -> "Installed on this TV."
    }

    companion object {
        /** Renders an icon full-bleed into a square bitmap (adaptive icons drop their mask so tiles look edge-to-edge). */
        fun renderIcon(d: Drawable, size: Int): Bitmap {
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            if (d is AdaptiveIconDrawable) {
                val inset = size / 4
                d.background?.apply { setBounds(-inset, -inset, size + inset, size + inset); draw(canvas) }
                d.foreground?.apply { setBounds(-inset, -inset, size + inset, size + inset); draw(canvas) }
            } else {
                d.setBounds(0, 0, size, size)
                d.draw(canvas)
            }
            return bmp
        }
    }
}
