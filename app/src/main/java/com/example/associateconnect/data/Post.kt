package com.example.associateconnect.data

import com.google.firebase.Timestamp

data class Post(
    val postId: String = "",
    val advisorId: String = "",
    val advisorName: String = "",
    val advisorProfileImage: String = "",
    val mediaUrl: String = "", // Primary/Thumbnail URL
    val mediaUrls: List<String> = emptyList(), // For multiple images
    val mediaType: String = "", // "IMAGE" or "VIDEO"
    val caption: String = "",
    val timestamp: Timestamp? = null,
    val likesCount: Int = 0,
    val viewCount: Int = 0,     // Total impressions/views
    val profileConnectCount: Int = 0, // Profile visits from this post
    val videoDuration: Long = 0,
    val category: String = "", // e.g., Mutual Funds, Stocks
    val marketSentiment: String = "" // e.g., BULLISH, BEARISH
)
