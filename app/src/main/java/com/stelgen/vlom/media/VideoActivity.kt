package com.stelgen.vlom.media

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.Toast
import com.stelgen.vlom.R

/**
 * TASK-07: лёгкая заставка видеоплеера (B3).
 * Прямой медиафайл / HLS .m3u8 / DASH .mpd -> системный проигрыватель через
 * ACTION_VIEW (MimeTypeMap). Если нет обработчика — WebView с видеоэлементом.
 * media3/ExoPlayer — только TODO-хук (зависимость не добавлена, согласовать с лидом).
 */
class VideoActivity : Activity() {

    private var webView: WebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra(EXTRA_URL) ?: run {
            Toast.makeText(this, getString(R.string.video_no_url), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        when (VideoRouter.route(url)) {
            VideoRouter.Route.DIRECT, VideoRouter.Route.HLS, VideoRouter.Route.DASH -> {
                if (!openSystemPlayer(url)) {
                    openWebView(url)
                }
            }
            VideoRouter.Route.WEB -> openWebView(url)
        }
    }

    override fun onDestroy() {
        webView?.destroy()
        super.onDestroy()
    }

    /** Системный проигрыватель через ACTION_VIEW + MimeTypeMap. */
    private fun openSystemPlayer(url: String): Boolean {
        val mime = VideoRouter.mimeType(url)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(url), mime)
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            startActivity(intent)
            true
        } catch (_: android.content.ActivityNotFoundException) {
            false
        }
    }

    /** WebView с видеоэлементом (фоллбек, также для WEB-роута). */
    private fun openWebView(url: String) {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val wv = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webViewClient = WebViewClient()
            loadUrl(url)
        }
        webView = wv
        root.addView(
            wv,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        )
        setContentView(root)
    }

    companion object {
        const val EXTRA_URL = "video_url"
    }
}
