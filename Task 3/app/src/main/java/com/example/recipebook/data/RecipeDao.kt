package com.example.recipebook.data

import androidx.room.*
import com.example.recipebook.Recipe
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes ORDER BY id")
    fun observeAll(): Flow<List<Recipe>>

    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun find(id: Int): Recipe?

    @Insert
    suspend fun insert(recipe: Recipe): Long

    @Query("UPDATE recipes SET name=:name, category=:category, ingredients=:ingredients, minutes=:minutes WHERE id=:id")
    suspend fun update(id: Int, name: String, category: String, ingredients: String, minutes: Int): Int

    @Query("UPDATE recipes SET isFavorite = NOT isFavorite WHERE id=:id")
    suspend fun toggleFavorite(id: Int): Int

    @Query("DELETE FROM recipes WHERE id=:id")
    suspend fun delete(id: Int): Int
}

@Dao
interface CookingDao {
    @Query("SELECT * FROM cooking_sessions ORDER BY startedAt DESC, id DESC")
    fun observeAll(): Flow<List<CookingSession>>

    @Query("SELECT * FROM cooking_sessions WHERE id=:id")
    suspend fun find(id: Int): CookingSession?

    @Query("SELECT * FROM cooking_sessions WHERE recipeId=:recipeId AND status != 'COMPLETED' LIMIT 1")
    suspend fun active(recipeId: Int): CookingSession?

    @Insert
    suspend fun insert(session: CookingSession): Long

    @Update
    suspend fun update(session: CookingSession)

    @Delete
    suspend fun delete(session: CookingSession)
}
