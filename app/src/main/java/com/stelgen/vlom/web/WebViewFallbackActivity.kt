package com.stelgen.vlom.web

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * TASK-05: встроенный WebView-фоллбек (полноэкранно, без JS-рисков по умолчанию).
 */
class WebViewFallbackActivity : Activity() {

    companion object {
        const val EXTRA_URL = "webview_fallback_url"
    }

    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra(EXTRA_URL) ?: "about:blank"

        webView = WebView(this).apply {
            settings.javaScriptEnabled = false
            settings.domStorageEnabled = true
            webViewClient = WebViewClient()
        }
        webView.loadUrl(url)
        setContentView(webView, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}
