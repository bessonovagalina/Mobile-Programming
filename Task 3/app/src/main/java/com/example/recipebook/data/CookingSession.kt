package com.example.recipebook.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.recipebook.Recipe
import com.example.recipebook.ingredientList

@Entity(
    tableName = "cooking_sessions",
    foreignKeys = [ForeignKey(
        entity = Recipe::class, parentColumns = ["id"],
        childColumns = ["recipeId"], onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["recipeId"])]
)
data class CookingSession(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val recipeId: Int,
    val recipeName: String,
    val ingredients: String,
    val checkedIndices: String = "",
    val status: String = PREPARING,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null,
    val rating: Int? = null
) {
    fun checked(): Set<Int> = checkedIndices.split(',').mapNotNull { it.toIntOrNull() }.toSet()
    fun allPrepared(): Boolean = ingredientList(ingredients).indices.all { it in checked() }
    companion object {
        const val PREPARING = "PREPARING"
        const val COOKING = "COOKING"
        const val COMPLETED = "COMPLETED"
    }
}
