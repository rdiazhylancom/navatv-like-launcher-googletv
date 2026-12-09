package com.halotv.home

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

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

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString() ?: ""
        // The profile picker is part of the stock launcher; let it show, but bounce any other stock screen (e.g. after pressing Back from it).
        if (pkg in STOCK_LAUNCHERS && !cls.contains("profile", true) && System.currentTimeMillis() > allowStockUntil) goHome()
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
