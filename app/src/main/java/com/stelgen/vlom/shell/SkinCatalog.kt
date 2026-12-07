package com.stelgen.vlom.shell

/**
 * S4.1+S4.3: каталог скинов тайлов с поддержкой тем.
 *
 * Факты из ресурсов (проверено по размерам IHDR / DIB-заголовкам):
 *  - QUICKLINK.<N>.FOCUS = 258×145 — большой стеклянный тайл фокуса (графика+текст вшиты);
 *  - QUICKLINK.<N>.NOFOCUS = 162×91 — маленькая иконка не-фокусного состояния;
 *  - QUICKLINK.BACKGROUND = 258×145 — общий фон фокусного тайла (для тайтлов
 *    без собственной FOCUS-картинки: Frigate/Погода/приложения/сайты);
 *  - COMMON.BACKGROUND = 500×300 — фон страницы.
 *
 * Все пути — относительно assets/images/<theme>/.
 *
 * Скины загружаются по активной теме. Если для темы нет собственного скина тайла,
 * используется фолбэк на синий референс (builtin). Это гарантирует, что переключение
 * темы Black/Green не оставляет тайтл без скина, даже когда собственные скины ещё не
 * сконвертированы из bins (см. TASK-01 и tools/convert_bins.py).
 */
object SkinCatalog {

    /** Пути скинов для одного тайтла (null = нет собственного, использовать fallback). */
    data class TileSkin(val focus: String?, val nofocus: String?)

    private const val QL = "type10_STARTMENU.QUICKLINK"
    private const val PNG = ".PNG.png"

    val homeBackground = "type10_COMMON.BACKGROUND.PNG.png"
    val focusBackground = "$QL.BACKGROUND$PNG"

    /** Синий референс (фолбэк для любой темы, если нет собственного скина темы). */
    private val builtin = mapOf(
        BuiltInTiles.MUSIC to TileSkin("$QL.MUSIC.FOCUS$PNG", "$QL.MUSIC.NOFOCUS$PNG"),
        BuiltInTiles.PICTURES to TileSkin("$QL.PICTURES.FOCUS$PNG", "$QL.PICTURES.NOFOCUS$PNG"),
        BuiltInTiles.VIDEO to TileSkin("$QL.VIDEOS.FOCUS$PNG", "$QL.VIDEOS.NOFOCUS$PNG"),
        BuiltInTiles.SETTINGS to TileSkin("$QL.SETTINGS.FOCUS$PNG", "$QL.SETTINGS.NOFOCUS$PNG"),
        // нет собственных FOCUS-картинок в ehres — общий стеклянный фон + иконка
        BuiltInTiles.FRIGATE to TileSkin(null, "type10_NOTIFICATIONS.TOAST.ICON.CAMERA.PNG.png"),
        BuiltInTiles.WEATHER to TileSkin(null, "$QL.EXTRAS.NOFOCUS$PNG"),
    )

    /**
     * Переопределения скинов под конкретную тему: themeId -> tileId -> TileSkin.
     * Заполняется при инициализации оболочки (например, после сканирования
     * assets/images/<theme>/ или конвертации bins через tools/convert_bins.py).
     */
    private val themeSkins = mutableMapOf<String, MutableMap<String, TileSkin>>()

    /**
     * Регистрирует скины темы. Ключ tileId — HomeTile.id (builtin.* или id
     * приложения/веб-тайтла).
     */
    fun registerThemeSkins(theme: String, skins: Map<String, TileSkin>) {
        themeSkins[theme] = skins.toMutableMap()
    }

    /**
     * Скин тайла для темы.
     * @param theme id темы (ThemeManager.Theme.id: "blue"/"black"/"green").
     * @return TileSkin для темы, или встроенный синий фолбэк, если для темы нет
     *         собственной записи, или null, если тайтл не известен каталогу.
     */
    fun forTile(tile: HomeTile, theme: String): TileSkin? =
        themeSkins[theme]?.get(tile.id) ?: builtin[tile.id]

    /** Скин тайла для темы по умолчанию (синий референс). */
    fun forTile(tile: HomeTile): TileSkin? = forTile(tile, ThemeManager.Theme.BLUE.id)

    /** Иконка фокусного тайла (для тайтлов без FOCUS-картинки). */
    fun focusIcon(tile: HomeTile, theme: String): String? = forTile(tile, theme)?.nofocus

    fun focusIcon(tile: HomeTile): String? = focusIcon(tile, ThemeManager.Theme.BLUE.id)

    /**
     * V10c: скины тем из DLL (ehres.black.dll / ehres.green.dll).
     * Пути — theme-relative (SkinBitmaps: images/<theme>/<path>).
     * Имена совпадают с blue (одинаковая схема ресурсов); байты — родные темы.
     */
    private val themeDirs = listOf("blue", "black", "green")

    init {
        val dllSkins = mapOf(
            BuiltInTiles.MUSIC to TileSkin("$QL.MUSIC.FOCUS$PNG", "$QL.MUSIC.NOFOCUS$PNG"),
            BuiltInTiles.PICTURES to TileSkin("$QL.PICTURES.FOCUS$PNG", "$QL.PICTURES.NOFOCUS$PNG"),
            BuiltInTiles.VIDEO to TileSkin("$QL.VIDEOS.FOCUS$PNG", "$QL.VIDEOS.NOFOCUS$PNG"),
            BuiltInTiles.SETTINGS to TileSkin("$QL.SETTINGS.FOCUS$PNG", "$QL.SETTINGS.NOFOCUS$PNG"),
            BuiltInTiles.FRIGATE to TileSkin(null, "type10_NOTIFICATIONS.TOAST.ICON.CAMERA.PNG.png"),
            BuiltInTiles.WEATHER to TileSkin(null, "$QL.EXTRAS.NOFOCUS$PNG"),
        )
        registerThemeSkins("black", dllSkins)
        registerThemeSkins("green", dllSkins)
    }

    /** Доступные quicklink-bins для темы; отсутствующая тема фолбэкит на "blue". */
    fun quicklinkBinFor(theme: String): List<String> =
        if (theme in themeDirs || themeSkins.containsKey(theme))
            listOf(theme)
        else
            listOf(ThemeManager.Theme.BLUE.id)
}
