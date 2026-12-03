package com.movievault.app.ui.form

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movievault.app.domain.model.Movie
import com.movievault.app.domain.model.MovieInput
import com.movievault.app.ui.theme.VaultBackground
import com.movievault.app.ui.theme.VaultMuted
import com.movievault.app.ui.theme.VaultRed
import com.movievault.app.ui.theme.VaultSurface
import com.movievault.app.ui.theme.VaultSurfaceElevated
import com.movievault.app.ui.theme.VaultText
import kotlinx.coroutines.flow.collect

@Composable
fun MovieFormScreen(
    viewModel: MovieFormViewModel,
    isEditing: Boolean,
    onCancel: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event == MovieFormEvent.Saved) onSaved()
        }
    }

    Scaffold(containerColor = VaultBackground) { padding ->
        Column(Modifier.fillMaxSize().background(VaultBackground).padding(padding)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 22.dp, top = 8.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onCancel, enabled = !state.isSaving) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to movie list", tint = VaultText)
                }
                Column(Modifier.padding(start = 7.dp)) {
                    Text("MOVIEVAULT", color = VaultRed, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text(if (isEditing) "EDIT MOVIE" else "ADD TO YOUR VAULT", color = VaultMuted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                }
            }

            when {
                state.isLoading -> FormLoading()
                isEditing && state.movie == null -> FormLoadError(state.errorMessage ?: "Movie not found.", viewModel::retryLoad)
                else -> MovieForm(
                    initialMovie = state.movie,
                    isSaving = state.isSaving,
                    errorMessage = state.errorMessage,
                    onSave = viewModel::save,
                )
            }
        }
    }
}

/** Shared create/edit form. The caller supplies the movie and persists the validated input. */
@Composable
fun MovieForm(
    initialMovie: Movie?,
    isSaving: Boolean,
    errorMessage: String?,
    onSave: (MovieInput) -> Unit,
) {
    var title by remember(initialMovie?.id) { mutableStateOf(initialMovie?.title.orEmpty()) }
    var director by remember(initialMovie?.id) { mutableStateOf(initialMovie?.director.orEmpty()) }
    var genre by remember(initialMovie?.id) { mutableStateOf(initialMovie?.genre.orEmpty()) }
    var releaseYear by remember(initialMovie?.id) { mutableStateOf(initialMovie?.releaseYear?.toString().orEmpty()) }
    var rating by remember(initialMovie?.id) { mutableStateOf(initialMovie?.rating?.toString().orEmpty()) }
    var description by remember(initialMovie?.id) { mutableStateOf(initialMovie?.description.orEmpty()) }
    var posterUrl by remember(initialMovie?.id) { mutableStateOf(initialMovie?.posterUrl.orEmpty()) }
    var watched by remember(initialMovie?.id) { mutableStateOf(initialMovie?.watched ?: false) }
    var validationError by remember(initialMovie?.id) { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 30.dp),
    ) {
        Surface(color = VaultSurface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = VaultRed.copy(alpha = .14f), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(46.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Movie, null, tint = VaultRed, modifier = Modifier.size(23.dp)) }
                }
                Column(Modifier.padding(start = 13.dp)) {
                    Text(if (initialMovie == null) "A new addition" else "Update your film", color = VaultText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Details can always be changed later.", color = VaultMuted, fontSize = 11.sp)
                }
            }
        }

        Spacer(Modifier.height(19.dp))
        if (errorMessage != null) {
            Surface(color = Color(0xFF3A1C22), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(errorMessage, color = Color(0xFFFFB9BD), fontSize = 13.sp, modifier = Modifier.padding(13.dp))
            }
            Spacer(Modifier.height(12.dp))
        }
        if (validationError != null) {
            Text(validationError!!, color = Color(0xFFFFB9BD), fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
        }

        MovieFormField(
            value = title,
            onValueChange = { title = it; validationError = null },
            label = "Title",
            placeholder = "Movie title",
            required = true,
        )
        Spacer(Modifier.height(13.dp))
        MovieFormField(director, { director = it }, "Director", "Director's name")
        Spacer(Modifier.height(13.dp))
        MovieFormField(genre, { genre = it }, "Genre", "e.g. Drama, Science Fiction")
        Spacer(Modifier.height(13.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            MovieFormField(
                value = releaseYear,
                onValueChange = { releaseYear = it },
                label = "Release year",
                placeholder = "2016",
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Number,
            )
            MovieFormField(
                value = rating,
                onValueChange = { rating = it },
                label = "Rating / 10",
                placeholder = "8.5",
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Decimal,
            )
        }
        Spacer(Modifier.height(13.dp))
        MovieFormField(posterUrl, { posterUrl = it }, "Poster URL", "https://…")
        Spacer(Modifier.height(13.dp))
        MovieFormField(
            value = description,
            onValueChange = { description = it },
            label = "Description",
            placeholder = "What is this film about?",
            singleLine = false,
        )
        Spacer(Modifier.height(13.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(VaultSurface)
                .clickable(enabled = !isSaving) { watched = !watched }.padding(horizontal = 12.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = watched, onCheckedChange = { watched = it }, enabled = !isSaving)
            Column(Modifier.padding(start = 4.dp)) {
                Text("Watched", color = VaultText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("Add this film to your watched collection", color = VaultMuted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = {
                val parsedYear = releaseYear.trim().takeIf(String::isNotEmpty)?.toIntOrNull()
                val parsedRating = rating.trim().takeIf(String::isNotEmpty)?.toDoubleOrNull()
                val poster = posterUrl.trim().takeIf(String::isNotEmpty)
                validationError = when {
                    title.isBlank() -> "Enter a movie title."
                    title.trim().length > 200 -> "Title must be 200 characters or fewer."
                    director.trim().length > 120 -> "Director must be 120 characters or fewer."
                    genre.trim().length > 80 -> "Genre must be 80 characters or fewer."
                    description.trim().length > 5000 -> "Description must be 5000 characters or fewer."
                    releaseYear.isNotBlank() && (parsedYear == null || parsedYear !in 1888..(java.time.Year.now().value + 10)) -> "Enter a reasonable release year."
                    rating.isNotBlank() && (parsedRating == null || parsedRating !in 0.0..10.0) -> "Rating must be between 0 and 10."
                    poster != null && (poster.length > 2048 || !isHttpUrl(poster)) -> "Enter a valid HTTP or HTTPS poster URL."
                    else -> null
                }
                if (validationError == null) {
                    onSave(
                        MovieInput(
                            title = title.trim(),
                            director = director.trim().takeIf(String::isNotEmpty),
                            genre = genre.trim().takeIf(String::isNotEmpty),
                            releaseYear = parsedYear,
                            rating = parsedRating,
                            description = description.trim().takeIf(String::isNotEmpty),
                            posterUrl = poster,
                            watched = watched,
                        ),
                    )
                }
            },
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = VaultRed),
        ) {
            if (isSaving) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            else {
                Icon(Icons.Default.Check, null)
                Text(if (initialMovie == null) "Save movie" else "Save changes", modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
            }
        }
        Text("* Required", color = VaultMuted, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), textAlign = TextAlign.Center)
    }
}

@Composable
private fun MovieFormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    required: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(if (required) "$label *" else label) },
        placeholder = { Text(placeholder, color = VaultMuted.copy(alpha = .75f)) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VaultRed,
            unfocusedBorderColor = VaultSurfaceElevated,
            focusedLabelColor = VaultRed,
            unfocusedLabelColor = VaultMuted,
            focusedTextColor = VaultText,
            unfocusedTextColor = VaultText,
            cursorColor = VaultRed,
        ),
    )
}

@Composable
private fun FormLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = VaultRed)
            Spacer(Modifier.height(12.dp))
            Text("Loading movie…", color = VaultMuted)
        }
    }
}

@Composable
private fun FormLoadError(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, color = Color(0xFFFFB9BD), textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = VaultRed)) { Text("Try again") }
        }
    }
}

private fun isHttpUrl(value: String): Boolean = runCatching {
    val uri = Uri.parse(value)
    uri.scheme in listOf("http", "https") && android.util.Patterns.WEB_URL.matcher(value).matches()
}.getOrDefault(false)
