package com.stelgen.vlom.media

import jcifs.NtlmPasswordAuthenticator
import jcifs.context.BaseContext
import jcifs.config.PropertyConfiguration
import jcifs.smb.SmbFile

/**
 * TASK-06b: источник медиаконтента SMB через jcifs-ng.
 * CIFSContext конфигурируется через BaseContext + NtlmPasswordAuthenticator
 * (credentials не попадают в логи). Ошибки -> IOException, UI уже имеет
 * мягкий экран. URL SmbFileには trailing slash для директорий.
 */
class SmbMediaSource(private val smbPath: SmbPath) : MediaSource {

    override val categories: List<MediaCategory> =
        listOf(MediaCategory("smb", "SMB: ${smbPath.share}"))

    override fun list(parentPath: String?): List<MediaEntry> {
        val ctx = buildContext()
        val dirPath = SmbPath.normalize(parentPath ?: "")
        val url = "smb://" + authority() + "/" + smbPath.share + "/" +
            (if (dirPath.isNotBlank()) dirPath + "/" else "")
        val dir = SmbFile(url, ctx)
        if (!dir.exists()) throw java.io.IOException("SMB path not found: $url")
        if (!dir.isDirectory) throw java.io.IOException("SMB path is not a directory: $url")

        return dir.listFiles().mapNotNull { file ->
            val name = file.getName()
            if (name.isBlank() || name == "." || name == "..") null
            else {
                val type = if (file.isDirectory) MediaType.FOLDER else MediaType.FILE
                val size = if (type == MediaType.FILE) file.length() else null
                MediaEntry(name = name, type = type,
                    path = SmbPath.join(dirPath, name), size = size)
            }
        }
    }

    private fun authority(): String {
        val sb = StringBuilder(smbPath.host)
        if (smbPath.port != 445) sb.append(":").append(smbPath.port)
        return sb.toString()
    }

    private fun buildContext(): jcifs.context.CIFSContext {
        val props = PropertyConfiguration()
        if (smbPath.port != 445) {
            props.set("jcifs.tcp.port", smbPath.port.toString())
        }
        val base = BaseContext(props)
        return if (smbPath.user.isNotBlank()) {
            val auth = NtlmPasswordAuthenticator("", smbPath.user, smbPath.password ?: "")
            base.withCredentials(auth)
        } else {
            base.withGuestCreds()
        }
    }
}
