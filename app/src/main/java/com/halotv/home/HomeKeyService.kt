package com.halotv.home

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.os.Handler
import android.os.Looper
import com.halotv.home.data.Profile

/**
 * Optional helper for Google TV, where the stock launcher keeps the Home button.
 * When enabled in Accessibility settings it sends Home presses (and the stock home screen
 * appearing on its own, e.g. after waking) to Halo TV instead.
 */
class HomeKeyService : AccessibilityService() {

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_HOME) {
            if (event.action == KeyEvent.ACTION_UP) goHome()
            return true
        }
        return false
    }

    private val handler = Handler(Looper.getMainLooper())
    private var pollUntil = 0L
    private var chooserUntil = 0L
    private var lastClickAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in STOCK_LAUNCHERS) return
        val now = System.currentTimeMillis()
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val cls = event.className?.toString() ?: ""
                if (cls.contains("profile", true)) { chooserUntil = now + 60_000; scanChooser() }
                else if (now > allowStockUntil) goHome()   // any other stock screen (e.g. after Back from the picker) goes to Halo
                else watchStock()
            }
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                val d = describe(event.source)
                if (d != null && d.contains("select to log in", true)) { lastClickAt = now; Profile.setActive(applicationContext, d.substringBefore(',')) }
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> if (now < chooserUntil) scanChooser()
        }
    }

    /** Text a picker avatar exposes, looking a few levels up from the clicked node. */
    private fun describe(n: AccessibilityNodeInfo?): String? {
        var cur = n; var depth = 0
        while (cur != null && depth < 4) {
            val d = cur.contentDescription?.toString()
            if (!d.isNullOrBlank()) return d
            cur = cur.parent; depth++
        }
        return null
    }

    private fun find(n: AccessibilityNodeInfo?, depth: Int, test: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (n == null || depth > 12) return null
        if (test(n)) return n
        for (i in 0 until n.childCount) find(n.getChild(i), depth + 1, test)?.let { return it }
        return null
    }

    /** Reads which profile Google TV's picker says is current. */
    private fun scanChooser() {
        if (System.currentTimeMillis() - lastClickAt < 4_000) return
        val hit = find(rootInActiveWindow, 0) { it.contentDescription?.contains("continue with current account", true) == true } ?: return
        Profile.setActive(applicationContext, hit.contentDescription.toString().substringBefore(','))
    }

    private fun chooserShowing(root: AccessibilityNodeInfo?) =
        find(root, 0) { it.contentDescription?.contains("select to", true) == true || it.text?.contains("Choose an account", true) == true } != null

    private val poll = object : Runnable {
        override fun run() {
            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString()
            if (pkg == packageName) return
            val now = System.currentTimeMillis()
            if (pkg in STOCK_LAUNCHERS && now > allowStockUntil && !chooserShowing(root)) { goHome(); return }
            if (now < pollUntil) handler.postDelayed(this, 700)
        }
    }

    /** After the profile picker (or any stock screen we allowed), make sure we end up back on Halo. */
    fun watchStock() {
        pollUntil = System.currentTimeMillis() + 30_000
        handler.removeCallbacks(poll); handler.postDelayed(poll, 700)
    }

    override fun onInterrupt() {}

    private fun goHome() {
        allowStockUntil = 0
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_FROM_HOME_KEY, true)
        )
    }

    companion object {
        /** Re-enables this service if Android switched it off (e.g. after an app update), when allowed. */
        fun ensureEnabled(ctx: android.content.Context) {
            if (ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") != android.content.pm.PackageManager.PERMISSION_GRANTED) return
            runCatching {
                val cr = ctx.contentResolver
                val me = android.content.ComponentName(ctx, HomeKeyService::class.java).flattenToString()
                val cur = android.provider.Settings.Secure.getString(cr, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                val list = cur.split(':').filter { it.isNotBlank() }
                if (list.none { it.equals(me, true) }) {
                    android.provider.Settings.Secure.putString(cr, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, (list + me).joinToString(":"))
                }
                if (android.provider.Settings.Secure.getInt(cr, android.provider.Settings.Secure.ACCESSIBILITY_ENABLED, 0) != 1) {
                    android.provider.Settings.Secure.putInt(cr, android.provider.Settings.Secure.ACCESSIBILITY_ENABLED, 1)
                }
            }
        }

        @Volatile var instance: HomeKeyService? = null
        @Volatile var allowStockUntil: Long = 0
        val STOCK_LAUNCHERS = setOf(
            "com.google.android.apps.tv.launcherx",
            "com.google.android.tvlauncher",
            "com.google.android.leanbacklauncher",
        )
    }
}
