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
import androidx.compose.runtime.rememberUpdatedState
import android.widget.FrameLayout
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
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
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    val host = request.url.host ?: return null
                    return if (AD_HOSTS.any { host == it || host.endsWith(".$it") }) WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0))) else null
                }
                override fun onPageFinished(view: WebView, u: String?) {
                    for (d in longArrayOf(0, 1500, 3500, 6000, 10000, 15000)) view.postDelayed({ view.evaluateJavascript(FOCUS_PLAYER_JS, null) }, d)
                    // Press play once the player fills the screen (same as the viewer pressing OK).
                    view.postDelayed({ view.evaluateJavascript("!!document.querySelector('.halo-player')") { if (it == "true") tapCenter(view) } }, 6500)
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
    val exit = rememberUpdatedState(onExit); val next = rememberUpdatedState(onNext); val prev = rememberUpdatedState(onPrev)
    AndroidView(
        factory = { c ->
            // Container sees every key before the page does, so Back/Up/Down always work.
            object : FrameLayout(c) {
                override fun dispatchKeyEvent(e: KeyEvent): Boolean {
                    val code = e.keyCode
                    val mine = code in setOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_DPAD_UP,
                        KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                    if (!mine) return super.dispatchKeyEvent(e)
                    if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) when (code) {
                        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> exit.value()
                        KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_DPAD_UP -> next.value()
                        KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_DPAD_DOWN -> prev.value()
                        else -> tapCenter(web)
                    }
                    return true
                }
            }.apply {
                (web.parent as? ViewGroup)?.removeView(web)
                addView(web)
                isFocusable = true; descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            }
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

private val AD_HOSTS = listOf(
    "doubleclick.net", "googlesyndication.com", "googleadservices.com", "google-analytics.com", "googletagmanager.com", "googletagservices.com",
    "adservice.google.com", "adnxs.com", "criteo.com", "criteo.net", "taboola.com", "outbrain.com", "amazon-adsystem.com", "pubmatic.com",
    "rubiconproject.com", "openx.net", "smartadserver.com", "teads.tv", "advertising.com", "adform.net", "casalemedia.com", "moatads.com",
    "scorecardresearch.com", "quantserve.com", "facebook.net", "onesignal.com", "popads.net", "propellerads.com", "mgid.com", "revcontent.com",
    "sharethrough.com", "yieldmo.com", "3lift.com", "media.net", "adsafeprotected.com", "imasdk.googleapis.com", "vidoomy.com", "seedtag.com",
)

private const val FOCUS_PLAYER_JS = """
(function(){
  var el = document.querySelector('iframe[src*="dailymotion"],iframe[src*="dmcdn"],iframe[src*="youtube"],video,iframe[src*="player"],iframe[allowfullscreen]');
  if(!el) return;
  if(!document.getElementById('halo-style')){
    var s = document.createElement('style'); s.id='halo-style';
    s.textContent = 'html,body{overflow:hidden!important;background:#000!important} body *{visibility:hidden!important} .halo-player,.halo-player *{visibility:visible!important}';
    document.head.appendChild(s);
  }
  el.classList.add('halo-player');
  if (el.parentNode !== document.body) { document.body.appendChild(el); }
  for (var p = el.parentElement; p; p = p.parentElement) { p.style.transform = 'none'; p.style.filter = 'none'; p.style.contain = 'none'; }
  el.style.cssText = 'position:fixed!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;z-index:2147483647!important;background:#000!important;border:0!important;max-width:none!important;max-height:none!important';
  if (el.tagName === 'VIDEO') { el.muted = false; el.play && el.play(); }
})();
"""
