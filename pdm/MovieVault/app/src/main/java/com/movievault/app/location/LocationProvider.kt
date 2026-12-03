package com.movievault.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.movievault.app.domain.model.DeviceLocation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/** Small boundary around Play Services so callers do not depend on its Task-based API. */
class LocationProvider(context: Context) {
    private val appContext = context.applicationContext
    private val client = LocationServices.getFusedLocationProviderClient(appContext)

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): DeviceLocation? {
        if (!hasPermission()) throw LocationPermissionRequiredException()
        if (!isLocationEnabled()) throw LocationServicesDisabledException()
        val cancellation = CancellationTokenSource()
        return try {
            val location: Location? = client.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                cancellation.token,
            ).await()
            location?.let { DeviceLocation(it.latitude, it.longitude) }
        } catch (exception: CancellationException) {
            cancellation.cancel()
            throw exception
        }
    }

    fun hasPermission(): Boolean =
        hasLocationPermission(appContext)

    private fun isLocationEnabled(): Boolean {
        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) || manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }
}

class LocationPermissionRequiredException : Exception("Allow MovieVault to access your location to record this cinema visit.")
class LocationServicesDisabledException : Exception("Location services are turned off. Enable device location and try again.")
