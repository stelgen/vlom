package com.stelgen.vlom.media

import android.content.ContentResolver
import android.database.Cursor
import android.provider.MediaStore
import android.content.res.Resources
import com.stelgen.vlom.R

/**
 * TASK-06: локальный источник медиаконтента на базе MediaStore.
 * ContentResolver-взаимодействие изолировано здесь; чистая логика (сортировка,
 * стек навигации, кодирование путей) — в MediaNavigator.
 * SMB — отдельным шагом после согласования зависимости.
 */
class LocalMediaSource(
    private val resolver: ContentResolver,
    private val resources: Resources,
) : MediaSource {

    override val categories: List<MediaCategory> = listOf(
        MediaCategory("music", resources.getString(R.string.media_category_music)),
        MediaCategory("video", resources.getString(R.string.media_category_video)),
        MediaCategory("pictures", resources.getString(R.string.media_category_pictures)),
    )

    override fun list(parentPath: String?): List<MediaEntry> {
        val segments = MediaNavigator.decodePath(parentPath ?: "")

        // Корень: возвращаем категории как папки
        if (segments.isEmpty()) {
            return categories.map { cat ->
                MediaEntry(name = cat.label, type = MediaType.FOLDER, path = cat.id)
            }
        }

        // Внутри категории: файлы из MediaStore
        val category = MediaNavigator.findCategory(segments, categories)
        if (category == null) return emptyList()

        val uri = when (category.id) {
            "music" -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            "video" -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            "pictures" -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            else -> return emptyList()
        }

        val projection = arrayOf(
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATA,
        )

        return try {
            resolver.query(
                uri, projection, null, null,
                "${MediaStore.MediaColumns.DISPLAY_NAME} ASC",
            ).use { cursor ->
                if (cursor == null) emptyList() else buildEntries(cursor)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun buildEntries(cursor: Cursor): List<MediaEntry> {
        val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
        val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
        val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
        return (0 until cursor.count).mapNotNull {
            cursor.moveToPosition(it)
            val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "" else ""
            val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else null
            val data = if (dataIdx >= 0) cursor.getString(dataIdx) ?: "" else ""
            if (name.isBlank()) null
            else MediaEntry(name = name, type = MediaType.FILE, path = data, size = size)
        }
    }
}
