package com.movievault.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.movievault.app.domain.model.Movie
import com.movievault.app.repository.MovieRepository
import com.movievault.app.sensors.DeviceOrientation
import com.movievault.app.sensors.OrientationRepository
import com.movievault.app.sensors.SensorRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ShakeSelection(val movie: Movie, val sequence: Long)

data class ShakeToDiscoverUiState(
    val accelerometerAvailable: Boolean,
    val orientationSensorAvailable: Boolean,
    val orientation: DeviceOrientation = DeviceOrientation(),
    val movies: List<Movie>? = null,
    val selection: ShakeSelection? = null,
)

class ShakeToDiscoverViewModel(
    private val sensorRepository: SensorRepository,
    private val orientationRepository: OrientationRepository,
    movieRepository: MovieRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        ShakeToDiscoverUiState(
            accelerometerAvailable = sensorRepository.hasAccelerometer,
            orientationSensorAvailable = orientationRepository.hasRotationVectorSensor,
        ),
    )
    val uiState = _uiState.asStateFlow()

    private var sensorJob: Job? = null
    private var selectionSequence = 0L

    init {
        viewModelScope.launch {
            orientationRepository.orientation.collect { orientation ->
                _uiState.value = _uiState.value.copy(orientation = orientation)
            }
        }
        // MovieRepository emits the user's Room-backed collection, including offline changes.
        viewModelScope.launch {
            movieRepository.getMovies().collect { movies ->
                val currentSelection = _uiState.value.selection
                    ?.takeIf { selection -> movies.any { it.id == selection.movie.id } }
                _uiState.value = _uiState.value.copy(movies = movies, selection = currentSelection)
            }
        }
    }

    fun startListening() {
        val orientationAvailable = orientationRepository.startMonitoring()
        if (_uiState.value.orientationSensorAvailable != orientationAvailable) {
            _uiState.value = _uiState.value.copy(orientationSensorAvailable = orientationAvailable)
        }
        if (!sensorRepository.hasAccelerometer || sensorJob?.isActive == true) return
        sensorJob = viewModelScope.launch {
            sensorRepository.observeShakes().collect {
                val movies = _uiState.value.movies.orEmpty()
                if (movies.isNotEmpty()) {
                    selectionSequence += 1
                    _uiState.value = _uiState.value.copy(
                        selection = ShakeSelection(movies.random(), selectionSequence),
                    )
                }
            }
        }
    }

    fun stopListening() {
        sensorJob?.cancel()
        sensorJob = null
        orientationRepository.stopMonitoring()
    }

    override fun onCleared() {
        stopListening()
        super.onCleared()
    }
}

class ShakeToDiscoverViewModelFactory(
    private val sensorRepository: SensorRepository,
    private val orientationRepository: OrientationRepository,
    private val movieRepository: MovieRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(ShakeToDiscoverViewModel::class.java))
        return ShakeToDiscoverViewModel(sensorRepository, orientationRepository, movieRepository) as T
    }
}
