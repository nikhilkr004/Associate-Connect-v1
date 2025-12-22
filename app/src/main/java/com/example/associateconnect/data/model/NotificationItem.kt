package com.example.associateconnect.data.model

data class NotificationItem(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val type: String = "general", // "booking", "system", "alert"
    val profileImage: String = "" // URL or resource placeholder
)
