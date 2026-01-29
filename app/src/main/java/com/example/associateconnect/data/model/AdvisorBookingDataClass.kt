package com.example.associateconnect.data.model

import android.os.Parcelable
import com.example.associateconnect.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName
import kotlinx.parcelize.Parcelize

@Parcelize
@com.google.firebase.firestore.IgnoreExtraProperties
data class AdvisorBookingDataClass(
    var bookingId: String = "",
    val studentId: String = "",
    val advisorId: String = "",
    
    @PropertyName("userName")
    var studentName: String = "",
    
    @PropertyName("userProfileImage")
    var studentProfileImage: String = "",
    
    val advisorName: String = "",

    // Booking Details
    val purpose: String = "",
    val preferredLanguage: String = "",
    val additionalNotes: String = "",
    var urgencyLevel: String = "",
    val bookingType: String = "AUDIO", // CHAT, AUDIO, VIDEO

    // 🔥 UPDATED: Use Timestamp instead of Long
    var bookingTimestamp: Timestamp? = null,
    
    // Fallback for Instant Bookings
    @PropertyName("timestamp")
    var timestamp: Timestamp? = null,

    val advisorResponseDeadline: Timestamp? = null,
    val advisorCalledAt: Timestamp? = null,
    val sessionAmount: Double = 100.0,
    var bookingSlot: String = "",
    var bookingDate: String = "",
    // Status
    var bookingStatus: String = "",
    val paymentStatus: String = "",

    // Student Contact
    val studentPhone: String = "",

    // Call Duration
    val callDuration: Int = 0,
    val callStartedAt: Timestamp? = null,
    val callEndedAt: Timestamp? = null,
    
    // Category: Instant or Scheduled
    var bookingCategory: String = "Instant",

    // Room ID / Channel Name
    val roomId: String = ""
) : Parcelable {

    // Constructor for Firestore
    constructor() : this(
        bookingId = "",
        studentId = "",
        bookingTimestamp = null,
        roomId = ""
    )

    @com.google.firebase.firestore.Exclude
    fun isResponseExpired(): Boolean {
        val deadline = advisorResponseDeadline?.toDate()?.time ?: 0L
        // If deadline is 0 (missing), we assume it's NOT expired to avoid blocking scheduled bookings
        if (deadline == 0L) return false
        return System.currentTimeMillis() > deadline
    }

    @com.google.firebase.firestore.Exclude
    fun isActive(): Boolean {
        return bookingStatus == "pending" && !isResponseExpired()
    }

    @com.google.firebase.firestore.Exclude
    fun getRemainingTimeFormatted(): String {
        val deadline = advisorResponseDeadline?.toDate()?.time ?: 0L
        val remaining = deadline - System.currentTimeMillis()
        if (remaining <= 0) return "Expired"

        val minutes = (remaining / (60 * 1000)).toInt()
        val seconds = ((remaining % (60 * 1000)) / 1000).toInt()
        return String.format("%02d:%02d", minutes, seconds)
    }

    // 🔥 FIX: Safe timestamp conversion methods
    @com.google.firebase.firestore.Exclude
    fun getFormattedBookingTime(): String {
        return try {
            val ts = bookingTimestamp ?: timestamp
            if (ts != null) {
                java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                    .format(ts.toDate())
            } else {
                "Time N/A"
            }
        } catch (e: Exception) {
            "Time not available"
        }
    }

    @com.google.firebase.firestore.Exclude
    fun getFormattedDate(): String {
        return try {
            val ts = bookingTimestamp ?: timestamp
            if (ts != null) {
                java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
                    .format(ts.toDate())
            } else {
                "Date N/A"
            }
        } catch (e: Exception) {
            "Date not available"
        }
    }

    // 🔥 ADD: Get timestamp as Long for calculations
    @com.google.firebase.firestore.Exclude
    fun getBookingTimestampAsLong(): Long {
        // Default to 0L check to prevent "Today" false positives
        return (bookingTimestamp ?: timestamp)?.toDate()?.time ?: 0L
    }
    
    @com.google.firebase.firestore.Exclude
    fun getAdvisorResponseDeadlineAsLong(): Long {
         return advisorResponseDeadline?.toDate()?.time ?: 0L
    }

    // 🔥 ADD: Check if booking is recent (within 24 hours)
    @com.google.firebase.firestore.Exclude
    fun isRecent(): Boolean {
        val bookingTime = getBookingTimestampAsLong()
        val twentyFourHoursAgo = System.currentTimeMillis() - (24 * 60 * 60 * 1000)
        return bookingTime > twentyFourHoursAgo
    }

    // 🔥 ADD: Get display text for status
    @com.google.firebase.firestore.Exclude
    fun getStatusDisplayText(): String {
        return when (bookingStatus) {
            "pending" -> "Pending Response"
            "in_progress" -> "Call in Progress"
            "completed" -> "Completed"
            "expired" -> "Expired"
            "cancelled" -> "Cancelled"
            "rejected" -> "Rejected"
            "accepted" -> "Accepted"
            else -> bookingStatus
        }
    }

    @com.google.firebase.firestore.Exclude
    fun getStatusColor(): Int {
        return when (bookingStatus) {
            "pending" -> R.color.orange
            "in_progress" -> R.color.blue
            "completed" -> R.color.green
            "expired" -> R.color.gray
            "cancelled" -> R.color.red
            "rejected" -> R.color.red
            "accepted" -> R.color.green
            else -> R.color.gray
        }
    }
    

}
