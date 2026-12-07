# PARITY AUDIT — VLOM vs Windows Vista Media Center (эта программа)

Дата: 07.12.2026 (дополнение R-1..R-5: 08.12.2026). Метод: байт-сравнение ассетов, разбор корпуса MCML, код-аудит shell.
Верифицированный клон: /home/ot/docker/opencode/workspace/vlom (== github.com/stelgen/vlom @008a739).

## 0. ДОПОЛНЕНИЕ 08.12.2026 (R-раунды «полного 1:1»)

- **R-1 QUICKLINK bins ✅ ЗАКРЫТ**: `*.PN.bin` = контейнеры с голым PNG внутри (file(1): "PNG image data");
  tools/pack_pn_bins.py упаковал 1137×2 = 2274 PNG в assets/images/{black,green} (md5-гейт, cross-check black==green 1137/1137).
  black/green теперь по 2324 PNG; MUSIC-квиклинки больше не MISS; юнит-тесты на полноту скинов добавлены.
- **R-2 Звуки ✅ полный корпус**: SDK-корпус = 5 уникальных WAV (все были в APK; 24 файла — дубли).
  В assets/mcml/blue найдены 7 оригинальных shell-WAV из ehres.dll (INTRO_A, PAGE_TRANSITION, FOCUS_A, SELECT_A,
  MINISELECT_A, ERROR_A, RECORDINGSTARTED_A; SELECT_A == 10_None, md5 c77664…, одинаков во всех темах).
  Зарегистрированы как SoundId.ORIG_* (байты 1:1); семантика по именам вероятна, но НЕ верифицирована
  (ehshell.exe в артефактах отсутствует) — дефолтная карта SoundMap не изменена. Полный корпус оригиналов = 12 WAV.
- **R-3 MCML black/green ✅**: tools/pack_mcml.py упаковал 680 type23-файлов × 2 темы (470 mcml + txt/xml;
  md5-гейт; 231 совпадает с blue байт-в-байт, 0 расхождений). В ehres.black/green.dll НЕТ 449 blue-страниц —
  в Vista они фолбэкат из blue DLL; McmlView получил тот же фолбэк (loadFrom + blue fallback).
- **R-5 тайминги shell ✅ проверено**: ehshell.exe отсутствует во всех артефактах; в SDK-сэмплах анимации
  задаются Time-кейфреймами (секунды), констант shell нет. Реконструкция VistaMotion (180/350 easeOutCubic)
  остаётся единственно честной позицией; пометка в коде есть.

## 1. АССЕТЫ — проверка байт-в-байт

| Класс | Эталон | В приложении | Результат |
|---|---|---|---|
| PNG blue | ehres-extracted/blue-full (1904 уникальных md5) | assets/images/blue (2325) | **2325/2325 идентичны по md5** ✅ |
| WAV звуки | sdk-github/Samples/Sampler (оригиналы WMC SDK) | assets/audio (5) | **5/5 идентичны по байтам** ✅ |
| MCML-страницы | blue-full/*.mcml (473) | assets/mcml/blue (470) | **470/470 идентичны по md5** ✅ |

Вывод: ассеты уже 1:1 байт в байт (без перекодирования). Перекодировка запрещена — любой новый ассет обязан проходить md5-гейт против blue-full.

## 2. ЗВУК

- SoundEngine (SoundPool, WAV без перекодирования, U3) + SoundMap: FOCUS_CHANGED→AquaHover, BUTTON_CLICK→AquaSelected, PAGE_ENTER→Launch, PAGE_LEAVE→GlassBreaking; тест SoundMapTest.
- **S-2 ✅**: карта звуков — реконструкция shell (в MCML звуков нет), помечена в коде; PAGE_LEAVE подключён на back (V2) и выход из медиа (V4).
- Интеграция HomeView: PAGE_ENTER (73:75), FOCUS_CHANGED (114), BUTTON_CLICK (119). release() в onDetachedFromWindow.
- **GAP S-1**: PAGE_LEAVE не вызывается нигде — звук выхода/back не играет. Подключить на back-навигацию Home→внешние экраны и выход из тайтлов.
- **GAP S-2**: карта «звук события» — реконструкция (в MCML-страницах звуков нет; shell-карта в ehshell). Зафиксировано в коде как явная карта — приемлемо, но пометить в коде.

## 3. АНИМАЦИИ

- HomeView: стрип фокуса 180 мс, easeOutCubic (HomeView.kt:175,278); вход старт-скрина слайд+fade.
- PageTransition (mcml/anim): 350 мс, easeOutCubic, тест PageTransitionTest.
- **GAP A-1**: тайминги — реконструкция; в эталонном корпусе MCML анимационных тегов НЕТ (0 Duration/Time/Animations на 470 страниц) — shell-анимации зашиты в ehshell (двоичный код, извлечению не поддался). Честная позиция: держим единый объект VistaMotion (180/350/easeOutCubic) как единственный источник, докручивать по видео-эталону при его появлении.
- **A-2 ✅ ЗАКРЫТ (V6)**: старт-переход реализован как entryTransition в HomeView (PageTransition ENTER, PAGE_MS=350, easeOutCubic, fade+slide) — это и есть сплэш-переход холодного старта; отдельный экран логотипа не требуется (в WMC вход в home = fade/slide shell).

## 4. РАСПОЛОЖЕНИЕ ЭЛЕМЕНТОВ

- HomeLayout — пиксель-эталон (фазы 3-4): FOCUS 258x145, фокус-стрип, без VD-разлёта; тест HomeLayoutTest.
- **GAP L-1**: QUICKLINK-маппинг bins (иконки 4 верхних quicklink-плиток) не выведен (известное ограничение TASK-01, фолбэк на Blue).
- MCML-рендер страниц (McmlView) использует оригинальную разметку (470 страниц 1:1) — расположение на страницах Settings и др. валидируется самой разметкой.

## 5. ФУНКЦИИ ПОЛЬЗОВАТЕЛЯ (REQ-001)

| Функция ТЗ | Статус |
|---|---|
| Замена HOME | ✅ MainActivity (+ CrashGuard/Recovery) |
| Wink / Jellyfin / YouTube / Play Store — дефолтные тайтлы | **❌ GAP F-1: в BuiltInTiles.defaults их НЕТ** (только WMC-тайтлы + Погода + Наблюдение) |
| Добавление приложений тайтлом / пересортировка | ✅ AddAppActivity + PrefsTileStore |
| Бэкап/импорт настроек | ✅ SettingsBackup (SAF) |
| Погода (без ключей) | ✅ WeatherActivity (по локации) |
| Веб-сайты тайтлами (браузер) | ✅ WebActivity + VideoRouter |
| Медиа (Music/Video/Pictures) | ✅ MediaBrowserActivity (Local + SMB jcifs-ng) |
| Наблюдение (Frigate) | ✅ нативная сетка камер |
| Скринсейвер | ✅ VistaDream (DreamService) |
| Тема Blue/Black/Green | ✅ SkinCatalog (quicklink bins — GAP L-1) |

## 6. ПЛАН ЗАКРЫТИЯ ГЭПОВ (декомпозиция opencode)

- **V1 (F-1)**: DefaultUserTiles — Wink/Jellyfin/YouTube/Play Store в дефолтах ПЕРЕД WMC-тайтлами; матчинг по пакетам (org.jellyfin.mobile, com.google.android.youtube.tv, com.android.vending, ru.rw.wink) + fallback по label; отсутствующий пакет → hidden (не удалён); тесты.
- **V2 (S-1)**: PAGE_LEAVE на back-навигацию; (S-2) комментарий-пометка реконструкции.
- **V3 (A-1/A-2)**: VistaMotion — единый источник таймингов (stripe 180, page 350, вход старт-скрина), сплэш-переход; тесты.
- **V4**: функциональная матрица проверки (verification matrix) — тесты + чек-лист adb.

Ограничение среды (честно): Vista-машины/видео-эталона нет; тайминги shell-анимаций не извлекаются из бинарников — фиксируем реконструкцию, помечая код.
