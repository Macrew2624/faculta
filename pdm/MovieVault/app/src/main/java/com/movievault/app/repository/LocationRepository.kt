package com.movievault.app.repository

import com.movievault.app.domain.model.DeviceLocation
import com.movievault.app.location.LocationPermissionRequiredException
import com.movievault.app.location.LocationProvider
import com.movievault.app.location.LocationServicesDisabledException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface CurrentLocationState {
    data object Idle : CurrentLocationState
    data object Loading : CurrentLocationState
    data class Available(val location: DeviceLocation) : CurrentLocationState
    data object PermissionDenied : CurrentLocationState
    data object ServicesDisabled : CurrentLocationState
    data class Error(val message: String) : CurrentLocationState
}

/** Performs permission-checked, one-shot location reads and exposes their state to ViewModels. */
class LocationRepository(private val locationProvider: LocationProvider) {
    private val _locationState = MutableStateFlow<CurrentLocationState>(CurrentLocationState.Idle)
    val locationState: StateFlow<CurrentLocationState> = _locationState.asStateFlow()

    fun hasLocationPermission(): Boolean = locationProvider.hasPermission()

    suspend fun captureCurrentLocation(): DeviceLocation? {
        _locationState.value = CurrentLocationState.Loading
        return try {
            val location = locationProvider.getCurrentLocation()
            if (location == null) {
                _locationState.value = CurrentLocationState.Error("No current location is available. Try again in a moment.")
                null
            } else {
                _locationState.value = CurrentLocationState.Available(location)
                location
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: LocationPermissionRequiredException) {
            _locationState.value = CurrentLocationState.PermissionDenied
            null
        } catch (_: LocationServicesDisabledException) {
            _locationState.value = CurrentLocationState.ServicesDisabled
            null
        } catch (error: Exception) {
            _locationState.value = CurrentLocationState.Error(
                error.message?.takeIf(String::isNotBlank) ?: "Could not read the device location. Try again.",
            )
            null
        }
    }

    fun markPermissionDenied() {
        _locationState.value = CurrentLocationState.PermissionDenied
    }

    fun reset() {
        _locationState.value = CurrentLocationState.Idle
    }
}
