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

    /** Загрузить все WAV; безопасно вызывать повторно. */
    fun loadAll() {
        if (ids.isNotEmpty()) return
        SoundId.entries.forEach { id ->
            try {
                // R-2-фикс: ORIG_* лежат не в audio/, а в mcml/ — путь уже полный
                val path = if (id.asset.startsWith("mcml/")) id.asset else "audio/${id.asset}"
                context.assets.openFd(path).use { afd ->
                    ids[id] = soundPool.load(afd, 1)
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
     */
    fun playIntro() {
        if (introPlayer != null) return // уже играет
        try {
            val afd = context.assets.openFd(SoundId.ORIG_INTRO.asset)
            val mp = android.media.MediaPlayer()
            mp.setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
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

    private var introPlayer: android.media.MediaPlayer? = null

    fun release() {
        soundPool.release()
        ids.clear()
    }

    companion object {
        private const val TAG = "SoundEngine"
    }
}
