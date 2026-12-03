package com.movievault.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.movievault.app.domain.model.CinemaVisit

@Entity(
    tableName = "cinema_visits",
    indices = [Index(value = ["userId", "movieId", "visitedAt"])],
)
data class CinemaVisitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val movieId: Long,
    val cinemaName: String,
    val latitude: Double,
    val longitude: Double,
    val description: String?,
    val visitedAt: Long,
    val userId: Long,
)

fun CinemaVisitEntity.toDomain() = CinemaVisit(
    id = id,
    movieId = movieId,
    cinemaName = cinemaName,
    latitude = latitude,
    longitude = longitude,
    description = description,
    visitedAt = visitedAt,
    userId = userId,
)
