package com.movievault.app.ui.visits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.movievault.app.domain.model.CinemaMapVisit
import com.movievault.app.repository.CinemaVisitRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class CinemaVisitUiState(
    val isLoading: Boolean = true,
    val visits: List<CinemaMapVisit> = emptyList(),
    val deletingVisitId: Long? = null,
    val errorMessage: String? = null,
)

class CinemaVisitViewModel(
    private val repository: CinemaVisitRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(CinemaVisitUiState())
    val uiState = _uiState.asStateFlow()
    private var visitsJob: Job? = null

    init {
        observeVisits()
    }

    private fun observeVisits() {
        visitsJob?.cancel()
        visitsJob = viewModelScope.launch {
            repository.observeAllVisits()
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Could not load your cinema visits.",
                    )
                }
                .collect { visits ->
                    _uiState.value = _uiState.value.copy(isLoading = false, visits = visits, errorMessage = null)
                }
        }
    }

    fun retry() {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        observeVisits()
    }

    fun deleteVisit(visit: CinemaMapVisit) {
        if (_uiState.value.deletingVisitId != null) return
        _uiState.value = _uiState.value.copy(deletingVisitId = visit.id, errorMessage = null)
        viewModelScope.launch {
            try {
                repository.deleteVisit(visit.id)
                _uiState.value = _uiState.value.copy(deletingVisitId = null)
                // The Room Flow removes the item here and updates the map in its own observer.
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(
                    deletingVisitId = null,
                    errorMessage = error.message ?: "Could not delete this cinema visit.",
                )
            }
        }
    }

    fun showMapError(message: String) {
        _uiState.value = _uiState.value.copy(errorMessage = message)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}

class CinemaVisitViewModelFactory(
    private val repository: CinemaVisitRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(CinemaVisitViewModel::class.java))
        return CinemaVisitViewModel(repository) as T
    }
}
