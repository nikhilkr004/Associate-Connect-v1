package com.example.associateconnect.data.model

import com.google.firebase.Timestamp

data class ChatMessage(
    val messageId: String = "",
    val senderId: String = "",
    val content: String = "", // Text or URL
    val type: String = "text", // text, image, document
    val name: String = "", // For documents
     val duration: Long = 0,
    val status: String = "sent",
    val timestamp: Timestamp = Timestamp.now()
)
