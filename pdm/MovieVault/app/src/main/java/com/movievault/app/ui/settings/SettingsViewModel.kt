package com.movievault.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.movievault.app.data.local.MovieDao
import com.movievault.app.data.local.PendingMovieOperation
import com.movievault.app.data.preferences.PreferencesRepository
import com.movievault.app.network.MovieSyncScheduler
import com.movievault.app.network.SyncWorkState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

data class SettingsUiState(
    val username: String? = null,
    val darkThemeEnabled: Boolean = true,
    val notificationsEnabled: Boolean = false,
    val lastSuccessfulSyncAt: Long? = null,
    val syncWorkState: SyncWorkState = SyncWorkState(),
    val pendingMovieChanges: Int = 0,
    val failedMovieChanges: Int = 0,
    val failureMessage: String? = null,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(
    private val preferences: PreferencesRepository,
    private val syncScheduler: MovieSyncScheduler,
    movieDao: MovieDao,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        val operations = preferences.userId.flatMapLatest { userId ->
            if (userId == null) flowOf(emptyList()) else movieDao.observeOperations(userId)
        }
        viewModelScope.launch {
            combine(
                preferences.username,
                preferences.darkThemeEnabled,
                preferences.notificationsEnabled,
                preferences.lastSuccessfulSyncAt,
            ) { username, darkThemeEnabled, notificationsEnabled, lastSuccessfulSyncAt ->
                SettingsUiState(
                    username = username,
                    darkThemeEnabled = darkThemeEnabled,
                    notificationsEnabled = notificationsEnabled,
                    lastSuccessfulSyncAt = lastSuccessfulSyncAt,
                )
            }.combine(syncScheduler.observeWorkState()) { settings, workState ->
                settings.copy(syncWorkState = workState)
            }.combine(operations) { settings, pending ->
                settings.copy(
                    pendingMovieChanges = pending.size,
                    failedMovieChanges = pending.count { it.status == PendingMovieOperation.FAILED },
                    failureMessage = pending.firstOrNull { it.status == PendingMovieOperation.FAILED }?.lastError,
                )
            }.catch { error ->
                _uiState.value = _uiState.value.copy(errorMessage = error.message ?: "Could not load settings.")
            }.collect { state -> _uiState.value = state }
        }
    }

    fun setDarkThemeEnabled(enabled: Boolean) = updatePreference {
        preferences.setDarkThemeEnabled(enabled)
    }

    fun setNotificationsEnabled(enabled: Boolean) = updatePreference {
        preferences.setNotificationsEnabled(enabled)
    }

    fun onNotificationPermissionDenied() {
        _uiState.value = _uiState.value.copy(errorMessage = "Allow notifications in Android settings to receive MovieVault updates.")
    }

    fun syncNow() {
        try {
            syncScheduler.enqueueNow()
            _uiState.value = _uiState.value.copy(errorMessage = null)
        } catch (error: Exception) {
            _uiState.value = _uiState.value.copy(errorMessage = error.message ?: "Could not schedule synchronization.")
        }
    }

    private fun updatePreference(write: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                write()
                _uiState.value = _uiState.value.copy(errorMessage = null)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = error.message ?: "Could not save this setting.")
            }
        }
    }
}

class SettingsViewModelFactory(
    private val preferences: PreferencesRepository,
    private val syncScheduler: MovieSyncScheduler,
    private val movieDao: MovieDao,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(SettingsViewModel::class.java))
        return SettingsViewModel(preferences, syncScheduler, movieDao) as T
    }
}
