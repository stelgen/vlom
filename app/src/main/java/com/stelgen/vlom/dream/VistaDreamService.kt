package com.stelgen.vlom.dream

import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.service.dreams.DreamService
import android.view.View
import com.stelgen.vlom.shell.ThemeManager
import com.stelgen.vlom.ui.FontLoader
import com.stelgen.vlom.ui.FontLoader.Style

/**
 * S2.4/TASK-04: скринсейвер Windows Vista MCE (DreamService).
 *
 * Слайд-шоу фото из MediaStore.Images с кроссфейдом + большие часы в углу
 * шрифтом Selawik. Фон — текущая тема (ThemeManager palette).
 * Без звуков, без сети. Регистрируется в манифесте с intent-фильтром
 * android.service.dreams.DreamService и permisoion BIND_DREAM_SERVICE.
 *
 * Чистая логика вынесена в VistaDreamModel (JVM-тестируемая).
 */
class VistaDreamService : DreamService() {

    private val handler = Handler(Looper.getMainLooper())
    private val executor = java.util.concurrent.Executors.newSingleThreadExecutor()

    private lateinit var dreamView: DreamView
    private var slideTask: Runnable? = null

    private var photos: List<VistaDreamModel.PhotoItem> = emptyList()
    private var currentIndex = 0
    private var nextIndex = 0
    private var slideStart = 0L

    private var slideMs: Long = VistaDreamModel.DEFAULT_SLIDE_MS
    private var crossfadeMs: Long = VistaDreamModel.DEFAULT_CROSSFADE_MS

    private var currentBitmap: Bitmap? = null
    private var nextBitmap: Bitmap? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        setFullscreen(true)
        setInteractive(false)

        loadSettings()
        loadPhotos()
        dreamView = DreamView(this)
        setContentView(dreamView)
        startLoop()
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        executor.shutdown()
        super.onDetachedFromWindow()
    }

    /** Загрузить настройки скринсейвера (интервал смены фото). */
    private fun loadSettings() {
        val prefs = getSharedPreferences("vlom_dream", Context.MODE_PRIVATE)
        slideMs = prefs.getLong("dream_slide_ms", VistaDreamModel.DEFAULT_SLIDE_MS)
            .coerceIn(VistaDreamModel.MIN_SLIDE_MS, Long.MAX_VALUE)
        crossfadeMs = VistaDreamModel.DEFAULT_CROSSFADE_MS
    }

    /** Загрузить список фото из MediaStore.Images. */
    private fun loadPhotos() {
        photos = queryPhotos()
        if (photos.isNotEmpty()) {
            currentIndex = 0
            nextIndex = VistaDreamModel.selectNext(0, photos.size)
            loadBitmaps(photos[currentIndex].uri, photos[nextIndex].uri)
        }
    }

    private fun queryPhotos(): List<VistaDreamModel.PhotoItem> {
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATA,
            MediaStore.Images.Media.TITLE,
            MediaStore.Images.Media.DATE_TAKEN,
        )
        return try {
            contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Images.Media.DATE_TAKEN} DESC",
            ).use { cursor ->
                if (cursor == null) emptyList()
                else {
                    val idIdx = requireColumnIndex(cursor, MediaStore.Images.Media._ID)
                    val dataIdx = requireColumnIndex(cursor, MediaStore.Images.Media.DATA)
                    val titleIdx = requireColumnIndex(cursor, MediaStore.Images.Media.TITLE)
                    val dateIdx = requireColumnIndex(cursor, MediaStore.Images.Media.DATE_TAKEN)
                    (0 until cursor.count).mapNotNull {
                        cursor.moveToPosition(it)
                        VistaDreamModel.PhotoItem(
                            id = cursor.getLong(idIdx),
                            uri = cursor.getString(dataIdx) ?: "",
                            title = cursor.getString(titleIdx),
                            dateTaken = cursor.getLong(dateIdx),
                        )
                    }
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun requireColumnIndex(cursor: Cursor, name: String): Int {
        val idx = cursor.getColumnIndex(name)
        require(idx >= 0) { "column $name not found" }
        return idx
    }

    private fun loadBitmaps(currentPath: String, nextPath: String) {
        executor.execute {
            val cur = decodeBitmap(currentPath)
            val nxt = decodeBitmap(nextPath)
            handler.post {
                currentBitmap = cur
                nextBitmap = nxt
                dreamView.invalidate()
            }
        }
    }

    private fun decodeBitmap(path: String): Bitmap? =
        if (path.isNotBlank()) try {
            BitmapFactory.decodeFile(path)
        } catch (e: Exception) {
            null
        } else null

    /** Перейти к следующему фото (циклично). */
    private fun advancePhoto() {
        if (photos.isEmpty()) return
        currentIndex = nextIndex
        nextIndex = VistaDreamModel.selectNext(currentIndex, photos.size)
        slideStart = System.currentTimeMillis()
        loadBitmaps(photos[currentIndex].uri, photos[nextIndex].uri)
    }

    private fun startLoop() {
        stopLoop()
        slideStart = System.currentTimeMillis()
        slideTask = object : Runnable {
            override fun run() {
                val elapsed = System.currentTimeMillis() - slideStart
                if (photos.isNotEmpty() && VistaDreamModel.shouldAdvance(elapsed, slideMs)) {
                    advancePhoto()
                }
                dreamView.invalidate()
                handler.postDelayed(this, 200) // ~5 fps для плавности кроссфейда
            }
        }
        handler.postDelayed(slideTask ?: return, 200)
    }

    private fun stopLoop() {
        slideTask?.let { handler.removeCallbacks(it) }
        slideTask = null
    }

    /** Представление скринсейвера: фон, фото с кроссфейдом, часы. */
    private inner class DreamView(context: Context) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 96f
            typeface = FontLoader.get(context, Style.SEMIBOLD)
        }
        private val dest = RectF()

        override fun onDraw(canvas: Canvas) {
            val w = width
            val h = height
            if (w <= 0 || h <= 0) return

            // фон текущей темы
            canvas.drawColor(ThemeManager.palette(context).backgroundBottom)

            val now = System.currentTimeMillis()
            val elapsed = now - slideStart

            // текущее фото (фон слайда)
            currentBitmap?.let { bmp ->
                dest.set(0f, 0f, w.toFloat(), h.toFloat())
                canvas.drawBitmap(bmp, centerCropMatrix(bmp, w, h), paint)
            }

            // кроссфейд: следующее фото поверх текущего с растущей альфой
            val alpha = VistaDreamModel.nextAlpha(elapsed, slideMs, crossfadeMs)
            if (alpha > 0) nextBitmap?.let { bmp ->
                paint.alpha = alpha
                dest.set(0f, 0f, w.toFloat(), h.toFloat())
                canvas.drawBitmap(bmp, centerCropMatrix(bmp, w, h), paint)
                paint.alpha = 255
            }

            // большие часы в углу (стиль MCE)
            if (photos.isNotEmpty()) {
                val (hour, minute) = VistaDreamModel.timeComponents(now)
                val time = VistaDreamModel.formatTime(hour, minute)
                canvas.drawText(time, 40f, h - 60f, clockPaint)
            } else {
                canvas.drawText(
                    context.getString(com.stelgen.vlom.R.string.dream_no_photos),
                    40f,
                    h - 60f,
                    clockPaint,
                )
            }
        }

        /** Матрица中心-обрезки (center crop) bitmap под размер вью. */
        private fun centerCropMatrix(bmp: Bitmap, viewW: Int, viewH: Int): Matrix {
            val scale = maxOf(viewW.toFloat() / bmp.width, viewH.toFloat() / bmp.height)
            val dx = (viewW - bmp.width * scale) / 2f
            val dy = (viewH - bmp.height * scale) / 2f
            return Matrix().apply { setScale(scale, scale); postTranslate(dx, dy) }
        }
    }
}
