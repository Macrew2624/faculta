package com.movievault.app.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

data class MovieDto(
    val id: Long,
    val title: String,
    val director: String? = null,
    val genre: String? = null,
    val releaseYear: Int? = null,
    val rating: Double? = null,
    val description: String? = null,
    val posterUrl: String? = null,
    val watched: Boolean = false,
    val createdAt: String? = null,
    val userId: Long,
)

data class MovieWriteRequest(
    val title: String,
    val director: String? = null,
    val genre: String? = null,
    val releaseYear: Int? = null,
    val rating: Double? = null,
    val description: String? = null,
    val posterUrl: String? = null,
    val watched: Boolean = false,
)

data class MovieListEnvelope(
    val success: Boolean = false,
    val data: List<MovieDto>? = null,
    val error: ApiError? = null,
)

data class MovieEnvelope(
    val success: Boolean = false,
    val data: MovieDto? = null,
    val error: ApiError? = null,
)

data class MovieDeleteEnvelope(
    val success: Boolean = false,
    val data: DeletedMovie? = null,
    val error: ApiError? = null,
)

data class DeletedMovie(val id: Long)

interface MovieApi {
    @GET("api/movies")
    suspend fun getMovies(): Response<MovieListEnvelope>

    @GET("api/movies/{id}")
    suspend fun getMovie(@Path("id") id: Long): Response<MovieEnvelope>

    @POST("api/movies")
    suspend fun addMovie(@Body request: MovieWriteRequest): Response<MovieEnvelope>

    @PUT("api/movies/{id}")
    suspend fun updateMovie(@Path("id") id: Long, @Body request: MovieWriteRequest): Response<MovieEnvelope>

    @DELETE("api/movies/{id}")
    suspend fun deleteMovie(@Path("id") id: Long): Response<MovieDeleteEnvelope>
}
