package com.movievault.app.repository

import androidx.room.withTransaction
import com.movievault.app.data.local.MovieDao
import com.movievault.app.data.local.MovieDatabase
import com.movievault.app.data.local.MovieEntity
import com.movievault.app.data.local.PendingMovieOperation
import com.movievault.app.data.local.toDomain
import com.movievault.app.data.local.toEntity
import com.movievault.app.data.preferences.PreferencesRepository
import com.movievault.app.data.remote.MovieApi
import com.movievault.app.data.remote.MovieDto
import com.movievault.app.data.remote.MovieWriteRequest
import com.movievault.app.domain.model.Movie
import com.movievault.app.domain.model.MovieInput
import com.movievault.app.network.NetworkMonitor
import com.movievault.app.network.MovieSyncScheduler
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import retrofit2.Response

data class MovieSyncStatus(
    val isOnline: Boolean = false,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val failureMessage: String? = null,
    val lastSuccessfulSyncAt: Long? = null,
)

interface MovieRepository {
    fun getMovies(): Flow<List<Movie>>
    fun observeSyncStatus(): Flow<MovieSyncStatus>
    suspend fun refreshMovies()
    suspend fun retryFailedSync()
    suspend fun getMovie(id: Long): Movie
    suspend fun addMovie(input: MovieInput): Movie
    suspend fun updateMovie(id: Long, input: MovieInput): Movie
    suspend fun deleteMovie(id: Long)
}

/** Room is the source read by the UI; writes enter a persistent outbox before network sync. */
class ApiMovieRepository(
    private val api: MovieApi,
    private val movieDao: MovieDao,
    private val movieDatabase: MovieDatabase,
    private val tokenStore: PreferencesRepository,
    private val connectivity: NetworkMonitor,
    private val scheduler: MovieSyncScheduler,
) : MovieRepository {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getMovies(): Flow<List<Movie>> = tokenStore.userId.flatMapLatest { userId ->
        if (userId == null) flowOf(emptyList())
        else movieDao.getMoviesForUser(userId).map { entities -> entities.map(MovieEntity::toDomain) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSyncStatus(): Flow<MovieSyncStatus> {
        val operations = tokenStore.userId.flatMapLatest { userId ->
            if (userId == null) flowOf(emptyList()) else movieDao.observeOperations(userId)
        }
        return combine(operations, connectivity.observe(), tokenStore.lastSuccessfulSyncAt) { pending, online, lastSync ->
            MovieSyncStatus(
                isOnline = online,
                pendingCount = pending.size,
                failedCount = pending.count { it.status == PendingMovieOperation.FAILED },
                failureMessage = pending.firstOrNull { it.status == PendingMovieOperation.FAILED }?.lastError,
                lastSuccessfulSyncAt = lastSync,
            )
        }
    }

    override suspend fun refreshMovies() {
        if (!connectivity.isOnline()) return
        val userId = currentUserId()
        val body = api.getMovies().requireBody()
        if (!body.success) throw MovieApiException(body.error?.message ?: "Could not load your movies.")
        val movies = body.data ?: throw MovieApiException("The server returned an incomplete movie list.")
        if (movies.any { it.userId != userId }) throw MovieApiException("The server returned movies for another account.")

        movieDatabase.withTransaction {
            val pendingIds = movieDao.getOperationsOnce(userId).map { it.movieId }.toSet()
            val serverMovies = movies.associateBy { it.id }
            // Merge instead of replacing: pending rows and tombstones always win over stale server data.
            movies.filterNot { it.id in pendingIds }.forEach { movieDao.insertMovie(it.toEntity()) }
            movieDao.getMoviesForUserOnce(userId)
                .filter { it.id !in serverMovies && it.id !in pendingIds }
                .forEach { movieDao.deleteMovieForUser(it.id, userId) }
        }
        if (movieDao.getOperationsOnce(userId).isEmpty()) {
            tokenStore.recordSuccessfulSync()
        }
    }

    override suspend fun retryFailedSync() {
        val userId = currentUserId()
        movieDao.retryFailedOperations(userId)
        scheduler.enqueue()
    }

    override suspend fun getMovie(id: Long): Movie {
        val userId = currentUserId()
        val cached = movieDao.getMovieByIdForUser(id, userId).first()
        val operation = movieDao.getOperation(userId, id)
        if (operation != null || !connectivity.isOnline()) {
            return cached?.toDomain() ?: throw MovieApiException("This movie is not available offline yet.")
        }
        return try {
            val body = api.getMovie(id).requireBody()
            if (!body.success) throw MovieApiException(body.error?.message ?: "Could not load this movie.")
            val movie = body.data?.toDomain() ?: throw MovieApiException("The server returned an incomplete movie.")
            requireOwner(movie, userId)
            movieDao.insertMovie(movie.toEntity())
            movie
        } catch (error: CancellationException) {
            throw error
        } catch (error: IOException) {
            cached?.toDomain() ?: throw error
        }
    }

    /** Mutations are committed locally first and survive process death while WorkManager waits. */
    override suspend fun addMovie(input: MovieInput): Movie {
        val userId = currentUserId()
        val now = System.currentTimeMillis()
        val id = nextLocalId()
        val movie = Movie(
            id = id,
            title = input.title,
            director = input.director,
            genre = input.genre,
            releaseYear = input.releaseYear,
            rating = input.rating,
            description = input.description,
            posterUrl = input.posterUrl,
            watched = input.watched,
            createdAt = now.toString(),
            userId = userId,
        )
        movieDatabase.withTransaction {
            movieDao.insertMovie(movie.toEntity())
            movieDao.saveOperation(PendingMovieOperation(userId, id, PendingMovieOperation.ADD))
        }
        scheduler.enqueue()
        return movie
    }

    override suspend fun updateMovie(id: Long, input: MovieInput): Movie {
        val userId = currentUserId()
        val existing = movieDao.getMovieByIdForUser(id, userId).first()
            ?: throw MovieApiException("This movie is not in your local collection.")
        val updated = existing.copy(
            title = input.title,
            director = input.director,
            genre = input.genre,
            releaseYear = input.releaseYear,
            rating = input.rating,
            description = input.description,
            posterUrl = input.posterUrl,
            watched = input.watched,
        )
        movieDatabase.withTransaction {
            movieDao.insertMovie(updated)
            val current = movieDao.getOperation(userId, id)
            movieDao.saveOperation(
                PendingMovieOperation(
                    userId = userId,
                    movieId = id,
                    operationType = if (current?.operationType == PendingMovieOperation.ADD) PendingMovieOperation.ADD else PendingMovieOperation.UPDATE,
                    status = PendingMovieOperation.PENDING,
                    createdAt = current?.createdAt ?: System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    attempts = current?.attempts ?: 0,
                ),
            )
        }
        scheduler.enqueue()
        return updated.toDomain()
    }

    override suspend fun deleteMovie(id: Long) {
        val userId = currentUserId()
        movieDatabase.withTransaction {
            val current = movieDao.getOperation(userId, id)
            movieDao.deleteMovieForUser(id, userId)
            if (current?.operationType == PendingMovieOperation.ADD) {
                // A create that never reached the server can be canceled locally.
                movieDao.deleteOperation(userId, id)
            } else {
                movieDao.saveOperation(
                    PendingMovieOperation(
                        userId = userId,
                        movieId = id,
                        operationType = PendingMovieOperation.DELETE,
                        createdAt = current?.createdAt ?: System.currentTimeMillis(),
                    ),
                )
            }
        }
        scheduler.enqueue()
    }

    /** Uploads queued changes in order. Permanent conflicts remain visible as FAILED outbox rows. */
    suspend fun synchronizePendingChanges(userId: Long) {
        if (tokenStore.userId.first() != userId) return
        for (operation in movieDao.getPendingOperations(userId)) {
            try {
                when (operation.operationType) {
                    PendingMovieOperation.ADD -> syncAdd(operation)
                    PendingMovieOperation.UPDATE -> syncUpdate(operation)
                    PendingMovieOperation.DELETE -> syncDelete(operation)
                    else -> movieDao.markOperationFailed(userId, operation.movieId, "Unknown pending operation.")
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: AuthenticationRequiredException) {
                throw error
            } catch (error: RetryableSyncException) {
                throw error
            } catch (error: IOException) {
                // Leave it pending so WorkManager can retry without losing the local operation.
                throw error
            } catch (error: Exception) {
                movieDao.markOperationFailed(userId, operation.movieId, error.message ?: "The server rejected this change.")
            }
        }
        refreshMovies()
    }

    private suspend fun syncAdd(operation: PendingMovieOperation) {
        val local = movieDao.getMovieByIdForUser(operation.movieId, operation.userId).first()
            ?: throw MovieApiException("The locally saved movie for this create is missing.")
        val response = api.addMovie(local.toRequest()).requireBody()
        if (!response.success) throw MovieApiException(response.error?.message ?: "The server rejected this movie.")
        val serverMovie = response.data?.toDomain() ?: throw MovieApiException("The server returned an incomplete movie.")
        requireOwner(serverMovie, operation.userId)
        movieDatabase.withTransaction {
            val latestOperation = movieDao.getOperation(operation.userId, operation.movieId)
            val latestLocal = movieDao.getMovieByIdForUserOnce(operation.movieId, operation.userId)
            movieDao.deleteMovieForUser(operation.movieId, operation.userId)
            movieDao.deleteOperation(operation.userId, operation.movieId)
            if (latestOperation == null || latestLocal == null) {
                // The user canceled while POST was in flight; compensate with a server delete.
                movieDao.saveOperation(PendingMovieOperation(operation.userId, serverMovie.id, PendingMovieOperation.DELETE))
            } else if (latestLocal.sameContent(local)) {
                if (serverMovie.id != operation.movieId) {
                    movieDatabase.cinemaVisitDao().reassignVisitsToServerMovie(operation.userId, operation.movieId, serverMovie.id)
                }
                movieDao.insertMovie(serverMovie.toEntity())
            } else {
                // Preserve an edit made while the request was in flight and send it as a follow-up PUT.
                if (serverMovie.id != operation.movieId) {
                    movieDatabase.cinemaVisitDao().reassignVisitsToServerMovie(operation.userId, operation.movieId, serverMovie.id)
                }
                movieDao.insertMovie(latestLocal.copy(id = serverMovie.id))
                movieDao.saveOperation(PendingMovieOperation(operation.userId, serverMovie.id, PendingMovieOperation.UPDATE))
            }
        }
    }

    private suspend fun syncUpdate(operation: PendingMovieOperation) {
        val local = movieDao.getMovieByIdForUser(operation.movieId, operation.userId).first()
            ?: throw MovieApiException("The locally edited movie is missing.")
        val response = api.updateMovie(operation.movieId, local.toRequest()).requireBody()
        if (!response.success) throw MovieApiException(response.error?.message ?: "The server rejected this edit.")
        val serverMovie = response.data?.toDomain() ?: throw MovieApiException("The server returned an incomplete movie.")
        requireOwner(serverMovie, operation.userId)
        movieDatabase.withTransaction {
            val latestOperation = movieDao.getOperation(operation.userId, operation.movieId)
            val latestLocal = movieDao.getMovieByIdForUserOnce(operation.movieId, operation.userId)
            if (latestOperation?.operationType == PendingMovieOperation.DELETE) return@withTransaction
            if (latestOperation?.updatedAt == operation.updatedAt && latestLocal?.sameContent(local) == true) {
                movieDao.insertMovie(serverMovie.toEntity())
                movieDao.deleteOperation(operation.userId, operation.movieId)
            }
            // A more recent edit stays in Room and retains its queue entry for the next pass.
        }
    }

    private suspend fun syncDelete(operation: PendingMovieOperation) {
        val response = api.deleteMovie(operation.movieId).requireBody()
        if (!response.success) throw MovieApiException(response.error?.message ?: "The server rejected this deletion.")
        movieDatabase.withTransaction {
            val latestOperation = movieDao.getOperation(operation.userId, operation.movieId)
            if (latestOperation?.operationType == PendingMovieOperation.DELETE && latestOperation.updatedAt == operation.updatedAt) {
                movieDao.deleteOperation(operation.userId, operation.movieId)
                movieDao.deleteMovieForUser(operation.movieId, operation.userId)
            }
        }
    }

    private suspend fun currentUserId(): Long = tokenStore.userId.first()
        ?: throw MovieApiException("Sign in to access your movie collection.")

    private fun requireOwner(movie: Movie, userId: Long) {
        if (movie.userId != userId) throw MovieApiException("This movie does not belong to the signed-in account.")
    }

    private fun MovieInput.toRequest() = MovieWriteRequest(title, director, genre, releaseYear, rating, description, posterUrl, watched)
    private fun MovieEntity.toRequest() = MovieWriteRequest(title, director, genre, releaseYear, rating, description, posterUrl, watched)

    private fun MovieEntity.sameContent(other: MovieEntity): Boolean = copy(id = 0L) == other.copy(id = 0L)

    private fun MovieDto.toDomain() = Movie(id, title, director, genre, releaseYear, rating, description, posterUrl, watched, createdAt, userId)

    private companion object {
        val localIdCounter = AtomicLong()
        fun nextLocalId(): Long = -((System.currentTimeMillis() * 1_000L) + localIdCounter.incrementAndGet() % 1_000L)
    }
}

class MovieApiException(message: String) : Exception(message)
class AuthenticationRequiredException(message: String) : Exception(message)
class RetryableSyncException(message: String) : Exception(message)

fun Throwable.toMovieMessage(): String = when (this) {
    is MovieApiException -> message ?: "Could not load movies."
    is IOException -> "Could not reach MovieVault. Your local changes are saved and will sync when connected."
    else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong. Please try again."
}

private fun <T> Response<T>.requireBody(): T {
    if (!isSuccessful) {
        val message = errorBody()?.string()?.let { json ->
            runCatching { JSONObject(json).getJSONObject("error").optString("message") }.getOrNull()
        }?.takeIf(String::isNotBlank)
        val errorMessage = message ?: "The request failed (${code()})."
        when {
            code() == 401 || code() == 403 -> throw AuthenticationRequiredException("Sign in again to synchronize your movies.")
            code() == 408 || code() == 429 || code() >= 500 -> throw RetryableSyncException(errorMessage)
            else -> throw MovieApiException(errorMessage)
        }
    }
    return body() ?: throw MovieApiException("The server returned an empty response.")
}
