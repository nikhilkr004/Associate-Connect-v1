package com.example.associateconnect.data.repository

import android.util.Log
import com.example.associateconnect.data.model.NotificationItem
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

class NotificationRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    
    /**
     * Fetch notifications for the current advisor
     */
    suspend fun getAdvisorNotifications(): List<NotificationItem> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Log.e("NotificationRepo", "❌ User not logged in")
                return emptyList()
            }
            
            Log.d("NotificationRepo", "🔍 Fetching notifications for advisorId: ${currentUser.uid}")
            
            val snapshot = db.collection("notifications")
                .whereEqualTo("advisorId", currentUser.uid)
                //.orderBy("timestamp", Query.Direction.DESCENDING) // Removed to avoid Index requirement
                .limit(50)
                .get()
                .await()
            
            Log.d("NotificationRepo", "📦 Firestore returned ${snapshot.documents.size} documents")
            
            if (snapshot.isEmpty) {
                Log.w("NotificationRepo", "⚠️ No notifications found for advisorId: ${currentUser.uid}")
                return emptyList()
            }
            
            val notifications = snapshot.documents.mapNotNull { doc ->
                try {
                    Log.d("NotificationRepo", "📄 Processing doc: ${doc.id}, data: ${doc.data}")
                    NotificationItem(
                        id = doc.id,
                        title = doc.getString("title") ?: "",
                        message = doc.getString("message") ?: doc.getString("body") ?: "",
                        timestamp = doc.getLong("timestamp") 
                            ?: doc.getTimestamp("timestamp")?.toDate()?.time 
                            ?: System.currentTimeMillis(),
                        isRead = doc.getBoolean("isRead") ?: false,
                        type = doc.getString("type") ?: "general",
                        profileImage = doc.getString("profileImage") ?: ""
                    )
                } catch (e: Exception) {
                    Log.e("NotificationRepo", "❌ Error parsing notification: ${e.message}")
                    null
                }
            }.sortedByDescending { it.timestamp }
            
            Log.d("NotificationRepo", "✅ Successfully parsed ${notifications.size} notifications")
            notifications
        } catch (e: Exception) {
            Log.e("NotificationRepo", "❌ Failed to fetch notifications: ${e.message}", e)
            emptyList()
        }
    }
    
    /**
     * Mark notification as read
     */
    suspend fun markAsRead(notificationId: String): Boolean {
        return try {
            db.collection("notifications")
                .document(notificationId)
                .update("isRead", true)
                .await()
            true
        } catch (e: Exception) {
            Log.e("NotificationRepo", "Failed to mark as read: ${e.message}")
            false
        }
    }
    
    /**
     * Create a notification (used when booking is created)
     */
    suspend fun createNotification(
        advisorId: String,
        title: String,
        message: String,
        type: String = "booking",
        profileImage: String = ""
    ): Boolean {
        return try {
            val notification = hashMapOf(
                "advisorId" to advisorId,
                "title" to title,
                "message" to message,
                "body" to message, // For compatibility
                "timestamp" to System.currentTimeMillis(),
                "isRead" to false,
                "type" to type,
                "profileImage" to profileImage
            )
            
            db.collection("notifications")
                .add(notification)
                .await()
            true
        } catch (e: Exception) {
            Log.e("NotificationRepo", "Failed to create notification: ${e.message}")
            false
        }
    }
    
    /**
     * Delete a notification
     */
    suspend fun deleteNotification(notificationId: String): Boolean {
        return try {
            db.collection("notifications")
                .document(notificationId)
                .delete()
                .await()
            true
        } catch (e: Exception) {
            Log.e("NotificationRepo", "Failed to delete notification: ${e.message}")
            false
        }
    }
}
