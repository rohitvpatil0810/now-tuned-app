package net.rohitpatil.nowtuned.data.local

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import net.rohitpatil.nowtuned.BuildConfig
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runtime sync settings, mirroring the Chrome extension popup: the server
 * URL and write token are stored locally and can be changed without a
 * rebuild. The stored URL wins over the build-time [BuildConfig.API_BASE_URL]
 * default; clearing it falls back to that default. Never hardcode a token.
 */
@Singleton
class SyncSettingsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Effective server base URL (no trailing slash), e.g. http://localhost:8080 */
    val serverUrl: String
        get() = normalizeServerUrl(prefs.getString(KEY_SERVER_URL, null))
            ?: normalizeServerUrl(BuildConfig.API_BASE_URL)
            ?: DEFAULT_SERVER_URL

    /** Write token for "Authorization: Bearer <token>", or null if unset. */
    val token: String?
        get() = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }

    /** Private listening session: when true, nothing is synced to the server. */
    val privateSession: Boolean
        get() = prefs.getBoolean(KEY_PRIVATE_SESSION, false)

    fun setPrivateSession(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PRIVATE_SESSION, enabled).apply()
    }

    /** Stable UUID generated once per install (server ClientInfo.clientId). */
    val clientId: String
        get() = prefs.getString(KEY_CLIENT_ID, null) ?: UUID.randomUUID().toString()
            .also { prefs.edit().putString(KEY_CLIENT_ID, it).apply() }

    val deviceId: String by lazy {
        @Suppress("HardwareIds")
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?: "${Build.MANUFACTURER}-${Build.MODEL}"
    }

    /** Empty URL/token clears the stored value (falls back to defaults). */
    fun save(serverUrl: String, token: String) {
        val editor = prefs.edit()
        val url = normalizeServerUrl(serverUrl)
        if (url != null) editor.putString(KEY_SERVER_URL, url)
        else editor.remove(KEY_SERVER_URL)
        val trimmedToken = token.trim()
        if (trimmedToken.isNotEmpty()) editor.putString(KEY_TOKEN, trimmedToken)
        else editor.remove(KEY_TOKEN)
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "sync_settings"
        private const val KEY_SERVER_URL = "syncServerUrl"
        private const val KEY_TOKEN = "syncWriteToken"
        private const val KEY_CLIENT_ID = "syncClientId"
        private const val KEY_PRIVATE_SESSION = "privateSession"
        const val DEFAULT_SERVER_URL = "http://localhost:8080"

        fun normalizeServerUrl(url: String?): String? =
            url?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() && it != "null" }

        /** Retrofit requires the base URL to end with "/". */
        fun withTrailingSlash(url: String): String =
            if (url.endsWith("/")) url else "$url/"
    }
}
