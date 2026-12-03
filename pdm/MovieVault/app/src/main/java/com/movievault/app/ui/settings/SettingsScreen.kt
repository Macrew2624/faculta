package com.movievault.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import com.movievault.app.ui.theme.VaultBackground
import com.movievault.app.ui.theme.VaultMuted
import com.movievault.app.ui.theme.VaultRed
import com.movievault.app.ui.theme.VaultSurface
import com.movievault.app.ui.theme.VaultText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onLogout: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.setNotificationsEnabled(true)
        else viewModel.onNotificationPermissionDenied()
    }

    Scaffold(containerColor = VaultBackground) { insets ->
        Column(
            Modifier.fillMaxSize().background(VaultBackground).padding(insets)
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            Text("MOVIEVAULT", color = VaultRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.3.sp)
            Text("Settings", color = VaultText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(state.username?.let { "Signed in as $it" } ?: "Personalize your vault", color = VaultMuted, fontSize = 13.sp)

            Spacer(Modifier.height(24.dp))
            Surface(color = VaultSurface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    PreferenceSwitchRow(
                        icon = { Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = VaultRed) },
                        title = "Movie notifications",
                        description = "Allow reminders and movie updates",
                        checked = state.notificationsEnabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                viewModel.setNotificationsEnabled(false)
                            } else if (
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setNotificationsEnabled(true)
                            }
                        },
                    )
                    PreferenceSwitchRow(
                        icon = { Icon(Icons.Default.DarkMode, contentDescription = null, tint = VaultRed) },
                        title = "Dark cinematic theme",
                        description = if (state.darkThemeEnabled) "Dark appearance is on" else "Use the light appearance",
                        checked = state.darkThemeEnabled,
                        onCheckedChange = viewModel::setDarkThemeEnabled,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Surface(color = VaultSurface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(17.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        Icon(Icons.Default.Sync, contentDescription = null, tint = VaultRed)
                        Column {
                            Text("Last successful sync", color = VaultText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(formatTimestamp(state.lastSuccessfulSyncAt), color = VaultMuted, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (state.syncWorkState.isRunning) {
                            CircularProgressIndicator(Modifier.padding(end = 9.dp).size(18.dp), color = VaultRed, strokeWidth = 2.dp)
                        }
                        val statusText = when {
                            state.syncWorkState.isRunning -> "Synchronization is running"
                            state.failedMovieChanges > 0 -> "${state.failedMovieChanges} saved change${if (state.failedMovieChanges == 1) " needs" else "s need"} attention"
                            state.pendingMovieChanges > 0 && !state.syncWorkState.isQueued -> "${state.pendingMovieChanges} change${if (state.pendingMovieChanges == 1) " is" else "s are"} waiting to sync"
                            state.syncWorkState.lastError != null -> state.syncWorkState.lastError
                            state.pendingMovieChanges > 0 -> "${state.pendingMovieChanges} change${if (state.pendingMovieChanges == 1) " is" else "s are"} queued to sync"
                            state.syncWorkState.isQueued -> "Synchronization is scheduled"
                            else -> "Automatic sync is scheduled every 15 minutes"
                        }
                        Text(statusText ?: "Synchronization status unavailable", color = if (state.failedMovieChanges > 0 || state.syncWorkState.lastError != null) MaterialTheme.colorScheme.error else VaultMuted, fontSize = 12.sp)
                    }
                    state.failureMessage?.let { message ->
                        Spacer(Modifier.height(6.dp))
                        Text(message, color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = viewModel::syncNow,
                        enabled = !state.syncWorkState.isRunning,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultRed),
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null)
                        Text("Sync Now", modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
                    }
                }
            }

            state.errorMessage?.let { message ->
                Spacer(Modifier.height(12.dp))
                Text(message, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }

            Spacer(Modifier.weight(1f))
            Button(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VaultRed),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Text("Sign out", modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PreferenceSwitchRow(
    icon: @Composable () -> Unit,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Column(Modifier.weight(1f).padding(start = 13.dp, end = 8.dp)) {
            Text(title, color = VaultText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(description, color = VaultMuted, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun formatTimestamp(timestamp: Long?): String = timestamp?.let {
    runCatching {
        DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(it))
    }.getOrNull()
} ?: "Not synchronized yet"
