package com.stelgen.vlom.sound

/**
 * S1.4: звуковой движок (SoundPool, WAV 1:1 из assets/audio).
 *
 * В MCML-страницах звуков НЕТ (проверено по корпусу) — карта событий→звуки
 * живёт на стороне shell (ehshell). Здесь — явная карта:
 *   фокус сместился   -> ControlsJellyButtonAquaHover   (hover Jelly-кнопки)
 *   нажатие кнопки    -> ControlsJellyButtonAquaSelected
 *   выбор/активация   -> ControlsJellyButtonAquaSelecting
 *   вход на страницу  -> Launch
 *   выход (back)      -> ViewItemsVideoGlassBreaking
 *
 * SoundEngine — тонкая Android-обёртка над SoundPool; карта SoundMap — чистая
 * и тестируется в JVM.
 */
enum class SoundId(val asset: String) {
    HOVER("ControlsJellyButtonAquaHover.wav"),
    SELECTING("ControlsJellyButtonAquaSelecting.wav"),
    SELECTED("ControlsJellyButtonAquaSelected.wav"),
    LAUNCH("Launch.wav"),
    GLASS("ViewItemsVideoGlassBreaking.wav"),
    /**
     * R-2: полная инвентаризация корпуса — 7 оригинальных shell-WAV из ehres.dll
     * лежат в assets/mcml/blue/type10_*.WAV.bin (байты 1:1, проверено md5 против
     * blue-full). Имена ресурсов — оригинальные имена Vista; семантика по именам
     * вероятна, но НЕ верифицирована (ehshell недоступен), поэтому дефолтная карта
     * SoundMap не изменена. SELECT_A == 10_None (один и тот же md5 c77664...).
     *
     * R-7: ORIG_INTRO — интро-старт-экрана (jingle запуска shell), играется
     * один раз на холодном старте из HomeView.playIntro().
     */
    ORIG_INTRO("mcml/blue/type10_INTRO_A.WAV.bin"),
    ORIG_PAGE_TRANSITION("mcml/blue/type10_PAGE_TRANSITION.WAV.bin"),
    ORIG_FOCUS("mcml/blue/type10_FOCUS_A.WAV.bin"),
    ORIG_SELECT("mcml/blue/type10_SELECT_A.WAV.bin"),
    ORIG_MINISELECT("mcml/blue/type10_MINISELECT_A.WAV.bin"),
    ORIG_ERROR("mcml/blue/type10_ERROR_A.WAV.bin"),
    ORIG_RECORDING_STARTED("mcml/blue/type10_RECORDINGSTARTED_A.WAV.bin"),
}

object SoundMap {
    enum class UiEvent { FOCUS_CHANGED, BUTTON_CLICK, PAGE_ENTER, PAGE_LEAVE }

    fun soundFor(event: UiEvent): SoundId = when (event) {
        // R-8: оригинальные shell-звуки ehres (семантика по именам ресурсов):
        // Focus_A = движение фокуса, Select_A = выбор, PageTransition = вход/выход
        UiEvent.FOCUS_CHANGED -> SoundId.ORIG_FOCUS
        UiEvent.BUTTON_CLICK -> SoundId.ORIG_SELECT
        UiEvent.PAGE_ENTER -> SoundId.ORIG_PAGE_TRANSITION
        UiEvent.PAGE_LEAVE -> SoundId.ORIG_PAGE_TRANSITION
    }
}

/**
 * Android-обёртка. Ленивая загрузка WAV из assets/audio (U3: 1:1, без перекодирования).
 */
class SoundEngine(private val context: android.content.Context) {

    private val soundPool: android.media.SoundPool = android.media.SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val ids = mutableMapOf<SoundId, Int>()

    /**
     * R-10: загрузка через реальный ФАЙЛ.
     *
     * Корень «полной тишины на устройстве»: type10_*.WAV.bin в APK лежат
     * DEFLATE-сжатыми (zip compress_type=8), assets.openFd() у сжатых ассетов
     * бросает FileNotFoundException ("probably compressed") — старый код
     * глотал исключение, ids оставался пуст, play() молча выходил.
     *
     * Фикс (belt & suspenders, не зависит от упаковки APK):
     *  1) gradle noCompress для "bin"/"wav" — ассеты STORED, openFd всегда жив;
     *  2) рантайм: если openFd не удался — копируем поток в filesDir/snd и
     *     грузим soundPool.load(path) — работает с ЛЮБОЙ упаковкой.
     */
    fun loadAll() {
        if (ids.isNotEmpty()) return
        SoundId.entries.forEach { id ->
            if (id == SoundId.ORIG_INTRO) return@forEach // интро — только MediaPlayer
            try {
                val path = assetPath(id)
                val fd = tryOrNull { context.assets.openFd(path) }
                if (fd != null) {
                    try {
                        ids[id] = soundPool.load(fd, 1)
                    } finally {
                        fd.close()
                    }
                } else {
                    val f = cacheFile(path)
                    ids[id] = soundPool.load(f.absolutePath, 1)
                }
            } catch (e: Exception) {
                android.util.Log.w(TAG, "no sound asset ${id.asset}", e)
            }
        }
    }

    fun play(event: SoundMap.UiEvent) {
        val id = ids[SoundMap.soundFor(event)] ?: return
        soundPool.play(id, 1f, 1f, 1, 0, 1f)
    }

    /**
     * R-8: интро-джингл старт-экрана — ТОЛЬКО MediaPlayer: у SoundPool жёсткий
     * буфер ~1МБ, а INTRO_A.WAV.bin ровно такого размера — SoundPool молча терял
     * звук (причина «звука автозапуска нет» в v0.5.0).
     * R-10: путь — реальный файл (cacheFile), а не openFd сжатого ассета.
     */
    fun playIntro() {
        if (introPlayer != null) return // уже играет
        try {
            val f = cacheFile(assetPath(SoundId.ORIG_INTRO))
            val mp = android.media.MediaPlayer()
            mp.setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setDataSource(f.absolutePath)
            mp.setOnCompletionListener {
                it.release()
                introPlayer = null
            }
            mp.prepare()
            mp.start()
            introPlayer = mp
        } catch (e: Exception) {
            android.util.Log.w(TAG, "intro playback failed", e)
        }
    }

    /** R-10: единое правило пути ассета (mcml/...bin — полный путь, остальное — audio/). */
    private fun assetPath(id: SoundId): String =
        if (id.asset.startsWith("mcml/")) id.asset else "audio/${id.asset}"

    /**
     * R-10: материализовать ассет в файл. Если openFd работал (STORED) — можно
     * грузить напрямую; если нет — копия. Кэш в filesDir/snd, один раз.
     */
    private fun cacheFile(assetPath: String): java.io.File {
        val dir = java.io.File(context.filesDir, "snd").apply { mkdirs() }
        val out = java.io.File(dir, assetPath.substringAfterLast('/'))
        // R-11.4: инвалидация кэша по размеру ассета — filesDir ПЕРЕЖИВАЕТ
        // обновление APK, без этого после апдейта играли бы старые звуки
        val expected = tryOrNull {
            context.assets.open(assetPath).use { it.available().toLong() }
        } ?: -1L
        if (!out.exists() || out.length() == 0L || (expected > 0 && out.length() != expected)) {
            context.assets.open(assetPath).use { input ->
                java.io.FileOutputStream(out).use { output -> input.copyTo(output) }
            }
        }
        return out
    }

    private inline fun <T> tryOrNull(block: () -> T): T? =
        try {
            block()
        } catch (e: Exception) {
            null
        }

    private var introPlayer: android.media.MediaPlayer? = null

    fun release() {
        soundPool.release()
        ids.clear()
    }

    companion object {
        private const val TAG = "SoundEngine"
    }
}