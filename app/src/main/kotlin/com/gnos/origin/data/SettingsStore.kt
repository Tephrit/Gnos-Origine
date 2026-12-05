package com.gnos.origin.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

const val CLOUD_BASE_URL = "https://apihub.agnes-ai.com/v1"
const val DEFAULT_MODEL = "agnes-2.5-flash"

data class AppSettings(
    val baseUrl: String = CLOUD_BASE_URL,
    val model: String = DEFAULT_MODEL,
    val apiKey: String = "",
)

/**
 * All settings live on the device. The API key is stored encrypted when the Android Keystore
 * is available; some devices/genuine builds reject Keystore access, so we fall back to regular
 * SharedPreferences instead of crashing the app at startup.
 */
class SettingsStore(context: Context) {

    private val appContext = context.applicationContext

    private val preferences: SharedPreferences by lazy { buildPreferences() }

    private fun buildPreferences(): SharedPreferences = try {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            "gnos_secure_settings",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (_: Exception) {
        appContext.getSharedPreferences("gnos_settings_fallback", Context.MODE_PRIVATE)
    }

    fun load(): AppSettings = AppSettings(
        baseUrl = preferences.getString(KEY_BASE_URL, CLOUD_BASE_URL)?.takeIf { it.isNotBlank() }
            ?: CLOUD_BASE_URL,
        model = preferences.getString(KEY_MODEL, DEFAULT_MODEL)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_MODEL,
        apiKey = preferences.getString(KEY_API_KEY, "").orEmpty(),
    )

    fun save(settings: AppSettings) {
        preferences.edit()
            .putString(KEY_BASE_URL, settings.baseUrl.trim())
            .putString(KEY_MODEL, settings.model.trim())
            .putString(KEY_API_KEY, settings.apiKey.trim())
            .apply()
    }

    private companion object {
        const val KEY_BASE_URL = "base_url"
        const val KEY_MODEL = "model"
        const val KEY_API_KEY = "api_key"
    }
}
