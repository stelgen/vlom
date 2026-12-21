package com.stelgen.vlom.media

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import com.stelgen.vlom.R
import com.stelgen.vlom.sound.SoundEngine
import com.stelgen.vlom.sound.SoundMap

/**
 * R-9: фотореалистичная галерея в стиле MCE Pictures — полноэкранный просмотр
 * с плавным фейдом при перелистывании, D-pad Left/Right, свайпы, Center —
 * 1:1/FIT_CENTER. Декодирование с inSampleSize под экран (низкие P4 — R-1).
 */
class GalleryActivity : Activity() {

    private lateinit var paths: Array<String>
    private var index = 0
    private lateinit var image: ImageView
    private var decodedBitmap: Bitmap? = null
    private var fullscreen = false
    private var touchDownX = 0f
    private val sounds = SoundEngine(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sounds.loadAll()
        sounds.play(SoundMap.UiEvent.PAGE_ENTER)
        paths = intent.getStringArrayExtra(EXTRA_PATHS) ?: emptyArray()
        index = intent.getIntExtra(EXTRA_INDEX, 0)
        if (paths.isEmpty()) {
            Toast.makeText(this, R.string.media_no_items, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        image = ImageView(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            scaleType = ImageView.ScaleType.FIT_CENTER
            setOnClickListener { toggleZoom() }
        }
        setContentView(image)
        show(index)
    }

    private fun toggleZoom() {
        sounds.play(SoundMap.UiEvent.BUTTON_CLICK)
        fullscreen = !fullscreen
        image.scaleType =
            if (fullscreen) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
    }

    private fun show(newIndex: Int) {
        index = MediaLibrary.wrapIndex(newIndex, paths.size, 0)
        val bmp = decode(paths.getOrNull(index) ?: return) ?: run {
            Toast.makeText(this, R.string.video_no_playback, Toast.LENGTH_SHORT).show()
            return
        }
        val old = decodedBitmap
        image.setImageDrawable(BitmapDrawable(resources, bmp))
        decodedBitmap = bmp
        image.alpha = 0f
        image.animate().alpha(1f).setDuration(220).start()
        old?.recycle() // память P4: только текущий кадр держим
    }

    private fun decode(path: String): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val sample = maxOf(
            1,
            maxOf(bounds.outWidth, bounds.outHeight) / targetPx(),
        )
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    } catch (e: Exception) {
        null
    }

    private fun targetPx(): Int {
        val dm = resources.displayMetrics
        return maxOf(dm.widthPixels, dm.heightPixels)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP -> {
                sounds.play(SoundMap.UiEvent.FOCUS_CHANGED)
                show(MediaLibrary.wrapIndex(index, paths.size, -1)); return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN -> {
                sounds.play(SoundMap.UiEvent.FOCUS_CHANGED)
                show(MediaLibrary.wrapIndex(index, paths.size, 1)); return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                toggleZoom(); return true
            }
            KeyEvent.KEYCODE_BACK -> {
                sounds.play(SoundMap.UiEvent.PAGE_LEAVE)
                finish(); return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = event.x
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = event.x - touchDownX
                val slop = 60f
                if (dx < -slop) show(MediaLibrary.wrapIndex(index, paths.size, 1))
                else if (dx > slop) show(MediaLibrary.wrapIndex(index, paths.size, -1))
                else toggleZoom()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDestroy() {
        decodedBitmap?.recycle()
        decodedBitmap = null
        sounds.release()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PATHS = "gallery_paths"
        const val EXTRA_INDEX = "gallery_index"
    }
}