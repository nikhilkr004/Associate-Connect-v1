package com.example.associateconnect.PreferencesHelper

import android.content.Context
import android.util.Log
import com.example.associateconnect.DataClass.AdvisorBookingDataClass
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.Timestamp

class AdvisorBookingManager(private val context: Context) {

    private val db = FirebaseFirestore.getInstance()

    fun getRecentBookings(advisorId: String, onResult: (List<AdvisorBookingDataClass>) -> Unit) {
        Log.d("DEBUG", "Fetching bookings from Firestore for advisor: $advisorId")

        db.collection("instant_bookings")
            .whereEqualTo("advisorId", advisorId)
            .get() // 🔥 Simple query without orderBy
            .addOnSuccessListener { documents ->
                Log.d("DEBUG", "Firestore query successful. Documents found: ${documents.size()}")

                val bookings = mutableListOf<AdvisorBookingDataClass>()
                for (document in documents) {
                    try {
                        val booking = document.toObject(AdvisorBookingDataClass::class.java)
                        booking.bookingId = document.id

                        Log.d("DEBUG", "✅ Booking parsed: ${booking.studentName}, Status: ${booking.bookingStatus}")

                        bookings.add(booking)
                    } catch (e: Exception) {
                        Log.e("DEBUG", "❌ Error parsing booking: ${e.message}")
                    }
                }

                // 🔥 MANUAL SORTING - Latest bookings first
                val sortedBookings = bookings.sortedByDescending { booking ->
                    booking.getBookingTimestampAsLong()
                }.take(20) // Limit to 20 after sorting

                Log.d("DEBUG", "✅ Total bookings after sorting: ${sortedBookings.size}")
                onResult(sortedBookings)
            }
            .addOnFailureListener { exception ->
                Log.e("DEBUG", "❌ Error fetching bookings: ${exception.message}")
                onResult(emptyList())
            }
    }

    // Real-time listener without orderBy
    fun setupBookingsListener(advisorId: String, onUpdate: (List<AdvisorBookingDataClass>) -> Unit): ListenerRegistration {
        return db.collection("instant_bookings")
            .whereEqualTo("advisorId", advisorId)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    Log.e("DEBUG", "Real-time listener error: ${error.message}")
                    return@addSnapshotListener
                }

                val bookings = mutableListOf<AdvisorBookingDataClass>()
                snapshots?.documents?.forEach { document ->
                    try {
                        val booking = document.toObject(AdvisorBookingDataClass::class.java)
                        booking?.let {
                            it.bookingId = document.id
                            bookings.add(it)
                        }
                    } catch (e: Exception) {
                        Log.e("DEBUG", "Error parsing booking in real-time: ${e.message}")
                    }
                }

                // Manual sorting for real-time updates too
                val sortedBookings = bookings.sortedByDescending {
                    it.getBookingTimestampAsLong()
                }

                Log.d("DEBUG", "Real-time update: ${sortedBookings.size} bookings")
                onUpdate(sortedBookings)
            }
    }

    // Get pending bookings without orderBy
    fun getPendingBookings(advisorId: String, onResult: (List<AdvisorBookingDataClass>) -> Unit) {
        db.collection("instant_bookings")
            .whereEqualTo("advisorId", advisorId)
            .whereEqualTo("bookingStatus", "pending")
            .get() // 🔥 Simple query
            .addOnSuccessListener { documents ->
                val bookings = documents.documents.mapNotNull { document ->
                    try {
                        document.toObject(AdvisorBookingDataClass::class.java)?.apply {
                            bookingId = document.id
                        }
                    } catch (e: Exception) {
                        null
                    }
                }

                // Manual sort by timestamp
                val sortedBookings = bookings.sortedBy {
                    it.getBookingTimestampAsLong()
                }

                onResult(sortedBookings)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }


// ...

    // Mark booking as in progress
    fun markBookingAsInProgress(bookingId: String, onResult: (Boolean) -> Unit) {
        val updates = hashMapOf<String, Any>(
            "bookingStatus" to "in_progress",
            "advisorCalledAt" to Timestamp.now(),
            "callStartedAt" to Timestamp.now()
        )

        db.collection("instant_bookings")
            .document(bookingId)
            .update(updates)
            .addOnSuccessListener {
                Log.d("DEBUG", "Booking marked as in progress: $bookingId")
                onResult(true)
            }
            .addOnFailureListener { exception ->
                Log.e("DEBUG", "Error marking booking as in progress: ${exception.message}")
                onResult(false)
            }
    }

    // Complete booking
    fun completeBooking(bookingId: String, callDuration: Int, onResult: (Boolean) -> Unit) {
        val updates = hashMapOf<String, Any>(
            "bookingStatus" to "completed",
            "callEndedAt" to Timestamp.now(),
            "callDuration" to callDuration,
            "paymentStatus" to "completed"
        )

        db.collection("instant_bookings")
            .document(bookingId)
            .update(updates)
            .addOnSuccessListener {
                Log.d("DEBUG", "Booking completed: $bookingId")
                onResult(true)
            }
            .addOnFailureListener { exception ->
                Log.e("DEBUG", "Error completing booking: ${exception.message}")
                onResult(false)
            }
    }

    // 🔥 NEW: Get today's bookings
    fun getTodaysBookings(advisorId: String, onResult: (List<AdvisorBookingDataClass>) -> Unit) {
        val startOfDay = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        db.collection("instant_bookings")
            .whereEqualTo("advisorId", advisorId)
            .get()
            .addOnSuccessListener { documents ->
                val bookings = documents.documents.mapNotNull { document ->
                    try {
                        document.toObject(AdvisorBookingDataClass::class.java)?.apply {
                            bookingId = document.id
                        }
                    } catch (e: Exception) {
                        null
                    }
                }

                // Filter today's bookings manually
                val todaysBookings = bookings.filter { booking ->
                    booking.getBookingTimestampAsLong() >= startOfDay
                }.sortedByDescending {
                    it.getBookingTimestampAsLong()
                }

                onResult(todaysBookings)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }
}