package com.example.recipebook

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.recipebook.data.CookingSession
import com.example.recipebook.data.RecipeDatabase
import com.example.recipebook.data.RecipeRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecipePersistenceTest {
    @Test fun crudWorkflowAndReopenDatabase() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "room-test-${System.nanoTime()}.db"
        var db = Room.databaseBuilder(context, RecipeDatabase::class.java, name).build()
        try {
            var repo = RecipeRepository(db)
            repo.save(null, "Soup", "Lunch", "Water, carrot", 15)
            val id = repo.recipes.first().single().id
            repo.toggleFavorite(id)
            repo.save(id, "Carrot soup", "Lunch", "Water, carrot", 25)
            assertTrue(repo.recipes.first().single().isFavorite)
            repo.start(id)
            val session = repo.sessions.first().single()
            try {
                repo.beginCooking(session.id)
                fail("Cooking should require prepared ingredients")
            } catch (_: IllegalStateException) {}
            repo.checkIngredient(session.id, 0, true)
            db.close()
            db = Room.databaseBuilder(context, RecipeDatabase::class.java, name).build()
            repo = RecipeRepository(db)
            assertEquals("Carrot soup", repo.recipes.first().single().name)
            assertEquals(setOf(0), repo.sessions.first().single().checked())
            repo.checkIngredient(session.id, 1, true)
            repo.beginCooking(session.id)
            repo.finish(session.id, 5)
            db.close()
            db = Room.databaseBuilder(context, RecipeDatabase::class.java, name).build()
            repo = RecipeRepository(db)
            assertEquals(CookingSession.COMPLETED, repo.sessions.first().single().status)
            assertEquals(5, repo.sessions.first().single().rating)
            repo.delete(id)
            assertTrue(repo.recipes.first().isEmpty())
            assertTrue(repo.sessions.first().isEmpty())
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
