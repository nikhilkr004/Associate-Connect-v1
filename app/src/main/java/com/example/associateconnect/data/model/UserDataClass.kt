package com.example.associateconnect.data.model

import com.google.firebase.firestore.PropertyName
import java.util.Date

@com.google.firebase.firestore.IgnoreExtraProperties
data class UserDataClass(
    var userId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val city: String = "",
    var gender: String = "",
    val profilePhotoUrl: String? = null,
    val dateOfBirth: Date? = null,
    val location: String? = null,
    val preferredLanguage: String = "en",
    val jointAt: String = "",
    val walletBalance: Double = 0.0,
    val fcmToken: String? = null,
    val favoriteAdvisors: List<String> = emptyList(),
    val stability: Long? = null
)