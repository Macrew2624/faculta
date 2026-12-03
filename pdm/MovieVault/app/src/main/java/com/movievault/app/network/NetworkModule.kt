package com.movievault.app.network

import com.movievault.app.BuildConfig
import com.movievault.app.data.remote.AuthApi
import com.movievault.app.data.remote.MovieApi
import com.movievault.app.data.secure.TokenStore
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object NetworkModule {
    private fun retrofit(tokenStore: TokenStore): Retrofit {
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthTokenInterceptor(tokenStore))
            .build()

        return Retrofit.Builder()
            .baseUrl(BuildConfig.MOVIEVAULT_API_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    fun authApi(tokenStore: TokenStore): AuthApi = retrofit(tokenStore).create(AuthApi::class.java)

    fun movieApi(tokenStore: TokenStore): MovieApi = retrofit(tokenStore).create(MovieApi::class.java)
}
