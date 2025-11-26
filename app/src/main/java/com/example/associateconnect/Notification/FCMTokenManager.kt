package com.example.associateconnect.Notification

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging

/**
 * FCM Token Manager for Advisor App
 * Handles FCM token registration and updates
 */
object FCMTokenManager {
    
    private const val TAG = "FCMTokenManager"
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    
    /**
     * Get and save FCM token to Firestore
     * Call this when user logs in
     */
    fun registerFCMToken(onSuccess: (() -> Unit)? = null, onFailure: ((Exception) -> Unit)? = null) {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            Log.w(TAG, "⚠️ User not logged in, cannot register FCM token")
            onFailure?.invoke(Exception("User not logged in"))
            return
        }
        
        val advisorId = currentUser.uid
        
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                Log.d(TAG, "🔑 FCM Token retrieved: $token")
                saveFCMTokenToFirestore(advisorId, token, onSuccess, onFailure)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Failed to get FCM token: ${e.message}")
                onFailure?.invoke(e)
            }
    }
    
    /**
     * Save FCM token to Firestore
     */
    private fun saveFCMTokenToFirestore(
        advisorId: String,
        token: String,
        onSuccess: (() -> Unit)?,
        onFailure: ((Exception) -> Unit)?
    ) {
        val tokenData = mapOf(
            "fcmToken" to token,
            "tokenUpdatedAt" to System.currentTimeMillis(),
            "platform" to "android"
        )
        
        db.collection("advisors")
            .document(advisorId)
            .set(tokenData, com.google.firebase.firestore.SetOptions.merge())
            .addOnSuccessListener {
                Log.d(TAG, "✅ FCM Token saved to Firestore for advisor: $advisorId")
                onSuccess?.invoke()
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Failed to save FCM token: ${e.message}")
                onFailure?.invoke(e)
            }
    }
    
    /**
     * Remove FCM token from Firestore
     * Call this when user logs out
     */
    fun unregisterFCMToken(onSuccess: (() -> Unit)? = null, onFailure: ((Exception) -> Unit)? = null) {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            Log.w(TAG, "⚠️ User not logged in, cannot unregister FCM token")
            return
        }
        
        val advisorId = currentUser.uid
        
        db.collection("advisors")
            .document(advisorId)
            .update(
                mapOf(
                    "fcmToken" to null,
                    "tokenUpdatedAt" to System.currentTimeMillis()
                )
            )
            .addOnSuccessListener {
                Log.d(TAG, "✅ FCM Token removed from Firestore for advisor: $advisorId")
                onSuccess?.invoke()
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Failed to remove FCM token: ${e.message}")
                onFailure?.invoke(e)
            }
    }
    
    /**
     * Check if notification permission is granted (Android 13+)
     */
    fun checkNotificationPermission(context: Context): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            android.content.pm.PackageManager.PERMISSION_GRANTED == 
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                )
        } else {
            true // Permission not required for Android 12 and below
        }
    }
}
