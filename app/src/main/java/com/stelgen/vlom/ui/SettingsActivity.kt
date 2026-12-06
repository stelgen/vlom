package com.stelgen.vlom.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import java.util.Locale
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import com.stelgen.vlom.R
import com.stelgen.vlom.shell.AppRepository
import com.stelgen.vlom.shell.BuiltInTiles
import com.stelgen.vlom.shell.HomeTile
import com.stelgen.vlom.shell.SettingsBackup
import com.stelgen.vlom.shell.SharedPreferencesTileStore
import com.stelgen.vlom.shell.ThemeManager
import com.stelgen.vlom.shell.TileIconProvider
import com.stelgen.vlom.shell.TileRepository
import com.stelgen.vlom.shell.TileSettings

/**
 * S2.4 / S2.2: настройки v1 в стиле MCE — управление тайтлами:
 * скрытие/показ, пересортировка (вверх/вниз), добавление приложений,
 * выбор темы (S4.3). D-pad: UP/DOWN — выбор строки, OK — действия.
 */
class SettingsActivity : Activity() {

    private lateinit var store: SharedPreferencesTileStore
    private lateinit var settings: TileSettings
    private lateinit var adapter: TileAdapter
    private var pendingExportJson: String? = null

    // S2.4/TASK-03: пользовательский акцент и масштаб тайлов
    private lateinit var accentChoices: List<Pair<String, Int?>>
    private var accentIndex = 0
    private val tileScales = listOf(0.9f, 1.0f, 1.1f)
    private var tileScaleIndex = 1

    companion object {
        private const val REQ_EXPORT = 1001
        private const val REQ_IMPORT = 1002
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        store = SharedPreferencesTileStore(this)
        val apps = AppRepository(this).launchableApps()
        settings = TileRepository.load(store, apps.map { it.packageName }.toSet())

        // S2.4/TASK-03: загрузить сохранённые акцент и масштаб (живут после рестарта)
        accentChoices = buildAccentChoices()
        accentIndex = accentChoices.indexOfFirst { it.second == ThemeManager.accentColor(this) }
            .takeIf { it >= 0 } ?: 0
        tileScaleIndex = tileScales.indexOf(ThemeManager.tileScale(this))
            .takeIf { it >= 0 } ?: 1

        val themeBg = ThemeManager.palette(this).backgroundBottom

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(themeBg)
            setPadding(px(48), px(36), px(48), px(36))
        }

        val title = TextView(this).apply {
            text = getString(R.string.settings_title)
            textSize = 32f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(context, FontLoader.Style.SEMIBOLD)
            setPadding(0, 0, 0, px(24))
        }
        root.addView(title)

        val addBtn = Button(this).apply {
            text = getString(R.string.settings_add_app)
            textSize = 20f
            setOnClickListener { startActivity(Intent(this@SettingsActivity, AddAppActivity::class.java)) }
        }
        root.addView(addBtn)

        // S4.3: выбор темы Blue/Black/Green
        val themeBtn = Button(this).apply {
            text = getString(R.string.settings_theme, ThemeManager.current(context).label)
            textSize = 20f
            setOnClickListener {
                val list = ThemeManager.Theme.entries
                val next = list[(list.indexOf(ThemeManager.current(context)) + 1) % list.size]
                ThemeManager.set(context, next)
                text = getString(R.string.settings_theme, next.label)
                root.setBackgroundColor(ThemeManager.palette(context).backgroundBottom)
            }
        }
        root.addView(themeBtn)

        // S2.4/TASK-03: пользовательский акцентный цвет
        val accentBtn = Button(this).apply {
            text = getString(R.string.settings_accent, accentChoices[accentIndex].first)
            textSize = 20f
            setOnClickListener {
                accentIndex = (accentIndex + 1) % accentChoices.size
                val (label, color) = accentChoices[accentIndex]
                text = getString(R.string.settings_accent, label)
                ThemeManager.setAccentColor(this@SettingsActivity, color)
            }
        }
        root.addView(accentBtn)

        // S2.4/TASK-03: масштаб тайлов
        val scaleBtn = Button(this).apply {
            text = getString(R.string.settings_tile_scale, fmt(tileScales[tileScaleIndex]))
            textSize = 20f
            setOnClickListener {
                tileScaleIndex = (tileScaleIndex + 1) % tileScales.size
                val scale = tileScales[tileScaleIndex]
                text = getString(R.string.settings_tile_scale, fmt(scale))
                ThemeManager.setTileScale(this@SettingsActivity, scale)
            }
        }
        root.addView(scaleBtn)

        // S2.4: бэкап/восстановление настроек
        val exportBtn = Button(this).apply {
            text = getString(R.string.settings_export)
            textSize = 20f
            setOnClickListener {
                pendingExportJson = SettingsBackup.encode(
                    settings,
                    ThemeManager.current(context).id,
                    currentCity(),
                )
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    setType("application/json")
                    putExtra(Intent.EXTRA_TITLE, getString(R.string.settings_backup_filename))
                }
                startActivityForResult(intent, REQ_EXPORT)
            }
        }
        root.addView(exportBtn)

        val importBtn = Button(this).apply {
            text = getString(R.string.settings_import)
            textSize = 20f
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    setType("application/json")
                }
                startActivityForResult(intent, REQ_IMPORT)
            }
        }
        root.addView(importBtn)

        val listView = ListView(this).apply {
            adapter = TileAdapter().also { adapter = it }
            setDivider(null)
        }
        root.addView(
            listView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )

        val doneBtn = Button(this).apply {
            text = getString(R.string.settings_done)
            textSize = 20f
            setOnClickListener {
                store.save(settings)
                setResult(RESULT_OK)
                finish()
            }
        }
        root.addView(doneBtn)

        setContentView(root)
    }

    private inner class TileAdapter : BaseAdapter() {
        override fun getCount(): Int = settings.tiles.size
        override fun getItem(position: Int): HomeTile = settings.tiles[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val tile = getItem(position)
            val row = convertView as? TextView ?: TextView(this@SettingsActivity).apply {
                textSize = 22f
                typeface = FontLoader.get(context)
                gravity = Gravity.CENTER_VERTICAL
                minHeight = px(72)
                setPadding(px(16), 0, px(16), 0)
            }
            row.text = buildString {
                append(tile.label)
                if (tile.hidden) append("  · скрыт")
                if (tile.isAppTile) append("  · приложение")
                if (tile.isWebTile) append("  · сайт")
            }
            row.setTextColor(if (tile.hidden) 0xFF8899AA.toInt() else 0xFFFFFFFF.toInt())
            row.setOnClickListener { showActions(position) }
            return row
        }
    }

    private fun showActions(position: Int) {
        val tile = settings.tiles[position]
        val options = buildList {
            if (position > 0) add("Переместить вверх")
            if (position < settings.tiles.size - 1) add("Переместить вниз")
            add(if (tile.hidden) "Показать" else "Скрыть")
            if (!tile.builtIn) add("Удалить")
        }
        AlertDialog.Builder(this)
            .setTitle(tile.label)
            .setItems(options.toTypedArray()) { _, which ->
                val action = options[which]
                settings = when (action) {
                    "Переместить вверх" -> settings.move(position, position - 1)
                    "Переместить вниз" -> settings.move(position, position + 1)
                    "Показать" -> settings.setHidden(tile.id, false)
                    "Скрыть" -> settings.setHidden(tile.id, true)
                    "Удалить" -> settings.remove(tile.id)
                    else -> settings
                }
                store.save(settings)
                adapter.notifyDataSetChanged()
            }
            .show()
    }

    private fun px(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != Activity.RESULT_OK || data == null) return
        val uri = data.data ?: return
        when (requestCode) {
            REQ_EXPORT -> {
                val json = pendingExportJson ?: return
                pendingExportJson = null
                try {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    toast(R.string.settings_export_done)
                } catch (e: Exception) {
                    toast(R.string.settings_export_error)
                }
            }
            REQ_IMPORT -> {
                try {
                    contentResolver.openInputStream(uri)?.use { input ->
                        val json = input.bufferedReader().readText()
                        SettingsBackup.decode(json)?.let { backup ->
                            settings = backup.tiles
                            store.save(settings)
                            ThemeManager.set(
                                this,
                                ThemeManager.Theme.fromId(backup.themeId),
                            )
                            getSharedPreferences("vlom_weather", MODE_PRIVATE).edit()
                                .putString("city", backup.city)
                                .apply()
                            toast(R.string.settings_import_done)
                        } ?: run {
                            toast(R.string.settings_import_error)
                        }
                    } ?: run {
                        toast(R.string.settings_import_error)
                    }
                } catch (e: Exception) {
                    toast(R.string.settings_import_error)
                }
            }
        }
    }

    private fun currentCity(): String? =
        getSharedPreferences("vlom_weather", MODE_PRIVATE).getString("city", null)

    private fun toast(resId: Int) = Toast.makeText(this, getString(resId), Toast.LENGTH_SHORT).show()

    /** Форматировать масштаб с одной десятичной (в ресурсе подставляется как строка). */
    private fun fmt(scale: Float): String = String.format(Locale.ROOT, "%.1f", scale)

    /** Подписи вариантов акцент-цвета (первый — "по теме", null = дефолт темы). */
    private fun buildAccentChoices(): List<Pair<String, Int?>> =
        listOf(
            getString(R.string.settings_accent_theme) to null,
            getString(R.string.settings_accent_blue) to 0xFF2A5298.toInt(),
            getString(R.string.settings_accent_green) to 0xFF2E7D32.toInt(),
            getString(R.string.settings_accent_orange) to 0xFFE65100.toInt(),
            getString(R.string.settings_accent_purple) to 0xFF7B1FA2.toInt(),
            getString(R.string.settings_accent_red) to 0xFFC62828.toInt(),
        )
}
