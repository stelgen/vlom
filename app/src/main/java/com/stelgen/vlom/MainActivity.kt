package com.stelgen.vlom

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.os.StrictMode
import android.view.View
import com.stelgen.vlom.shell.AppRepository
import com.stelgen.vlom.shell.BuiltInTiles
import com.stelgen.vlom.shell.CrashGuard
import com.stelgen.vlom.shell.CrashGuardInstaller
import com.stelgen.vlom.shell.DefaultUserTiles
import com.stelgen.vlom.shell.SharedPreferencesTileStore
import com.stelgen.vlom.shell.TileRepository
import com.stelgen.vlom.shell.TileSettings
import com.stelgen.vlom.frigate.FrigateTileActivity
import com.stelgen.vlom.media.MEDIA_PERMISSIONS
import com.stelgen.vlom.media.MediaBrowserActivity
import com.stelgen.vlom.ui.HomeView
import com.stelgen.vlom.ui.MceStartupView
import com.stelgen.vlom.ui.McmlStartView
import com.stelgen.vlom.ui.RecoveryActivity
import com.stelgen.vlom.ui.SettingsActivity
import com.stelgen.vlom.ui.WeatherActivity

/**
 * Старт-скрин / home-сетка Vista MCE (S2.1).
 *
 * S5.2: CrashGuard — счётчик падений; 2+ подряд -> RecoveryActivity
 * (запуск стокового лаунчера / сброс настроек), пользователь не заперт.
 * S5.1: замер холодного старта (attach -> первый кадр home) в логкат.
 *
 * v0.7.1 (black-screen hotfix): если MCML-движок не смог собрать страницу
 * (parse/build упал на платформе), showHome откатывается на легаси
 * [HomeView] — чёрный экран невозможен по построению.
 */
class MainActivity : Activity() {

    private var createdAtMs = 0L
    private var lastSettingsJson: String? = null
    private var healthyMarked = false
    private var homeView: View? = null
    private var mcmlView: McmlStartView? = null
    private var startupOverlay: View? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build()
            )
        }
        super.onCreate(savedInstanceState)
        createdAtMs = SystemClock.uptimeMillis()

        CrashGuardInstaller.install(this)
        val guard = CrashGuardInstaller.guard(this)
        if (guard.isRecoveryMode()) {
            startActivity(Intent(this, RecoveryActivity::class.java))
            finish()
            return
        }
        showHome(guard)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_SETTINGS) showHome(CrashGuardInstaller.guard(this))
    }

    override fun onResume() {
        super.onResume()
        // вернулись из настроек/добавления приложения — перечитать, если менялось
        val current = TileSettingsCodecJson(loadSettings())
        if (current != lastSettingsJson) showHome(CrashGuardInstaller.guard(this))
    }

    private fun loadSettings(): TileSettings {
        val repo = AppRepository(this)
        val store = SharedPreferencesTileStore(this)
        val settings = TileRepository.load(store, repo.launchableApps().map { it.packageName }.toSet())
        // DefaultUserTiles: резолв пакета (по кандидату или лейблу), нереsolved -> hidden
        val resolved = DefaultUserTiles.match(repo.installedLabelPkgPairs())
        return settings.copy(
            tiles = settings.tiles.map { t ->
                if (t.id in resolved) {
                    val pkg = resolved[t.id]
                    if (pkg == null) t.copy(hidden = true)
                    else t.copy(packageName = pkg)
                } else t
            },
        )
    }

    private fun showHome(guard: CrashGuard) {
        val settings = loadSettings()
        lastSettingsJson = TileSettingsCodecJson(settings)

        // Роутинг активаций тайлов — общий для MCML-движка и легаси-вью.
        val onTile: (com.stelgen.vlom.shell.HomeTile) -> Unit = { tile ->
            when (tile.id) {
                BuiltInTiles.SETTINGS ->
                    startActivityForResult(
                        Intent(this, SettingsActivity::class.java), REQUEST_SETTINGS,
                    )
                BuiltInTiles.FRIGATE ->
                    startActivity(Intent(this, FrigateTileActivity::class.java))
                BuiltInTiles.WEATHER ->
                    startActivity(Intent(this, WeatherActivity::class.java))
                BuiltInTiles.MUSIC,
                BuiltInTiles.VIDEO,
                BuiltInTiles.PICTURES ->
                    startActivity(Intent(this, MediaBrowserActivity::class.java))
                // Музыка/Картинки/Видео — внутренние экраны (медиабраузер, backlog v2)
                else -> android.util.Log.i("MainActivity", "builtin tile: ${tile.id}")
            }
        }

        val mcml = McmlStartView(this, settings, onTile)
        mcmlView = mcml
        homeView = if (mcml.isLoaded) {
            mcml
        } else {
            // MCML-движок не собрал страницу (парсер/билдер на платформе) —
            // гарантированный фолбэк на легаси-вью вместо чёрного экрана.
            android.util.Log.w("MainActivity", "MCML page not loaded -> legacy HomeView fallback")
            HomeView(this, settings, onTile)
        }
        setContentView(wrapWithStartup(homeView!!))
        requestMediaPermissionsOnce()
        // успешный полноценный запуск: сброс счётчика сбоев + замер старта
        if (!healthyMarked) {
            guard.onHealthyHome()
            healthyMarked = true
            android.util.Log.i(
                "StartupTimer",
                "cold start (attach -> home shown): ${SystemClock.uptimeMillis() - createdAtMs} ms",
            )
        }
    }

    /**
     * R-10.2: оверлей стартовой анимации Vista MCE (орб + влёт тайтла)
     * поверх home; скипается любой клавишей/тапом; звук — из McmlStartView.
     */
    private fun wrapWithStartup(home: View): View {
        val root = android.widget.FrameLayout(this)
        root.addView(home, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
        ))
        val overlay = MceStartupView(this) {
            root.removeView(startupOverlay)
            startupOverlay = null
        }
        startupOverlay = overlay
        root.addView(overlay, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
        ))
        return root
    }

    /**
     * R-10.5: медиа-пермишены запрашиваются на СТАРТЕ приложения (один раз),
     * а не только при входе в медиабраузер — иначе фото/видео/музыка
     * упираются в пустой MediaStore и выглядит как «чёрный экран».
     */
    private fun requestMediaPermissionsOnce() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_MEDIA_PERM_ASKED, false)) return
        prefs.edit().putBoolean(KEY_MEDIA_PERM_ASKED, true).apply()
        val perms = MEDIA_PERMISSIONS
        val missing = perms.filter {
            checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), REQ_MEDIA_PERMS)
        }
    }

    override fun onBackPressed() {
        mcmlView?.playPageLeave()
        super.onBackPressed()
    }

    private fun TileSettingsCodecJson(s: TileSettings): String =
        com.stelgen.vlom.shell.TileSettingsCodec.encode(s)

    companion object {
        private const val REQUEST_SETTINGS = 1
        private const val REQ_MEDIA_PERMS = 2
        private const val PREFS_NAME = "vlom_shell"
        private const val KEY_MEDIA_PERM_ASKED = "media_perm_asked_r10"
    }
}