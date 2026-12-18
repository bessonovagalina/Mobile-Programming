package com.example.recipebook

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recipes")
data class Recipe(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val category: String,
    val ingredients: String,
    val minutes: Int,
    val isFavorite: Boolean = false
)

val recipeCategories = listOf("Breakfast", "Lunch", "Dinner", "Dessert")
fun ingredientList(text: String): List<String> =
    text.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }
