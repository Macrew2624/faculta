package com.movievault.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import com.movievault.app.ui.animations.AnimatedMoviePoster
import com.movievault.app.domain.model.Movie
import com.movievault.app.ui.theme.VaultBackground
import com.movievault.app.ui.theme.VaultMuted
import com.movievault.app.ui.theme.VaultRed
import com.movievault.app.ui.theme.VaultSurface
import com.movievault.app.ui.theme.VaultSurfaceElevated
import com.movievault.app.ui.theme.VaultText
import kotlinx.coroutines.flow.collect

private enum class MovieSortOrder(val label: String) {
    TITLE("Title"), YEAR("Year"), RATING("Rating")
}

@Composable
fun MovieListScreen(
    viewModel: MovieListViewModel,
    shakeViewModel: ShakeToDiscoverViewModel? = null,
    sectionTitle: String = "Your collection",
    onMovieClick: (Long) -> Unit,
    onAddMovie: () -> Unit,
    onEditMovie: (Long) -> Unit,
    onLogout: () -> Unit,
    onOpenCinemaMap: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(MovieSortOrder.TITLE) }
    var deleteCandidate by remember { mutableStateOf<Movie?>(null) }

    if (sectionTitle == "Your collection" && shakeViewModel != null) {
        LifecycleStartEffect(shakeViewModel) {
            shakeViewModel.startListening()
            onStopOrDispose { shakeViewModel.stopListening() }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                MovieListEvent.MovieDeleted -> deleteCandidate = null
            }
        }
    }

    val genres = remember(state.movies) {
        state.movies.mapNotNull { it.genre?.trim()?.takeIf(String::isNotEmpty) }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }
    val visibleMovies = remember(state.movies, searchQuery, selectedGenre, sortOrder) {
        state.movies.filter { movie ->
            movie.title.contains(searchQuery.trim(), ignoreCase = true) &&
                (selectedGenre == null || movie.genre.equals(selectedGenre, ignoreCase = true))
        }
        .let { movies ->
            when (sortOrder) {
                MovieSortOrder.TITLE -> movies.sortedBy { it.title.lowercase() }
                MovieSortOrder.YEAR -> movies.sortedByDescending { it.releaseYear ?: Int.MIN_VALUE }
                MovieSortOrder.RATING -> movies.sortedByDescending { it.rating ?: Double.NEGATIVE_INFINITY }
            }
        }
    }

    Scaffold(
        containerColor = VaultBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddMovie,
                containerColor = VaultRed,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add a movie")
            }
        },
    ) { contentPadding ->
        Column(
            Modifier.fillMaxSize().padding(contentPadding).background(VaultBackground),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("MOVIEVAULT", color = VaultRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.3.sp)
                    Text(sectionTitle, color = VaultText, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("${state.movies.size} ${if (state.movies.size == 1) "film" else "films"} in your vault", color = VaultMuted, fontSize = 12.sp)
                }
                if (state.isRefreshing) {
                    CircularProgressIndicator(Modifier.padding(12.dp).size(22.dp), color = VaultRed, strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh movies", tint = VaultText)
                    }
                }
                IconButton(onClick = onOpenCinemaMap) {
                    Icon(Icons.Default.Map, contentDescription = "Open Cinema Map", tint = VaultRed)
                }
                IconButton(onClick = onLogout, enabled = !state.isSaving) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = VaultMuted)
                }
            }

            MovieSearchField(value = searchQuery, onValueChange = { searchQuery = it })
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("SORT BY", color = VaultMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Box {
                    TextButton(onClick = { sortMenuExpanded = true }) {
                        Text(sortOrder.label, color = VaultText)
                        Icon(Icons.Default.MoreVert, contentDescription = "Choose sort order", tint = VaultMuted)
                    }
                    DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                        MovieSortOrder.entries.forEach { order ->
                            DropdownMenuItem(text = { Text(order.label) }, onClick = { sortOrder = order; sortMenuExpanded = false })
                        }
                    }
                }
            }

            val syncStatus = state.syncStatus
            val syncLabel = if (!syncStatus.isOnline) {
                if (syncStatus.pendingCount > 0) "Offline · ${syncStatus.pendingCount} change${if (syncStatus.pendingCount == 1) "" else "s"} saved on device" else "Offline · showing saved movies"
            } else when {
                syncStatus.failedCount > 0 -> "${syncStatus.failedCount} change${if (syncStatus.failedCount == 1) "" else "s"} need attention"
                syncStatus.pendingCount > 0 -> "Online · syncing ${syncStatus.pendingCount} saved change${if (syncStatus.pendingCount == 1) "" else "s"}"
                else -> "Online · synchronized"
            }
            val syncColor = when {
                syncStatus.failedCount > 0 -> Color(0xFFFFB45E)
                !syncStatus.isOnline -> VaultMuted
                syncStatus.pendingCount > 0 -> VaultRed
                else -> Color(0xFF78C99A)
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 18.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(Modifier.size(7.dp), shape = CircleShape, color = syncColor) { }
                Text(syncLabel, color = syncColor, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp).weight(1f))
                if (syncStatus.failedCount > 0) {
                    TextButton(onClick = viewModel::retryFailedSync, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Text("Retry", color = syncColor, fontSize = 11.sp)
                    }
                }
            }
            state.connectivityMessage?.let { message ->
                Text(
                    message,
                    color = if (syncStatus.isOnline) Color(0xFF9ADCB3) else VaultMuted,
                    fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth().padding(start = 37.dp, end = 20.dp, bottom = 3.dp),
                )
            }
            if (syncStatus.failedCount > 0 && syncStatus.failureMessage != null) {
                Text(
                    syncStatus.failureMessage!!,
                    color = Color(0xFFFFB9BD),
                    fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth().padding(start = 37.dp, end = 20.dp, bottom = 3.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (genres.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.foundation.lazy.LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = selectedGenre == null,
                                onClick = { selectedGenre = null },
                                label = { Text("All genres") },
                                leadingIcon = if (selectedGenre == null) ({ Icon(Icons.Default.FilterList, null, Modifier.size(16.dp)) }) else null,
                            )
                        }
                        items(genres) { genre ->
                            FilterChip(
                                selected = selectedGenre.equals(genre, ignoreCase = true),
                                onClick = { selectedGenre = if (selectedGenre.equals(genre, ignoreCase = true)) null else genre },
                                label = { Text(genre) },
                            )
                        }
                    }
                }
            }

            if (sectionTitle == "Your collection" && shakeViewModel != null) {
                ShakeToDiscoverContent(shakeViewModel, onMovieClick)
            }

            if (state.errorMessage != null && state.movies.isNotEmpty()) {
                ErrorBanner(message = state.errorMessage!!, onRetry = viewModel::refresh)
            }

            when {
                state.isLoading -> LoadingState()
                state.movies.isEmpty() && state.errorMessage != null -> ErrorState(
                    message = state.errorMessage!!,
                    onRetry = viewModel::refresh,
                )
                state.movies.isEmpty() -> EmptyState(onAddMovie = onAddMovie)
                visibleMovies.isEmpty() -> NoMatchesState(onClearFilters = { searchQuery = ""; selectedGenre = null })
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 158.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 94.dp),
                    horizontalArrangement = Arrangement.spacedBy(13.dp),
                    verticalArrangement = Arrangement.spacedBy(15.dp),
                ) {
                    items(visibleMovies, key = Movie::id) { movie ->
                        MovieCard(
                            movie = movie,
                            busy = state.isSaving,
                            onClick = { onMovieClick(movie.id) },
                            onEdit = { onEditMovie(movie.id) },
                            onDelete = { deleteCandidate = movie },
                        )
                    }
                }
            }
        }
    }

    deleteCandidate?.let { movie ->
        AlertDialog(
            onDismissRequest = { if (!state.isSaving) deleteCandidate = null },
            title = { Text("Remove from your vault?", color = VaultText) },
            text = { Text("${movie.title} will be deleted from your collection.", color = VaultMuted) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteMovie(movie.id) }, enabled = !state.isSaving) {
                    if (state.isSaving) CircularProgressIndicator(Modifier.size(18.dp), color = VaultRed, strokeWidth = 2.dp)
                    else Text("Delete", color = Color(0xFFFF777F))
                }
            },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Cancel", color = VaultMuted) } },
            containerColor = VaultSurface,
        )
    }
}

@Composable
private fun ShakeToDiscoverContent(
    viewModel: ShakeToDiscoverViewModel,
    onMovieClick: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ShakeToDiscoverCard(state = state, onMovieClick = onMovieClick)
}

@Composable
private fun ShakeToDiscoverCard(
    state: ShakeToDiscoverUiState,
    onMovieClick: (Long) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = VaultSurface),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Text("SHAKE TO DISCOVER", color = VaultRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Find your next film", color = VaultText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (state.orientationSensorAvailable) OrientationTiltIndicator(state.orientation)
            }
            Spacer(Modifier.height(4.dp))

            when {
                !state.accelerometerAvailable -> Text(
                    "This device has no accelerometer, so shake discovery is unavailable.",
                    color = VaultMuted,
                    fontSize = 12.sp,
                )
                state.movies == null -> Text("Loading your local collection…", color = VaultMuted, fontSize = 12.sp)
                state.movies.isEmpty() -> Text(
                    "Your local collection is empty. Add a movie to start discovering films.",
                    color = VaultMuted,
                    fontSize = 12.sp,
                )
                else -> {
                    Text(
                        if (state.selection == null) "Give your phone a gentle shake to pick a random movie." else "Shake again to discover another movie.",
                        color = VaultMuted,
                        fontSize = 12.sp,
                    )
                    AnimatedContent(
                        targetState = state.selection,
                        transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(180)) },
                        label = "shake-movie-selection",
                    ) { selection ->
                        if (selection != null) {
                            Row(
                                Modifier.fillMaxWidth().padding(top = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AnimatedMoviePoster(
                                    model = selection.movie.posterUrl,
                                    contentDescription = "Poster for ${selection.movie.title}",
                                    contentScale = ContentScale.Crop,
                                    modifier = orientationParallaxModifier(state.orientation)
                                        .size(width = 66.dp, height = 94.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(selection.movie.title, color = VaultText, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOfNotNull(selection.movie.releaseYear?.toString(), selection.movie.rating?.let { "★ ${String.format("%.1f", it)}" }).joinToString("  ·  ").ifBlank { "Year and rating unavailable" },
                                        color = VaultMuted,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                    OutlinedButton(
                                        onClick = { onMovieClick(selection.movie.id) },
                                        modifier = Modifier.padding(top = 7.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 3.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text("Details", modifier = Modifier.padding(start = 5.dp), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrientationTiltIndicator(orientation: com.movievault.app.sensors.DeviceOrientation) {
    val markerX = (orientation.rollDegrees / 35f).coerceIn(-1f, 1f) * 8f
    val markerY = (orientation.pitchDegrees / 35f).coerceIn(-1f, 1f) * 8f
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(VaultSurfaceElevated),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxWidth(0.55f).height(1.dp).background(VaultMuted.copy(alpha = 0.45f)))
        Box(Modifier.height(18.dp).width(1.dp).background(VaultMuted.copy(alpha = 0.45f)))
        Box(
            Modifier.offset(x = markerX.dp, y = markerY.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(VaultRed),
        )
    }
}

@Composable
private fun orientationParallaxModifier(orientation: com.movievault.app.sensors.DeviceOrientation): Modifier {
    val targetX = (orientation.rollDegrees / 35f).coerceIn(-1f, 1f) * 3.5f
    val targetY = (orientation.pitchDegrees / 35f).coerceIn(-1f, 1f) * 3.5f
    val offsetX by animateFloatAsState(targetX, tween(220, easing = FastOutSlowInEasing), label = "poster-parallax-x")
    val offsetY by animateFloatAsState(targetY, tween(220, easing = FastOutSlowInEasing), label = "poster-parallax-y")
    val rotation by animateFloatAsState(orientation.rollDegrees.coerceIn(-35f, 35f) * 0.035f, tween(220, easing = FastOutSlowInEasing), label = "poster-parallax-rotation")
    return Modifier.graphicsLayer {
        translationX = offsetX.dp.toPx()
        translationY = offsetY.dp.toPx()
        rotationZ = rotation
    }
}

@Composable
private fun MovieSearchField(value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        singleLine = true,
        placeholder = { Text("Search your movies", color = VaultMuted) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VaultMuted) },
        trailingIcon = if (value.isNotEmpty()) ({
            IconButton(onClick = { onValueChange("") }) {
                Icon(Icons.Default.Close, contentDescription = "Clear search", tint = VaultMuted)
            }
        }) else null,
        shape = RoundedCornerShape(15.dp),
        colors = movieFieldColors(),
    )
}

@Composable
private fun MovieCard(movie: Movie, busy: Boolean, onClick: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var menuExpanded by remember { mutableStateOf(false) }
    var hasEntered by remember(movie.id) { mutableStateOf(false) }
    LaunchedEffect(movie.id) { hasEntered = true }
    AnimatedVisibility(
        visible = hasEntered,
        enter = fadeIn(tween(240)) + slideInVertically(initialOffsetY = { it / 16 }, animationSpec = tween(240)) + scaleIn(tween(240), initialScale = .97f),
    ) {
      Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = VaultSurface),
        shape = RoundedCornerShape(18.dp),
      ) {
        Column {
            Box(
                Modifier.fillMaxWidth().height(205.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF51242B), Color(0xFF232127), Color(0xFF151518)))),
            ) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = VaultRed.copy(alpha = .72f), modifier = Modifier.size(38.dp))
                    Spacer(Modifier.height(7.dp))
                    Text(movie.title.take(24).uppercase(), color = VaultText.copy(alpha = .65f), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                }
                movie.posterUrl?.takeIf(String::isNotBlank)?.let { posterUrl ->
                    AnimatedMoviePoster(
                        model = posterUrl,
                        contentDescription = "Poster for ${movie.title}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                    IconButton(onClick = { menuExpanded = true }, enabled = !busy) {
                        Surface(color = Color.Black.copy(alpha = .58f), shape = CircleShape) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Movie actions", tint = Color.White, modifier = Modifier.padding(7.dp).size(20.dp))
                        }
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit movie") },
                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                            onClick = { menuExpanded = false; onEdit() },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete movie", color = Color(0xFFFF777F)) },
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = Color(0xFFFF777F)) },
                            onClick = { menuExpanded = false; onDelete() },
                        )
                    }
                }
                Surface(
                    modifier = Modifier.align(Alignment.BottomStart).padding(9.dp),
                    color = if (movie.watched) Color(0xCC2D674B) else Color(0xCC25252B),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    androidx.compose.animation.AnimatedContent(
                        targetState = movie.watched,
                        transitionSpec = { fadeIn(tween(160)) + scaleIn(tween(160)) togetherWith fadeOut(tween(100)) },
                        label = "watched-status-${movie.id}",
                    ) { watched -> Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (watched) Icon(Icons.Default.Check, null, tint = Color(0xFFB8F4D0), modifier = Modifier.size(13.dp))
                        Text(
                            if (watched) "Watched" else "To watch",
                            color = if (watched) Color(0xFFB8F4D0) else VaultText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = if (watched) 3.dp else 0.dp),
                        )
                    } }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp)) {
                Text(movie.title, color = VaultText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    listOfNotNull(movie.releaseYear?.toString(), movie.genre?.takeIf(String::isNotBlank)).joinToString(" · ").ifBlank { "Details not added" },
                    color = VaultMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, contentDescription = "Rating", tint = Color(0xFFFFC857), modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(movie.rating?.let { String.format("%.1f", it) } ?: "Not rated", color = VaultText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
      }
    }
}

@Composable
private fun LoadingState() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = VaultRed)
            Spacer(Modifier.height(14.dp))
            Text("Opening your vault…", color = VaultMuted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun EmptyState(onAddMovie: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(color = VaultSurface, shape = CircleShape, modifier = Modifier.size(76.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Movie, null, tint = VaultRed, modifier = Modifier.size(34.dp)) }
            }
            Spacer(Modifier.height(18.dp))
            Text("Your vault is waiting", color = VaultText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(7.dp))
            Text("Add your first film and start building a collection that feels like yours.", color = VaultMuted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(18.dp))
            Button(onClick = onAddMovie, colors = ButtonDefaults.buttonColors(containerColor = VaultRed)) {
                Icon(Icons.Default.Add, null)
                Text("Add a movie", modifier = Modifier.padding(start = 7.dp))
            }
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("We couldn't load your vault", color = VaultText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(message, color = VaultMuted, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = VaultRed)) { Text("Try again") }
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp)).background(Color(0xFF3A1C22)).padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, color = Color(0xFFFFB9BD), fontSize = 12.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onRetry) { Text("Retry", color = Color(0xFFFFB9BD)) }
    }
}

@Composable
private fun NoMatchesState(onClearFilters: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("No matching films", color = VaultText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text("Try another title or genre.", color = VaultMuted, fontSize = 13.sp)
            TextButton(onClick = onClearFilters) { Text("Clear filters", color = VaultRed) }
        }
    }
}

@Composable
private fun movieFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = VaultRed,
    unfocusedBorderColor = VaultSurfaceElevated,
    focusedLabelColor = VaultRed,
    unfocusedLabelColor = VaultMuted,
    focusedTextColor = VaultText,
    unfocusedTextColor = VaultText,
    cursorColor = VaultRed,
)
