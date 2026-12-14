package com.example.astralite.ui.screens.profile

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.astralite.data.repository.LocationRepository
import com.example.astralite.domain.model.BirthLocation
import com.example.astralite.ui.viewmodel.AuthUiState
import com.example.astralite.ui.viewmodel.AuthViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

@Composable
fun ProfileScreen(state: AuthUiState, vm: AuthViewModel) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("My profile", style = MaterialTheme.typography.headlineMedium)
        if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        val p = state.profile
        if (p == null) {
            if (!state.isLoading) Text("Profile unavailable. Retry to load your account.")
        } else {
            var name by rememberSaveable(p.name, p.uid) { mutableStateOf(p.name) }
            var date by rememberSaveable(p.birthDate, p.uid) { mutableStateOf(p.birthDate) }
            var time by rememberSaveable(p.birthTime, p.uid) { mutableStateOf(p.birthTime) }
            var timeKnown by rememberSaveable(p.timeKnown, p.uid) { mutableStateOf(p.timeKnown) }
            var city by rememberSaveable(p.birthCity, p.uid) { mutableStateOf(p.birthCity) }
            var lat by rememberSaveable(p.latitude, p.uid) { mutableStateOf(p.latitude) }
            var lng by rememberSaveable(p.longitude, p.uid) { mutableStateOf(p.longitude) }
            var zone by rememberSaveable(p.timezone, p.uid) { mutableStateOf(p.timezone) }
            var results by remember { mutableStateOf(emptyList<BirthLocation>()) }
            var searching by remember { mutableStateOf(false) }
            var searchError by remember { mutableStateOf<String?>(null) }
            var retry by remember { mutableIntStateOf(0) }
            val repository = remember { LocationRepository() }
            val selected = lat != null && lng != null && zone.isNotBlank() && city.isNotBlank()
            LaunchedEffect(city, selected, retry) {
                results = emptyList(); searchError = null; searching = false
                if (!selected && city.trim().length >= 2) {
                    searching = true
                    try {
                        delay(400)
                        results = repository.search(city)
                        if (results.isEmpty()) searchError = "No matching cities. Try another spelling."
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { searchError = "City search failed. Check your connection and retry." }
                    finally { searching = false }
                }
            }
            Text(p.email, style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true, enabled = !state.isLoading)
            OutlinedButton(onClick = {
                val initial = runCatching { LocalDate.parse(date) }.getOrElse { LocalDate.now().minusYears(18) }
                val dialog = DatePickerDialog(context, { _, y, m, d -> date = LocalDate.of(y, m + 1, d).toString() }, initial.year, initial.monthValue - 1, initial.dayOfMonth)
                dialog.datePicker.maxDate = System.currentTimeMillis()
                dialog.show()
            }, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) { Text(if (date.isBlank()) "Select birth date" else "Birth date: $date") }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = !timeKnown, onCheckedChange = { timeKnown = !it }, enabled = !state.isLoading)
                Text("I don't know my birth time")
            }
            if (timeKnown) OutlinedButton(onClick = {
                val initial = runCatching { LocalTime.parse(time) }.getOrElse { LocalTime.NOON }
                TimePickerDialog(context, { _, h, m -> time = String.format(Locale.ROOT, "%02d:%02d", h, m) }, initial.hour, initial.minute, true).show()
            }, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) { Text(if (time.isBlank()) "Select birth time" else "Birth time: $time") }
            OutlinedTextField(city, { city = it; lat = null; lng = null; zone = "" }, Modifier.fillMaxWidth(), label = { Text("Birth city") }, singleLine = true, enabled = !state.isLoading)
            if (searching) LinearProgressIndicator(Modifier.fillMaxWidth())
            searchError?.let { Text(it, color = MaterialTheme.colorScheme.error); TextButton(onClick = { retry++ }) { Text("Retry") } }
            results.forEach { location ->
                OutlinedButton(onClick = { city = location.label; lat = location.latitude; lng = location.longitude; zone = location.timezone }, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) { Text(location.label) }
            }
            if (selected) Text("Location selected · $zone", color = MaterialTheme.colorScheme.primary)
            else Text("Search for a city and choose a matching result. Coordinates are detected automatically.", style = MaterialTheme.typography.bodySmall)
            Text("City data: Open-Meteo / GeoNames", style = MaterialTheme.typography.labelSmall)
            Button(onClick = { vm.saveProfile(name, date, time, city, lat.toString(), lng.toString(), zone, timeKnown) }, enabled = !state.isLoading && selected, modifier = Modifier.fillMaxWidth()) { Text("Save profile") }
            NotificationSettings(p.uid, p.birthDate.isNotBlank() && p.birthCity.isNotBlank() && p.latitude != null && p.longitude != null && p.timezone.isNotBlank() && (!p.timeKnown || p.birthTime.isNotBlank()))
        }
        OutlinedButton(onClick = vm::refreshProfile, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) { Text("Reload profile") }
        TextButton(onClick = vm::logout, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
    }
}
