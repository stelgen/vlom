# VLOM: R8-правила для фазы 0 — пусто, заполним при подключении MCML-парсера
# (рефлексия появляется в фазе 1 — тогда же добавим keep-правила)

# V12: slf4j (транзитивная) — биндинг не нужен на Android, логирование NOOP
-dontwarn org.slf4j.impl.StaticLoggerBinder
-dontwarn org.slf4j.spi.SLF4JServiceProvider
