package com.example.astralite.data.repository

import com.example.astralite.domain.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await

class AuthRepository {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    val currentUser get() = auth.currentUser

    suspend fun register(name: String, email: String, password: String) {
        val user = auth.createUserWithEmailAndPassword(email, password).await().user
            ?: error("Registration failed")
        user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name).build()).await()
    }

    suspend fun login(email: String, password: String) {
        auth.signInWithEmailAndPassword(email, password).await()
    }

    // If Auth succeeded but profile creation failed, retrying this method repairs it.
    suspend fun getProfile(): UserProfile {
        val user = currentUser ?: error("Sign in first")
        val ref = firestore.collection("users").document(user.uid)
        val snapshot = try {
            ref.get(Source.SERVER).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.UNAVAILABLE && e.code != FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) throw e
            val cached = ref.get(Source.CACHE).await()
            if (!cached.exists()) throw e
            cached
        }
        check(auth.currentUser?.uid == user.uid) { "Account changed" }
        if (snapshot.exists()) {
            return (snapshot.toObject(UserProfile::class.java) ?: error("Invalid profile"))
                .copy(uid = user.uid, email = user.email.orEmpty())
        }
        val profile = UserProfile(uid = user.uid, name = user.displayName.orEmpty(), email = user.email.orEmpty())
        ref.set(profile).await()
        return profile
    }

    suspend fun updateProfile(profile: UserProfile): UserProfile {
        val user = currentUser ?: error("Sign in first")
        require(profile.uid == user.uid) { "Account changed" }
        val saved = profile.copy(email = user.email.orEmpty())
        firestore.collection("users").document(user.uid).set(saved).await()
        return saved
    }

    fun logout() = auth.signOut()
}
