package com.stelgen.vlom.web

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * TASK-05: WebView-фоллбек для живого потока Frigate.
 * Пытается открыть URL системным интентом; если нет обработчика — открывает
 * встроенный WebView (WebViewFallbackActivity).
 */
object WebViewFallback {

    fun open(context: Context, url: String) {
        val u = Uri.parse(url)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setData(u)
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        if (u.scheme == "http" || u.scheme == "https") {
            // пробуем системный браузер/проигрыватель
            try {
                context.startActivity(intent)
                return
            } catch (_: android.content.ActivityNotFoundException) {
                // фоллбек ниже
            }
        }
        // встроенный WebView
        context.startActivity(Intent(context, WebViewFallbackActivity::class.java).apply {
            putExtra(WebViewFallbackActivity.EXTRA_URL, url)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
