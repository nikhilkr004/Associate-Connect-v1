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
        
        Log.d(TAG, "Data Payload: ${message.data}")

        // 1. Handle Data Payload (PRIORITY)
        if (message.data.isNotEmpty()) {
            val type = message.data["notificationType"] ?: message.data["type"]
            
            if (type == "call_invite" || type == "call_offer" || type == "video_call") {
                // 🛑 RESTRICTION: Advisors should NOT receive incoming calls (they initiate them).
                // Only Students (Users) should process this.
                val prefs = com.example.associateconnect.PreferencesHelper.PreferencesHelper(this)
                if (prefs.isAdvisor()) {
                    Log.d(TAG, "Ignored Incoming Call: User is Advisor. Advisors only send requests.")
                    return
                }

                handleIncomingCall(message.data)
                return
            }
            
            if (type == "booking_request") {
                val title = "New Session Request 🎯"
                val body = "${message.data["studentName"] ?: "Student"} wants to connect"
                showNotification(title, body, message.data)
                return
            }
        }

        // 2. Handle Notification Payload (Fallback)
        message.notification?.let {
            Log.d(TAG, "Notification: ${it.title} - ${it.body}")
            showNotification(
                it.title ?: "New Notification",
                it.body ?: "You have a new message",
                message.data
            )
        }
    }

    private fun handleIncomingCall(data: Map<String, String>) {
        val callId = data["CALL_ID"] ?: data["callId"] ?: return
        val advisorName = data["advisorName"] ?: data["title"] ?: "Advisor"
        val callType = data["CALL_TYPE"] ?: "VIDEO"
        val bookingId = data["BOOKING_ID"] ?: ""
        val channelName = data["CHANNEL_NAME"] ?: ""
        val advisorId = data["ADVISOR_ID"] ?: ""
        val advisorAvatar = data["advisorAvatar"] ?: ""
        val urgencyLevel = data["urgencyLevel"] ?: "Medium"

        Log.d(TAG, "Handling Incoming Call: $callId, Type: $callType")

        // Prepare Intent
        val targetActivity = if (callType == "AUDIO") 
            com.example.associateconnect.ui.activity.AdvisorAudioCallActivity::class.java 
        else 
            com.example.associateconnect.ui.activity.AdvisorVideoCallActivity::class.java

        val intent = Intent(this, targetActivity).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("CALL_ID", callId)
            putExtra("BOOKING_REQUEST_ID", bookingId)
            putExtra("advisorName", advisorName)
            putExtra("CALL_TYPE", callType)
            putExtra("CHANNEL_NAME", channelName)
            putExtra("ADVISOR_ID", advisorId)
            putExtra("advisorAvatar", advisorAvatar)
            putExtra("urgencyLevel", urgencyLevel)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            callId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Show High Priority Notification (Heads-up)
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.video) // Ensure this exists
            .setContentTitle("Incoming $callType Call")
            .setContentText("$advisorName is calling...")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setFullScreenIntent(pendingIntent, true) // Wakes up screen
            .setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE))
            .addAction(R.drawable.telephone, "Answer", pendingIntent)
        
        notificationManager.notify(callId.hashCode(), builder.build())
    }

    private fun showNotification(title: String, body: String, data: Map<String, String>) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = System.currentTimeMillis().toInt()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data.forEach { (key, value) -> putExtra(key, value) }
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.notification)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(pendingIntent, true)
            
        notificationManager.notify(notificationId, builder.build())
    }

    private fun saveFCMTokenToFirestore(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()
        
        // 1. Update Advisor Collection
        db.collection("advisors").document(uid)
            .update("fcmToken", token)
            .addOnFailureListener { 
                 // If not an advisor, it might be a new advisor or error. 
                 // But wait, we also need to update USERS collection for Students.
            }
            
        // 2. Update Users Collection (Critical for Students)
        db.collection("users").document(uid)
            .update("fcmToken", token) // Try update first
            .addOnFailureListener {
                 // Creating doc if missing is risky if we don't have other data, 
                 // but typically 'users' doc should exist after login. 
                 // If not, we might use set with merge.
                 db.collection("users").document(uid)
                    .set(mapOf("fcmToken" to token), com.google.firebase.firestore.SetOptions.merge())
            }
    }
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESCRIPTION
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
}
