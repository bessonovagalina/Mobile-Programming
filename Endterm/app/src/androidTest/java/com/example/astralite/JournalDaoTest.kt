package com.example.astralite

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.astralite.data.local.JournalDatabase
import com.example.astralite.data.local.JournalEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JournalDaoTest {
    @Test fun crudAndAccountIsolation() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, JournalDatabase::class.java).build()
        try {
            val dao = db.journalDao()
            val id = dao.create(JournalEntry(ownerId = "a", entryDate = "2026-12-14", title = "Day", body = "Text", mood = null, updatedAt = 1))
            assertEquals(id, dao.observe("a").first().single().id)
            assertTrue(dao.observe("b").first().isEmpty())
            assertEquals(0, dao.edit("b", id, "2026-12-14", "Wrong", "Wrong", null, 2))
            assertEquals(1, dao.edit("a", id, "2026-12-14", "Edited", "New text", "😊", 3))
            assertEquals("New text", dao.observe("a").first().single().body)
            assertEquals(0, dao.delete("b", id))
            assertEquals(1, dao.delete("a", id))
            assertTrue(dao.observe("a").first().isEmpty())
        } finally { db.close() }
    }
}
