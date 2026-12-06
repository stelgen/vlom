package com.stelgen.vlom.media

import android.content.Context
import android.content.SharedPreferences

/**
 * TASK-06b: конфигурация SMB в SharedPreferences.
 * Пароль не попадает в логи: toString() маскирует.
 */
data class SmbConfig(
    val host: String = "",
    val share: String = "",
    val user: String = "",
    val password: String = "",
    val enabled: Boolean = false,
) {
    override fun toString(): String =
        "SmbConfig(host=$host, share=$share, user=$user, password=<masked>, enabled=$enabled)"
}

class SmbConfigStore(private val prefs: SharedPreferences) {

    companion object {
        private const val KEY_HOST = "smb_host"
        private const val KEY_SHARE = "smb_share"
        private const val KEY_USER = "smb_user"
        private const val KEY_PASS = "smb_pass"
        private const val KEY_ENABLED = "smb_enabled"

        fun from(context: Context): SmbConfigStore =
            SmbConfigStore(context.getSharedPreferences("vlom_smb", Context.MODE_PRIVATE))
    }

    fun save(config: SmbConfig) {
        prefs.edit()
            .putString(KEY_HOST, config.host)
            .putString(KEY_SHARE, config.share)
            .putString(KEY_USER, config.user)
            .putString(KEY_PASS, config.password)
            .putBoolean(KEY_ENABLED, config.enabled)
            .apply()
    }

    fun load(): SmbConfig = SmbConfig(
        host = prefs.getString(KEY_HOST, "").orEmpty(),
        share = prefs.getString(KEY_SHARE, "").orEmpty(),
        user = prefs.getString(KEY_USER, "").orEmpty(),
        password = prefs.getString(KEY_PASS, "").orEmpty(),
        enabled = prefs.getBoolean(KEY_ENABLED, false),
    )

    /** Спец, если SMB включён и заполнены host+share; иначе null. */
    fun toSpec(): SmbPathSpec? {
        val c = load()
        if (!c.enabled || c.host.isBlank() || c.share.isBlank()) return null
        return SmbPathSpec(
            user = c.user.ifBlank { null },
            password = c.password.ifBlank { null },
            host = c.host,
            port = 445,
            share = c.share,
            path = "",
        )
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
