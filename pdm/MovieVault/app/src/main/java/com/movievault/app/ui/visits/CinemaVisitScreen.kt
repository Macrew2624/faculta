package com.movievault.app.ui.visits

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movievault.app.domain.model.CinemaMapVisit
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
fun CinemaVisitScreen(
    viewModel: CinemaVisitViewModel,
    onBack: () -> Unit,
    onOpenMovie: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var deleteCandidate by remember { mutableStateOf<CinemaMapVisit?>(null) }

    Scaffold(containerColor = VaultBackground) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).background(VaultBackground)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = VaultText)
                }
                Column(Modifier.weight(1f).padding(start = 7.dp)) {
                    Text("MOVIEVAULT", color = VaultRed, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("MY CINEMA VISITS", color = VaultMuted, fontSize = 10.sp, letterSpacing = 1.6.sp)
                }
                Text("${state.visits.size}", color = VaultText, fontWeight = FontWeight.SemiBold)
            }

            state.errorMessage?.let { message ->
                Surface(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                    color = Color(0xFF3A1C22),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(message, color = Color(0xFFFFB9BD), fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::retry) { Text("Retry", color = Color(0xFFFFB9BD)) }
                    }
                }
            }

            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VaultRed)
                }
                state.visits.isEmpty() -> EmptyCinemaVisits()
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.visits, key = CinemaMapVisit::id) { visit ->
                        CinemaVisitCard(
                            visit = visit,
                            isDeleting = state.deletingVisitId == visit.id,
                            anyDeleteInProgress = state.deletingVisitId != null,
                            onOpenMap = {
                                viewModel.clearError()
                                try {
                                    val uri = Uri.parse(
                                        "geo:${visit.latitude},${visit.longitude}?q=${visit.latitude},${visit.longitude}(${Uri.encode(visit.cinemaName)})",
                                    )
                                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                } catch (_: ActivityNotFoundException) {
                                    viewModel.showMapError("No map application is available to open this cinema visit.")
                                } catch (error: Exception) {
                                    viewModel.showMapError(error.message ?: "Could not open this location.")
                                }
                            },
                            onOpenMovie = { onOpenMovie(visit.movieId) },
                            onDelete = { deleteCandidate = visit },
                        )
                    }
                }
            }
        }
    }

    deleteCandidate?.let { visit ->
        AlertDialog(
            onDismissRequest = { if (state.deletingVisitId == null) deleteCandidate = null },
            title = { Text("Delete this cinema visit?", color = VaultText) },
            text = { Text("${visit.cinemaName} will be removed from your saved visits.", color = VaultMuted) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteVisit(visit)
                        deleteCandidate = null
                    },
                    enabled = state.deletingVisitId == null,
                ) { Text("Delete", color = Color(0xFFFF777F)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }, enabled = state.deletingVisitId == null) {
                    Text("Cancel", color = VaultMuted)
                }
            },
            containerColor = VaultSurface,
        )
    }
}

@Composable
private fun CinemaVisitCard(
    visit: CinemaMapVisit,
    isDeleting: Boolean,
    anyDeleteInProgress: Boolean,
    onOpenMap: () -> Unit,
    onOpenMovie: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = VaultSurface), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(38.dp), color = VaultSurfaceElevated, shape = RoundedCornerShape(12.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Place, contentDescription = null, tint = VaultRed, modifier = Modifier.size(20.dp))
                    }
                }
                Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                    Text(visit.cinemaName, color = VaultText, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(visitDate(visit.visitedAt), color = VaultMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                }
                IconButton(onClick = onDelete, enabled = !anyDeleteInProgress) {
                    if (isDeleting) CircularProgressIndicator(Modifier.size(18.dp), color = VaultRed, strokeWidth = 2.dp)
                    else Icon(Icons.Default.DeleteOutline, contentDescription = "Delete cinema visit", tint = Color(0xFFFF777F))
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Movie, contentDescription = null, tint = VaultMuted, modifier = Modifier.size(17.dp))
                Text(
                    visit.movieTitle,
                    color = if (visit.movieAvailable) VaultText else VaultMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 7.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "%.5f, %.5f".format(Locale.US, visit.latitude, visit.longitude),
                color = VaultMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(start = 24.dp, top = 4.dp),
            )
            visit.description?.takeIf(String::isNotBlank)?.let { description ->
                Text(description, color = VaultMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }

            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Button(
                    onClick = onOpenMap,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = VaultRed),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Open map", modifier = Modifier.padding(start = 6.dp), fontSize = 12.sp)
                }
                Button(
                    onClick = onOpenMovie,
                    enabled = visit.movieAvailable,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = VaultSurfaceElevated),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(if (visit.movieAvailable) "View movie" else "Movie unavailable", fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun EmptyCinemaVisits() {
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Place, contentDescription = null, tint = VaultRed, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(13.dp))
            Text("No cinema visits yet", color = VaultText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "Open a movie's details and record a cinema visit to see it here.",
                color = VaultMuted,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

private fun visitDate(timestamp: Long): String = runCatching {
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
        .withLocale(Locale.getDefault())
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(timestamp))
}.getOrDefault("Visit date unavailable")
