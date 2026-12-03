package com.movievault.app.repository

import com.movievault.app.data.remote.AuthApi
import com.movievault.app.data.remote.AuthData
import com.movievault.app.data.remote.LoginRequest
import com.movievault.app.data.remote.RegisterRequest
import com.movievault.app.data.secure.TokenStore
import org.json.JSONObject
import retrofit2.Response
import java.io.IOException

class AuthRepository(
    private val authApi: AuthApi,
    private val tokenStore: TokenStore,
) {
    suspend fun login(email: String, password: String) {
        val response = authApi.login(LoginRequest(email = email.trim(), password = password))
        val data = response.requireData()
        val token = data.token?.takeIf(String::isNotBlank)
            ?: throw AuthException("The server did not return an authentication token.")
        val user = data.user ?: throw AuthException("The server did not return account information.")
        tokenStore.saveSession(token, user.id, user.username)
    }

    suspend fun register(username: String, email: String, password: String) {
        // Registration intentionally returns to Login; the JWT from register is not persisted.
        val response = authApi.register(
            RegisterRequest(username = username.trim(), email = email.trim(), password = password),
        )
        response.requireData()
    }

    suspend fun logout() = tokenStore.clearToken()

    private fun Response<com.movievault.app.data.remote.AuthEnvelope>.requireData(): AuthData {
        if (!isSuccessful) {
            val message = errorBody()?.string()?.let(::errorMessage)
            throw AuthException(message ?: "The request failed (${code()}).")
        }
        val body = body() ?: throw AuthException("The server returned an empty response.")
        if (!body.success) throw AuthException(body.error?.message ?: "The request could not be completed.")
        return body.data ?: throw AuthException("The server returned an incomplete response.")
    }

    private fun errorMessage(json: String): String? = runCatching {
        JSONObject(json).getJSONObject("error").optString("message").takeIf(String::isNotBlank)
    }.getOrNull()
}

class AuthException(message: String) : Exception(message)

fun Throwable.toAuthMessage(): String = when (this) {
    is AuthException -> message ?: "Authentication failed."
    is IOException -> "Could not reach MovieVault. Check that the backend is running and try again."
    else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong. Please try again."
}
