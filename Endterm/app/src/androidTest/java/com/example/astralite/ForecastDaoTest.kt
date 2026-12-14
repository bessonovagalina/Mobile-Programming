package com.example.astralite

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.astralite.data.local.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ForecastDaoTest {
    @Test fun cacheRefreshAndIsolation() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, JournalDatabase::class.java).build()
        try {
            val dao = db.forecastDao()
            val row = ForecastEntity("key", "a", "daily", "2026-12-14", "profile", "old", 1)
            dao.save(row)
            assertEquals("old", dao.get("a", "key")?.payload)
            assertNull(dao.get("b", "key"))
            assertTrue(dao.observe("a", "weekly", "profile").first().isEmpty())
            assertTrue(dao.observe("a", "daily", "other").first().isEmpty())
            dao.save(row.copy(payload = "new", fetchedAt = 2))
            assertEquals("new", dao.observe("a", "daily", "profile").first().single().payload)
        } finally { db.close() }
    }
}
