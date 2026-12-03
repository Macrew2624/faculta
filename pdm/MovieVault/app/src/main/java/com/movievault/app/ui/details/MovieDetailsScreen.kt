package com.movievault.app.ui.details

import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movievault.app.location.rememberRequestLocationPermission
import com.movievault.app.repository.CurrentLocationState
import com.movievault.app.ui.animations.AnimatedMoviePoster
import com.movievault.app.domain.model.Movie
import com.movievault.app.domain.model.CinemaVisit
import com.movievault.app.ui.theme.VaultBackground
import com.movievault.app.ui.theme.VaultMuted
import com.movievault.app.ui.theme.VaultRed
import com.movievault.app.ui.theme.VaultSurface
import com.movievault.app.ui.theme.VaultText
import kotlinx.coroutines.flow.collect

@Composable
fun MovieDetailsScreen(
    viewModel: MovieDetailsViewModel,
    onBackToList: () -> Unit,
    onMovieChanged: () -> Unit,
    onMovieDeleted: () -> Unit,
    onEditMovie: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showCinemaVisitDialog by remember { mutableStateOf(false) }
    val requestLocationPermission = rememberRequestLocationPermission { granted ->
        if (granted) viewModel.captureCinemaLocation() else viewModel.onLocationPermissionDenied()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                MovieDetailsEvent.MovieUpdated -> {
                    onMovieChanged()
                }
                MovieDetailsEvent.MovieDeleted -> onMovieDeleted()
                MovieDetailsEvent.CinemaVisitSaved -> showCinemaVisitDialog = false
            }
        }
    }

    Scaffold(containerColor = VaultBackground) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).background(VaultBackground)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 22.dp, top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBackToList) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to movie list", tint = VaultText)
                }
                Column(Modifier.padding(start = 7.dp)) {
                    Text("MOVIEVAULT", color = VaultRed, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("MOVIE DETAILS", color = VaultMuted, fontSize = 10.sp, letterSpacing = 1.6.sp)
                }
            }

            when {
                state.isLoading && state.movie == null -> LoadingDetails()
                state.movie == null -> DetailsError(message = state.errorMessage ?: "This movie could not be found.", onRetry = viewModel::refresh)
                else -> MovieDetailsContent(
                    movie = state.movie!!,
                    cinemaVisits = state.cinemaVisits,
                    isSaving = state.isSaving,
                    errorMessage = state.errorMessage,
                    onEdit = { onEditMovie(state.movie!!.id) },
                    onDelete = { showDeleteConfirmation = true },
                    onToggleWatched = viewModel::toggleWatched,
                    onBack = onBackToList,
                    onRetry = viewModel::refresh,
                    onRecordCinemaVisit = {
                        showCinemaVisitDialog = true
                        requestLocationPermission()
                    },
                )
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!state.isSaving) showDeleteConfirmation = false },
            title = { Text("Delete this movie?", color = VaultText) },
            text = {
                Column {
                    Text(state.errorMessage ?: "This will permanently remove the movie from your vault.", color = if (state.errorMessage != null) Color(0xFFFFB9BD) else VaultMuted)
                    if (state.isSaving) {
                        Spacer(Modifier.height(14.dp))
                        CircularProgressIndicator(Modifier.size(20.dp), color = VaultRed, strokeWidth = 2.dp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::deleteMovie, enabled = !state.isSaving) {
                    Text("Delete", color = Color(0xFFFF777F))
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirmation = false }, enabled = !state.isSaving) { Text("Cancel", color = VaultMuted) } },
            containerColor = VaultSurface,
        )
    }

    if (showCinemaVisitDialog) {
        CinemaVisitDialog(
            state = state,
            onCinemaNameChange = viewModel::onCinemaNameChanged,
            onDescriptionChange = viewModel::onCinemaDescriptionChanged,
            onRetryLocation = requestLocationPermission,
            onSave = viewModel::saveCinemaVisit,
            onDismiss = {
                if (!state.isSavingVisit) {
                    showCinemaVisitDialog = false
                    viewModel.resetCinemaLocation()
                }
            },
        )
    }
}

@Composable
private fun MovieDetailsContent(
    movie: Movie,
    cinemaVisits: List<CinemaVisit>,
    isSaving: Boolean,
    errorMessage: String?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleWatched: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRecordCinemaVisit: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(440.dp).clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF54262E), Color(0xFF27252C), Color(0xFF151518)))),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Movie, contentDescription = null, tint = VaultRed.copy(alpha = .75f), modifier = Modifier.size(54.dp))
                Spacer(Modifier.height(8.dp))
                Text(movie.title.uppercase(), color = VaultText.copy(alpha = .65f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            movie.posterUrl?.takeIf(String::isNotBlank)?.let { posterUrl ->
                AnimatedMoviePoster(
                    model = posterUrl,
                    contentDescription = "Poster for ${movie.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(140.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .75f)))))
            Surface(
                modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                color = if (movie.watched) Color(0xCC2D674B) else Color(0xCC25252B),
                shape = RoundedCornerShape(9.dp),
            ) {
                AnimatedContent(
                    targetState = movie.watched,
                    transitionSpec = { fadeIn(tween(170)) + scaleIn(tween(170)) togetherWith fadeOut(tween(110)) },
                    label = "details-watched-status",
                ) { watched -> Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (watched) Icon(Icons.Default.Check, null, tint = Color(0xFFB8F4D0), modifier = Modifier.size(15.dp))
                    Text(
                        if (watched) "Watched" else "To watch",
                        color = if (watched) Color(0xFFB8F4D0) else Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = if (watched) 4.dp else 0.dp),
                    )
                } }
            }
        }

        Spacer(Modifier.height(22.dp))
        Text(movie.title, color = VaultText, fontSize = 29.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Star, contentDescription = "Rating", tint = Color(0xFFFFC857), modifier = Modifier.size(19.dp))
            Text(movie.rating?.let { String.format("%.1f / 10", it) } ?: "Not rated", color = VaultText, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
        }

        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailValue(label = "DIRECTOR", value = movie.director ?: "Not added", modifier = Modifier.weight(1.2f))
            DetailValue(label = "GENRE", value = movie.genre ?: "Not added", modifier = Modifier.weight(1f))
            DetailValue(label = "YEAR", value = movie.releaseYear?.toString() ?: "—", modifier = Modifier.weight(.65f))
        }
        Spacer(Modifier.height(22.dp))
        Text("ABOUT THE FILM", color = VaultRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(8.dp))
        Text(movie.description?.takeIf(String::isNotBlank) ?: "No description has been added yet.", color = VaultMuted, fontSize = 14.sp, lineHeight = 21.sp)

        if (errorMessage != null) {
            Spacer(Modifier.height(16.dp))
            Surface(color = Color(0xFF3A1C22), shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(errorMessage, color = Color(0xFFFFB9BD), fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = onRetry) { Text("Retry", color = Color(0xFFFFB9BD)) }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onEdit,
                enabled = !isSaving,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VaultRed),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(Icons.Default.Edit, null, modifier = Modifier.size(17.dp))
                Text("Edit movie", modifier = Modifier.padding(start = 7.dp), fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = onDelete,
                enabled = !isSaving,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VaultSurface),
                contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
                Icon(Icons.Default.DeleteOutline, null, tint = Color(0xFFFF777F), modifier = Modifier.size(18.dp))
                Text("Delete", color = Color(0xFFFFB9BD), modifier = Modifier.padding(start = 6.dp), fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onToggleWatched,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = VaultSurface),
        ) {
            if (isSaving) CircularProgressIndicator(Modifier.size(18.dp), color = VaultRed, strokeWidth = 2.dp)
            else {
                Icon(Icons.Default.Check, null, tint = VaultRed, modifier = Modifier.size(18.dp))
                Text(if (movie.watched) "Mark as unwatched" else "Mark as watched", color = VaultText, modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
            }
        }
        Button(
            onClick = onRecordCinemaVisit,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(top = 4.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = VaultSurface),
        ) {
            Icon(Icons.Default.Place, null, tint = VaultRed, modifier = Modifier.size(18.dp))
            Text("Record cinema visit", color = VaultText, modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
        }
        if (cinemaVisits.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text("CINEMA VISITS", color = VaultRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
            Spacer(Modifier.height(8.dp))
            cinemaVisits.forEach { visit ->
                Surface(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    color = VaultSurface,
                    shape = RoundedCornerShape(13.dp),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(visit.cinemaName, color = VaultText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${"%.5f".format(visit.latitude)}, ${"%.5f".format(visit.longitude)}", color = VaultMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                        visit.description?.takeIf(String::isNotBlank)?.let { description ->
                            Text(description, color = VaultMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                        }
                    }
                }
            }
        }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = VaultMuted, modifier = Modifier.size(17.dp))
            Text("Back to movie list", color = VaultMuted, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun CinemaVisitDialog(
    state: MovieDetailsUiState,
    onCinemaNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onRetryLocation: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record cinema visit", color = VaultText) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                when (val location = state.locationState) {
                    CurrentLocationState.Idle -> Text("Capturing your current location…", color = VaultMuted, fontSize = 12.sp)
                    CurrentLocationState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = VaultRed, strokeWidth = 2.dp)
                        Text("Getting your location…", color = VaultMuted, fontSize = 12.sp, modifier = Modifier.padding(start = 9.dp))
                    }
                    is CurrentLocationState.Available -> Text(
                        "Location captured: %.5f, %.5f".format(location.location.latitude, location.location.longitude),
                        color = Color(0xFF9ADCB3),
                        fontSize = 12.sp,
                    )
                    CurrentLocationState.PermissionDenied -> Text(
                        "Location permission was denied. Allow approximate or precise location to save a cinema visit.",
                        color = Color(0xFFFFB9BD),
                        fontSize = 12.sp,
                    )
                    CurrentLocationState.ServicesDisabled -> Text(
                        "Location services are turned off. Enable device location, then try again.",
                        color = Color(0xFFFFB9BD),
                        fontSize = 12.sp,
                    )
                    is CurrentLocationState.Error -> Text(location.message, color = Color(0xFFFFB9BD), fontSize = 12.sp)
                }

                if (state.locationState is CurrentLocationState.PermissionDenied ||
                    state.locationState is CurrentLocationState.ServicesDisabled ||
                    state.locationState is CurrentLocationState.Error
                ) {
                    TextButton(onClick = onRetryLocation, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Text("Try location again", color = VaultRed)
                    }
                }

                OutlinedTextField(
                    value = state.cinemaName,
                    onValueChange = onCinemaNameChange,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("Cinema name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VaultRed,
                        focusedLabelColor = VaultRed,
                        focusedTextColor = VaultText,
                        unfocusedTextColor = VaultText,
                    ),
                )
                OutlinedTextField(
                    value = state.cinemaDescription,
                    onValueChange = onDescriptionChange,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VaultRed,
                        focusedLabelColor = VaultRed,
                        focusedTextColor = VaultText,
                        unfocusedTextColor = VaultText,
                    ),
                )
                state.visitErrorMessage?.let { error ->
                    Text(error, color = Color(0xFFFFB9BD), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                enabled = !state.isSavingVisit && state.cinemaName.isNotBlank() && state.locationState is CurrentLocationState.Available,
                colors = ButtonDefaults.buttonColors(containerColor = VaultRed),
            ) {
                if (state.isSavingVisit) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                else Text("Save visit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isSavingVisit) { Text("Cancel", color = VaultMuted) }
        },
        containerColor = VaultSurface,
    )
}

@Composable
private fun DetailValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = VaultMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(5.dp))
        Text(value, color = VaultText, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2)
    }
}

@Composable
private fun LoadingDetails() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = VaultRed)
            Spacer(Modifier.height(14.dp))
            Text("Loading movie…", color = VaultMuted)
        }
    }
}

@Composable
private fun DetailsError(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(26.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Movie details unavailable", color = VaultText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(message, color = VaultMuted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = VaultRed)) { Text("Try again") }
        }
    }
}
