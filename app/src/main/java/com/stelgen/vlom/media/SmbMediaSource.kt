package com.stelgen.vlom.media

import jcifs.CIFSContext
import jcifs.config.PropertyConfiguration
import jcifs.context.BaseContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbFile
import java.io.IOException
import java.util.Properties

/**
 * TASK-06b: источник медиаконтента SMB через jcifs-ng.
 * Credentials НЕ попадают в URL/логи — только через CIFSContext.
 * Реальный API jcifs-ng 2.1.10: BaseContext(Configuration),
 * NtlmPasswordAuthenticator(domain, user, pass), withCredentials(),
 * withGuestCrendentials() (имя с опечаткой — такое в библиотеке).
 */
class SmbMediaSource(private val spec: SmbPathSpec) : MediaSource {

    override val categories: List<MediaCategory> =
        listOf(MediaCategory("smb", "SMB: ${spec.share}"))

    override fun list(parentPath: String?): List<MediaEntry> {
        val ctx = buildContext()
        val dirPath = SmbPath.normalize(parentPath ?: "")
        val url = SmbPath.fileUrl(spec, dirPath)
        val dir = SmbFile(url, ctx)
        if (!dir.exists()) throw IOException("SMB path not found: $url")
        if (!dir.isDirectory) throw IOException("SMB path is not a directory: $url")

        return dir.listFiles().orEmpty().mapNotNull { file ->
            val name = file.name.removeSuffix("/")
            if (name.isBlank()) {
                null
            } else {
                val type = if (file.isDirectory) MediaType.FOLDER else MediaType.FILE
                val size = if (type == MediaType.FILE) file.length() else null
                MediaEntry(name = name, type = type,
                    path = SmbPath.join(dirPath, name), size = size)
            }
        }
    }

    private fun buildContext(): CIFSContext {
        val base = BaseContext(PropertyConfiguration(Properties()))
        val user = spec.user
        return if (user.isNullOrBlank()) {
            base.withGuestCrendentials()
        } else {
            base.withCredentials(NtlmPasswordAuthenticator("", user, spec.password ?: ""))
        }
    }
}
