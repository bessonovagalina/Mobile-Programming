package com.example.astralite.data.repository

import com.example.astralite.data.local.JournalDao
import com.example.astralite.data.local.JournalEntry
import com.google.firebase.auth.FirebaseAuth

class JournalRepository(private val dao: JournalDao, private val uid: String) {
    private fun checkAccount() {
        check(FirebaseAuth.getInstance().currentUser?.uid == uid) { "Sign in to access your journal" }
    }
    fun observe() = dao.observe(uid)
    suspend fun save(id: Long?, date: String, title: String, body: String, mood: String?) {
        checkAccount()
        val now = System.currentTimeMillis()
        if (id == null) dao.create(JournalEntry(ownerId = uid, entryDate = date, title = title,
            body = body, mood = mood, updatedAt = now))
        else check(dao.edit(uid, id, date, title, body, mood, now) == 1) { "Entry not found" }
    }
    suspend fun delete(id: Long) {
        checkAccount()
        check(dao.delete(uid, id) == 1) { "Entry not found" }
    }
}
