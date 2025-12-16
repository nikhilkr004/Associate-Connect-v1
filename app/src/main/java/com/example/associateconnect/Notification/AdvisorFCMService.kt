package com.example.associateconnect.Notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.associateconnect.MainActivity
import com.example.associateconnect.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Firebase Cloud Messaging Service for Advisor App
 * Handles notifications in all states: Foreground, Background, and Killed
 */
class AdvisorFCMService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "AdvisorFCMService"
        const val CHANNEL_ID = "advisor_session_alerts"
        const val CHANNEL_NAME = "Session Alerts"
    }

    /**
     * Called when a new FCM token is generated
     * This happens on first app install or when token is refreshed
     */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "🔑 New FCM Token: $token")
        
        // Save token to Firestore for this advisor
        saveFCMTokenToFirestore(token)
    }

    /**
     * Called when a message is received from FCM
     * Works in FOREGROUND, BACKGROUND, and KILLED states
     */
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        
        // Acquire WakeLock to ensure CPU runs long enough to handle the notification
        val powerManager = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        val wakeLock = powerManager.newWakeLock(
            android.os.PowerManager.PARTIAL_WAKE_LOCK,
            "AdvisorConnect:FCMWakeLock"
        )
        wakeLock.acquire(3000) // Hold for 3 seconds max

        try {
            Log.d(TAG, "📨 Message received from: ${message.from}")
            
            // Check if message contains data payload
            if (message.data.isNotEmpty()) {
                Log.d(TAG, "📦 Message data payload: ${message.data}")
                handleDataMessage(message.data)
            }

            // Check if message contains notification payload
            message.notification?.let {
                Log.d(TAG, "🔔 Notification Title: ${it.title}")
                Log.d(TAG, "🔔 Notification Body: ${it.body}")
                
                // Show notification with custom design
                showNotification(
                    title = it.title ?: "New Session Request",
                    body = it.body ?: "A student wants to connect with you",
                    data = message.data
                )
            }
        } finally {
            if (wakeLock.isHeld) {
                wakeLock.release()
            }
        }
    }

    /**
     * Handle data payload from FCM
     */
    private fun handleDataMessage(data: Map<String, String>) {
        val notificationType = data["type"] ?: ""
        val studentName = data["studentName"] ?: "Student"
        val bookingId = data["bookingId"] ?: ""
        val advisorId = data["advisorId"] ?: ""
        
        Log.d(TAG, "📋 Notification Type: $notificationType")
        Log.d(TAG, "👤 Student Name: $studentName")
        Log.d(TAG, "🆔 Booking ID: $bookingId")
        
        when (notificationType) {
            "instant_booking", "booking_request" -> {
                showNotification(
                    title = "New Session Request 🎯",
                    body = "$studentName wants to connect with you",
                    data = data
                )
            }
            "session_reminder" -> {
                showNotification(
                    title = "Session Reminder ⏰",
                    body = "Your session with $studentName starts soon",
                    data = data
                )
            }
            "session_cancelled" -> {
                showNotification(
                    title = "Session Cancelled ❌",
                    body = "$studentName has cancelled the session",
                    data = data
                )
            }
            else -> {
                // Generic notification
                showNotification(
                    title = data["title"] ?: "Notification",
                    body = data["body"] ?: "You have a new notification",
                    data = data
                )
            }
        }
    }

    /**
     * Display notification with custom design
     */
    private fun showNotification(title: String, body: String, data: Map<String, String>) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        // Create notification channel for Android O and above
        createNotificationChannel(notificationManager)
        
        // Create intent to open MainActivity when notification is clicked
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("notification_type", data["type"])
            putExtra("booking_id", data["bookingId"])
            putExtra("student_name", data["studentName"])
            putExtra("advisor_id", data["advisorId"])
        }
        
        val pendingIntent = PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // Get default notification sound
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        
        // Build notification
        val notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.notification) // Make sure this icon exists
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setSound(soundUri)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVibrate(longArrayOf(0, 500, 250, 500))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        
        // Show notification with unique ID
        val notificationId = System.currentTimeMillis().toInt()
        notificationManager.notify(notificationId, notificationBuilder.build())
        
        Log.d(TAG, "✅ Notification displayed with ID: $notificationId")
    }

    /**
     * Create notification channel for Android O and above
     */
    private fun createNotificationChannel(notificationManager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Receive session requests and updates from students"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 250, 500)
                enableLights(true)
                setShowBadge(true)
            }
            
            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "📢 Notification channel created: $CHANNEL_ID")
        }
    }

    /**
     * Save FCM token to Firestore for this advisor
     */
    private fun saveFCMTokenToFirestore(token: String) {
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            Log.w(TAG, "⚠️ User not logged in, cannot save FCM token")
            return
        }
        
        val advisorId = currentUser.uid
        val db = FirebaseFirestore.getInstance()
        
        // Update advisor document with FCM token
        db.collection("advisors")
            .document(advisorId)
            .update(
                mapOf(
                    "fcmToken" to token,
                    "tokenUpdatedAt" to System.currentTimeMillis()
                )
            )
            .addOnSuccessListener {
                Log.d(TAG, "✅ FCM Token saved to Firestore for advisor: $advisorId")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Failed to save FCM token: ${e.message}")
                
                // If update fails, try to set the token (in case document doesn't exist)
                db.collection("advisors")
                    .document(advisorId)
                    .set(
                        mapOf(
                            "fcmToken" to token,
                            "tokenUpdatedAt" to System.currentTimeMillis()
                        ),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                    .addOnSuccessListener {
                        Log.d(TAG, "✅ FCM Token set in Firestore for advisor: $advisorId")
                    }
                    .addOnFailureListener { error ->
                        Log.e(TAG, "❌ Failed to set FCM token: ${error.message}")
                    }
            }
    }

    /**
     * Get current FCM token and save it
     * Call this method when user logs in
     */
    fun refreshFCMToken() {
        com.google.firebase.messaging.FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                Log.d(TAG, "🔑 Current FCM Token: $token")
                saveFCMTokenToFirestore(token)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Failed to get FCM token: ${e.message}")
            }
    }
}
