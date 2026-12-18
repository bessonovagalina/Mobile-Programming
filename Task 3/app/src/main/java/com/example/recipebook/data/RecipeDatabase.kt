package com.example.recipebook.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.recipebook.Recipe

@Database(entities = [Recipe::class, CookingSession::class], version = 1, exportSchema = false)
abstract class RecipeDatabase : RoomDatabase() {
    abstract fun recipeDao(): RecipeDao
    abstract fun cookingDao(): CookingDao

    companion object {
        @Volatile private var instance: RecipeDatabase? = null
        fun get(context: Context): RecipeDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, RecipeDatabase::class.java, "recipe_book.db"
            ).addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    val initialRecipes = listOf(
                        Recipe(name="Pancakes", category="Breakfast", ingredients="Milk, eggs, flour, sugar", minutes=20),
                        Recipe(name="Caesar Salad", category="Lunch", ingredients="Chicken, lettuce, parmesan", minutes=25),
                        Recipe(name="Pasta Carbonara", category="Dinner", ingredients="Pasta, eggs, cheese, bacon", minutes=30),
                        Recipe(name="Chocolate Cake", category="Dessert", ingredients="Chocolate, flour, eggs, butter", minutes=50)
                    )
                    initialRecipes.forEach { recipe ->
                        db.execSQL(
                            "INSERT INTO recipes (name,category,ingredients,minutes,isFavorite) VALUES (?,?,?,?,0)",
                            arrayOf(recipe.name, recipe.category, recipe.ingredients, recipe.minutes)
                        )
                    }
                }
            }).build().also { instance = it }
        }
    }
}
