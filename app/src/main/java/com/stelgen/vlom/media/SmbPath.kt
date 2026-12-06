package com.stelgen.vlom.media

/**
 * TASK-06b: чистый хелпер путей SMB (JVM, без jcifs).
 * SmbPathSpec — компоненты smb://[user[:pass]@]host[:port]/share/path;
 * SmbPath — утилиты парсинга/склейки/нормализации.
 */
data class SmbPathSpec(
    val user: String? = null,
    val password: String? = null,
    val host: String,
    val port: Int,
    val share: String,
    val path: String, // без ведущего "/", может быть пустым (корень шары)
)

object SmbPath {

    private const val SMB_PREFIX = "smb://"

    /** Распарсить smb:// URL. Бросает IllegalArgumentException при неверном формате. */
    fun parse(url: String): SmbPathSpec {
        val trimmed = url.trim()
        if (!trimmed.startsWith(SMB_PREFIX, ignoreCase = true)) {
            throw IllegalArgumentException("not an smb URL: $url")
        }
        val rest = trimmed.substring(SMB_PREFIX.length)

        // отделить credentials: user[:pass]@
        var credentials: String? = null
        var hostPart = rest
        val atIdx = rest.indexOf('@')
        if (atIdx >= 0) {
            credentials = rest.substring(0, atIdx)
            hostPart = rest.substring(atIdx + 1)
        }

        // отделить share/path: host[:port]/share/path
        val slashIdx = hostPart.indexOf('/')
        val authority = if (slashIdx >= 0) hostPart.substring(0, slashIdx) else hostPart
        val sharePath = if (slashIdx >= 0) hostPart.substring(slashIdx + 1) else ""

        // authority: host[:port]
        var host = authority
        var port = 445
        val colonIdx = authority.lastIndexOf(':')
        if (colonIdx >= 0 && colonIdx < authority.length - 1) {
            host = authority.substring(0, colonIdx)
            port = authority.substring(colonIdx + 1).toInt()
        }

        // credentials: user[:pass]
        var user: String? = null
        var password: String? = null
        credentials?.let {
            val colon = it.indexOf(':')
            if (colon >= 0) {
                user = it.substring(0, colon)
                password = it.substring(colon + 1)
            } else {
                user = it
            }
        }

        // share: первый сегмент sharePath; остальное — path
        val segments = sharePath.split("/").filter { it.isNotEmpty() }
        val share = if (segments.isEmpty()) "" else segments.first()
        val path = if (segments.size > 1) segments.drop(1).joinToString("/") else ""

        return SmbPathSpec(user = user, password = password, host = host, port = port,
            share = share, path = path)
    }

    /** Построить smb:// URL из компонентов (с credentials, если есть). */
    fun build(smb: SmbPathSpec): String {
        val sb = StringBuilder("smb://")
        val user = smb.user
        if (!user.isNullOrBlank()) {
            sb.append(user)
            if (!smb.password.isNullOrBlank()) sb.append(":").append(smb.password)
            sb.append("@")
        }
        sb.append(smb.host)
        if (smb.port != 445) sb.append(":").append(smb.port)
        sb.append("/").append(smb.share)
        if (smb.path.isNotBlank()) sb.append("/").append(smb.path)
        return sb.toString()
    }

    /** URL для jcifs SmbFile: без credentials (учётка уходит через CIFSContext), со слэшем в конце. */
    fun fileUrl(smb: SmbPathSpec, dirPath: String): String {
        val sb = StringBuilder("smb://")
        sb.append(smb.host)
        if (smb.port != 445) sb.append(":").append(smb.port)
        sb.append("/").append(smb.share)
        val dir = normalize(dirPath)
        if (dir.isNotBlank()) sb.append("/").append(dir)
        sb.append("/")
        return sb.toString()
    }

    /** Нормализовать путь: убрать пустые/точечные сегменты, без ведущего/завершающего "/". */
    fun normalize(path: String): String {
        val segments = path.split("/").filter { it.isNotEmpty() && it != "." }
        val result = mutableListOf<String>()
        for (seg in segments) {
            if (seg == "..") {
                if (result.isNotEmpty()) result.removeAt(result.lastIndex)
            } else {
                result += seg
            }
        }
        return result.joinToString("/")
    }

    /** Родительский путь (без последнего сегмента). */
    fun parent(path: String): String {
        val segments = normalize(path).split("/").filter { it.isNotEmpty() }
        return if (segments.size <= 1) "" else segments.dropLast(1).joinToString("/")
    }

    /** Соединить базовый путь и дочерний сегмент. */
    fun join(base: String, child: String): String {
        val parts = mutableListOf<String>()
        if (base.isNotBlank()) parts += normalize(base)
        if (child.isNotBlank()) parts += normalize(child)
        return parts.joinToString("/")
    }
}
