package com.example.recipebook

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.recipebook.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class RecipeUiState(
    val recipes: List<Recipe> = emptyList(),
    val sessions: List<CookingSession> = emptyList(),
    val loading: Boolean = true,
    val loadError: String? = null
)

class RecipeViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RecipeRepository(RecipeDatabase.get(application))
    val state: StateFlow<RecipeUiState> = combine(repository.recipes, repository.sessions) { recipes, sessions ->
        RecipeUiState(recipes, sessions, loading=false)
    }.catch { emit(RecipeUiState(loading=false, loadError="Unable to open the recipe database.")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RecipeUiState())

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    fun clearMessage() { _message.value = null }
    private fun action(success: String? = null, onSuccess: () -> Unit = {}, block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                block()
                _message.value = success
                onSuccess()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _message.value = e.message ?: "Action failed." }
            finally { _busy.value = false }
        }
    }

    fun save(id: Int?, name: String, category: String, ingredients: String, minutes: String, done: () -> Unit) =
        action(if (id == null) "Recipe added." else "Recipe updated.", done) {
            repository.save(id, name, category, ingredients, minutes.toIntOrNull() ?: 0)
        }
    fun toggleFavorite(id: Int) = action { repository.toggleFavorite(id) }
    fun delete(id: Int, done: () -> Unit = {}) = action("Recipe deleted.", done) { repository.delete(id) }
    fun start(recipeId: Int) = action("Cooking session started.") { repository.start(recipeId) }
    fun checkIngredient(id: Int, index: Int, checked: Boolean) = action { repository.checkIngredient(id, index, checked) }
    fun beginCooking(id: Int) = action("All ingredients ready. Let's cook!") { repository.beginCooking(id) }
    fun finish(id: Int, rating: Int) = action("Saved to your cooking journal.") { repository.finish(id, rating) }
    fun cancel(id: Int) = action("Session cancelled.") { repository.cancel(id) }
}
