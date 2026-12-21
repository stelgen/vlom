package com.stelgen.vlom.media

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import com.stelgen.vlom.R
import com.stelgen.vlom.shell.SectionTints
import com.stelgen.vlom.sound.SoundEngine
import com.stelgen.vlom.sound.SoundMap
import com.stelgen.vlom.ui.FontLoader
import com.stelgen.vlom.ui.MceStyle

/**
 * TASK-06 + R-9: браузер медиатеки в стиле MCE Vista — фон Aurora (слои ehres),
 * стеклянные строки (MceStyle), фокус-звуки SoundEngine. Источник: MediaStore
 * (локальная медиатека — после гранта разрешений) либо SMB.
 *
 * Разрешения (R-9): API 33+ — READ_MEDIA_AUDIO/VIDEO/IMAGES, ниже —
 * READ_EXTERNAL_STORAGE. Без гранта — мягкий экран с подсказкой.
 * Плееры: Музыка -> [MusicPlayerActivity] (плейлист), Видео (локальный файл) ->
 * [VideoPlayerActivity], Картинки -> [GalleryActivity]; SMB — легаси VideoActivity.
 */
/** R-10.5: набор медиа-пермишенов — public, чтобы MainActivity запросил их на старте. */
val MEDIA_PERMISSIONS: List<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        listOf(
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_IMAGES,
        )
    } else {
        listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

class MediaBrowserActivity : Activity() {

    private lateinit var mediaSource: MediaSource
    private var navStack: List<String> = emptyList()
    private var entries: List<MediaEntry> = emptyList()
    private var pendingRefreshAfterGrant = false
    private val sounds = SoundEngine(this)

    private lateinit var root: FrameLayout
    private lateinit var titleView: TextView
    private lateinit var listView: ListView
    private lateinit var hintView: TextView
    private lateinit var adapter: RowsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val smbSpec = SmbConfigStore.from(this).toSpec()
        mediaSource = if (smbSpec != null) SmbMediaSource(smbSpec)
        else LocalMediaSource(contentResolver, resources)
        buildUi()
        sounds.loadAll()
        sounds.play(SoundMap.UiEvent.PAGE_ENTER)
        requestMediaPermissions()
        refresh()
    }

    override fun onDestroy() {
        sounds.release()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK) {
            goBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun buildUi() {
        root = FrameLayout(this).apply { background = MceStyle.aurora(this, section = SectionTints.MEDIA) }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(56), px(28), px(56), px(24))
        }
        root.addView(column)

        titleView = TextView(this).apply {
            textSize = 26f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(this@MediaBrowserActivity, FontLoader.Style.SEMIBOLD)
            setPadding(0, 0, 0, px(16))
        }
        column.addView(titleView)

        adapter = RowsAdapter()
        listView = ListView(this).apply {
            adapter = adapter
            setDivider(null)
            selector = null
            setPadding(0, 0, 0, 0)
        }
        column.addView(
            listView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )

        hintView = TextView(this).apply {
            textSize = 15f
            setTextColor(MceStyle.TEXT_DORMANT)
            setPadding(0, px(10), 0, 0)
        }
        column.addView(hintView)

        setContentView(root)
    }

    /** R-9: грант чтения медиа — иначе MediaStore пуст (локальная медиатека). */
    private fun requestMediaPermissions() {
        val needed = mediaPermissions()
        if (needed.isEmpty()) return
        val denied = needed.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (denied.isEmpty()) return
        pendingRefreshAfterGrant = true
        requestPermissions(denied.toTypedArray(), REQ_MEDIA)
    }

    private fun mediaPermissions(): List<String> = MEDIA_PERMISSIONS



    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_MEDIA) return
        if (grantResults.all { it == PackageManager.PERMISSION_GRANTED } && pendingRefreshAfterGrant) {
            pendingRefreshAfterGrant = false
            refresh()
        } else if (grantResults.any { it != PackageManager.PERMISSION_GRANTED }) {
            hintView.text = getString(R.string.media_permission_denied)
            hintView.setTextColor(0xFFFFB555.toInt())
        }
    }

    private inner class RowsAdapter : BaseAdapter() {
        override fun getCount(): Int = entries.size
        override fun getItem(position: Int): MediaEntry = entries[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val entry = getItem(position)
            val row = convertView as? TextView ?: TextView(this@MediaBrowserActivity).apply {
                isFocusable = true
                isFocusableInTouchMode = true
                minHeight = px(62)
                MceStyle.listRow(this, MceStyle.skins(this@MediaBrowserActivity))
                setOnFocusChangeListener { _, hasFocus ->
                    if (hasFocus) sounds.play(SoundMap.UiEvent.FOCUS_CHANGED)
                }
            }
            row.setOnClickListener { select(position) }
            val label = if (entry.type == MediaType.FOLDER) {
                entry.name
            } else {
                val bits = listOfNotNull(
                    entry.meta, MediaLibrary.formatSize(entry.size).takeIf { it.isNotEmpty() },
                ).joinToString(" · ")
                "${MediaLibrary.stripExtension(entry.name)}" +
                    (if (bits.isNotEmpty()) "  ·  $bits" else "") +
                    (entry.durationMs?.takeIf { it > 0 }?.let { "  ·  ${MediaLibrary.formatDuration(it)}" } ?: "")
            }
            row.text = label
            row.setTextColor(if (entry.type == MediaType.FOLDER) 0xFFFFFFFF.toInt() else MceStyle.TEXT_DORMANT)
            MceStyle.styleGlass(row, MceStyle.skins(this@MediaBrowserActivity), dormantStrip = false)
            return row
        }
    }

    private fun refresh() {
        val currentPath = if (navStack.isEmpty()) null else MediaNavigator.encodePath(navStack)
        entries = try {
            MediaNavigator.sortEntries(mediaSource.list(currentPath))
        } catch (e: Exception) {
            emptyList()
        }
        updateTitle()
        adapter.notifyDataSetChanged()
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
        hintView.text = when {
            navStack.isEmpty() -> getString(R.string.media_hint_categories)
            entries.isEmpty() -> getString(R.string.media_no_items)
            else -> getString(R.string.media_hint_files)
        }
    }

    private fun select(position: Int) {
        val entry = entries.getOrNull(position) ?: return
        when (entry.type) {
            MediaType.FOLDER -> {
                navStack = MediaNavigator.push(navStack, entry.path)
                sounds.play(SoundMap.UiEvent.PAGE_ENTER)
                refresh()
            }
            MediaType.FILE -> selectFile(position, entry)
        }
    }

    private fun selectFile(position: Int, entry: MediaEntry) {
        val category = MediaNavigator.findCategory(navStack, mediaSource.categories)?.id ?: return
        when (category) {
            "music" -> openMusic(position)
            "pictures" -> openGallery(position)
            "video" -> if (entry.path.startsWith("/") || entry.path.startsWith("file:")) {
                openLocalVideo(entry)
            } else openLegacyVideo(entry) // SMB: легаси-роут (системный плеер/WebView)
        }
    }

    private fun openMusic(position: Int) {
        val files = entries.filter { it.type == MediaType.FILE }
        val current = entries.getOrNull(position) ?: return
        val tracks = files.map {
            MediaLibrary.Track(
                name = MediaLibrary.stripExtension(it.name),
                path = it.path,
                subtitle = it.meta,
                durationMs = it.durationMs,
            )
        }
        if (tracks.isEmpty()) return
        val index = tracks.indexOfFirst { it.path == current.path }.coerceAtLeast(0)
        sounds.play(SoundMap.UiEvent.BUTTON_CLICK)
        startActivity(
            Intent(this, MusicPlayerActivity::class.java)
                .putExtra(MusicPlayerActivity.EXTRA_PLAYLIST, MediaLibrary.encodePlaylist(tracks))
                .putExtra(MusicPlayerActivity.EXTRA_INDEX, index)
        )
    }

    private fun openGallery(position: Int) {
        val images = entries.filter { it.type == MediaType.FILE }
        val current = entries.getOrNull(position) ?: return
        if (images.isEmpty()) return
        val index = images.indexOfFirst { it.path == current.path }.coerceAtLeast(0)
        sounds.play(SoundMap.UiEvent.BUTTON_CLICK)
        startActivity(
            Intent(this, GalleryActivity::class.java)
                .putExtra(GalleryActivity.EXTRA_PATHS, images.map { it.path }.toTypedArray())
                .putExtra(GalleryActivity.EXTRA_INDEX, index)
        )
    }

    private fun openLocalVideo(entry: MediaEntry) {
        sounds.play(SoundMap.UiEvent.BUTTON_CLICK)
        startActivity(
            Intent(this, VideoPlayerActivity::class.java)
                .putExtra(VideoPlayerActivity.EXTRA_PATH, entry.path)
                .putExtra(VideoPlayerActivity.EXTRA_TITLE, MediaLibrary.stripExtension(entry.name))
        )
    }

    private fun openLegacyVideo(entry: MediaEntry) {
        startActivity(
            Intent(this, VideoActivity::class.java).apply {
                putExtra(VideoActivity.EXTRA_URL, entry.path)
            }
        )
    }

    private fun goBack() {
        if (navStack.isEmpty()) {
            sounds.play(SoundMap.UiEvent.PAGE_LEAVE)
            finish()
        } else {
            navStack = MediaNavigator.pop(navStack)
            sounds.play(SoundMap.UiEvent.PAGE_ENTER)
            refresh()
        }
    }

    private fun px(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private companion object {
        const val REQ_MEDIA = 701
    }
}