package com.stelgen.vlom.media

import android.app.Activity
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.stelgen.vlom.R
import com.stelgen.vlom.sound.SoundEngine
import com.stelgen.vlom.sound.SoundMap
import com.stelgen.vlom.ui.FontLoader
import com.stelgen.vlom.ui.MceStyle

/**
 * R-9: аудиоплеер в стиле MCE Vista — Now Playing на живом Aurora-фоне:
 * крупное название, исполнитель, стеклянная полоса прогресса, D-pad
 * (Left/Right — трек, Center — пауза/играть). Плейлист передаётся кодеком
 * [MediaLibrary] (чистые поля Base64), автопереход по завершении трека.
 */
class MusicPlayerActivity : Activity() {

    private var tracks: List<MediaLibrary.Track> = emptyList()
    private var index = 0
    private var player: MediaPlayer? = null
    private var prepared = false
    private val handler = Handler(Looper.getMainLooper())
    private val sounds = SoundEngine(this)

    private lateinit var titleView: TextView
    private lateinit var subtitleView: TextView
    private lateinit var timeView: TextView
    private lateinit var barView: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sounds.loadAll()
        sounds.play(SoundMap.UiEvent.PAGE_ENTER)
        tracks = MediaLibrary.decodePlaylist(intent.getStringExtra(EXTRA_PLAYLIST))
        index = intent.getIntExtra(EXTRA_INDEX, 0)
        if (tracks.isEmpty()) {
            Toast.makeText(this, R.string.media_no_items, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        buildUi()
        playAt(index)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        sounds.release()
        super.onDestroy()
    }

    private fun buildUi() {
        val root = FrameLayout(this).apply {
            background = MceStyle.aurora(this)
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
        }
        root.addView(column, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
        ).apply { setMargins(px(56), px(40), px(56), px(40)) })

        titleView = TextView(this).apply {
            textSize = 30f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(this@MusicPlayerActivity, FontLoader.Style.SEMIBOLD)
            gravity = android.view.Gravity.CENTER
            setPadding(0, 0, 0, px(8))
        }
        column.addView(titleView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
        ))

        subtitleView = TextView(this).apply {
            textSize = 17f
            setTextColor(com.stelgen.vlom.ui.MceStyle.TEXT_DORMANT)
            typeface = FontLoader.get(this@MusicPlayerActivity)
            gravity = android.view.Gravity.CENTER
            setPadding(0, 0, 0, px(24))
        }
        column.addView(subtitleView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
        ))

        barView = ProgressView(this)
        column.addView(barView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, px(8),
        ).apply { setMargins(px(0), px(0), px(0), px(10)) })

        timeView = TextView(this).apply {
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(this@MusicPlayerActivity)
            gravity = android.view.Gravity.CENTER
        }
        column.addView(timeView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
        ))

        setContentView(root)
    }

    private fun playAt(newIndex: Int) {
        index = MediaLibrary.wrapIndex(newIndex, tracks.size, 0)
        val track = tracks.getOrNull(index) ?: return
        titleView.text = track.name
        subtitleView.text = track.subtitle ?: ""
        prepared = false
        player?.release()
        player = MediaPlayer().apply {
            try {
                setDataSource(track.path)
                setOnPreparedListener {
                    prepared = true
                    it.start()
                    updateBar()
                }
                setOnCompletionListener {
                    sounds.play(SoundMap.UiEvent.BUTTON_CLICK)
                    playAt(MediaLibrary.wrapIndex(index, tracks.size, 1))
                }
                prepare()
            } catch (e: Exception) {
                Toast.makeText(this@MusicPlayerActivity, R.string.video_no_playback, Toast.LENGTH_SHORT).show()
            }
        }
        handler.postDelayed(tick, 250)
    }

    private val tick = object : Runnable {
        override fun run() {
            updateBar()
            handler.postDelayed(this, 500)
        }
    }

    private fun updateBar() {
        val p = player
        val dur = if (prepared) p?.duration ?: 0 else 0
        val pos = if (prepared) p?.currentPosition ?: 0 else 0
        val track = tracks.getOrNull(index)
        timeView.text = getString(
            R.string.media_time_template,
            MediaLibrary.formatDuration(pos.toLong()),
            MediaLibrary.formatDuration(dur.toLong() ?: track?.durationMs),
        )
        val frac = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
        (barView as ProgressView).setFraction(frac)
        barView.postInvalidateOnAnimation()
    }

    /** Стеклянная полоса прогресса (MCE): скруглённая дорожка + заливка слева. */
    private class ProgressView(context: android.content.Context) : View(context) {
        private var frac = 0f
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(
                0f, 0f, 1f, 0f,
                0xFF5B8FD9.toInt(), 0xFF9FC5F8.toInt(), android.graphics.Shader.TileMode.CLAMP,
            )
        }
        fun setFraction(f: Float) {
            frac = f.coerceIn(0f, 1f)
        }
        override fun onDraw(canvas: android.graphics.Canvas) {
            val r = height / 2f
            fillFg(this, canvas, r)
        }
        private fun fillFg(v: View, canvas: android.graphics.Canvas, r: Float) {
            canvas.drawRoundRect(0f, 0f, v.width.toFloat(), v.height.toFloat(), r, r, trackPaint)
            if (frac > 0f) canvas.drawRoundRect(
                0f, 0f, v.width * frac, v.height.toFloat(), r, r, fill,
            )
        }
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FFFFFF }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                sounds.play(SoundMap.UiEvent.FOCUS_CHANGED)
                playAt(MediaLibrary.wrapIndex(index, tracks.size, -1)); return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                sounds.play(SoundMap.UiEvent.FOCUS_CHANGED)
                playAt(MediaLibrary.wrapIndex(index, tracks.size, 1)); return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                val p = player
                if (prepared && p != null) {
                    if (p.isPlaying) p.pause() else p.start()
                    sounds.play(SoundMap.UiEvent.BUTTON_CLICK)
                    updateBar()
                }
                return true
            }
            KeyEvent.KEYCODE_BACK -> {
                sounds.play(SoundMap.UiEvent.PAGE_LEAVE)
                finish()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun px(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_PLAYLIST = "playlist_json"
        const val EXTRA_INDEX = "index"
    }
}