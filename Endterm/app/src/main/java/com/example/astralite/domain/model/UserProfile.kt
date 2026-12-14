package com.example.astralite.domain.model

data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val birthDate: String = "",
    val birthTime: String = "",
    val birthCity: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timezone: String = "",
    val notificationsEnabled: Boolean = false,
    val timeKnown: Boolean = true
)
