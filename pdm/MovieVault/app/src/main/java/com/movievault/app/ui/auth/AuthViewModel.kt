package com.movievault.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.movievault.app.repository.AuthRepository
import com.movievault.app.repository.toAuthMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val noticeMessage: String? = null,
)

sealed interface AuthEvent {
    data object LoginSucceeded : AuthEvent
    data object RegistrationSucceeded : AuthEvent
    data object LogoutSucceeded : AuthEvent
}

class AuthViewModel(
    private val repository: AuthRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AuthEvent>(extraBufferCapacity = 1)
    val events = _events.asSharedFlow()

    fun login(email: String, password: String) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            try {
                repository.login(email, password)
                _uiState.value = AuthUiState()
                _events.emit(AuthEvent.LoginSucceeded)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = AuthUiState(errorMessage = error.toAuthMessage())
            }
        }
    }

    fun register(username: String, email: String, password: String) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            try {
                repository.register(username, email, password)
                _uiState.value = AuthUiState(noticeMessage = "Your account is ready. Sign in to enter your vault.")
                _events.emit(AuthEvent.RegistrationSucceeded)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = AuthUiState(errorMessage = error.toAuthMessage())
            }
        }
    }

    fun logout() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            try {
                repository.logout()
                _uiState.value = AuthUiState()
                _events.emit(AuthEvent.LogoutSucceeded)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.value = AuthUiState(errorMessage = error.toAuthMessage())
            }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, noticeMessage = null)
    }

    fun clearError() {
        if (_uiState.value.errorMessage != null) {
            _uiState.value = _uiState.value.copy(errorMessage = null)
        }
    }
}

class AuthViewModelFactory(
    private val repository: AuthRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(AuthViewModel::class.java))
        return AuthViewModel(repository) as T
    }
}
