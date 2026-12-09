package com.halotv.home.ui

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/**
 * A "web channel": the station's own official live page, shown full screen so its own player runs.
 * After load, the page's video player (iframe/video) is stretched over the whole screen.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebChannel(url: String, onExit: () -> Unit, onNext: () -> Unit, onPrev: () -> Unit) {
    val ctx = LocalContext.current
    val web = remember {
        WebView(ctx).apply {
            val webRef = this
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"
            webChromeClient = WebChromeClient()
            android.webkit.CookieManager.getInstance().apply { setAcceptCookie(true); setAcceptThirdPartyCookies(webRef, true) }
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, u: String?) {
                    view.evaluateJavascript(FOCUS_PLAYER_JS, null)
                    view.postDelayed({ view.evaluateJavascript(FOCUS_PLAYER_JS, null) }, 2500)
                }
            }
            isFocusable = true; isFocusableInTouchMode = true
        }
    }
    DisposableEffect(url) {
        web.loadUrl(url)
        web.requestFocus()
        onDispose { }
    }
    DisposableEffect(Unit) { onDispose { web.stopLoading(); web.loadUrl("about:blank"); web.destroy() } }
    AndroidView(
        factory = {
            web.setOnKeyListener { v, code, e ->
                if (e.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener code == KeyEvent.KEYCODE_BACK
                when (code) {
                    KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> { onExit(); true }
                    KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_DPAD_UP -> { onNext(); true }
                    KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_DPAD_DOWN -> { onPrev(); true }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { tapCenter(v as WebView); true }
                    else -> false
                }
            }
            web
        },
        modifier = Modifier.fillMaxSize(),
    )
}

/** Tapping the middle of the screen starts/unmutes the station's player. */
private fun tapCenter(v: WebView) {
    val t = SystemClock.uptimeMillis(); val x = v.width / 2f; val y = v.height / 2f
    v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
    v.dispatchTouchEvent(MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, x, y, 0))
}

private const val FOCUS_PLAYER_JS = """
(function(){
  var el = document.querySelector('iframe[src*="dailymotion"],iframe[src*="dmcdn"],iframe[src*="youtube"],video,iframe[src*="player"],iframe[allowfullscreen]');
  if(!el) return;
  var s = document.createElement('style');
  s.textContent = 'html,body{overflow:hidden!important;background:#000!important}';
  document.head.appendChild(s);
  el.style.cssText = 'position:fixed!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;z-index:2147483647!important;background:#000!important;border:0!important;max-width:none!important;max-height:none!important';
  if (el.tagName === 'VIDEO') { el.muted = false; el.play && el.play(); }
})();
"""
