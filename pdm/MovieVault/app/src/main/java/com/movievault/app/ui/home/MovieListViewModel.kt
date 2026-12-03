package com.movievault.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.movievault.app.domain.model.Movie
import com.movievault.app.repository.MovieRepository
import com.movievault.app.repository.MovieSyncStatus
import com.movievault.app.repository.toMovieMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class MovieListUiState(
    val movies: List<Movie> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSaving: Boolean = false,
    val syncStatus: MovieSyncStatus = MovieSyncStatus(),
    val connectivityMessage: String? = null,
    val errorMessage: String? = null,
)

sealed interface MovieListEvent {
    data object MovieDeleted : MovieListEvent
}

class MovieListViewModel(
    private val repository: MovieRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MovieListUiState())
    val uiState = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<MovieListEvent>(extraBufferCapacity = 1)
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            var previousConnectivity: Boolean? = null
            repository.observeSyncStatus().collect { syncStatus ->
                val wasOnline = previousConnectivity
                previousConnectivity = syncStatus.isOnline
                _uiState.value = _uiState.value.copy(syncStatus = syncStatus)
                if (wasOnline != null && wasOnline != syncStatus.isOnline) {
                    val message = if (syncStatus.isOnline) {
                        "Connection restored. Syncing your saved movies."
                    } else {
                        "Connection lost. Your downloaded movies are still available."
                    }
                    _uiState.value = _uiState.value.copy(connectivityMessage = message)
                    viewModelScope.launch {
                        delay(4_000)
                        if (_uiState.value.connectivityMessage == message) {
                            _uiState.value = _uiState.value.copy(connectivityMessage = null)
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            repository.getMovies()
                .catch { error ->
                    _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = error.toMovieMessage())
                }
                .collect { movies ->
                    _uiState.value = _uiState.value.copy(
                        movies = movies,
                        isLoading = if (movies.isNotEmpty()) false else _uiState.value.isLoading,
                    )
                }
        }
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isLoading || _uiState.value.isRefreshing) return
        val initialLoad = _uiState.value.movies.isEmpty()
        _uiState.value = _uiState.value.copy(
            isLoading = initialLoad,
            isRefreshing = !initialLoad,
            errorMessage = null,
        )
        viewModelScope.launch {
            try {
                repository.refreshMovies()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isRefreshing = false,
                    errorMessage = null,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isRefreshing = false,
                    errorMessage = error.toMovieMessage(),
                )
            }
        }
    }

    fun retryFailedSync() {
        if (_uiState.value.isRefreshing || _uiState.value.isLoading) return
        viewModelScope.launch {
            try {
                repository.retryFailedSync()
                repository.refreshMovies()
                _uiState.value = _uiState.value.copy(errorMessage = null)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = error.toMovieMessage())
            }
        }
    }

    fun deleteMovie(id: Long) {
        if (_uiState.value.isSaving) return
        _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
        viewModelScope.launch {
            try {
                repository.deleteMovie(id)
                _uiState.value = _uiState.value.copy(isSaving = false)
                _events.emit(MovieListEvent.MovieDeleted)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(isSaving = false, errorMessage = error.toMovieMessage())
            }
        }
    }
}

class MovieListViewModelFactory(
    private val repository: MovieRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(MovieListViewModel::class.java))
        return MovieListViewModel(repository) as T
    }
}
