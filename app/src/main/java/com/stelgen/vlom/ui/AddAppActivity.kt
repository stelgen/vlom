package com.stelgen.vlom.ui

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import com.stelgen.vlom.R
import com.stelgen.vlom.shell.AppRepository
import com.stelgen.vlom.shell.SharedPreferencesTileStore
import com.stelgen.vlom.shell.SkinBitmaps
import com.stelgen.vlom.shell.TileRepository
import com.stelgen.vlom.shell.TileSettings

/**
 * S2.2 (T3): добавление приложения отдельным тайтлом — список установленных
 * APK (кроме системных), клик = добавить тайтл с автоиконкой.
 *
 * v0.7.1 (R-4 Visual): скин-фон COMMON.BACKGROUND, строки со стеклянным
 * фокусом, кнопка «Добавить сайт» — как в MCE Vista.
 */
class AddAppActivity : Activity() {

    private lateinit var skins: SkinBitmaps

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val store = SharedPreferencesTileStore(this)
        val apps = AppRepository(this).launchableApps()
        skins = MceStyle.skins(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(56), px(32), px(56), px(32))
        }
        MceStyle.applyBackground(root, skins)

        root.addView(TextView(this).apply {
            text = "Добавить приложение"
            textSize = 26f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(context, FontLoader.Style.SEMIBOLD)
            setPadding(0, 0, 0, px(20))
        })

        val addSite = TextView(this).apply {
            text = getString(R.string.add_site)
            isFocusable = true
            isFocusableInTouchMode = true
            minHeight = px(52)
            MceStyle.button(this, skins)
            setOnClickListener { promptSite() }
        }
        root.addView(
            addSite,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = px(10) }
        )

        val listView = ListView(this)
        listView.adapter = object : BaseAdapter() {
            override fun getCount(): Int = apps.size
            override fun getItem(position: Int): AppRepository.InstalledApp = apps[position]
            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val app = getItem(position)
                val row = convertView as? TextView ?: TextView(this@AddAppActivity).apply {
                    isFocusable = true
                    isFocusableInTouchMode = true
                    minHeight = px(64)
                    MceStyle.listRow(this, skins)
                    setOnClickListener { addApp(app) }
                }
                row.text = app.label
                MceStyle.styleGlass(row, skins, dormantStrip = false)
                return row
            }
        }
        root.addView(
            listView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )

        setContentView(root)
    }

    /** S3.3: веб-тайтл — произвольный сайт. */
    private fun promptSite() {
        val input = android.widget.EditText(this).apply {
            hint = getString(R.string.site_url_hint)
            setSingleLine(true)
        }
        AlertDialogs.confirm(this, getString(R.string.add_site_title), input) {
            val raw = input.text.toString().trim()
            val url = com.stelgen.vlom.ui.FrigateActivity.normalizeUrl(raw)
            if (url != null) {
                val store = SharedPreferencesTileStore(this)
                val installed = AppRepository(this).launchableApps().map { it.packageName }.toSet()
                val current = TileRepository.load(store, installed)
                val label = java.net.URI(url).host ?: url
                store.save(current.addWebsite("web.$label", label, url))
            }
            finish()
        }
    }

    private fun addApp(app: AppRepository.InstalledApp) {
        val store = SharedPreferencesTileStore(this)
        val installed = AppRepository(this).launchableApps().map { it.packageName }.toSet()
        val current = TileRepository.load(store, installed)
        val id = "app.${app.packageName}"
        val updated = current.addApp(id, app.label, app.packageName, app.activityName)
        store.save(updated)
        finish()
    }

    private fun px(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()
}
