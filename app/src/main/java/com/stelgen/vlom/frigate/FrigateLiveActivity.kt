package com.stelgen.vlom.frigate

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.stelgen.vlom.R
import com.stelgen.vlom.shell.ThemeManager
import com.stelgen.vlom.web.WebViewFallback

/**
 * TASK-05: полноэкранный live камеры Frigate.
 * Показывает последний снапшот (автообновление таймером) и кнопку открытия потока
 * (HLS через системный интент, WebView-фоллбек). Ошибки — мягкий экран, без крашей.
 */
class FrigateLiveActivity : Activity() {

    companion object {
        const val EXTRA_URL = "frigate_live_url"
        const val EXTRA_CAMERA = "frigate_live_camera"
        const val EXTRA_HLS = "frigate_live_hls"
    }

    private lateinit var imageView: ImageView
    private lateinit var status: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var refreshTask: Runnable? = null
    private var snapshotUrl: String = ""
    private var hlsUrl: String = ""
    private var cameraName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        snapshotUrl = intent.getStringExtra(EXTRA_URL) ?: ""
        cameraName = intent.getStringExtra(EXTRA_CAMERA) ?: ""
        hlsUrl = intent.getStringExtra(EXTRA_HLS) ?: ""

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ThemeManager.palette(this@FrigateLiveActivity).backgroundBottom)
        }

        status = TextView(this).apply {
            text = if (cameraName.isNotEmpty()) cameraName else getString(R.string.frigate_live_title)
            textSize = 24f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, px(24f), 0, px(12f))
            gravity = android.view.Gravity.CENTER
        }
        root.addView(status)

        imageView = ImageView(this).apply {
            setScaleType(ImageView.ScaleType.FIT_CENTER)
            setBackgroundColor(Color.BLACK)
        }
        root.addView(imageView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val hlsBtn = Button(this).apply {
            text = getString(R.string.frigate_open_hls)
            setOnClickListener { openHls() }
            setPadding(px(24f), px(12f), px(24f), px(24f))
        }
        root.addView(hlsBtn)

        setContentView(root)
        startRefresh()
    }

    override fun onDestroy() {
        stopRefresh()
        super.onDestroy()
    }

    private fun startRefresh() {
        stopRefresh()
        refreshTask = object : Runnable {
            override fun run() {
                refreshSnapshot()
                handler.postDelayed(this, 3000)
            }
        }
        handler.postDelayed(refreshTask ?: return, 3000)
        refreshSnapshot()
    }

    private fun stopRefresh() {
        refreshTask?.let { handler.removeCallbacks(it) }
        refreshTask = null
    }

    private fun refreshSnapshot() {
        if (snapshotUrl.isEmpty()) return
        Thread {
            try {
                val bytes = FrigateClient.getBytes(snapshotUrl)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) {
                    runOnUiThread {
                        imageView.setImageBitmap(bmp)
                        status.text = getString(R.string.frigate_live_updated)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = getString(R.string.frigate_live_error, e.message)
                }
            }
        }.start()
    }

    private fun openHls() {
        if (hlsUrl.isNotEmpty()) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(Uri.parse(hlsUrl), "application/x-mpegURL")
                    addCategory(Intent.CATEGORY_BROWSABLE)
                })
                return
            } catch (_: android.content.ActivityNotFoundException) {
                // системный проигрыватель не prisвоил HLS — фоллбек ниже
            }
        }
        // WebView-фоллбек: открыть веб-морду камеры
        WebViewFallback.open(this, snapshotUrl.takeIf { it.isNotEmpty() } ?: hlsUrl)
    }

    private fun px(dp: Float): Int = (dp * resources.displayMetrics.density).toInt()
}
