package com.example.recipebook.data

import androidx.room.withTransaction
import com.example.recipebook.Recipe
import com.example.recipebook.ingredientList
import com.example.recipebook.recipeCategories

class RecipeRepository(private val database: RecipeDatabase) {
    private val recipesDao = database.recipeDao()
    private val cookingDao = database.cookingDao()
    val recipes = recipesDao.observeAll()
    val sessions = cookingDao.observeAll()

    suspend fun save(id: Int?, name: String, category: String, ingredients: String, minutes: Int) {
        require(name.isNotBlank() && name.length <= 100) { "Enter a recipe name (1–100 characters)." }
        require(category in recipeCategories) { "Choose a category." }
        require(ingredientList(ingredients).isNotEmpty()) { "Enter at least one ingredient." }
        require(minutes in 1..1440) { "Cooking time must be 1–1440 minutes." }
        if (id == null) recipesDao.insert(Recipe(name=name.trim(), category=category, ingredients=ingredients.trim(), minutes=minutes))
        else check(recipesDao.update(id, name.trim(), category, ingredients.trim(), minutes) == 1) { "Recipe no longer exists." }
    }
    suspend fun toggleFavorite(id: Int) { check(recipesDao.toggleFavorite(id) == 1) { "Recipe not found." } }
    suspend fun delete(id: Int) { check(recipesDao.delete(id) == 1) { "Recipe not found." } }

    suspend fun start(recipeId: Int) = database.withTransaction {
        val recipe = checkNotNull(recipesDao.find(recipeId)) { "Recipe not found." }
        check(cookingDao.active(recipeId) == null) { "A cooking session is already in progress." }
        cookingDao.insert(CookingSession(recipeId=recipeId, recipeName=recipe.name, ingredients=recipe.ingredients))
    }
    suspend fun checkIngredient(id: Int, index: Int, checked: Boolean) = database.withTransaction {
        val session = requireSession(id)
        check(session.status == CookingSession.PREPARING) { "Preparation is already complete." }
        require(index in ingredientList(session.ingredients).indices)
        val selection = if (checked) session.checked() + index else session.checked() - index
        cookingDao.update(session.copy(checkedIndices=selection.sorted().joinToString(",")))
    }
    suspend fun beginCooking(id: Int) = database.withTransaction {
        val session = requireSession(id)
        check(session.status == CookingSession.PREPARING && session.allPrepared()) { "Prepare all ingredients first." }
        cookingDao.update(session.copy(status=CookingSession.COOKING))
    }
    suspend fun finish(id: Int, rating: Int) = database.withTransaction {
        val session = requireSession(id)
        check(session.status == CookingSession.COOKING) { "Begin cooking first." }
        require(rating in 1..5) { "Select a rating from 1 to 5." }
        cookingDao.update(session.copy(status=CookingSession.COMPLETED, finishedAt=System.currentTimeMillis(), rating=rating))
    }
    suspend fun cancel(id: Int) = database.withTransaction {
        val session = requireSession(id)
        check(session.status != CookingSession.COMPLETED) { "Completed sessions cannot be cancelled." }
        cookingDao.delete(session)
    }
    private suspend fun requireSession(id: Int) = checkNotNull(cookingDao.find(id)) { "Session not found." }
}
