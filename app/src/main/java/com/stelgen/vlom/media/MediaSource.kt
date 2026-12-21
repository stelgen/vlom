package com.stelgen.vlom.media

/**
 * TASK-06: источник медиаконтента.
 * Чистый интерфейс без Android-зависимостей — реализация изолирует ContentResolver.
 * SMB-клиент будет добавлен вторым шагом после согласования зависимости.
 */
enum class MediaType { FOLDER, FILE }

data class MediaEntry(
    val name: String,
    val type: MediaType,
    val path: String,
    val size: Long? = null,
    val meta: String? = null,          // R-9: "исполнитель · альбом" (музыка)
    val durationMs: Long? = null,      // R-9: длительность (музыка/видео)
)

data class MediaCategory(
    val id: String,
    val label: String,
)

interface MediaSource {
    val categories: List<MediaCategory>
    fun list(parentPath: String?): List<MediaEntry>
}
