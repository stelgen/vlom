package com.stelgen.vlom.media

/**
 * TASK-06: чистая логика навигации, сортировки и кодирования путей.
 * Тестируется в JVM без Android-зависимостей.
 */
object MediaNavigator {

    /** Папки первыми, затем по имени без учёта регистра. */
    fun sortEntries(entries: List<MediaEntry>): List<MediaEntry> =
        entries.sortedWith(compareBy({ it.type != MediaType.FOLDER }, { it.name.lowercase() }))

    /** Добавить сегмент в стек навигации. */
    fun push(stack: List<String>, segment: String): List<String> = stack + segment

    /** Удалить последний сегмент из стека навигации. */
    fun pop(stack: List<String>): List<String> =
        if (stack.isEmpty()) emptyList() else stack.dropLast(1)

    /** Закодировать сегменты в один путь. */
    fun encodePath(segments: List<String>): String = segments.joinToString("/")

    /** Декодировать путь в сегменты. */
    fun decodePath(path: String): List<String> =
        if (path.isBlank()) emptyList() else path.split("/").filter { it.isNotEmpty() }

    /** Найти категорию по первому сегменту пути. */
    fun findCategory(segments: List<String>, categories: List<MediaCategory>): MediaCategory? =
        segments.firstOrNull()?.let { id -> categories.find { it.id == id } }
}
