package com.delfan.tv.data.remote

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

data class StoredSession(
    val userName: String,
    val token: String,
    val displayName: String? = null,
    val subscriptionStatus: String? = null,
    val subscriptionActive: Boolean = false,
)

/**
 * Stores only the account name, server token and non-secret account labels.
 * Passwords are never stored. If encrypted storage cannot be opened, sessions
 * stay in memory instead of falling back to plaintext SharedPreferences.
 */
class SecureSessionStore(context: Context) {

    private val prefs: SharedPreferences? = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.getOrNull()

    @Volatile
    private var memory: StoredSession? = null

    fun load(): StoredSession? {
        val p = prefs ?: return memory
        val userName = p.getString(KEY_USER, null)
        val token = p.getString(KEY_TOKEN, null)
        if (userName.isNullOrBlank() || token.isNullOrBlank()) return memory
        return StoredSession(
            userName = userName,
            token = token,
            displayName = p.getString(KEY_NAME, null),
            subscriptionStatus = p.getString(KEY_SUBSCRIPTION, null),
            subscriptionActive = p.getBoolean(KEY_SUBSCRIPTION_ACTIVE, false),
        )
    }

    fun save(session: StoredSession) {
        memory = session
        val p = prefs ?: return
        p.edit()
            .putString(KEY_USER, session.userName)
            .putString(KEY_TOKEN, session.token)
            .putString(KEY_NAME, session.displayName)
            .putString(KEY_SUBSCRIPTION, session.subscriptionStatus)
            .putBoolean(KEY_SUBSCRIPTION_ACTIVE, session.subscriptionActive)
            .apply()
    }

    fun clear() {
        memory = null
        prefs?.edit()?.clear()?.apply()
    }

    private companion object {
        const val FILE_NAME = "delfan_secure_session"
        const val KEY_USER = "user_name"
        const val KEY_TOKEN = "token"
        const val KEY_NAME = "display_name"
        const val KEY_SUBSCRIPTION = "subscription_status"
        const val KEY_SUBSCRIPTION_ACTIVE = "subscription_active"
    }
}
