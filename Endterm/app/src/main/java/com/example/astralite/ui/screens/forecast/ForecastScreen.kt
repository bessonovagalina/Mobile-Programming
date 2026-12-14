package com.example.astralite.ui.screens.forecast

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.astralite.data.repository.ForecastRepository
import com.example.astralite.domain.model.UserProfile
import com.example.astralite.ui.viewmodel.ForecastViewModel
import com.example.astralite.domain.model.ForecastHighlight
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@Composable
fun ForecastScreen(profile: UserProfile?, profileLoading: Boolean, profileError: String?, retryProfile: () -> Unit, openProfile: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Your horoscope", style = MaterialTheme.typography.headlineMedium)
        if (profile == null) {
            if (profileLoading) CircularProgressIndicator() else {
                Text(profileError ?: "Load your profile to continue.")
                Button(onClick = retryProfile) { Text("Retry") }
            }
            return@Column
        }
        if (profile.birthDate.isBlank() || profile.birthCity.isBlank() || profile.latitude == null ||
            profile.longitude == null || profile.timezone.isBlank() || (profile.timeKnown && profile.birthTime.isBlank())) {
            Text("Complete your birth profile to unlock personal forecasts.")
            Button(onClick = openProfile) { Text("Complete profile") }
            return@Column
        }
        key(profile.uid, profile.birthDate, profile.birthTime, profile.birthCity, profile.latitude, profile.longitude, profile.timezone, profile.timeKnown) {
            ForecastContent(profile)
        }
    }
}

@Composable
private fun ForecastContent(profile: UserProfile) {
    val context = LocalContext.current.applicationContext
    val factory = remember(context) { viewModelFactory { initializer { ForecastViewModel(ForecastRepository(context)) } } }
    val vm: ForecastViewModel = viewModel(key = "forecast-" + profile.uid, factory = factory)
    val state by vm.state.collectAsStateWithLifecycle()
    var weekly by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val currentDate = if (weekly) today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) else today
    var savedDate by rememberSaveable(weekly, profile.uid, currentDate.toString()) { mutableStateOf<String?>(null) }
    val date = savedDate?.let { LocalDate.parse(it) } ?: currentDate
    val archiveRepository = remember(context) { ForecastRepository(context) }
    val savedDatesFlow = remember(profile, weekly) { archiveRepository.observeSavedDates(profile, weekly) }
    val savedDates by savedDatesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var selected by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(profile, weekly, date) { selected = null; vm.load(profile, weekly, date) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !weekly, onClick = { weekly = false }, label = { Text("Daily") })
        FilterChip(selected = weekly, onClick = { weekly = true }, label = { Text("Weekly") })
    }
    Text(if (weekly) "Week of $date" else date.toString())
    var archiveOpen by remember { mutableStateOf(false) }
    if (savedDates.isNotEmpty()) {
        OutlinedButton(onClick = { archiveOpen = true }) { Text("Saved forecasts (" + savedDates.size + ")") }
    }
    if (savedDate != null) TextButton(onClick = { savedDate = null }) { Text("Back to current forecast") }
    if (archiveOpen) AlertDialog(
        onDismissRequest = { archiveOpen = false },
        title = { Text("Saved forecasts") },
        text = { Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
            savedDates.forEach { day -> TextButton(onClick = { savedDate = day; archiveOpen = false }) { Text(day) } }
        } },
        confirmButton = { TextButton(onClick = { archiveOpen = false }) { Text("Close") } }
    )
    OutlinedButton(onClick = { vm.load(profile, weekly, date, true) }, enabled = !state.loading) { Text("Refresh forecast") }
    if (state.loading) CircularProgressIndicator()
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    state.result?.let { result ->
        if (result.cached) Text("Saved forecast · " + result.date, style = MaterialTheme.typography.labelMedium)
        result.warning?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val content = result.data.optJSONObject("content") ?: JSONObject()
        val summary = content
        val personal = content.optJSONObject("personal") ?: result.data.optJSONObject("personal") ?: JSONObject()
        val theme = summary.text("theme")
        if (!weekly) Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (date == today) "Today’s insight" else "Daily insight", style = MaterialTheme.typography.titleMedium)
                Text(ForecastHighlight.from(result.data))
            }
        }
        if (theme.isNotBlank()) Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Theme", style = MaterialTheme.typography.titleMedium)
                Text(theme)
                val narrative = if (weekly) content.text("weekly_summary").ifBlank { content.text("text") } else content.text("text")
                if (narrative.isNotBlank()) Text(narrative)
                val keywords = summary.optJSONArray("keywords")
                if (keywords != null) Text(keywords.strings().joinToString(" · "))
            }
        }
        val astro = result.data.optJSONObject("astro") ?: JSONObject()
        val moon = astro.optJSONObject("moon_sign")?.text("label").orEmpty()
        val phase = astro.optJSONObject("moon_phase")?.text("label").orEmpty()
        if (moon.isNotBlank() || phase.isNotBlank()) Text(listOf(moon, phase).filter { it.isNotBlank() }.joinToString(" · "))
        val transits = personal.optJSONArray("transits_top") ?: content.optJSONArray("transits_top")
        if (transits != null && transits.length() > 0) {
            Text("Personal transits", style = MaterialTheme.typography.titleLarge)
            for (i in 0 until transits.length()) {
                val item = transits.optJSONObject(i) ?: continue
                OutlinedCard(onClick = { selected = item }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(item.text("label").ifBlank { item.text("aspect").ifBlank { "Transit" } }, style = MaterialTheme.typography.titleMedium)
                        item.text("exact_at").takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        Text("View interpretation")
                    }
                }
            }
        }
        val days = personal.optJSONArray("days")
        if (weekly && days != null) {
            Text("Day by day", style = MaterialTheme.typography.titleLarge)
            for (i in 0 until days.length()) {
                val day = days.optJSONObject(i) ?: continue
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                    Text(day.text("date").ifBlank { "Day " + (i + 1) }, style = MaterialTheme.typography.titleMedium)
                    Text(day.text("theme").ifBlank { day.text("summary").ifBlank { "No daily summary provided" } })
                } }
            }
        }
        if (theme.isBlank() && (transits == null || transits.length() == 0)) Text("No interpretation provided for this period.")
        Text("Astrology is for reflection and entertainment.", style = MaterialTheme.typography.bodySmall)
    }
    selected?.let { item ->
        val explanation = item.optJSONObject("explanation")
        val main = explanation?.text("main").orEmpty()
        val supporting = explanation?.opt("supporting")
        AlertDialog(onDismissRequest = { selected = null }, title = { Text(item.text("label").ifBlank { "Transit" }) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(main.ifBlank { "No detailed interpretation provided." })
                if (supporting is JSONArray) supporting.strings().forEach { Text(it, Modifier.padding(top = 8.dp)) }
                else if (supporting is String && supporting.isNotBlank()) Text(supporting, Modifier.padding(top = 8.dp))
            } }, confirmButton = { TextButton(onClick = { selected = null }) { Text("Close") } })
    }
}

private fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key, "")
private fun JSONArray.strings(): List<String> = (0 until length()).mapNotNull { opt(it) as? String }
