package com.movievault.app.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.movievault.app.domain.model.Movie
import com.movievault.app.domain.model.MovieInput
import com.movievault.app.domain.model.CinemaVisit
import com.movievault.app.repository.CinemaVisitRepository
import com.movievault.app.repository.CurrentLocationState
import com.movievault.app.repository.LocationRepository
import com.movievault.app.location.LocationPermissionRequiredException
import com.movievault.app.repository.MovieRepository
import com.movievault.app.repository.toMovieMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MovieDetailsUiState(
    val movie: Movie? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val cinemaVisits: List<CinemaVisit> = emptyList(),
    val cinemaName: String = "",
    val cinemaDescription: String = "",
    val locationState: CurrentLocationState = CurrentLocationState.Idle,
    val isSavingVisit: Boolean = false,
    val visitErrorMessage: String? = null,
)

sealed interface MovieDetailsEvent {
    data object MovieUpdated : MovieDetailsEvent
    data object MovieDeleted : MovieDetailsEvent
    data object CinemaVisitSaved : MovieDetailsEvent
}

class MovieDetailsViewModel(
    private val movieId: Long,
    private val repository: MovieRepository,
    private val locationRepository: LocationRepository,
    private val cinemaVisitRepository: CinemaVisitRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MovieDetailsUiState())
    val uiState = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<MovieDetailsEvent>(extraBufferCapacity = 1)
    val events = _events.asSharedFlow()

    var hasChanges: Boolean = false
        private set

    init {
        refresh()
        viewModelScope.launch {
            cinemaVisitRepository.observeVisits(movieId).collect { visits ->
                _uiState.value = _uiState.value.copy(cinemaVisits = visits)
            }
        }
        viewModelScope.launch {
            locationRepository.locationState.collect { locationState ->
                _uiState.value = _uiState.value.copy(locationState = locationState)
            }
        }
    }

    fun refresh() {
        if (_uiState.value.isLoading || _uiState.value.isSaving) return
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            try {
                val movie = repository.getMovie(movieId)
                _uiState.value = MovieDetailsUiState(movie = movie, isLoading = false)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = error.toMovieMessage())
            }
        }
    }

    fun updateMovie(input: MovieInput) {
        if (_uiState.value.isSaving) return
        _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
        viewModelScope.launch {
            try {
                val updated = repository.updateMovie(movieId, input)
                hasChanges = true
                _uiState.value = MovieDetailsUiState(movie = updated)
                _events.emit(MovieDetailsEvent.MovieUpdated)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(isSaving = false, errorMessage = error.toMovieMessage())
            }
        }
    }

    fun toggleWatched() {
        val movie = _uiState.value.movie ?: return
        updateMovie(movie.toInput().copy(watched = !movie.watched))
    }

    fun deleteMovie() {
        if (_uiState.value.isSaving) return
        _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
        viewModelScope.launch {
            try {
                repository.deleteMovie(movieId)
                hasChanges = true
                _events.emit(MovieDetailsEvent.MovieDeleted)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(isSaving = false, errorMessage = error.toMovieMessage())
            }
        }
    }

    fun onCinemaNameChanged(value: String) {
        _uiState.value = _uiState.value.copy(cinemaName = value, visitErrorMessage = null)
    }

    fun onCinemaDescriptionChanged(value: String) {
        _uiState.value = _uiState.value.copy(cinemaDescription = value, visitErrorMessage = null)
    }

    fun captureCinemaLocation() {
        viewModelScope.launch { locationRepository.captureCurrentLocation() }
    }

    fun onLocationPermissionDenied() = locationRepository.markPermissionDenied()

    fun resetCinemaLocation() = locationRepository.reset()

    fun saveCinemaVisit() {
        val state = _uiState.value
        if (state.isSavingVisit) return
        if (!locationRepository.hasLocationPermission()) {
            locationRepository.markPermissionDenied()
            return
        }
        val location = (state.locationState as? CurrentLocationState.Available)?.location
        if (location == null) {
            _uiState.value = state.copy(visitErrorMessage = "Capture the cinema location before saving this visit.")
            return
        }
        if (state.cinemaName.isBlank()) {
            _uiState.value = state.copy(visitErrorMessage = "Enter the cinema name.")
            return
        }

        _uiState.value = state.copy(isSavingVisit = true, visitErrorMessage = null)
        viewModelScope.launch {
            try {
                cinemaVisitRepository.saveVisit(
                    movieId = movieId,
                    cinemaName = state.cinemaName,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    description = state.cinemaDescription,
                )
                _uiState.value = _uiState.value.copy(
                    cinemaName = "",
                    cinemaDescription = "",
                    isSavingVisit = false,
                )
                locationRepository.reset()
                _events.emit(MovieDetailsEvent.CinemaVisitSaved)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (error is LocationPermissionRequiredException) locationRepository.markPermissionDenied()
                _uiState.value = _uiState.value.copy(
                    isSavingVisit = false,
                    visitErrorMessage = error.message ?: "Could not save this cinema visit.",
                )
            }
        }
    }

    private fun Movie.toInput() = MovieInput(
        title = title,
        director = director,
        genre = genre,
        releaseYear = releaseYear,
        rating = rating,
        description = description,
        posterUrl = posterUrl,
        watched = watched,
    )
}

class MovieDetailsViewModelFactory(
    private val movieId: Long,
    private val repository: MovieRepository,
    private val locationRepository: LocationRepository,
    private val cinemaVisitRepository: CinemaVisitRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(MovieDetailsViewModel::class.java))
        return MovieDetailsViewModel(movieId, repository, locationRepository, cinemaVisitRepository) as T
    }
}
