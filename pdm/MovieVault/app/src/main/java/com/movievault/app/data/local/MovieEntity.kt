package com.movievault.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "movies",
    indices = [Index(value = ["userId"])],
)
data class MovieEntity(
    @PrimaryKey val id: Long,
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

/** Durable outbox entry; create and edit payloads are held in the matching movie row. */
@Entity(
    tableName = "pending_movie_operations",
    primaryKeys = ["userId", "movieId"],
    indices = [Index(value = ["userId", "status", "createdAt"])],
)
data class PendingMovieOperation(
    val userId: Long,
    val movieId: Long,
    val operationType: String,
    val status: String = PENDING,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
    val attempts: Int = 0,
    val lastError: String? = null,
) {
    companion object {
        const val ADD = "ADD"
        const val UPDATE = "UPDATE"
        const val DELETE = "DELETE"
        const val PENDING = "PENDING"
        const val FAILED = "FAILED"
    }
}
