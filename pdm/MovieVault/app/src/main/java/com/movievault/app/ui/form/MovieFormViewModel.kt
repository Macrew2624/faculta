package com.movievault.app.ui.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.movievault.app.domain.model.Movie
import com.movievault.app.domain.model.MovieInput
import com.movievault.app.repository.MovieRepository
import com.movievault.app.repository.toMovieMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MovieFormUiState(
    val movie: Movie? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
)

sealed interface MovieFormEvent {
    data object Saved : MovieFormEvent
}

class MovieFormViewModel(
    private val movieId: Long?,
    private val repository: MovieRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MovieFormUiState(isLoading = movieId != null))
    val uiState = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<MovieFormEvent>(extraBufferCapacity = 1)
    val events = _events.asSharedFlow()

    init {
        if (movieId != null) loadMovie(movieId)
    }

    private fun loadMovie(id: Long) {
        viewModelScope.launch {
            try {
                val movie = repository.getMovie(id)
                _uiState.value = MovieFormUiState(movie = movie)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = error.toMovieMessage())
            }
        }
    }

    fun retryLoad() {
        val id = movieId ?: return
        if (_uiState.value.isLoading) return
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        loadMovie(id)
    }

    fun save(input: MovieInput) {
        if (_uiState.value.isSaving) return
        _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
        viewModelScope.launch {
            try {
                if (movieId == null) repository.addMovie(input) else repository.updateMovie(movieId, input)
                _uiState.value = _uiState.value.copy(isSaving = false)
                _events.emit(MovieFormEvent.Saved)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(isSaving = false, errorMessage = error.toMovieMessage())
            }
        }
    }
}

class MovieFormViewModelFactory(
    private val movieId: Long?,
    private val repository: MovieRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(MovieFormViewModel::class.java))
        return MovieFormViewModel(movieId, repository) as T
    }
}
