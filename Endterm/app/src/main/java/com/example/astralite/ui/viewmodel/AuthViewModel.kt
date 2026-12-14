package com.example.astralite.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.astralite.data.repository.AuthRepository
import com.example.astralite.domain.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class AuthUiState(
    val uid: String? = null,
    val guest: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val profile: UserProfile? = null,
    val message: String? = null
)

class AuthViewModel : ViewModel() {
    private val repository = AuthRepository()
    private val _uiState = MutableStateFlow(AuthUiState(uid = repository.currentUser?.uid))
    val uiState = _uiState.asStateFlow()

    init { if (repository.currentUser != null) refreshProfile() }

    fun clearError() { _uiState.update { it.copy(error = null, message = null) } }
    fun continueAsGuest() { if (!_uiState.value.isLoading) _uiState.value = AuthUiState(guest = true) }
    fun logout() {
        if (_uiState.value.isLoading) return
        repository.logout()
        _uiState.value = AuthUiState()
    }
    fun login(email: String, password: String) {
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() || password.isBlank()) {
            fail("Enter a valid email and password"); return
        }
        execute { repository.login(email.trim(), password); loadProfile() }
    }
    fun register(name: String, email: String, password: String, confirm: String) {
        val error = when {
            name.isBlank() -> "Enter your name"
            !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "Invalid email address"
            password.length < 6 -> "Use at least 6 characters"
            password != confirm -> "Passwords do not match"
            else -> null
        }
        if (error != null) { fail(error); return }
        execute { repository.register(name.trim(), email.trim(), password); loadProfile() }
    }
    fun refreshProfile() { if (repository.currentUser != null) execute { loadProfile() } }
    private suspend fun loadProfile() {
        _uiState.update { it.copy(uid = repository.currentUser?.uid, guest = false) }
        val profile = repository.getProfile()
        _uiState.update { it.copy(profile = profile) }
    }
    fun saveProfile(name: String, date: String, time: String, city: String, lat: String, lng: String, tz: String, timeKnown: Boolean) {
        val profile = _uiState.value.profile ?: return
        val parsedDate = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
        val parsedTime = runCatching { LocalTime.parse(time.trim()) }.getOrNull()
        val latitude = lat.trim().toDoubleOrNull()
        val longitude = lng.trim().toDoubleOrNull()
        val error = when {
            name.isBlank() || city.isBlank() -> "Enter your name and birth city"
            parsedDate == null || parsedDate.isAfter(LocalDate.now()) -> "Use a valid birth date (YYYY-MM-DD)"
            timeKnown && parsedTime == null -> "Use a valid birth time (HH:mm)"
            latitude == null || latitude !in -90.0..90.0 -> "Latitude must be between -90 and 90"
            longitude == null || longitude !in -180.0..180.0 -> "Longitude must be between -180 and 180"
            tz.trim() !in ZoneId.getAvailableZoneIds() -> "Enter an IANA time zone, e.g. Asia/Almaty"
            else -> null
        }
        if (error != null) { fail(error); return }
        execute {
            val saved = repository.updateProfile(profile.copy(
                name = name.trim(), birthDate = parsedDate.toString(), birthTime = if (timeKnown) requireNotNull(parsedTime).toString() else "", timeKnown = timeKnown,
                birthCity = city.trim(), latitude = latitude, longitude = longitude, timezone = tz.trim()
            ))
            _uiState.update { it.copy(profile = saved, message = "Profile saved") }
        }
    }
    private fun fail(message: String) { _uiState.update { it.copy(error = message, message = null) } }
    private fun execute(action: suspend () -> Unit) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null, message = null) }
        viewModelScope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                _uiState.update { it.copy(uid = repository.currentUser?.uid, error = e.localizedMessage ?: "Request failed. Try again.") }
            } finally { _uiState.update { it.copy(isLoading = false) } }
        }
    }
}
