package com.movievault.app.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.movievault.app.domain.model.CinemaMapVisit
import com.movievault.app.domain.model.DeviceLocation
import com.movievault.app.repository.CinemaVisitRepository
import com.movievault.app.repository.CurrentLocationState
import com.movievault.app.repository.LocationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class CinemaMapUiState(
    val isLoading: Boolean = true,
    val visits: List<CinemaMapVisit> = emptyList(),
    val selectedVisitId: Long? = null,
    val hasLocationPermission: Boolean = false,
    val currentLocation: DeviceLocation? = null,
    val locationRequestId: Long = 0L,
    val locationState: CurrentLocationState = CurrentLocationState.Idle,
    val errorMessage: String? = null,
)

class CinemaMapViewModel(
    private val cinemaVisitRepository: CinemaVisitRepository,
    private val locationRepository: LocationRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        CinemaMapUiState(hasLocationPermission = locationRepository.hasLocationPermission()),
    )
    val uiState = _uiState.asStateFlow()

    private var visitsJob: Job? = null

    init {
        observeVisits()
        viewModelScope.launch {
            locationRepository.locationState.collect { locationState ->
                _uiState.value = _uiState.value.copy(
                    locationState = locationState,
                    currentLocation = when (locationState) {
                        is CurrentLocationState.Available -> locationState.location
                        CurrentLocationState.PermissionDenied,
                        CurrentLocationState.ServicesDisabled,
                        is CurrentLocationState.Error -> null
                        else -> _uiState.value.currentLocation
                    },
                )
            }
        }
    }

    private fun observeVisits() {
        visitsJob?.cancel()
        visitsJob = viewModelScope.launch {
            cinemaVisitRepository.observeAllVisitsWithMovies()
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Could not load saved cinema visits.",
                    )
                }
                .collect { visits ->
                    val selectedId = _uiState.value.selectedVisitId?.takeIf { id -> visits.any { it.id == id } }
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        visits = visits,
                        selectedVisitId = selectedId,
                        errorMessage = null,
                    )
                }
        }
    }

    fun retryLoadingVisits() {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        observeVisits()
    }

    fun onScreenOpened() {
        val granted = locationRepository.hasLocationPermission()
        _uiState.value = _uiState.value.copy(
            hasLocationPermission = granted,
            currentLocation = if (granted) _uiState.value.currentLocation else null,
        )
        if (granted && _uiState.value.currentLocation == null) centerOnCurrentLocation()
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _uiState.value = _uiState.value.copy(hasLocationPermission = granted)
        if (granted) centerOnCurrentLocation() else locationRepository.markPermissionDenied()
    }

    fun centerOnCurrentLocation() {
        if (!locationRepository.hasLocationPermission()) {
            _uiState.value = _uiState.value.copy(hasLocationPermission = false, currentLocation = null)
            locationRepository.markPermissionDenied()
            return
        }
        _uiState.value = _uiState.value.copy(
            hasLocationPermission = true,
            locationRequestId = _uiState.value.locationRequestId + 1,
        )
        viewModelScope.launch { locationRepository.captureCurrentLocation() }
    }

    fun selectVisit(visitId: Long?) {
        _uiState.value = _uiState.value.copy(selectedVisitId = visitId)
    }
}

class CinemaMapViewModelFactory(
    private val cinemaVisitRepository: CinemaVisitRepository,
    private val locationRepository: LocationRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(CinemaMapViewModel::class.java))
        return CinemaMapViewModel(cinemaVisitRepository, locationRepository) as T
    }
}
