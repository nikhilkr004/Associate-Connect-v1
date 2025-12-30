package com.example.associateconnect.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName

data class SupportTicket(
    @PropertyName("ticketId") val ticketId: String = "",
    @PropertyName("userId") val userId: String = "",
    @PropertyName("userType") val userType: String = "advisor", // "advisor" or "user"
    @PropertyName("userName") val userName: String = "",
    @PropertyName("userEmail") val userEmail: String = "",
    @PropertyName("category") val category: String = "",
    @PropertyName("subject") val subject: String = "",
    @PropertyName("description") val description: String = "",
    @PropertyName("photoUrls") val photoUrls: List<String> = emptyList(),
    @PropertyName("status") val status: String = "open", // "open", "in_progress", "resolved", "closed"
    @PropertyName("priority") val priority: String = "medium", // "low", "medium", "high"
    @PropertyName("createdAt") val createdAt: Timestamp? = null,
    @PropertyName("updatedAt") val updatedAt: Timestamp? = null,
    @PropertyName("responses") val responses: List<TicketResponse> = emptyList()
)

data class TicketResponse(
    @PropertyName("responseId") val responseId: String = "",
    @PropertyName("message") val message: String = "",
    @PropertyName("respondedBy") val respondedBy: String = "", // "admin" or "user"
    @PropertyName("respondedAt") val respondedAt: Timestamp? = null
)
