package com.example.astralite.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.astralite.data.repository.ForecastRepository
import com.example.astralite.data.repository.ForecastResult
import com.example.astralite.domain.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ForecastUiState(val loading: Boolean = false, val result: ForecastResult? = null, val error: String? = null)
class ForecastViewModel(private val repository: ForecastRepository) : ViewModel() {
    private val _state = MutableStateFlow(ForecastUiState())
    val state = _state.asStateFlow()
    private var job: Job? = null
    fun load(profile: UserProfile, weekly: Boolean, date: LocalDate, refresh: Boolean = false) {
        job?.cancel()
        _state.value = ForecastUiState(loading = true)
        job = viewModelScope.launch {
            try { _state.value = ForecastUiState(result = repository.load(profile, weekly, date, refresh)) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.value = ForecastUiState(error = e.message ?: "Forecast unavailable") }
        }
    }
}
