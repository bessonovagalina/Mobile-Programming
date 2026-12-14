package com.example.astralite.ui.screens.journal

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.astralite.ui.viewmodel.JournalViewModel
import java.time.LocalDate

@Composable
fun JournalScreen(vm: JournalViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf(false) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var mood by rememberSaveable { mutableStateOf<String?>(null) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var filterDate by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    fun pickDate(initial: String, onPick: (String) -> Unit) {
        val d = runCatching { LocalDate.parse(initial) }.getOrElse { LocalDate.now() }
        DatePickerDialog(context, { _, y, m, day -> onPick(LocalDate.of(y, m + 1, day).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    }
    Column(Modifier.fillMaxSize().imePadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (editing) "Your reflection" else "My Journal", style = MaterialTheme.typography.headlineMedium)
        Text("Private on this device · Available offline", style = MaterialTheme.typography.bodySmall)
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (state.loading || state.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (editing) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { pickDate(date) { date = it } }, enabled = !state.saving) { Text(date) }
                Text("How are you feeling? (optional)")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("😊", "😌", "😐", "😔", "😣").forEach { option ->
                        FilterChip(selected = mood == option, onClick = { mood = if (mood == option) null else option }, label = { Text(option) }, enabled = !state.saving)
                    }
                }
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Title (optional)") }, singleLine = true, enabled = !state.saving)
                OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth(), label = { Text("Your thoughts") }, minLines = 5, enabled = !state.saving)
                Button(onClick = { vm.save(editId, date, title, body, mood) { editing = false } }, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) { Text("Save entry") }
                TextButton(onClick = { editing = false; vm.clearError() }, enabled = !state.saving) { Text("Cancel") }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDate(filterDate ?: LocalDate.now().toString()) { filterDate = it } }) { Text(filterDate ?: "Filter by date") }
                if (filterDate != null) TextButton(onClick = { filterDate = null }) { Text("All") }
            }
            Button(onClick = {
                editId = null; title = ""; body = ""; mood = null; date = LocalDate.now().toString(); vm.clearError(); editing = true
            }, modifier = Modifier.fillMaxWidth(), enabled = !state.saving) { Text("+ New entry") }
            val entries = state.entries.filter { filterDate == null || it.entryDate == filterDate }
            if (!state.loading && entries.isEmpty()) Text("No entries yet for this view. Start with a reflection.")
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(entries, key = { it.id }) { entry ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(listOfNotNull(entry.mood, entry.title.ifBlank { "Reflection" }).joinToString(" "), style = MaterialTheme.typography.titleMedium)
                            Text(entry.entryDate, style = MaterialTheme.typography.labelMedium)
                            Text(entry.body, maxLines = 4)
                            Row {
                                TextButton(onClick = { editId = entry.id; title = entry.title; body = entry.body; mood = entry.mood; date = entry.entryDate; vm.clearError(); editing = true }, enabled = !state.saving) { Text("Read / Edit") }
                                TextButton(onClick = { deleteId = entry.id }, enabled = !state.saving) { Text("Delete") }
                            }
                        }
                    }
                }
            }
        }
    }
    deleteId?.let { id ->
        AlertDialog(onDismissRequest = { if (!state.saving) deleteId = null }, title = { Text("Delete entry?") }, text = { Text("This reflection will be permanently removed from this device.") }, confirmButton = {
            TextButton(onClick = { vm.delete(id) { deleteId = null } }, enabled = !state.saving) { Text("Delete") }
        }, dismissButton = { TextButton(onClick = { deleteId = null }, enabled = !state.saving) { Text("Cancel") } })
    }
}
