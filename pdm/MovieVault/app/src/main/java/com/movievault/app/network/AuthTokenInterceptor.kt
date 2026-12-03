package com.movievault.app.network

import com.movievault.app.data.secure.TokenStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

class AuthTokenInterceptor(
    private val tokenStore: TokenStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.header("Authorization") != null) return chain.proceed(request)

        // Read the persisted token on the OkHttp worker thread so every protected request uses the latest session.
        val token = runBlocking { tokenStore.token.first() }
        val authenticatedRequest = token
            ?.takeIf(String::isNotBlank)
            ?.let { request.newBuilder().header("Authorization", "Bearer $it").build() }
            ?: request

        return chain.proceed(authenticatedRequest)
    }
}
