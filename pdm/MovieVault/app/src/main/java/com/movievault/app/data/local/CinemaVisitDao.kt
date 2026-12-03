package com.movievault.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CinemaVisitDao {
    @Query("SELECT * FROM cinema_visits WHERE userId = :userId AND movieId = :movieId ORDER BY visitedAt DESC, id DESC")
    fun observeVisitsForMovie(userId: Long, movieId: Long): Flow<List<CinemaVisitEntity>>

    @Query("SELECT v.id, v.movieId, v.cinemaName, v.latitude, v.longitude, v.description, v.visitedAt, v.userId, COALESCE(m.title, 'Movie no longer in your collection') AS movieTitle, m.id IS NOT NULL AS movieAvailable FROM cinema_visits AS v LEFT JOIN movies AS m ON m.id = v.movieId AND m.userId = v.userId WHERE v.userId = :userId ORDER BY v.visitedAt DESC, v.id DESC")
    fun observeVisitsWithMovieForUser(userId: Long): Flow<List<CinemaVisitWithMovieRow>>

    @Insert
    suspend fun insertVisit(visit: CinemaVisitEntity): Long

    @Query("UPDATE cinema_visits SET movieId = :newMovieId WHERE movieId = :oldMovieId AND userId = :userId")
    suspend fun reassignVisitsToServerMovie(userId: Long, oldMovieId: Long, newMovieId: Long)

    @Query("DELETE FROM cinema_visits WHERE id = :visitId AND userId = :userId")
    suspend fun deleteVisitForUser(visitId: Long, userId: Long): Int
}

data class CinemaVisitWithMovieRow(
    val id: Long,
    val movieId: Long,
    val cinemaName: String,
    val latitude: Double,
    val longitude: Double,
    val description: String?,
    val visitedAt: Long,
    val userId: Long,
    val movieTitle: String,
    val movieAvailable: Boolean,
)
