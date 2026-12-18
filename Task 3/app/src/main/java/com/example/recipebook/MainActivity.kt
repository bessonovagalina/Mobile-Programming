package com.example.recipebook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.recipebook.ui.*

val Peach = Color(0xFFAA5737)
val Cream = Color(0xFFFFF8F1)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Peach, background = Cream, surface = Color.White,
                secondaryContainer = Color(0xFFFFE1D0)
            )) { RecipeBookApp() }
        }
    }
}

@Composable
fun RecipeBookApp(vm: RecipeViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.clearMessage() }
    }
    Scaffold(containerColor = Cream, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (state.loading) {
                CircularProgressIndicator(Modifier.align(androidx.compose.ui.Alignment.Center))
            } else if (state.loadError != null) {
                Text(state.loadError.orEmpty(), Modifier.align(androidx.compose.ui.Alignment.Center))
            } else {
                NavHost(navController = nav, startDestination = "recipes") {
                    composable("recipes") {
                        RecipeListScreen(state.recipes, busy,
                            onOpen = { nav.navigate("detail/$it") },
                            onAdd = { nav.navigate("new") },
                            onJournal = { nav.navigate("journal") },
                            onFavorite = vm::toggleFavorite,
                            onDelete = { vm.delete(it) })
                    }
                    composable("new") {
                        RecipeForm(null, busy, onBack = { nav.popBackStack() },
                            onSave = { name, category, ingredients, minutes ->
                                vm.save(null, name, category, ingredients, minutes) { nav.popBackStack() }
                            })
                    }
                    composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
                        val id = entry.arguments?.getInt("id") ?: 0
                        val recipe = state.recipes.find { it.id == id }
                        if (recipe == null) MissingRecipe { nav.popBackStack() }
                        else RecipeDetailScreen(recipe, state.sessions.filter { it.recipeId == id }, busy,
                            onBack = { nav.popBackStack() },
                            onEdit = { nav.navigate("edit/$id") },
                            onFavorite = { vm.toggleFavorite(id) },
                            onDelete = { vm.delete(id) { nav.popBackStack("recipes", false) } },
                            onStart = { vm.start(id) }, onCheck = vm::checkIngredient,
                            onBegin = vm::beginCooking, onFinish = vm::finish, onCancel = vm::cancel)
                    }
                    composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
                        val id = entry.arguments?.getInt("id") ?: 0
                        val recipe = state.recipes.find { it.id == id }
                        if (recipe == null) MissingRecipe { nav.popBackStack() }
                        else RecipeForm(recipe, busy, onBack = { nav.popBackStack() },
                            onSave = { name, category, ingredients, minutes ->
                                vm.save(id, name, category, ingredients, minutes) { nav.popBackStack() }
                            })
                    }
                    composable("journal") {
                        JournalScreen(state.sessions, onBack = { nav.popBackStack() },
                            onOpen = { nav.navigate("detail/$it") })
                    }
                }
            }
        }
    }
}
