package com.movievault.app.domain.model

data class Movie(
    val id: Long,
    val title: String,
    val director: String?,
    val genre: String?,
    val releaseYear: Int?,
    val rating: Double?,
    val description: String?,
    val posterUrl: String?,
    val watched: Boolean,
    val createdAt: String?,
    val userId: Long,
)

data class MovieInput(
    val title: String,
    val director: String?,
    val genre: String?,
    val releaseYear: Int?,
    val rating: Double?,
    val description: String?,
    val posterUrl: String?,
    val watched: Boolean,
)
