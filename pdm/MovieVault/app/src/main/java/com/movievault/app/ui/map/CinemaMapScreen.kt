package com.movievault.app.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.movievault.app.BuildConfig
import com.movievault.app.domain.model.CinemaMapVisit
import com.movievault.app.location.rememberRequestLocationPermission
import com.movievault.app.repository.CurrentLocationState
import com.movievault.app.ui.theme.VaultBackground
import com.movievault.app.ui.theme.VaultMuted
import com.movievault.app.ui.theme.VaultRed
import com.movievault.app.ui.theme.VaultSurface
import com.movievault.app.ui.theme.VaultSurfaceElevated
import com.movievault.app.ui.theme.VaultText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun CinemaMapScreen(
    viewModel: CinemaMapViewModel,
    onBack: () -> Unit,
    onOpenVisits: () -> Unit,
    onOpenMovie: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val requestLocationPermission = rememberRequestLocationPermission(viewModel::onLocationPermissionResult)
    val cameraPositionState = rememberCameraPositionState()
    val mapAvailable = BuildConfig.MAPS_API_KEY_CONFIGURED
    var hasInitialCameraPosition by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) { viewModel.onScreenOpened() }
    LaunchedEffect(state.isLoading, state.visits, state.currentLocation) {
        if (!hasInitialCameraPosition) {
            val current = state.currentLocation
            if (current != null) {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(LatLng(current.latitude, current.longitude), 13f),
                    durationMs = 650,
                )
                hasInitialCameraPosition = true
            } else if (!state.isLoading && state.visits.isNotEmpty()) {
                positionCameraOnVisits(cameraPositionState, state.visits)
                hasInitialCameraPosition = true
            }
        }
    }
    LaunchedEffect(state.locationRequestId, state.currentLocation) {
        val current = state.currentLocation
        if (state.locationRequestId > 0 && current != null) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(LatLng(current.latitude, current.longitude), 13f),
                durationMs = 650,
            )
            hasInitialCameraPosition = true
        }
    }
    LaunchedEffect(state.selectedVisitId) {
        val selected = state.visits.firstOrNull { it.id == state.selectedVisitId } ?: return@LaunchedEffect
        cameraPositionState.animate(
            CameraUpdateFactory.newLatLngZoom(LatLng(selected.latitude, selected.longitude), 14f),
            durationMs = 450,
        )
    }

    Scaffold(containerColor = VaultBackground) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).background(VaultBackground)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 22.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = VaultText)
                }
                Column(Modifier.padding(start = 7.dp)) {
                    Text("MOVIEVAULT", color = VaultRed, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("CINEMA MAP", color = VaultMuted, fontSize = 10.sp, letterSpacing = 1.6.sp)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onOpenVisits) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = "My cinema visits", tint = VaultRed)
                }
            }

            Box(Modifier.fillMaxSize()) {
                when {
                    !mapAvailable -> MapMessage(
                        title = "Maps API key needed",
                        message = "Add MAPS_API_KEY to your ignored local.properties file, then rebuild the app.",
                    )
                    state.errorMessage != null && state.visits.isEmpty() -> MapMessage(
                        title = "Cinema visits unavailable",
                        message = state.errorMessage!!,
                        actionLabel = "Retry",
                        onAction = viewModel::retryLoadingVisits,
                    )
                    else -> GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraPositionState,
                        properties = MapProperties(isMyLocationEnabled = state.hasLocationPermission),
                        uiSettings = MapUiSettings(myLocationButtonEnabled = false, zoomControlsEnabled = false),
                    ) {
                        state.visits.forEach { visit ->
                            key(visit.id) {
                                Marker(
                                    state = rememberUpdatedMarkerState(position = LatLng(visit.latitude, visit.longitude)),
                                    title = visit.cinemaName,
                                    snippet = visit.movieTitle,
                                    onClick = {
                                        viewModel.selectVisit(visit.id)
                                        true
                                    },
                                )
                            }
                        }
                    }
                }

                if (mapAvailable && state.isLoading) {
                    Surface(
                        Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                        color = VaultSurface.copy(alpha = .94f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(16.dp), color = VaultRed, strokeWidth = 2.dp)
                            Text("Loading saved visits…", color = VaultText, fontSize = 12.sp, modifier = Modifier.padding(start = 9.dp))
                        }
                    }
                }

                if (mapAvailable && !state.isLoading && state.visits.isEmpty() && state.errorMessage == null) {
                    MapNotice(
                        message = "No cinema visits yet. Record a visit from a movie's details to add its real location here.",
                        modifier = Modifier.align(Alignment.TopCenter).padding(12.dp),
                    )
                }

                if (mapAvailable && !state.hasLocationPermission) {
                    MapNotice(
                        message = when (state.locationState) {
                            CurrentLocationState.PermissionDenied -> "Location permission denied. Saved cinema markers are still available."
                            CurrentLocationState.ServicesDisabled -> "Device location is off. Saved cinema markers are still available."
                            else -> "Allow location to center the map on you. Cinema markers remain available without it."
                        },
                        modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 12.dp, vertical = if (state.visits.isEmpty()) 74.dp else 12.dp),
                    )
                }

                if (mapAvailable && state.locationState is CurrentLocationState.ServicesDisabled) {
                    MapNotice(
                        "Device location is off. Saved cinema markers are still available.",
                        Modifier.align(Alignment.TopCenter).padding(horizontal = 12.dp, vertical = if (state.visits.isEmpty()) 74.dp else 12.dp),
                    )
                }

                if (mapAvailable && state.locationState is CurrentLocationState.Error) {
                    MapNotice(
                        (state.locationState as CurrentLocationState.Error).message,
                        Modifier.align(Alignment.TopCenter).padding(horizontal = 12.dp, vertical = if (state.visits.isEmpty()) 74.dp else 12.dp),
                    )
                }

                if (mapAvailable && state.errorMessage != null && state.visits.isNotEmpty()) {
                    MapNotice(state.errorMessage!!, Modifier.align(Alignment.TopCenter).padding(12.dp))
                }

                if (mapAvailable) {
                    FloatingActionButton(
                        onClick = {
                            if (state.hasLocationPermission) viewModel.centerOnCurrentLocation()
                            else requestLocationPermission()
                        },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp).size(52.dp),
                        shape = CircleShape,
                        containerColor = VaultRed,
                        contentColor = Color.White,
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Center map on my location")
                    }
                }

                state.visits.firstOrNull { it.id == state.selectedVisitId }?.let { visit ->
                    SelectedVisitCard(
                        visit = visit,
                        onOpenMovie = { onOpenMovie(visit.movieId) },
                        onDismiss = { viewModel.selectVisit(null) },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(start = 14.dp, end = 82.dp, bottom = 14.dp),
                    )
                }
            }
        }
    }
}

private suspend fun positionCameraOnVisits(
    cameraState: com.google.maps.android.compose.CameraPositionState,
    visits: List<CinemaMapVisit>,
) {
    val uniqueVisits = visits.distinctBy { it.latitude to it.longitude }
    if (uniqueVisits.size == 1) {
        val onlyVisit = uniqueVisits.first()
        cameraState.animate(
            CameraUpdateFactory.newLatLngZoom(LatLng(onlyVisit.latitude, onlyVisit.longitude), 13f),
            durationMs = 650,
        )
    } else {
        val bounds = LatLngBounds.builder().also { builder ->
            uniqueVisits.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
        }.build()
        cameraState.animate(CameraUpdateFactory.newLatLngBounds(bounds, 80), durationMs = 650)
    }
}

@Composable
private fun MapMessage(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(Modifier.fillMaxSize().background(VaultBackground).padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Place, contentDescription = null, tint = VaultRed, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(12.dp))
            Text(title, color = VaultText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(message, color = VaultMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 7.dp))
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) { Text(actionLabel, color = VaultRed) }
            }
        }
    }
}

@Composable
private fun MapNotice(message: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = VaultSurface.copy(alpha = .95f), shape = RoundedCornerShape(13.dp)) {
        Text(message, color = VaultText, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
    }
}

@Composable
private fun SelectedVisitCard(
    visit: CinemaMapVisit,
    onOpenMovie: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VaultSurface), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(visit.cinemaName, color = VaultText, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${visit.movieTitle} · ${visitDate(visit.visitedAt)}", color = VaultMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp), maxLines = 2)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close cinema visit details", tint = VaultMuted)
                }
            }
            visit.description?.takeIf(String::isNotBlank)?.let { description ->
                Text(description, color = VaultMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = onOpenMovie,
                    enabled = visit.movieAvailable,
                modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VaultRed),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(if (visit.movieAvailable) "Open movie details" else "Movie unavailable")
            }
        }
    }
}

private fun visitDate(timestamp: Long): String = runCatching {
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
        .withLocale(Locale.getDefault())
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(timestamp))
}.getOrDefault("Visit date unavailable")
