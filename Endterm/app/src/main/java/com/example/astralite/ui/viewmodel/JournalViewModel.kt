package com.example.astralite.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.astralite.data.local.JournalEntry
import com.example.astralite.data.repository.JournalRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate

data class JournalUiState(val entries: List<JournalEntry> = emptyList(), val loading: Boolean = true,
    val saving: Boolean = false, val error: String? = null)

class JournalViewModel(private val repository: JournalRepository) : ViewModel() {
    private val _state = MutableStateFlow(JournalUiState())
    val state = _state.asStateFlow()
    init {
        viewModelScope.launch {
            repository.observe().catch { e -> _state.update { it.copy(loading = false, error = e.message ?: "Cannot load journal") } }
                .collect { entries -> _state.update { it.copy(entries = entries, loading = false) } }
        }
    }
    fun clearError() { _state.update { it.copy(error = null) } }
    fun save(id: Long?, date: String, title: String, body: String, mood: String?, onSuccess: () -> Unit) {
        if (body.isBlank()) { _state.update { it.copy(error = "Write a few words before saving") }; return }
        if (runCatching { LocalDate.parse(date) }.isFailure) { _state.update { it.copy(error = "Select a valid date") }; return }
        execute(onSuccess) { repository.save(id, date, title.trim(), body.trim(), mood) }
    }
    fun delete(id: Long, onSuccess: () -> Unit) = execute(onSuccess) { repository.delete(id) }
    private fun execute(onSuccess: () -> Unit, action: suspend () -> Unit) {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try { action(); onSuccess() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.update { it.copy(error = e.message ?: "Could not save your changes") } }
            finally { _state.update { it.copy(saving = false) } }
        }
    }
}
