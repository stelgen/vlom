package com.stelgen.vlom.media

import android.app.Activity
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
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
 * TASK-06: браузер медиаконтента в стиле MCE (локальная заглушка, MediaStore).
 * Список с D-pad фокусом, навигация по категориям и файлам, кнопка Назад — возврат.
 * Ошибки — мягкий экран, без крашей. Плеер — заглушка (TASK-07).
 */
class MediaBrowserActivity : Activity() {

    private lateinit var mediaSource: MediaSource
    private var navStack: List<String> = emptyList()
    private var entries: List<MediaEntry> = emptyList()
    private var focusedIndex = 0
    private val handler = Handler(Looper.getMainLooper())
    private val sounds = SoundEngine(this)

    private lateinit var root: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var listView: MediaListView
    private lateinit var hintView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val smbSpec = SmbConfigStore.from(this).toSpec()
        mediaSource = if (smbSpec != null) SmbMediaSource(smbSpec)
        else LocalMediaSource(contentResolver, resources)
        setContentView(buildUi())
        sounds.loadAll()
        sounds.play(SoundMap.UiEvent.PAGE_ENTER)
        refresh()
    }

    override fun onDestroy() {
        sounds.release()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> { moveFocus(-1); return true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { moveFocus(1); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                selectFocused(); return true
            }
            KeyEvent.KEYCODE_BACK -> { goBack(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun buildUi(): View {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ThemeManager.palette(this@MediaBrowserActivity).backgroundBottom)
        }

        titleView = TextView(this).apply {
            textSize = 32f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(this@MediaBrowserActivity, FontLoader.Style.SEMIBOLD)
            setPadding(px(24f), px(24f), px(24f), px(24f))
        }
        root.addView(titleView)

        listView = MediaListView(this)
        root.addView(listView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        hintView = TextView(this).apply {
            textSize = 18f
            setTextColor(0xFFB0B0B0.toInt())
            setPadding(px(24f), 0, px(24f), px(24f))
        }
        root.addView(hintView)

        return root
    }

    private fun refresh() {
        val currentPath = if (navStack.isEmpty()) null else MediaNavigator.encodePath(navStack)
        try {
            val list = mediaSource.list(currentPath)
            entries = MediaNavigator.sortEntries(list)
        } catch (e: Exception) {
            entries = emptyList()
            showError(getString(R.string.media_error_load, e.message))
            return
        }
        focusedIndex = if (entries.isNotEmpty() && focusedIndex >= entries.size) entries.lastIndex else 0
        updateTitle()
        listView.setEntries(entries, focusedIndex)
        updateHint()
    }

    private fun updateTitle() {
        titleView.text = if (navStack.isEmpty()) {
            getString(R.string.media_browser_title)
        } else {
            val first = navStack.firstOrNull() ?: ""
            val label = mediaSource.categories.find { it.id == first }?.label ?: first
            if (navStack.size > 1) "$label / ${navStack.last()}" else label
        }
    }

    private fun updateHint() {
        hintView.text = if (entries.isEmpty()) {
            getString(R.string.media_no_items)
        } else if (navStack.isEmpty()) {
            getString(R.string.media_hint_categories)
        } else {
            getString(R.string.media_hint_files)
        }
    }

    private fun selectFocused() {
        val entry = entries.getOrNull(focusedIndex) ?: return
        when (entry.type) {
            MediaType.FOLDER -> {
                navStack = MediaNavigator.push(navStack, entry.path)
                focusedIndex = 0
                refresh()
            }
            MediaType.FILE -> {
                val intent = Intent(this, VideoActivity::class.java).apply {
                    putExtra(VideoActivity.EXTRA_URL, entry.path)
                }
                startActivity(intent)
            }
        }
    }

    private fun goBack() {
        if (navStack.isEmpty()) {
            sounds.play(SoundMap.UiEvent.PAGE_LEAVE)
            finish()
        } else {
            navStack = MediaNavigator.pop(navStack)
            focusedIndex = 0
            refresh()
        }
    }

    private fun moveFocus(delta: Int) {
        if (entries.isEmpty()) return
        var next = focusedIndex + delta
        while (next < 0) next += entries.size
        while (next >= entries.size) next -= entries.size
        focusedIndex = next
        listView.setFocusedIndex(focusedIndex)
    }

    private fun showMessage(message: String) {
        hintView.text = message
        hintView.setTextColor(0xFF4A90E2.toInt())
        handler.postDelayed({ hintView.setTextColor(0xFFB0B0B0.toInt()); updateHint() }, 3000)
    }

    private fun showError(message: String) {
        hintView.text = message
        hintView.setTextColor(0xFFFF5555.toInt())
    }

    private fun px(dp: Float): Int = (dp * resources.displayMetrics.density).toInt()

    /** Список записей с подсветкой фокуса. */
    private class MediaListView(context: android.content.Context) : android.view.View(context) {

        private var entries: List<MediaEntry> = emptyList()
        private var focusedIndex = 0
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 24f
            color = 0xFFFFFFFF.toInt()
        }
        private val focusedPaint = Paint().apply {
            color = 0xFF4A90E2.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        private val itemHeight = 56f

        init {
            setFocusable(true)
            setFocusableInTouchMode(true)
        }

        fun setEntries(entries: List<MediaEntry>, focusedIndex: Int) {
            this.entries = entries
            this.focusedIndex = focusedIndex.coerceIn(0, entries.lastIndex.tryCoerce(0))
            invalidate()
        }

        fun setFocusedIndex(index: Int) {
            focusedIndex = index
            invalidate()
        }

        override fun onDraw(canvas: android.graphics.Canvas) {
            canvas.drawColor(0xFF1A1A1A.toInt())
            var y = 40f
            val w = width
            for ((i, entry) in entries.withIndex()) {
                val focused = i == focusedIndex
                if (focused) {
                    canvas.drawRect(0f, y - 8f, w.toFloat(), y + itemHeight + 8f, focusedPaint)
                }
                val typePrefix = if (entry.type == MediaType.FOLDER) "[Папка] " else "[Файл] "
                val sizeText = entry.size?.let { " (${it / 1024} КБ)" } ?: ""
                paint.color = if (focused) 0xFFFFFFFF.toInt() else 0xFFB0B0B0.toInt()
                canvas.drawText("$typePrefix${entry.name}$sizeText", 24f, y + 20f, paint)
                y += itemHeight
            }
        }

        private companion object {
            fun Int.tryCoerce(default: Int): Int = if (this < 0) default else this
        }
    }
}
