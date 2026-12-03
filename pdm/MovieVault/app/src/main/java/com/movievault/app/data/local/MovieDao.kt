package com.movievault.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MovieDao {
    @Query("SELECT * FROM movies ORDER BY createdAt DESC, id DESC")
    fun getAllMovies(): Flow<List<MovieEntity>>

    @Query("SELECT * FROM movies WHERE id = :id LIMIT 1")
    fun getMovieById(id: Long): Flow<MovieEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovies(movies: List<MovieEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovie(movie: MovieEntity)

    @Update
    suspend fun updateMovie(movie: MovieEntity): Int

    @Query("DELETE FROM movies WHERE id = :id")
    suspend fun deleteMovie(id: Long)

    @Query("DELETE FROM movies")
    suspend fun deleteAllMovies()

    @Query("SELECT * FROM movies WHERE userId = :userId ORDER BY createdAt DESC, id DESC")
    fun getMoviesForUser(userId: Long): Flow<List<MovieEntity>>

    @Query("SELECT * FROM movies WHERE id = :id AND userId = :userId LIMIT 1")
    fun getMovieByIdForUser(id: Long, userId: Long): Flow<MovieEntity?>

    @Query("SELECT * FROM movies WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getMovieByIdForUserOnce(id: Long, userId: Long): MovieEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoviesForUser(movies: List<MovieEntity>)

    @Query("DELETE FROM movies WHERE userId = :userId")
    suspend fun deleteMoviesForUser(userId: Long)

    @Query("DELETE FROM movies WHERE id = :id AND userId = :userId")
    suspend fun deleteMovieForUser(id: Long, userId: Long)

    @Query("SELECT * FROM movies WHERE userId = :userId")
    suspend fun getMoviesForUserOnce(userId: Long): List<MovieEntity>

    @Query("SELECT * FROM pending_movie_operations WHERE userId = :userId ORDER BY createdAt")
    fun observeOperations(userId: Long): Flow<List<PendingMovieOperation>>

    @Query("SELECT * FROM pending_movie_operations WHERE userId = :userId")
    suspend fun getOperationsOnce(userId: Long): List<PendingMovieOperation>

    @Query("SELECT * FROM pending_movie_operations WHERE userId = :userId AND status = 'PENDING' ORDER BY createdAt")
    suspend fun getPendingOperations(userId: Long): List<PendingMovieOperation>

    @Query("SELECT * FROM pending_movie_operations WHERE userId = :userId AND movieId = :movieId LIMIT 1")
    suspend fun getOperation(userId: Long, movieId: Long): PendingMovieOperation?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveOperation(operation: PendingMovieOperation)

    @Query("DELETE FROM pending_movie_operations WHERE userId = :userId AND movieId = :movieId")
    suspend fun deleteOperation(userId: Long, movieId: Long)

    @Query("UPDATE pending_movie_operations SET status = 'FAILED', attempts = attempts + 1, lastError = :message WHERE userId = :userId AND movieId = :movieId")
    suspend fun markOperationFailed(userId: Long, movieId: Long, message: String)

    @Query("UPDATE pending_movie_operations SET status = 'PENDING', lastError = NULL WHERE userId = :userId AND status = 'FAILED'")
    suspend fun retryFailedOperations(userId: Long)
}
