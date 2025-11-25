package com.example.associateconnect.Notification


import android.content.Context
import android.util.Log

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class AdvisorAlertManager(private val context: Context) {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var alertListener: ListenerRegistration? = null
    private lateinit var notificationHelper: AdvisorNotificationHelper

    fun startAlertMonitoring() {
        val currentAdvisorId = auth.currentUser?.uid ?: return

        notificationHelper = AdvisorNotificationHelper(context)

        // ✅ notifications collection listen karen
        alertListener = db.collection("notifications")
            .whereEqualTo("advisorId", currentAdvisorId)
            .whereEqualTo("notificationSeen", false)  // ✅ YEH FIELD CHECK KAREN
            .whereEqualTo("type", "instant_booking")
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    Log.e("AdvisorAlert", "❌ Listen error: ${error.message}")
                    return@addSnapshotListener
                }

                Log.d("AdvisorAlert", "📡 Listener active. Documents: ${snapshots?.size()}")

                snapshots?.documents?.forEach { document ->
                    val notificationData = document.data
                    Log.d("AdvisorAlert", "📨 New notification: ${notificationData?.get("bookingId")}")

                    notificationData?.let { data ->
                        val studentName = data["studentName"] as? String ?: "Student"
                        val bookingId = data["bookingId"] as? String ?: ""
                        val notificationId = document.id

                        if (bookingId.isNotEmpty()) {
                            // Show notification to advisor
                            showNewBookingAlert(studentName, bookingId)

                            // Mark as seen
                            markNotificationAsSeen(notificationId)
                        }
                    }
                }
            }
    }

    private fun markNotificationAsSeen(notificationId: String) {
        db.collection("notifications")
            .document(notificationId)
            .update("notificationSeen", true)
            .addOnSuccessListener {
                Log.d("AdvisorAlert", "✅ Notification marked as seen: $notificationId")
            }
    }


    private fun showNewBookingAlert(studentName: String, bookingId: String) {
        // Local notification show karein
        notificationHelper.showNewSessionAlert(
            studentName = studentName,
            bookingId = bookingId
        )

        Log.d("AdvisorAlert", "Alert shown for booking: $bookingId")
    }

    private fun markAlertAsProcessed(alertId: String) {
        db.collection("booking_alerts")
            .document(alertId)
            .update("alertActive", false)
            .addOnSuccessListener {
                Log.d("AdvisorAlert", "Alert processed: $alertId")
            }
    }



    fun stopAlertMonitoring() {
        alertListener?.remove()
    }
}