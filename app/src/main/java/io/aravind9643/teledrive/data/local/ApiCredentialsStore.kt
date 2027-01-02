package io.aravind9643.teledrive.data.local

import java.security.SecureRandom
import android.util.Base64
import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import io.aravind9643.teledrive.BuildConfig

data class TelegramApiCredentials(
    val apiId: Int,
    val apiHash: String,
) {
    val isValid: Boolean get() = apiId > 0 && apiHash.length >= 16
}

/**
 * Stores user-provided Telegram API credentials (from my.telegram.org) securely in
 * Android Keystore-backed EncryptedSharedPreferences, falling back to BuildConfig values
 * if provided at build time.
 */
class ApiCredentialsStore(context: Context) {
    private val prefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context.applicationContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context.applicationContext,
                "teledrive_secure_creds",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }.getOrElse {
            context.applicationContext.getSharedPreferences("teledrive_creds_fallback", Context.MODE_PRIVATE)
        }
    }

    fun getCredentials(): TelegramApiCredentials? {
        val savedId = prefs.getInt(KEY_API_ID, 0)
        val savedHash = prefs.getString(KEY_API_HASH, "").orEmpty().trim()
        if (savedId > 0 && savedHash.length >= 16) {
            return TelegramApiCredentials(savedId, savedHash)
        }
        val buildId = BuildConfig.TELEGRAM_API_ID
        val buildHash = BuildConfig.TELEGRAM_API_HASH.trim()
        if (buildId > 0 && buildHash.length >= 16) {
            return TelegramApiCredentials(buildId, buildHash)
        }
        return null
    }

    /**
     * The key TDLib's database is locked with. A database made before there were keys stays without
     * one, since handing TDLib a key it doesn't expect would lock the person out of it.
     */
    fun databaseKey(isNew: Boolean): ByteArray {
        prefs.getString(KEY_DATABASE, null)?.let { return Base64.decode(it, Base64.NO_WRAP) }
        if (!isNew) return ByteArray(0)
        val key = ByteArray(32).also(SecureRandom()::nextBytes)
        // Without the key safely stored the database couldn't be opened again.
        return if (prefs.edit().putString(KEY_DATABASE, Base64.encodeToString(key, Base64.NO_WRAP)).commit()) key else ByteArray(0)
    }

    fun forgetDatabaseKey() { prefs.edit().remove(KEY_DATABASE).commit() }

    fun saveCredentials(apiId: Int, apiHash: String) {
        prefs.edit()
            .putInt(KEY_API_ID, apiId)
            .putString(KEY_API_HASH, apiHash.trim())
            .apply()
    }

    fun clearCredentials() {
        prefs.edit()
            .remove(KEY_API_ID)
            .remove(KEY_API_HASH)
            .apply()
    }

    companion object {
        private const val KEY_DATABASE = "tdlib_database_key"
        private const val KEY_API_ID = "telegram_api_id"
        private const val KEY_API_HASH = "telegram_api_hash"
    }
}
