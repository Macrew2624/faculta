package com.movievault.app.data.preferences

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.nio.charset.StandardCharsets

private val Context.movieVaultPreferences by preferencesDataStore(name = "secure_session")

/** Preferences/DataStore facade. JWT values remain AES-GCM encrypted with a Keystore key. */
open class PreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.movieVaultPreferences

    private companion object {
        val encryptedJwtKey = stringPreferencesKey("encrypted_jwt")
        val userIdKey = longPreferencesKey("user_id")
        val usernameKey = stringPreferencesKey("username")
        val loggedInKey = booleanPreferencesKey("is_logged_in")
        val darkThemeKey = booleanPreferencesKey("dark_theme")
        val notificationsEnabledKey = booleanPreferencesKey("movie_notifications_enabled")
        val lastSyncKey = longPreferencesKey("last_successful_sync")
        val lastKnownNetworkOnlineKey = booleanPreferencesKey("last_known_network_online")
    }

    /** Existing interceptor-facing flow retained for compatibility with TokenStore. */
    val token: Flow<String?> = dataStore.data
        .map { preferences -> preferences[encryptedJwtKey]?.let(::decryptSafely) }
        .flowOn(Dispatchers.IO)

    val userId: Flow<Long?> = dataStore.data.map { preferences ->
        preferences[userIdKey] ?: preferences[encryptedJwtKey]?.let(::decryptSafely)?.let(::userIdFromJwt)
    }.flowOn(Dispatchers.IO)

    val username: Flow<String?> = dataStore.data.map { preferences ->
        preferences[usernameKey] ?: preferences[encryptedJwtKey]?.let(::decryptSafely)?.let(::usernameFromJwt)
    }.flowOn(Dispatchers.IO)

    val isLoggedIn: Flow<Boolean> = dataStore.data.map { preferences ->
        val storedJwt = preferences[encryptedJwtKey]?.let(::decryptSafely)
        (preferences[loggedInKey] ?: !storedJwt.isNullOrBlank()) && !storedJwt.isNullOrBlank()
    }.flowOn(Dispatchers.IO)

    val darkThemeEnabled: Flow<Boolean> = dataStore.data
        .map { it[darkThemeKey] ?: true }
        .flowOn(Dispatchers.IO)

    val notificationsEnabled: Flow<Boolean> = dataStore.data
        .map { it[notificationsEnabledKey] ?: false }
        .flowOn(Dispatchers.IO)

    val lastSuccessfulSyncAt: Flow<Long?> = dataStore.data
        .map { it[lastSyncKey] }
        .flowOn(Dispatchers.IO)

    val lastKnownNetworkOnline: Flow<Boolean?> = dataStore.data
        .map { it[lastKnownNetworkOnlineKey] }
        .flowOn(Dispatchers.IO)

    suspend fun saveSession(token: String, userId: Long, username: String) {
        val encryptedJwt = withContext(Dispatchers.IO) { encrypt(token) }
        dataStore.edit { preferences ->
            preferences[encryptedJwtKey] = encryptedJwt
            preferences[userIdKey] = userId
            preferences[usernameKey] = username
            preferences[loggedInKey] = true
        }
    }

    /** Backward-compatible entry point for any caller that only has a JWT. */
    suspend fun saveToken(token: String) {
        val claims = jwtClaims(token)
        val userId = claims?.optString("sub")?.toLongOrNull()
            ?: throw IllegalArgumentException("The token does not include a user ID.")
        val username = claims.optString("username")
        saveSession(token, userId, username)
    }

    suspend fun clearAuthentication() {
        dataStore.edit { preferences ->
            preferences.remove(encryptedJwtKey)
            preferences.remove(userIdKey)
            preferences.remove(usernameKey)
            preferences[loggedInKey] = false
        }
    }

    /** Retained for existing AuthRepository and logout call sites. */
    suspend fun clearToken() = clearAuthentication()

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        dataStore.edit { it[darkThemeKey] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[notificationsEnabledKey] = enabled }
    }

    suspend fun setLastKnownNetworkOnline(online: Boolean) {
        dataStore.edit { it[lastKnownNetworkOnlineKey] = online }
    }

    /** Atomically deduplicates notification events across worker retries and process restarts. */
    suspend fun claimNotificationEvent(category: String, eventId: String): Boolean {
        var isNewEvent = false
        val key = stringPreferencesKey("last_notification_event_$category")
        dataStore.edit { preferences ->
            if (preferences[key] != eventId) {
                preferences[key] = eventId
                isNewEvent = true
            }
        }
        return isNewEvent
    }

    suspend fun recordSuccessfulSync(timestampMillis: Long = System.currentTimeMillis()) {
        dataStore.edit { it[lastSyncKey] = timestampMillis }
    }

    suspend fun readToken(): String? = token.first()

    /** A worker skips absent or expired sessions without changing the durable movie outbox. */
    suspend fun hasUsableSession(nowEpochSeconds: Long = System.currentTimeMillis() / 1_000L): Boolean {
        val storedToken = readToken()?.takeIf(String::isNotBlank) ?: return false
        val expiresAt = jwtClaims(storedToken)?.optLong("exp") ?: 0L
        return expiresAt == 0L || expiresAt > nowEpochSeconds
    }

    private fun encrypt(plainText: String): String =
        com.movievault.app.data.secure.JwtCipher.encrypt(plainText)

    private fun decryptSafely(encoded: String): String? =
        runCatching { com.movievault.app.data.secure.JwtCipher.decrypt(encoded) }.getOrNull()

    private fun userIdFromJwt(token: String): Long? = jwtClaims(token)?.optString("sub")?.toLongOrNull()

    private fun usernameFromJwt(token: String): String? = jwtClaims(token)?.optString("username")?.takeIf(String::isNotBlank)

    private fun jwtClaims(token: String): JSONObject? = runCatching {
        val payload = token.split('.').getOrNull(1) ?: return null
        val decoded = Base64.decode(payload, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        JSONObject(String(decoded, StandardCharsets.UTF_8))
    }.getOrNull()
}
