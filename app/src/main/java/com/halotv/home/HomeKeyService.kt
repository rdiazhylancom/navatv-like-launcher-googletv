package com.halotv.home

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.util.Log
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
            if (Profile.isKids(applicationContext)) return false   // kids profile: Google TV's Kids home keeps the Home button
            if (event.action == KeyEvent.ACTION_UP) goHome()
            return true
        }
        // OK on an avatar in Google TV's picker selects that profile: remember which one was focused.
        if ((event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER || event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) &&
            event.action == KeyEvent.ACTION_DOWN && System.currentTimeMillis() < chooserUntil) {
            lastOkAt = System.currentTimeMillis()
            runCatching {
                val d = describe(rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT))
                if (d != null && d.contains("select to", true) && d.contains(',')) {
                    lastClickAt = System.currentTimeMillis()
                    Log.d("HaloProfile", "OK on '" + d.substringBefore(',') + "'")
                    Profile.setActive(applicationContext, d.substringBefore(','), d.takeIf { Profile.looksKids(it) })
                } else Log.d("HaloProfile", "OK but focused desc=" + d)
            }
        }
        return false
    }

    private val handler = Handler(Looper.getMainLooper())
    private var pollUntil = 0L
    private var chooserUntil = 0L
    private var lastClickAt = 0L
    private var lastOkAt = 0L
    private var focusedName: String? = null
    private var focusedDesc: String? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in STOCK_LAUNCHERS) return
        val now = System.currentTimeMillis()
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val cls = event.className?.toString() ?: ""
                if (cls.contains("profile", true)) { chooserUntil = now + 60_000; scanChooser(); handler.postDelayed({ captureAvatars() }, 800); handler.postDelayed({ lastShot = 0; captureAvatars() }, 2_200) }
                else if (now > allowStockUntil) { applyPendingSwitch(); if (!Profile.isKids(applicationContext)) goHome() }   // any other stock screen (e.g. after Back from the picker) goes to Halo
                else watchStock()
            }
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                val d = describe(event.source)
                if (d != null && d.contains("select to log in", true)) { lastClickAt = now; Profile.setActive(applicationContext, d.substringBefore(','), d) }
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> if (now < chooserUntil) scanChooser()
            AccessibilityEvent.TYPE_VIEW_FOCUSED, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED -> if (now < chooserUntil) {
                val d = describe(event.source) ?: event.contentDescription?.toString()
                if (d != null && d.contains("select to", true) && d.contains(',')) { focusedName = d.substringBefore(',').trim(); focusedDesc = d }
            }
        }
    }

    /** Text a picker avatar exposes, looking a few levels up from the clicked node. */
    /** The picker closed right after OK: the avatar that had focus is the profile that was picked. */
    private fun applyPendingSwitch() {
        val n = focusedName ?: return
        if (System.currentTimeMillis() - lastOkAt < 3_000) { Log.d("HaloProfile", "switch via focus -> $n"); Profile.setActive(applicationContext, n, focusedDesc) }
        focusedName = null; focusedDesc = null
    }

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
        val d = hit.contentDescription.toString()
        Profile.setActive(applicationContext, d.substringBefore(','), d.takeIf { Profile.looksKids(it) })
    }

    private var lastShot = 0L

    /** Copies each profile's picture off Google TV's own picker (photos stay in app-private storage on this TV). */
    private fun captureAvatars() {
        if (android.os.Build.VERSION.SDK_INT < 30) return
        val now = System.currentTimeMillis()
        if (now - lastShot < 1_200) return
        lastShot = now
        val items = mutableListOf<Pair<String, android.graphics.Rect>>()
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 12) return
            val d = n.contentDescription?.toString()
            if (d != null && d.contains("select to", true) && d.contains(',')) {
                val r = android.graphics.Rect(); n.getBoundsInScreen(r)
                if (r.width() > 20 && r.height() > 20) items += d.substringBefore(',').trim() to r
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(rootInActiveWindow, 0)
        if (items.isEmpty()) return
        runCatching {
            takeScreenshot(android.view.Display.DEFAULT_DISPLAY, java.util.concurrent.Executors.newSingleThreadExecutor(), object : TakeScreenshotCallback {
                override fun onSuccess(r: ScreenshotResult) {
                    runCatching {
                        val hb = r.hardwareBuffer
                        val full = android.graphics.Bitmap.wrapHardwareBuffer(hb, r.colorSpace)?.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                        hb.close()
                        if (full != null) {
                            var saved = false
                            for ((name, b) in items) {
                                val side = minOf(b.width(), b.height()); val inset = (side * 0.06f).toInt()
                                val left = (b.centerX() - side / 2 + inset).coerceIn(0, full.width - 1)
                                val top = (if (b.height() > b.width()) b.top else b.centerY() - side / 2).plus(inset).coerceIn(0, full.height - 1)
                                val sz = (side - 2 * inset).coerceAtMost(minOf(full.width - left, full.height - top))
                                if (sz < 20) continue
                                val out = android.graphics.Bitmap.createBitmap(256, 256, android.graphics.Bitmap.Config.ARGB_8888)
                                val cv = android.graphics.Canvas(out)
                                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                                cv.drawCircle(128f, 128f, 128f, paint)
                                paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
                                cv.drawBitmap(full, android.graphics.Rect(left, top, left + sz, top + sz), android.graphics.Rect(0, 0, 256, 256), paint)
                                Profile.photoFile(applicationContext, name).outputStream().use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                                saved = true
                            }
                            if (saved) handler.post { Profile.onPhoto?.invoke() }
                        }
                    }
                }
                override fun onFailure(errorCode: Int) {}
            })
        }
    }

    private fun chooserShowing(root: AccessibilityNodeInfo?) =
        find(root, 0) { it.contentDescription?.contains("select to", true) == true || it.text?.contains("Choose an account", true) == true } != null

    private val poll = object : Runnable {
        override fun run() {
            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString()
            if (pkg == packageName) return
            val now = System.currentTimeMillis()
            if (Profile.isKids(applicationContext)) return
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
