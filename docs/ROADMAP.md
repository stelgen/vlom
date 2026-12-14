# ROADMAP — VLOM (клон Vista Media Center для Android TV)

Точка отсчёта: `13b2739+` (v7). Сборка: 149 unit-тестов, 0 падений. Гит: `~/vlom` → `origin/main`.

## Статус паритета (см. docs/PARITY-AUDIT.md)

| Блок | Статус |
|---|---|
| Ассеты (PNG/WAV/MCML) | ✅ байт-в-байт, md5-гейт |
| Звук: hover/click/enter/leave | ✅ (V2/V4/V7) |
| Анимации: единый VistaMotion | ✅ (V3) |
| Старт-переход | ✅ entryTransition (V6) |
| Дефолтные тайтлы (Wink/Jellyfin/YouTube/Play Store) | ✅ (V1) |
| QUICKLINK bins | ⚠️ известное ограничение TASK-01, фолбэк Blue (тест V5) |
| Тайминги shell | ⚠️ реконструкция (180/350 easeOutCubic), докрутка по видео-эталону |

## Выполнено (v1–v7)

- v1: DefaultUserTiles (пакет+лейбл fallback, hidden если нет пакета), prune-семантика, резолв на load.
- v2: PAGE_LEAVE на back из home.
- v3: VistaMotion — единый источник таймингов/кривых.
- v4: PAGE_LEAVE на выход из медиабраузера.
- v5: тест quicklink bins fallback.
- v6: аудит A-2 закрыт (entryTransition = старт-переход).
- v7: PAGE_ENTER на входе в Media/Weather/Frigate.

## Дальше (приоритет)

1. **L-1: QUICKLINK bins — реальный маппинг** (TASK-01): вывести соответствие bins ↔ скины из корпуса blue (quicklink.*.BIN → ссылки на пакеты/активити эталона), подключить к ThemeManager вместо фолбэка. Тест: bins для pink/pink.white содержат не только blue. **Статус R-1 (08.12): закрыт другим путём — PN.bin = контейнер с PNG, все 2274 PNG упакованы (pack_pn_bins.py), тесты полноты скинов стоят.**
2. **Рендер MCML 1:1 в McmlView** (R-4): свалка рендер-фич по очереди — фокус-модель по MCML-группам, скролл, media-плейхолдеры. Критерий: страница Settings рендерится пиксель-в-пиксель против разметки. + **R-7 (14.12): HomeView получил тач-ввод (HomeTouch: tap=фокус/активация, свайп=движение полосы), интро-джингл ORIG_INTRO на холодном старте, фикс loadAll для mcml/*-ассетов (баг R-2: ORIG_* никогда не грузились).**
3. **Экран запуска тайтла**: анимация перехода home → приложение (PageTransition EXIT + звук) — сейчас только звук.
4. **Скринсейвер-интеграция**: VistaDream запуск по таймауту простоя (SettingsActivity → системный daydream intent) + звук уход/возврат.
5. **VideоRouter**: довести веб-тайтлы до прямых ссылок видео (YouTube встроенный плеер).
6. **Release-сборка**: minify-исключения для MCML-парсера, versionName по ТЗ, подпись, changelog.

## Честные ограничения

- Видеоматериалов Vista MCE нет — тайминги реконструированы (помечены VistaMotion + S-2).
- QUICKLINK bins в эталоне — бинарные ресурсы; извлечение требует парсера BINS (backlog п.1).
