package com.stelgen.vlom.media

import android.app.Activity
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
import android.widget.VideoView
import com.stelgen.vlom.R
import com.stelgen.vlom.sound.SoundEngine
import com.stelgen.vlom.sound.SoundMap
import com.stelgen.vlom.ui.FontLoader
import com.stelgen.vlom.ui.MceStyle

/**
 * R-9: локальный видеоплеер в стиле MCE — VideoView на весь экран, нижняя
 * стеклянная полоса с названием и прогрессом; D-pad Center — пауза/играть,
 * Back — выход со звуком страницы. Файл передаётся абсолютным путём
 * (MediaStore.DATA); SMB/URL — легаси VideoActivity.
 */
class VideoPlayerActivity : Activity() {

    private lateinit var video: VideoView
    private lateinit var titleView: TextView
    private lateinit var progressView: ProgressTrackView
    private lateinit var timeView: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val sounds = SoundEngine(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sounds.loadAll()
        sounds.play(SoundMap.UiEvent.PAGE_ENTER)

        val path = intent.getStringExtra(EXTRA_PATH) ?: run {
            Toast.makeText(this, R.string.video_no_url, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        val title = intent.getStringExtra(EXTRA_TITLE) ?: ""

        val root = FrameLayout(this).apply { setBackgroundColor(0xFF000000.toInt()) }
        video = VideoView(this)
        root.addView(video, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
        ))

        val barWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = android.graphics.drawable.ColorDrawable(0x66000000)
            setPadding(px(24), px(10), px(24), px(14))
            addView(TextView(this@VideoPlayerActivity).apply {
                text = title
                textSize = 17f
                setTextColor(0xFFFFFFFF.toInt())
                typeface = FontLoader.get(this@VideoPlayerActivity, FontLoader.Style.SEMIBOLD)
                setPadding(0, 0, 0, px(4))
            }, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            ))
            addView(ProgressTrackView(this@VideoPlayerActivity), LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, px(6),
            ).apply { setMargins(0, px(4), 0, px(6)) })
            addView(TextView(this@VideoPlayerActivity).apply {
                textSize = 14f
                setTextColor(com.stelgen.vlom.ui.MceStyle.TEXT_DORMANT)
                typeface = FontLoader.get(this@VideoPlayerActivity)
            }, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            ))
        }
        timeView = barWrap.getChildAt(2) as TextView
        titleView = barWrap.getChildAt(0) as TextView
        progressView = barWrap.getChildAt(1) as ProgressTrackView
        root.addView(barWrap, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.BOTTOM,
        ))

        setContentView(root)

        video.setVideoPath(path)
        video.setOnPreparedListener { mp ->
            mp.start()
            handler.post(tick)
        }
        video.setOnCompletionListener {
            sounds.play(SoundMap.UiEvent.BUTTON_CLICK)
            finish()
        }
        video.setOnErrorListener { _, _, _ ->
            Toast.makeText(this, R.string.video_no_playback, Toast.LENGTH_SHORT).show()
            false
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            val dur = video.duration
            val pos = video.currentPosition
            if (dur > 0) {
                timeView.text = getString(
                    R.string.media_time_template,
                    MediaLibrary.formatDuration(pos.toLong()),
                    MediaLibrary.formatDuration(dur.toLong()),
                )
                progressView.setFraction(pos.toFloat() / dur)
                progressView.postInvalidateOnAnimation()
            }
            handler.postDelayed(this, 500)
        }
    }

    private class ProgressTrackView(context: android.content.Context) : View(context) {
        private val fill = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(0xFF5B8FD9.toInt(), 0xFF9FC5F8.toInt()),
        ).apply { cornerRadius = 100f }
        private val track = android.graphics.drawable.GradientDrawable().apply {
            setColor(0x44FFFFFF)
            cornerRadius = 100f
        }
        private var frac = 0f
        fun setFraction(f: Float) { frac = f.coerceIn(0f, 1f) }
        override fun onDraw(canvas: android.graphics.Canvas) {
            track.setBounds(0, 0, width, height); track.draw(canvas)
            val w = (width * frac).toInt()
            if (w > 0) { fill.setBounds(0, 0, w, height); fill.draw(canvas) }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (video.isPlaying) video.pause() else video.start()
                sounds.play(SoundMap.UiEvent.BUTTON_CLICK)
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

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        video.stopPlayback()
        sounds.release()
        super.onDestroy()
    }

    private fun px(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_PATH = "video_path"
        const val EXTRA_TITLE = "video_title"
    }
}