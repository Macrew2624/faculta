package com.movievault.app.repository

import androidx.room.withTransaction
import com.movievault.app.data.local.CinemaVisitDao
import com.movievault.app.data.local.CinemaVisitEntity
import com.movievault.app.data.local.CinemaVisitWithMovieRow
import com.movievault.app.data.local.MovieDao
import com.movievault.app.data.local.MovieDatabase
import com.movievault.app.data.local.toDomain
import com.movievault.app.data.preferences.PreferencesRepository
import com.movievault.app.domain.model.CinemaVisit
import com.movievault.app.domain.model.CinemaMapVisit
import com.movievault.app.location.LocationPermissionRequiredException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class CinemaVisitRepository(
    private val database: MovieDatabase,
    private val movieDao: MovieDao,
    private val cinemaVisitDao: CinemaVisitDao,
    private val preferences: PreferencesRepository,
    private val locationRepository: LocationRepository,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeAllVisitsWithMovies(): Flow<List<CinemaMapVisit>> = preferences.userId
        .flatMapLatest { userId ->
            if (userId == null) flowOf(emptyList())
            else cinemaVisitDao.observeVisitsWithMovieForUser(userId).map { visits -> visits.map(CinemaVisitWithMovieRow::toMapVisit) }
        }

    fun observeAllVisits(): Flow<List<CinemaMapVisit>> = observeAllVisitsWithMovies()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeVisits(movieId: Long): Flow<List<CinemaVisit>> = preferences.userId
        .flatMapLatest { userId ->
            if (userId == null) flowOf(emptyList())
            else cinemaVisitDao.observeVisitsForMovie(userId, movieId).map { visits -> visits.map(CinemaVisitEntity::toDomain) }
        }

    suspend fun saveVisit(
        movieId: Long,
        cinemaName: String,
        latitude: Double,
        longitude: Double,
        description: String?,
    ): CinemaVisit {
        // Re-check at the persistence boundary in case permission was revoked after the fix was captured.
        if (!locationRepository.hasLocationPermission()) throw LocationPermissionRequiredException()
        val userId = preferences.userId.first()
            ?: throw IllegalStateException("Sign in before recording a cinema visit.")
        val movie = movieDao.getMovieByIdForUserOnce(movieId, userId)
            ?: throw IllegalStateException("This movie is not available in your collection.")
        val visit = CinemaVisitEntity(
            movieId = movie.id,
            cinemaName = cinemaName.trim(),
            latitude = latitude,
            longitude = longitude,
            description = description?.trim()?.takeIf(String::isNotEmpty),
            visitedAt = System.currentTimeMillis(),
            userId = userId,
        )
        val savedId = database.withTransaction { cinemaVisitDao.insertVisit(visit) }
        return visit.copy(id = savedId).toDomain()
    }

    suspend fun deleteVisit(visitId: Long) {
        val userId = preferences.userId.first()
            ?: throw IllegalStateException("Sign in before managing cinema visits.")
        cinemaVisitDao.deleteVisitForUser(visitId, userId)
    }
}

private fun CinemaVisitWithMovieRow.toMapVisit() = CinemaMapVisit(
    id = id,
    movieId = movieId,
    cinemaName = cinemaName,
    latitude = latitude,
    longitude = longitude,
    description = description,
    visitedAt = visitedAt,
    movieTitle = movieTitle,
    movieAvailable = movieAvailable,
)
