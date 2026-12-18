package com.example.recipebook.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.recipebook.*
import com.example.recipebook.data.CookingSession
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun Heading(title: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Peach)
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    TextButton(onClick = onBack) { Text("‹ Back") }
}

@Composable
fun CategoryFilter(categories: List<String>, selected: String, onSelect: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(categories, key = { it }) { category ->
            FilterChip(selected = selected == category, onClick = { onSelect(category) }, label = { Text(category) })
        }
    }
}

@Composable
fun RecipeListScreen(
    recipes: List<Recipe>, busy: Boolean,
    onOpen: (Int) -> Unit, onAdd: () -> Unit, onJournal: () -> Unit,
    onFavorite: (Int) -> Unit, onDelete: (Int) -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("All") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var deletingId by rememberSaveable { mutableStateOf<Int?>(null) }
    val filtered = remember(recipes, search, category, favoritesOnly) {
        recipes.filter { it.name.contains(search.trim(), true) &&
            (category == "All" || it.category == category) && (!favoritesOnly || it.isFavorite) }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading("My Recipe Book")
        OutlinedTextField(search, { search = it }, label = { Text("Search recipes") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        CategoryFilter(listOf("All") + recipeCategories, category) { category = it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = favoritesOnly, onCheckedChange = { favoritesOnly = it })
            Text("Favorites only")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onAdd, modifier = Modifier.weight(1f)) { Text("+ Add Recipe") }
            OutlinedButton(onClick = onJournal, modifier = Modifier.weight(1f)) { Text("Cooking journal") }
        }
        Text("${filtered.size} recipes", style = MaterialTheme.typography.labelLarge)
        if (filtered.isEmpty()) {
            Text(if (recipes.isEmpty()) "Your collection is empty. Add your first recipe!" else "No matching recipes.")
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)) {
            items(filtered, key = { it.id }) { recipe ->
                RecipeCard(recipe, busy, { onOpen(recipe.id) }, { onFavorite(recipe.id) }, { deletingId = recipe.id })
            }
        }
    }
    recipes.find { it.id == deletingId }?.let { recipe ->
        DeleteDialog(recipe.name, { deletingId = null }) { deletingId = null; onDelete(recipe.id) }
    }
}

@Composable
fun RecipeCard(recipe: Recipe, busy: Boolean, onOpen: () -> Unit, onFavorite: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(recipe.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${recipe.category} · ${recipe.minutes} min")
                }
                TextButton(onClick = onFavorite, enabled = !busy) { Text(if (recipe.isFavorite) "♥" else "♡", style = MaterialTheme.typography.headlineSmall) }
            }
            Spacer(Modifier.height(8.dp))
            Text("Ingredients: ${recipe.ingredients}")
            Row {
                TextButton(onClick = onOpen) { Text("Details") }
                TextButton(onClick = onDelete, enabled = !busy) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
fun RecipeForm(recipe: Recipe?, busy: Boolean, onBack: () -> Unit,
    onSave: (String, String, String, String) -> Unit) {
    var name by rememberSaveable(recipe?.id) { mutableStateOf(recipe?.name.orEmpty()) }
    var ingredients by rememberSaveable(recipe?.id) { mutableStateOf(recipe?.ingredients.orEmpty()) }
    var category by rememberSaveable(recipe?.id) { mutableStateOf(recipe?.category ?: "Breakfast") }
    var minutes by rememberSaveable(recipe?.id) { mutableStateOf((recipe?.minutes ?: 20).toString()) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val nameInvalid = name.isBlank() || name.length > 100
    val ingredientsInvalid = ingredientList(ingredients).isEmpty()
    val minutesInvalid = minutes.toIntOrNull()?.let { it !in 1..1440 } ?: true
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackButton(onBack)
        Heading(if (recipe == null) "Add New Recipe" else "Edit Recipe")
        OutlinedTextField(name, { name = it }, label = { Text("Recipe name") }, singleLine = true,
            isError = attempted && nameInvalid, supportingText = { if (attempted && nameInvalid) Text("Enter 1–100 characters.") },
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(ingredients, { ingredients = it }, label = { Text("Ingredients") },
            isError = attempted && ingredientsInvalid,
            supportingText = { Text(if (attempted && ingredientsInvalid) "Enter at least one ingredient." else "Separate ingredients with commas or new lines.") },
            modifier = Modifier.fillMaxWidth(), minLines = 3)
        Text("Category")
        CategoryFilter(recipeCategories, category) { category = it }
        OutlinedTextField(minutes, { minutes = it }, label = { Text("Cooking time (minutes)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
            isError = attempted && minutesInvalid, supportingText = { if (attempted && minutesInvalid) Text("Enter 1–1440 minutes.") },
            modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            attempted = true
            if (!nameInvalid && !ingredientsInvalid && !minutesInvalid) onSave(name, category, ingredients, minutes)
        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Save Recipe") }
    }
}

@Composable
private fun DeleteDialog(name: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Delete recipe?") },
        text = { Text("Delete \"$name\" and its cooking history? This cannot be undone.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
fun MissingRecipe(onBack: () -> Unit) {
    Column(Modifier.padding(20.dp)) { BackButton(onBack); Text("Recipe no longer exists.") }
}

@Composable
fun RecipeDetailScreen(
    recipe: Recipe, sessions: List<CookingSession>, busy: Boolean,
    onBack: () -> Unit, onEdit: () -> Unit, onFavorite: () -> Unit, onDelete: () -> Unit,
    onStart: () -> Unit, onCheck: (Int, Int, Boolean) -> Unit, onBegin: (Int) -> Unit,
    onFinish: (Int, Int) -> Unit, onCancel: (Int) -> Unit
) {
    var deleting by rememberSaveable { mutableStateOf(false) }
    val active = sessions.firstOrNull { it.status != CookingSession.COMPLETED }
    val completed = sessions.filter { it.status == CookingSession.COMPLETED }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp).testTag("detailList"), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            BackButton(onBack)
            Heading(recipe.name)
            Text("${recipe.category} · ${recipe.minutes} min")
            Row {
                TextButton(onClick = onFavorite, enabled = !busy) { Text(if (recipe.isFavorite) "♥ Favorite" else "♡ Favorite") }
                TextButton(onClick = onEdit, enabled = !busy) { Text("Edit") }
                TextButton(onClick = { deleting = true }, enabled = !busy) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        }
        item {
            Text("Ingredients", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(recipe.ingredients)
            HorizontalDivider(Modifier.padding(top = 12.dp))
        }
        item {
            Text("Cooking session", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (active == null) {
                Text("Prepare ingredients, cook, then rate your result.")
                Button(onClick = onStart, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Start cooking session") }
            } else {
                key(active.id) { SessionCard(active, busy, onCheck, onBegin, onFinish, onCancel) }
            }
        }
        item {
            Text("Recipe history · ${completed.size} completed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (completed.isEmpty()) Text("No completed sessions yet.")
        }
        items(completed, key = { "history-${it.id}" }) { SessionSummary(it) }
    }
    if (deleting) DeleteDialog(recipe.name, { deleting = false }) { deleting = false; onDelete() }
}

@Composable
private fun SessionCard(session: CookingSession, busy: Boolean,
    onCheck: (Int, Int, Boolean) -> Unit, onBegin: (Int) -> Unit,
    onFinish: (Int, Int) -> Unit, onCancel: (Int) -> Unit) {
    var rating by rememberSaveable(session.id) { mutableIntStateOf(0) }
    var cancelDialog by rememberSaveable(session.id) { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val preparing = session.status == CookingSession.PREPARING
            val ingredients = ingredientList(session.ingredients)
            val checked = session.checked()
            Text(if (preparing) "1 / 3 · Preparing" else "2 / 3 · Cooking", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            if (preparing) {
                Text("${checked.size} of ${ingredients.size} ingredients ready")
                LinearProgressIndicator(progress = { checked.size.toFloat() / ingredients.size.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth())
                ingredients.forEachIndexed { index, ingredient ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = index in checked, enabled = !busy, modifier = Modifier.testTag("ingredient-$index"),
                            onCheckedChange = { onCheck(session.id, index, it) })
                        Text(ingredient)
                    }
                }
                Button(onClick = { onBegin(session.id) }, enabled = !busy && session.allPrepared(),
                    modifier = Modifier.fillMaxWidth()) { Text("Begin cooking") }
            } else {
                Text("All ingredients are ready. When the dish is done, rate the result.")
                Text("Your rating")
                LazyRow(Modifier.testTag("ratingRow"), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items((1..5).toList(), key = { it }) { value ->
                        FilterChip(selected = rating == value, enabled = !busy, onClick = { rating = value },
                            label = { Text("$value ★") })
                    }
                }
                Button(onClick = { onFinish(session.id, rating) }, enabled = !busy && rating in 1..5,
                    modifier = Modifier.fillMaxWidth()) { Text("Finish & save to journal") }
            }
            TextButton(onClick = { cancelDialog = true }, enabled = !busy) { Text("Cancel session") }
        }
    }
    if (cancelDialog) AlertDialog(onDismissRequest = { cancelDialog = false },
        title = { Text("Cancel cooking session?") }, text = { Text("The current preparation progress will be lost.") },
        confirmButton = { TextButton(onClick = { cancelDialog = false; onCancel(session.id) }) { Text("Cancel session") } },
        dismissButton = { TextButton(onClick = { cancelDialog = false }) { Text("Keep cooking") } })
}

@Composable
fun JournalScreen(sessions: List<CookingSession>, onBack: () -> Unit, onOpen: (Int) -> Unit) {
    val completed = sessions.filter { it.status == CookingSession.COMPLETED }
    val active = sessions.filter { it.status != CookingSession.COMPLETED }
    val average = completed.mapNotNull { it.rating }.average()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp).testTag("journalList"), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            BackButton(onBack)
            Heading("Cooking journal")
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Row(Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text("Completed", style = MaterialTheme.typography.labelLarge); Text("${completed.size}", style = MaterialTheme.typography.headlineLarge) }
                    Column { Text("Average rating", style = MaterialTheme.typography.labelLarge); Text(if (average.isNaN()) "—" else String.format(Locale.US, "%.1f / 5", average), style = MaterialTheme.typography.headlineMedium) }
                }
            }
        }
        item {
            Text("In progress", style = MaterialTheme.typography.titleLarge)
            if (active.isEmpty()) Text("No active cooking sessions.")
        }
        items(active, key = { "active-${it.id}" }) { session ->
            Card(onClick = { onOpen(session.recipeId) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(session.recipeName, fontWeight = FontWeight.Bold)
                    Text(if (session.status == CookingSession.PREPARING) "Preparing · ${session.checked().size}/${ingredientList(session.ingredients).size} ready" else "Cooking")
                    Text("Resume session", color = Peach)
                }
            }
        }
        item {
            Text("Completed history", style = MaterialTheme.typography.titleLarge)
            if (completed.isEmpty()) Text("Finish a cooking session to see it here.")
        }
        items(completed, key = { "done-${it.id}" }) { session ->
            SessionSummary(session, onOpen = { onOpen(session.recipeId) })
        }
    }
}

@Composable
private fun SessionSummary(session: CookingSession, onOpen: (() -> Unit)? = null) {
    Card(Modifier.fillMaxWidth().then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)) {
        Column(Modifier.padding(16.dp)) {
            Text(session.recipeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("3 / 3 · Completed · ${session.rating ?: 0}/5 ★")
            session.finishedAt?.let { Text(DateFormat.getDateTimeInstance().format(Date(it)), style = MaterialTheme.typography.bodySmall) }
        }
    }
}
