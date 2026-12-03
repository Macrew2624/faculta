package com.movievault.app.domain.model

data class CinemaVisit(
    val id: Long,
    val movieId: Long,
    val cinemaName: String,
    val latitude: Double,
    val longitude: Double,
    val description: String?,
    val visitedAt: Long,
    val userId: Long,
)

data class CinemaMapVisit(
    val id: Long,
    val movieId: Long,
    val cinemaName: String,
    val latitude: Double,
    val longitude: Double,
    val description: String?,
    val visitedAt: Long,
    val movieTitle: String,
    val movieAvailable: Boolean = true,
)
