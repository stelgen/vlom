package com.stelgen.vlom.ui

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import com.stelgen.vlom.BuildConfig
import com.stelgen.vlom.R
import com.stelgen.vlom.shell.AppRepository
import com.stelgen.vlom.shell.BuiltInTiles
import com.stelgen.vlom.shell.HomeTile
import com.stelgen.vlom.shell.SectionTints
import com.stelgen.vlom.shell.SettingsBackup
import com.stelgen.vlom.media.MediaBrowserActivity
import com.stelgen.vlom.sound.SoundEngine
import com.stelgen.vlom.sound.SoundMap
import com.stelgen.vlom.shell.SharedPreferencesTileStore
import com.stelgen.vlom.shell.SkinBitmaps
import com.stelgen.vlom.shell.ThemeManager
import com.stelgen.vlom.shell.TileIconProvider
import com.stelgen.vlom.shell.TileRepository
import com.stelgen.vlom.shell.TileSettings

/**
 * S2.4 / S2.2: настройки в стиле MCE Vista — управление тайтлами:
 * скрытие/показ, пересортировка (вверх/вниз), добавление приложений,
 * выбор темы (S4.3). D-pad: UP/DOWN — выбор строки, OK — действия.
 *
 * v0.7.1 (R-4 Visual): скин-фон COMMON.BACKGROUND, стеклянные кнопки
 * (GLASSY.BUTTON.FOCUS / NOFOCUS.FULL), строки со стеклянным фокусом,
 * контекст-меню в панеле CONTEXTMENU.BACKGROUND — вместо системных виджетов.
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

    private lateinit var skins: SkinBitmaps
    private lateinit var root: LinearLayout
    // R-10: MCE-звуки и в настройках (фокус/клик/переход страниц подменю)
    private val sounds = SoundEngine(this)
    private val mceButtons = mutableListOf<TextView>()
    private var page = Page.ROOT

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

        skins = MceStyle.skins(this)
        sounds.loadAll()
        showPage(Page.ROOT)
    }

    /**
     * R-10.7: структура в духе Vista MCE «Tasks» — корневая страница с группами
     * (Оформление / Медиа / Система), каждая группа — своё подменю, из подменю
     * «Назад» возвращает к корню. Страницы перерисовываются (тэкки скролла
     * ListView работает нативно), звуки — SoundEngine MCE.
     */
    private fun showPage(p: Page) {
        page = p
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(56), px(32), px(56), px(32))
        }
        MceStyle.aurora(root, section = SectionTints.SETTINGS).let { root.background = it }
        mceButtons.clear()
        sounds.play(SoundMap.UiEvent.PAGE_ENTER)

        root.addView(TextView(this).apply {
            text = when (p) {
                Page.ROOT -> getString(R.string.settings_title)
                Page.LOOK -> getString(R.string.settings_group_look)
                Page.MEDIA -> getString(R.string.settings_group_media)
                Page.SYSTEM -> getString(R.string.settings_group_system)
            }
            textSize = 26f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(context, FontLoader.Style.SEMIBOLD)
            setPadding(0, 0, 0, px(20))
        })

        when (p) {
            Page.ROOT -> {
                addMceButton(getString(R.string.settings_group_look)) { showPage(Page.LOOK) }
                addMceButton(getString(R.string.settings_group_media)) { showPage(Page.MEDIA) }
                addMceButton(getString(R.string.settings_group_system)) { showPage(Page.SYSTEM) }
            }

            Page.LOOK -> {
                backRow()
                // S4.3: выбор темы Blue/Black/Green
                addMceButton(getString(R.string.settings_theme, ThemeManager.current(this).label)) { btn ->
                    val list = ThemeManager.Theme.entries
                    val next = list[(list.indexOf(ThemeManager.current(this)) + 1) % list.size]
                    ThemeManager.set(this, next)
                    btn.text = getString(R.string.settings_theme, next.label)
                    applyTheme()
                }
                // S2.4/TASK-03: пользовательский акцентный цвет
                addMceButton(getString(R.string.settings_accent, accentChoices[accentIndex].first)) { btn ->
                    accentIndex = (accentIndex + 1) % accentChoices.size
                    val (label, color) = accentChoices[accentIndex]
                    btn.text = getString(R.string.settings_accent, label)
                    ThemeManager.setAccentColor(this, color)
                }
                // S2.4/TASK-03: масштаб тайлов
                addMceButton(getString(R.string.settings_tile_scale, fmt(tileScales[tileScaleIndex]))) { btn ->
                    tileScaleIndex = (tileScaleIndex + 1) % tileScales.size
                    val scale = tileScales[tileScaleIndex]
                    btn.text = getString(R.string.settings_tile_scale, fmt(scale))
                    ThemeManager.setTileScale(this, scale)
                }
                // R-10.4: фон разделов (единый / по разделам)
                addMceButton(
                    getString(
                        R.string.settings_bg_sections,
                        bgSectionLabel(ThemeManager.bgPerSection(this)),
                    ),
                ) { btn ->
                    val next = !ThemeManager.bgPerSection(this)
                    ThemeManager.setBgPerSection(this, next)
                    btn.text = getString(R.string.settings_bg_sections, bgSectionLabel(next))
                    applyTheme()
                }
            }

            Page.MEDIA -> {
                backRow()
                addMceButton(getString(R.string.settings_add_app)) {
                    startActivity(Intent(this, AddAppActivity::class.java))
                }
                addMceButton(getString(R.string.settings_request_media)) {
                    // R-10.5: экран медиатеки сам запросит недостающие гранты
                    startActivity(Intent(this, MediaBrowserActivity::class.java))
                }
                val listView = ListView(this)
                adapter = TileAdapter()
                listView.adapter = adapter
                listView.setDivider(null)
                root.addView(
                    listView,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f,
                    ),
                )
            }

            Page.SYSTEM -> {
                backRow()
                // S2.4: бэкап/восстановление настроек
                addMceButton(getString(R.string.settings_export)) {
                    pendingExportJson = SettingsBackup.encode(
                        settings,
                        ThemeManager.current(this).id,
                        currentCity(),
                    )
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        setType("application/json")
                        putExtra(Intent.EXTRA_TITLE, getString(R.string.settings_backup_filename))
                    }
                    startActivityForResult(intent, REQ_EXPORT)
                }
                addMceButton(getString(R.string.settings_import)) {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        setType("application/json")
                    }
                    startActivityForResult(intent, REQ_IMPORT)
                }
                addMceButton(getString(R.string.settings_about, BuildConfig.VERSION_NAME)) { }
                addMceButton(getString(R.string.settings_done)) {
                    store.save(settings)
                    setResult(RESULT_OK)
                    finish()
                }
            }
        }

        setContentView(root)
    }

    override fun onDestroy() {
        sounds.release()
        super.onDestroy()
    }

    private enum class Page { ROOT, LOOK, MEDIA, SYSTEM }

    private fun bgSectionLabel(by: Boolean): String =
        getString(
            if (by) R.string.settings_bg_by_section else R.string.settings_bg_single,
        )

    private fun backRow() {
        addMceButton(getString(R.string.settings_back)) { showPage(Page.ROOT) }
    }

    /** MCE-кнопка: стеклянная полоса на всю ширину контента. */
    private fun addMceButton(label: String, onClick: (TextView) -> Unit): TextView =
        TextView(this).apply {
            text = label
            isFocusable = true
            isFocusableInTouchMode = true
            minHeight = px(52)
            MceStyle.button(this, skins)
            setOnClickListener { sounds.play(SoundMap.UiEvent.BUTTON_CLICK); onClick(this) }
            mceButtons += this
        }.also { btn ->
            root.addView(
                btn,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = px(10) }
            )
        }

    /** После смены темы — пересобрать скин (фон, кнопки, строки). */
    private fun applyTheme() {
        skins = MceStyle.skins(this)
        MceStyle.aurora(root, section = SectionTints.SETTINGS).let { root.background = it }
        mceButtons.forEach { MceStyle.button(it, skins) }
        adapter.notifyDataSetChanged()
    }

    private inner class TileAdapter : BaseAdapter() {
        override fun getCount(): Int = settings.tiles.size
        override fun getItem(position: Int): HomeTile = settings.tiles[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val tile = getItem(position)
            val row = convertView as? TextView ?: TextView(this@SettingsActivity).apply {
                isFocusable = true
                isFocusableInTouchMode = true
                minHeight = px(64)
                MceStyle.listRow(this, skins)
                setOnClickListener { showActions(position) }
            }
            row.text = buildString {
                append(tile.label)
                if (tile.hidden) append("  · скрыт")
                if (tile.isAppTile) append("  · приложение")
                if (tile.isWebTile) append("  · сайт")
            }
            row.setTextColor(if (tile.hidden) MceStyle.TEXT_DORMANT else 0xFFFFFFFF.toInt())
            MceStyle.styleGlass(row, skins, dormantStrip = false)
            return row
        }
    }

    /** Меню действий в панеле MCE (CONTEXTMENU.BACKGROUND) вместо системного диалога. */
    private fun showActions(position: Int) {
        val tile = settings.tiles[position]
        val options = buildList {
            if (position > 0) add("Переместить вверх")
            if (position < settings.tiles.size - 1) add("Переместить вниз")
            add(if (tile.hidden) "Показать" else "Скрыть")
            if (!tile.builtIn) add("Удалить")
        }

        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = MceStyle.stretched(this@SettingsActivity, skins, MceStyle.MENU_BG)
            setPadding(px(26), px(18), px(26), px(24))
        }
        panel.addView(TextView(this@SettingsActivity).apply {
            text = tile.label
            textSize = 21f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(context, FontLoader.Style.SEMIBOLD)
            setPadding(0, 0, 0, px(12))
        })
        var first: View? = null
        options.forEach { opt ->
            val b = TextView(this).apply {
                text = opt
                isFocusable = true
                isFocusableInTouchMode = true
                minHeight = px(50)
                MceStyle.button(this, skins)
                setOnClickListener { dlg.dismiss(); applyAction(position, opt) }
            }
            if (first == null) first = b
            panel.addView(
                b,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = px(8) }
            )
        }

        val content = FrameLayout(this).apply {
            addView(
                panel,
                FrameLayout.LayoutParams(px(380), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER
                },
            )
        }
        dlg.setContentView(content)
        dlg.window?.apply {
            setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundDrawable(ColorDrawable(0x00000000))
            setDimAmount(0.55f)
        }
        dlg.show()
        first?.post { first?.requestFocus() }
    }

    private fun applyAction(position: Int, action: String) {
        val tile = settings.tiles[position]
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
    private fun fmt(scale: Float): String = String.format(java.util.Locale.ROOT, "%.1f", scale)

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
