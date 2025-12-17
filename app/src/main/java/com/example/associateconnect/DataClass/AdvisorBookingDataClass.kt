package com.example.associateconnect.DataClass

import android.os.Parcelable
import com.example.associateconnect.R
import com.google.firebase.Timestamp
import kotlinx.parcelize.Parcelize

@Parcelize
data class AdvisorBookingDataClass(
    var bookingId: String = "",
    val studentId: String = "",
    val advisorId: String = "",
    val studentName: String = "",
    val advisorName: String = "",

    // Booking Details
    val purpose: String = "",
    val preferredLanguage: String = "",
    val additionalNotes: String = "",
    val urgencyLevel: String = "",

    // 🔥 FIX: Timestamp nullable with default value
    val bookingTimestamp: Timestamp? = null,
    val advisorResponseDeadline: Timestamp? = null,
    val advisorCalledAt: Timestamp? = null,

    // Status
    val bookingStatus: String = "",
    val paymentStatus: String = "",

    // Student Contact
    val studentPhone: String = "",

    // Call Duration
    val callDuration: Int = 0,
    val callStartedAt: Timestamp? = null,
    val callEndedAt: Timestamp? = null
) : Parcelable {

    // 🔥 ADD: Empty constructor for Firestore
    constructor() : this(
        bookingId = "",
        studentId = "",
        advisorId = "",
        studentName = "",
        advisorName = "",
        purpose = "",
        preferredLanguage = "",
        additionalNotes = "",
        urgencyLevel = "",
        bookingTimestamp = null,
        advisorResponseDeadline = null,
        advisorCalledAt = null,
        bookingStatus = "",
        paymentStatus = "",
        studentPhone = "",
        callDuration = 0,
        callStartedAt = null,
        callEndedAt = null
    )

    fun isResponseExpired(): Boolean {
        val deadline = advisorResponseDeadline?.toDate()?.time ?: 0L
        return System.currentTimeMillis() > deadline
    }

    fun isActive(): Boolean {
        return bookingStatus == "pending" && !isResponseExpired()
    }

    fun getRemainingTimeFormatted(): String {
        val deadline = advisorResponseDeadline?.toDate()?.time ?: 0L
        val remaining = deadline - System.currentTimeMillis()
        if (remaining <= 0) return "Expired"

        val minutes = (remaining / (60 * 1000)).toInt()
        val seconds = ((remaining % (60 * 1000)) / 1000).toInt()
        return String.format("%02d:%02d", minutes, seconds)
    }

    // 🔥 FIX: Safe timestamp conversion methods
    fun getFormattedBookingTime(): String {
        return try {
            val timestamp = bookingTimestamp ?: Timestamp.now()
            val date = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                .format(timestamp.toDate())
            date
        } catch (e: Exception) {
            "Time not available"
        }
    }

    fun getBookingDate(): String {
        return try {
            val timestamp = bookingTimestamp ?: Timestamp.now()
            val date = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
                .format(timestamp.toDate())
            date
        } catch (e: Exception) {
            "Date not available"
        }
    }

    // 🔥 ADD: Get timestamp as Long for calculations
    fun getBookingTimestampAsLong(): Long {
        return bookingTimestamp?.toDate()?.time ?: System.currentTimeMillis()
    }

    // 🔥 ADD: Check if booking is recent (within 24 hours)
    fun isRecent(): Boolean {
        val bookingTime = getBookingTimestampAsLong()
        val twentyFourHoursAgo = System.currentTimeMillis() - (24 * 60 * 60 * 1000)
        return bookingTime > twentyFourHoursAgo
    }

    // 🔥 ADD: Get time ago string (e.g., "2 hours ago")
    fun getTimeAgo(): String {
        val bookingTime = getBookingTimestampAsLong()
        val currentTime = System.currentTimeMillis()
        val difference = currentTime - bookingTime

        return when {
            difference < 60000 -> "Just now" // Less than 1 minute
            difference < 3600000 -> "${difference / 60000} min ago" // Less than 1 hour
            difference < 86400000 -> "${difference / 3600000} hours ago" // Less than 1 day
            difference < 604800000 -> "${difference / 86400000} days ago" // Less than 1 week
            else -> getBookingDate() // More than 1 week
        }
    }

    fun getStatusColor(): Int {
        return when (bookingStatus) {
            "pending" -> R.color.orange
            "in_progress" -> R.color.blue
            "completed" -> R.color.green
            "expired" -> R.color.gray
            "cancelled" -> R.color.red
            else -> R.color.gray
        }
    }

    fun getUrgencyIcon(): Int {
        return when (urgencyLevel) {
            "High" -> R.drawable.double_bg
            "Medium" -> R.drawable.double_bg
            "Low" -> R.drawable.double_bg
            else -> R.drawable.double_bg
        }
    }

    // 🔥 ADD: Get status display text
    fun getStatusDisplayText(): String {
        return when (bookingStatus) {
            "pending" -> "Pending Response"
            "in_progress" -> "Call in Progress"
            "completed" -> "Completed"
            "expired" -> "Expired"
            "cancelled" -> "Cancelled"
            else -> bookingStatus
        }
    }

    // 🔥 ADD: Check if call can be initiated
    fun canInitiateCall(): Boolean {
        return bookingStatus == "pending" && !isResponseExpired()
    }

    // 🔥 ADD: Get urgency color
    fun getUrgencyColor(): Int {
        return when (urgencyLevel) {
            "High" -> R.color.red
            "Medium" -> R.color.orange
            "Low" -> R.color.green
            else -> R.color.gray
        }
    }
}
