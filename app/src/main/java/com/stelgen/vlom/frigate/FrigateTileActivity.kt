package com.stelgen.vlom.frigate

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.stelgen.vlom.R
import com.stelgen.vlom.shell.ThemeManager
import com.stelgen.vlom.sound.SoundEngine
import com.stelgen.vlom.sound.SoundMap
import com.stelgen.vlom.ui.FontLoader

/**
 * TASK-05: нативный экран сетки камер Frigate в стиле MCE.
 * Заменяет WebView как основной (FrigateActivity остаётся WebView-фоллбеком).
 *
 * Экран: заголовок, сетка карточек камер (D-pad фокус), Enter — полноэкранный live.
 * Ошибки сети отображаются мягким экраном внутри сетки, никогда не крашат.
 */
class FrigateTileActivity : Activity() {

    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var grid: FrigateGridView
    private val handler = Handler(Looper.getMainLooper())
    private var refreshTask: Runnable? = null
    private val sounds = SoundEngine(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("vlom_frigate", Context.MODE_PRIVATE)
        val url = prefs.getString("url", null)
        if (url.isNullOrBlank()) {
            setContentView(configScreen())
        } else {
            setContentView(gridScreen(url))
            startRefresh()
        }
        sounds.loadAll()
        sounds.play(SoundMap.UiEvent.PAGE_ENTER)
    }

    override fun onDestroy() {
        stopRefresh()
        sounds.release()
        super.onDestroy()
    }

    private fun gridScreen(baseUrl: String): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ThemeManager.palette(this@FrigateTileActivity).backgroundBottom)
        }

        val title = TextView(this).apply {
            text = getString(R.string.frigate_grid_title)
            textSize = 32f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(this@FrigateTileActivity, FontLoader.Style.SEMIBOLD)
            setPadding(px(24f), px(24f), px(24f), px(24f))
        }
        root.addView(title)

        grid = FrigateGridView(this, baseUrl)
        root.addView(grid, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val hint = TextView(this).apply {
            text = getString(R.string.frigate_grid_hint)
            textSize = 18f
            setTextColor(0xFFB0B0B0.toInt())
            setPadding(px(24f), 0, px(24f), px(24f))
        }
        root.addView(hint)

        return root
    }

    private fun configScreen(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ThemeManager.palette(this@FrigateTileActivity).backgroundBottom)
        }

        val title = TextView(this).apply {
            text = getString(R.string.frigate_config_title)
            textSize = 32f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(this@FrigateTileActivity, FontLoader.Style.SEMIBOLD)
            setPadding(px(24f), px(24f), px(24f), px(24f))
        }
        root.addView(title)

        val hint = TextView(this).apply {
            text = getString(R.string.frigate_config_hint)
            textSize = 18f
            setTextColor(0xFFB0B0B0.toInt())
            setPadding(px(24f), 0, px(24f), px(24f))
        }
        root.addView(hint)

        return root
    }

    private fun startRefresh() {
        stopRefresh()
        refreshTask = object : Runnable {
            override fun run() {
                refreshCameras()
                handler.postDelayed(this, 5000)
            }
        }
        handler.postDelayed(refreshTask ?: return, 5000)
    }

    private fun stopRefresh() {
        refreshTask?.let { handler.removeCallbacks(it) }
        refreshTask = null
    }

    private fun refreshCameras() {
        val url = prefs.getString("url", null) ?: return
        try {
            val json = FrigateClient.getString(FrigateClient.statsPath(url))
            val stats = FrigateStatsParser.parse(json, url)
            runOnUiThread { grid.showCameras(stats.cameras) }
        } catch (e: Exception) {
            runOnUiThread {
                grid.showError(getString(R.string.frigate_error_network, e.message))
            }
        }
    }

    /** D-pad / клавиатура: Enter открывает выбранную камеру в live. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                grid.selectFocused()
                return true
            }
            KeyEvent.KEYCODE_BACK -> {
                stopRefresh()
                finish()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun px(dp: Float): Int = (dp * resources.displayMetrics.density).toInt()

    /** Сетка карточек камер: отрисовка, фокус D-pad, миниатюры снапшотов. */
    private class FrigateGridView(context: Context, private val baseUrl: String) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 22f
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        private val cardPaint = Paint().apply {
            color = 0xFF2A2A2A.toInt()
            style = Paint.Style.FILL
        }
        private val focusedPaint = Paint().apply {
            color = 0xFF4A90E2.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        private var cameras: List<FrigateCamera> = emptyList()
        private var focusedIndex = 0
        private var loading = true
        private var errorMessage: String? = null
        private val bitmaps = mutableMapOf<String, Bitmap>()

        private var cols = 2
        private var cardW = 0
        private var cardH = 0

        init {
            setFocusable(true)
            setFocusableInTouchMode(true)
        }

        fun showCameras(list: List<FrigateCamera>) {
            cameras = list
            loading = false
            errorMessage = null
            focusedIndex = if (list.isNotEmpty() && focusedIndex >= list.size) list.lastIndex else 0
            invalidate()
            loadThumbnails()
        }

        fun showError(message: String) {
            loading = false
            errorMessage = message
            invalidate()
        }

        private fun loadThumbnails() {
            for (cam in cameras) {
                val url = cam.snapshotUrl
                if (bitmaps.containsKey(url)) continue
                val u = url
                Thread {
                    try {
                        val bytes = FrigateClient.getBytes(u)
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null) {
                            bitmaps[u] = bmp
                            post { invalidate() }
                        }
                    } catch (_: Exception) {
                        // снапшот недоступен — карточка останется без миниатюры
                    }
                }.start()
            }
        }

        fun selectFocused() {
            val cam = cameras.getOrNull(focusedIndex) ?: return
            val ctx = context
            val intent = Intent(ctx, FrigateLiveActivity::class.java).apply {
                putExtra(FrigateLiveActivity.EXTRA_URL, cam.snapshotUrl)
                putExtra(FrigateLiveActivity.EXTRA_CAMERA, cam.name)
                putExtra(FrigateLiveActivity.EXTRA_HLS, FrigateClient.hlsPath(baseUrl, cam.name))
            }
            ctx.startActivity(intent)
        }

        override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> { moveFocus(-1); return true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { moveFocus(1); return true }
                KeyEvent.KEYCODE_DPAD_UP -> { moveFocus(-cols); return true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { moveFocus(cols); return true }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                    selectFocused(); return true
                }
            }
            return super.onKeyDown(keyCode, event)
        }

        private fun moveFocus(delta: Int) {
            if (cameras.isEmpty()) return
            var next = focusedIndex + delta
            while (next < 0) next += cameras.size
            while (next >= cameras.size) next -= cameras.size
            focusedIndex = next
            invalidate()
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            val w = View.MeasureSpec.getSize(widthMeasureSpec)
            cols = if (w > 720) 3 else 2
            cardW = (w / cols).coerceAtLeast(1)
            cardH = (cardW * 3 / 4).coerceAtLeast(1)
            setMeasuredDimension(w, cardH * ((cameras.size + cols - 1) / cols) + 40)
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(ThemeManager.palette(context).backgroundBottom)
            errorMessage?.let { msg ->
                paint.color = 0xFFFF5555.toInt()
                paint.textSize = 20f
                canvas.drawText(msg, 24f, 60f, paint)
                return
            }
            if (loading) {
                paint.color = 0xFFB0B0B0.toInt()
                paint.textSize = 20f
                canvas.drawText(context.getString(R.string.frigate_loading), 24f, 60f, paint)
                return
            }
            if (cameras.isEmpty()) {
                paint.color = 0xFFB0B0B0.toInt()
                paint.textSize = 20f
                canvas.drawText(context.getString(R.string.frigate_no_cameras), 24f, 60f, paint)
                return
            }

            for (i in cameras.indices) {
            val row = i / cols
            val col = i % cols
            val leftF = (col * cardW + 8).toFloat()
            val topF = (80 + row * (cardH + 12) + 8).toFloat()
            val cardInnerW = (cardW - 16).toFloat()
            val cardInnerH = (cardH - 16).toFloat()
            val rect = RectF(leftF, topF, leftF + cardInnerW, topF + cardInnerH)
            val focused = i == focusedIndex

            // карточка
            canvas.drawRoundRect(rect, 10f, 10f, cardPaint)
            if (focused) {
                canvas.drawRoundRect(rect, 10f, 10f, focusedPaint)
            }

            // миниатюра
            val cam = cameras[i]
            val bmp = bitmaps[cam.snapshotUrl]
            if (bmp != null) {
                val scaleW = (cardW - 32).toFloat() / bmp.width.toFloat()
                val scaleH = (cardH - 52).toFloat() / bmp.height.toFloat()
                val scale = if (scaleW < scaleH) scaleW else scaleH
                val dw = bmp.width.toFloat() * scale
                val dh = bmp.height.toFloat() * scale
                val cx = leftF + cardInnerW / 2f
                val cy = topF + cardInnerH / 2f
                canvas.drawBitmap(
                    bmp,
                    null,
                    RectF(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f),
                    bitmapPaint,
                )
            } else {
                paint.color = 0xFF444444.toInt()
                paint.textSize = 16f
                canvas.drawRect(rect.left + 8f, rect.top + 8f, rect.right - 8f, rect.bottom - 8f, paint)
            }

            // имя камеры
            paint.color = 0xFFFFFFFF.toInt()
            paint.textSize = 20f
            canvas.drawText(cam.name, leftF + 8f, topF + cardInnerH - 8f, paint)

            // статус / событие
            paint.color = 0xFFB0B0B0.toInt()
            paint.textSize = 16f
            canvas.drawText(buildStatus(cam), leftF + 8f, topF + cardH.toFloat() + 4f, paint)
        }
    }

        private fun buildStatus(cam: FrigateCamera): String {
            val parts = mutableListOf<String>()
            if (cam.fps > 0) parts += String.format("%.1f fps", cam.fps)
            cam.latestEvent?.label?.let { parts += it }
            return parts.joinToString("  ")
        }

        override fun onDetachedFromWindow() {
            bitmaps.values.forEach { it.recycle() }
            bitmaps.clear()
            super.onDetachedFromWindow()
        }
    }
}
