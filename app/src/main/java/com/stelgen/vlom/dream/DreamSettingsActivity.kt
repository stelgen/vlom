package com.stelgen.vlom.dream

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import com.stelgen.vlom.R
import com.stelgen.vlom.shell.ThemeManager
import com.stelgen.vlom.ui.FontLoader
import com.stelgen.vlom.ui.FontLoader.Style

/**
 * S2.4/TASK-04: экран настроек скринсейвера MCE (опциональный, по ТЗ).
 * Включение/выключение скринсейвера и выбор интервала смены фото.
 * D-pad: UP/DOWN — выбор строки, OK — действие.
 */
class DreamSettingsActivity : Activity() {

    private val slideOptions = listOf(
        5_000L to R.string.dream_interval_5,
        10_000L to R.string.dream_interval_10,
        15_000L to R.string.dream_interval_15,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs: SharedPreferences =
            getSharedPreferences("vlom_dream", Context.MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(
                ThemeManager.palette(this@DreamSettingsActivity).backgroundBottom,
            )
            setPadding(px(48), px(36), px(48), px(36))
        }

        val title = TextView(this).apply {
            text = getString(R.string.dream_title)
            textSize = 32f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(this@DreamSettingsActivity, Style.SEMIBOLD)
            setPadding(0, 0, 0, px(24))
        }
        root.addView(title)

        val enabledCb = CheckBox(this).apply {
            text = getString(R.string.dream_enabled)
            textSize = 22f
            isChecked = prefs.getBoolean("dream_enabled", false)
            setPadding(0, px(12), 0, px(24))
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("dream_enabled", checked).apply()
            }
        }
        root.addView(enabledCb)

        val intervalLabel = TextView(this).apply {
            text = getString(R.string.dream_slide_interval)
            textSize = 22f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, px(24), 0, px(8))
        }
        root.addView(intervalLabel)

        var intervalIndex = slideOptions.indexOfFirst { it.first ==
            prefs.getLong("dream_slide_ms", VistaDreamModel.DEFAULT_SLIDE_MS) }
            .takeIf { it >= 0 } ?: 1

        val intervalBtn = Button(this).apply {
            text = getString(slideOptions[intervalIndex].second)
            textSize = 20f
        }
        intervalBtn.setOnClickListener {
            intervalIndex = (intervalIndex + 1) % slideOptions.size
            val (ms, resId) = slideOptions[intervalIndex]
            intervalBtn.text = getString(resId)
            prefs.edit().putLong("dream_slide_ms", ms).apply()
        }
        root.addView(intervalBtn)

        val doneBtn = Button(this).apply {
            text = getString(R.string.settings_done)
            textSize = 20f
            setOnClickListener {
                setResult(Activity.RESULT_OK)
                finish()
            }
        }
        root.addView(
            doneBtn,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(32) },
        )

        setContentView(root)
    }

    private fun px(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()
}
