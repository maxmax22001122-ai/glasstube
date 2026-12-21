package com.glasstube.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.json.JSONObject

class MainActivity : Activity() {

    private lateinit var web: WebView
    private lateinit var root: FrameLayout
    private var customView: View? = null
    private var customCallback: WebChromeClient.CustomViewCallback? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this)
        web = WebView(this)
        root.addView(web, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            // Обычный Chrome-юзерагент, чтобы вход в Google не отклонялся как "WebView"
            userAgentString = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, true)
        }

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                val uri = r.url
                if (uri.scheme != "http" && uri.scheme != "https") return true
                if (isAllowedHost(uri.host)) return false
                try { startActivity(Intent(Intent.ACTION_VIEW, uri)) } catch (_: Exception) {}
                return true
            }

            override fun onPageStarted(v: WebView, url: String?, f: Bitmap?) = inject(v, url)
            override fun onPageFinished(v: WebView, url: String?) = inject(v, url)
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View, cb: CustomViewCallback) {
                if (customView != null) { cb.onCustomViewHidden(); return }
                customView = view
                customCallback = cb
                root.addView(view, FrameLayout.LayoutParams(-1, -1))
                web.visibility = View.GONE
                bars(false)
            }

            override fun onHideCustomView() {
                customView?.let { root.removeView(it) }
                customView = null
                customCallback?.onCustomViewHidden()
                customCallback = null
                web.visibility = View.VISIBLE
                bars(true)
            }
        }

        web.loadUrl(intent?.data?.toString() ?: START_URL)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        intent?.data?.let { web.loadUrl(it.toString()) }
    }

    private fun bars(show: Boolean) {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        WindowCompat.setDecorFitsSystemWindows(window, show)
        if (show) c.show(WindowInsetsCompat.Type.systemBars()) else {
            c.hide(WindowInsetsCompat.Type.systemBars())
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun isAllowedHost(host: String?): Boolean {
        val h = host ?: return false
        return ALLOWED.any { h == it || h.endsWith(".$it") }
    }

    private fun inject(v: WebView, url: String?) {
        val host = Uri.parse(url ?: return).host
        if (host == null || !(host == "youtube.com" || host.endsWith(".youtube.com"))) return
        // Звук продолжает играть при сворачивании: страница думает, что она всегда на экране
        v.evaluateJavascript(VISIBILITY_JS, null)
        val js = "(function(){var s=document.getElementById('gt-style');" +
            "if(!s){s=document.createElement('style');s.id='gt-style';" +
            "(document.head||document.documentElement).appendChild(s);}" +
            "s.textContent=" + JSONObject.quote(GLASS_CSS) + ";})();"
        v.evaluateJavascript(js, null)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            customView != null -> web.webChromeClient?.onHideCustomView()
            web.canGoBack() -> web.goBack()
            else -> super.onBackPressed()
        }
    }

    // Намеренно НЕ вызываем web.onPause(), чтобы звук играл в фоне
    override fun onResume() {
        super.onResume()
        web.onResume()
    }

    companion object {
        const val START_URL = "https://m.youtube.com"

        val ALLOWED = listOf(
            "youtube.com", "youtu.be", "google.com", "gstatic.com", "googleusercontent.com",
            "ggpht.com", "googlevideo.com", "youtube-nocookie.com", "ytimg.com"
        )

        const val VISIBILITY_JS = "(function(){try{" +
            "Object.defineProperty(document,'hidden',{configurable:true,get:function(){return false}});" +
            "Object.defineProperty(document,'visibilityState',{configurable:true,get:function(){return 'visible'}});" +
            "document.addEventListener('visibilitychange',function(e){e.stopImmediatePropagation()},true);" +
            "}catch(e){}})();"

        val GLASS_CSS = """
:root{--gt-glass:rgba(20,20,26,.55);--gt-line:rgba(255,255,255,.08)}
html,body{background:#0b0b0f!important}
ytm-mobile-topbar-renderer{
  background:var(--gt-glass)!important;
  -webkit-backdrop-filter:blur(24px) saturate(160%);backdrop-filter:blur(24px) saturate(160%);
  border-bottom:1px solid var(--gt-line)!important}
ytm-pivot-bar-renderer{
  background:var(--gt-glass)!important;
  -webkit-backdrop-filter:blur(24px) saturate(160%);backdrop-filter:blur(24px) saturate(160%);
  border-top:1px solid var(--gt-line)!important;border-radius:22px 22px 0 0}
ytm-pivot-bar-item-renderer .pivot-bar-item-title{display:none!important}
ytm-pivot-bar-item-renderer:nth-of-type(3),ytm-pivot-bar-item-renderer:nth-of-type(4){display:none!important}
ytm-chip-cloud-renderer{
  background:var(--gt-glass)!important;
  -webkit-backdrop-filter:blur(20px);backdrop-filter:blur(20px)}
ytm-promoted-sparkles-web-renderer,ytm-promoted-video-renderer,ytm-statement-banner-renderer,
ytm-mealbar-promo-renderer,ytm-companion-ad-renderer,ad-slot-renderer{display:none!important}
ytm-media-item .media-item-thumbnail-container,ytm-rich-item-renderer ytm-thumbnail-cover,
.video-thumbnail-container-large,.video-thumbnail-container-compact{
  border-radius:16px!important;overflow:hidden}
"""
    }
}
