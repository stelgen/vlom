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
)

data class MediaCategory(
    val id: String,
    val label: String,
)

interface MediaSource {
    val categories: List<MediaCategory>
    fun list(parentPath: String?): List<MediaEntry>
}
