# OPENCODE-BACKLOG — задачи до «полного клона WMC Vista»

Обновлено: 06.12.2026. Владелец плана: агент-лид (OWUI/Domini). Исполнитель: opencode (контейнер).

## Контекст проекта (читать первым)

**VLOM** (Vista Launcher Over Mess) — системный HOME-лаунчер Android TV, пиксель-верная
реконструкция **Windows VISTA Media Center** (НЕ Win7/XP). Канонический документ ТЗ:
`/home/ot/wmc-artifacts/REQ-001-roadmap.md` (на хосте; выжимка ниже).

### Неизменные требования (протокол REQ-001)
- P2: minSdk 28; P3: universal APK arm32-v7a+arm64 (+x86_64 для эмуляторов); P5: базис рендера 1366×768 (DesignScale → любой экран).
- P6: UI-только русский (все строки в resources); P7: телеметрия НОЛЬ; P8: zero-GMS (никаких Google-зависимостей в ядре).
- U1: собственный MCML-рендер (Canvas); U2: темы Blue/Black/Green; U3: оригинальные WAV Vista (assets/audio, SoundPool); U5: шрифты Selawik (Microsoft-шрифты в APK запрещены).
- 1:1 верность: скины тайлов = оригинальные PNG из ehres (SkinCatalog), звуки/анимации из MCML + референсы.

### Среда и правила работы (важно!)
- Репо: **этот клон** (`/home/ot/docker/opencode/workspace/vlom`). В контейнере НЕТ JDK/Gradle/Android-SDK:
  **не пытаться запускать `./gradlew`**. Пиши код + юнит-тесты по конвенциям репо; сборку и прогон тестов
  выполняет агент-лид на хосте (JDK 17 + android-sdk), результат вернёт в сессию.
- Не менять remote, не пушить. Коммить локально: `git commit` с сообщением формата
  `task<TN>: <короткое описание>`.
- Стикать к стилю кодовой базы: Kotlin без лишних зависимостей (WeatherApi — чистый
  HttpURLConnection; новые HTTP-зависимости согласовывать в отчёте, пока не добавлять).
- Все новые UI-строки → `app/src/main/res/values/strings.xml` (русский, стиль MCE).
- Каждый новый класс с логикой — юнит-тест в `app/src/test/java/com/stelgen/vlom/...`
  (там уже 55 тестов; держи их зелёными, ничего не ломай).
- Исходники тем (bin/jpg/png из ehres.dll black/green): `/home/ot/docker/opencode/workspace/wmc-src/`.
- Если нужен Python-скрипт-конвертер — положи в `tools/` репо, venv в `tools/.venv` (project-local).

## Статус до этих задач (не переделывать)
Фазы 0–3 закрыты (ядро MCML, home-сетка, тайтлы, погода, Frigate-WebView, веб-тайтлы).
Фаза 4: темы Blue/Black/Green (палитры) и анимации — сделаны; Blue-скины тайлов из PNG — сделаны.
Фаза 5: CrashGuard/Recovery, acceptance-скрипт, релиз v0.2.0 — сделано. Ожидалось: приёмка на
Xiaomi TV A2 32 ( adb) — вне scope opencode.

---

## TASK-01 — Скины тем Black/Green из bins ehres (S4.3-финал)  ⬅ ТЕКУЩАЯ
**Цель:** темы Black/Green используют собственные скины (не перекраску палитры Blue).
- Изучить формат `.bin` в `wmc-src/ehres.black` / `ehres.green` (сравнить с blue: часть уже
  конвертирована в jpg/png — понять, как получены). Найти/вывести соответствие имён
  `QUICKLINK.*.FOCUS / NOFOCUS`, `COMMON.BACKGROUND` с blue-full (в репо: `assets/images/blue/`).
- Скрипт `tools/convert_bins.py` (python3, stdlib; PIL — только если найдёшь в venv):
  декодирует bin → PNG, где формат нераспознан — НЕ выдумывать, а задокументировать оффсет-структуру в отчёте.
- Выход: `assets/images/black/`, `assets/images/green/` (минимум: QUICKLINK-набор + BACKGROUND);
  `SkinCatalog/SkinBitmaps` — загрузка скинов по активной теме, fallback на палитру Blue при отсутствии.
- Юнит-тесты: выбор скина по теме; отсутствие ассета → fallback.
- **AC:** переключение тем меняет скины тайлов; тесты зелёные; отчёт: что конвертировано, что не удалось и почему.

## TASK-02 — Бэкап/восстановление настроек (v2.4)
**Цель:** экспорт/импорт настроек (TileSettings JSON + theme + city погоды).
- Экспорт: SAF `ACTION_CREATE_DOCUMENT` (mime application/json); импорт: `ACTION_OPEN_DOCUMENT`.
- Валидация входа: JSON-схема v1, safe-decode как в `PrefsTileStore` (битый файл → отказ с тостом, НЕ падать).
- UI: две кнопки в SettingsActivity (D-pad), строки в resources.
- AC: экспортированный файл импортируется обратно 1:1; тесты на сериализацию/валидацию.

## TASK-03 — Настройки v2: акцент + размеры тайлов (v2.3)
**Цель:** кастомный акцент (цвет) и масштаб тайлов в настройках.
- SharedPreferences: accentColor (палитра-выбор, дефолт = тема), tileScale (0.9/1.0/1.1).
- Применение в `ThemeManager` (accent поверх палитры темы) и `HomeLayout.stripe` (масштаб ячейки).
- AC: выбор живёт после рестарта; тесты на интерполяцию layout.

## TASK-04 — Скринсейвер MCE (v2.5)
**Цель:** DreamService в стиле Vista MCE.
- Слайд-шоу фото (MediaStore.Images, кроссфейд) + большие часы шрифтом Selawik в углу (стиль MCE).
- Без звуков, без сети. Манифест: dream service, настройки-экран выбора.
- AC: тесты на выбор следующего фото/таймингов; DreamService-заготовка компилируется.

## TASK-05 — Нативный Frigate-тайтл (v2.2)
**Цель:** заменить WebView на нативный экран в стиле MCE (WebView остаётся fallback).
- Frigate REST API: GET `/api/stats` (камеры/статусы), `/api/{camera}/latest.jpg` (снапшоты),
  `/api/events?limit=` (список событий); автообновление снапшотов таймером.
- Клиент: HttpURLConnection (консистентно с WeatherApi), парсинг JSON чистым org.json.
- UI: сетка камер (D-pad фокус), тап → полноэкранный live (HLS через системный интент/WebView-фоллбек).
- URL/учётка — в настройках (как сейчас в FrigateActivity).
- AC: тесты на парсер stats/events; экран рендерит камер-сетку; ошибки сети → мягкий экран.

## TASK-06 — Медиабраузер v2.1a: SMB-браузер + плеер
**Цель:** внутренние тайтлы Музыка/Видео/Картинки открывают SMB-браузер (v2.1a без DLNA).
- SMB-клиент: согласовать зависимость с лидом (jcifs-ng или smbj) — пока только спроектировать
  интерфейс `MediaSource` + локальную заглушку (browse по MediaStore), SMB — вторым шагом после подтверждения.
- AC: интерфейс + заглушка + тесты; SMB-интеграция — отдельным коммитом после согласования.

## TASK-07 — HLS/DASH в веб-тайтлах (B3)
**Цель:** media3-ExoPlayer перехват видео в WebActivity (зависимость согласовать с лидом — media3 это AOSP, GMS-норма? нет Google-облака, допустимо, но confirm).
- Пока: только дизайн-спринт — протокол перехвата (shouldOverrideUrlLoading → VideoActivity) + заглушка VideoActivity с системным плеером.
- AC: заглушка играет прямые mp4/HLS через Intent; тесты на роутинг URL.

## НЕ ДЛЯ OPENCODE (ждут железа/решения юзера)
- S4.1 пиксель-скринтюнинг 1:1 (нужен adb на Xiaomi TV A2 32); S5.3 релиз v1.0 (после приёмки);
  DLNA (v2.1b); Live TV/EPG (v2.6); GeckoView (v2.7); публичный релиз.
