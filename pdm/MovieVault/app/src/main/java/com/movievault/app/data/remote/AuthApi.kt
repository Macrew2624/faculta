package com.movievault.app.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

data class RegisterRequest(
    val username: String,
    val email: String,
    val password: String,
)

data class LoginRequest(
    val email: String,
    val password: String,
)

data class AuthEnvelope(
    val success: Boolean = false,
    val data: AuthData? = null,
    val error: ApiError? = null,
)

data class AuthData(
    val user: AuthUser? = null,
    val token: String? = null,
)

data class AuthUser(
    val id: Long,
    val username: String,
    val email: String,
)

data class ApiError(
    val code: String? = null,
    val message: String? = null,
)

interface AuthApi {
    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthEnvelope>

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthEnvelope>
}
