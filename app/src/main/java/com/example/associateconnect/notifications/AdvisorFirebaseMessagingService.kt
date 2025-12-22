package com.example.associateconnect.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.example.associateconnect.MainActivity
import com.example.associateconnect.R

class AdvisorFirebaseMessagingService : FirebaseMessagingService() {
    companion object {
        private const val TAG = "AdvisorFCMService"
        private const val CHANNEL_ID = "advisor_session_alerts" // Must match Cloud Function
        private const val CHANNEL_NAME = "Session Alerts"
        private const val CHANNEL_DESCRIPTION = "Notifications for new session bookings"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "New FCM Token: $token")
        saveFCMTokenToFirestore(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        
        // 1. Handle Notification Payload (System handles this when background, we handle when foreground)
        message.notification?.let {
            Log.d(TAG, "Notification: ${it.title} - ${it.body}")
            // If app is in foreground, show notification manually
            showNotification(
                it.title ?: "New Notification",
                it.body ?: "You have a new message",
                message.data
            )
        }
        // 2. Handle Data Payload (Optional: for custom logic)
        if (message.data.isNotEmpty()) {
            Log.d(TAG, "Data Payload: ${message.data}")
            val type = message.data["notificationType"]
            
            if (type == "booking_request") {
                // If data-only message (rare with current setup), show notification
                val title = "New Session Request 🎯"
                val body = "${message.data["studentName"] ?: "Student"} wants to connect"
                showNotification(title, body, message.data)
            }
        }
    }

    private fun showNotification(title: String, body: String, data: Map<String, String>) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = System.currentTimeMillis().toInt()
        // Intent to open app when tapped
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            // Pass data to activity
            data.forEach { (key, value) -> putExtra(key, value) }
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.notification) // Using existing icon resource
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(pendingIntent, true)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        notificationManager.notify(notificationId, builder.build())
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESCRIPTION
                enableLights(true)
                enableVibration(true)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun saveFCMTokenToFirestore(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseFirestore.getInstance().collection("advisors").document(uid)
            .update("fcmToken", token)
            .addOnFailureListener { 
                // If doc doesn't exist, create it or merge
                FirebaseFirestore.getInstance().collection("advisors").document(uid)
                    .set(mapOf("fcmToken" to token), com.google.firebase.firestore.SetOptions.merge())
            }
    }
}
