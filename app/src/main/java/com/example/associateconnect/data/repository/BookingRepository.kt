package com.example.associateconnect.data.repository

import com.example.associateconnect.data.model.AdvisorBookingDataClass
import com.example.associateconnect.data.model.ChatMessage
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class BookingRepository {

    private val db = FirebaseFirestore.getInstance()
    private val userRepository = UserRepository()

    fun getBookingsFlow(advisorId: String): Flow<List<AdvisorBookingDataClass>> = callbackFlow {
        val listener = db.collection("instant_bookings")
            .whereEqualTo("advisorId", advisorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }

                launch {
                    val bookings = snapshot?.documents?.mapNotNull { doc ->
                        doc.toObject(AdvisorBookingDataClass::class.java)?.apply {
                            bookingId = doc.id
                        }
                    }?.sortedByDescending { it.getBookingTimestampAsLong() } ?: emptyList()

                    // Enrich with User Data
                    val enrichedBookings = bookings.map { booking ->
                        async {
                            if (booking.studentId.isNotEmpty()) {
                                val user = userRepository.getUser(booking.studentId)
                                if (user != null) {
                                    booking.studentName = user.name
                                    booking.studentProfileImage = user.profilePhotoUrl.toString()
                                }
                            }
                            booking
                        }
                    }.awaitAll()

                    trySend(enrichedBookings)
                }
            }

        awaitClose { listener.remove() }
    }

    suspend fun getRecentBookings(advisorId: String): List<AdvisorBookingDataClass> {
        return try {
            val snapshot = db.collection("instant_bookings")
                .whereEqualTo("advisorId", advisorId)
                .get()
                .await()

            snapshot.documents.mapNotNull { doc ->
                doc.toObject(AdvisorBookingDataClass::class.java)?.apply {
                    bookingId = doc.id
                }
            }.sortedByDescending { it.getBookingTimestampAsLong() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun markBookingAsInProgress(bookingId: String): Boolean {
        return try {
            val updates = mapOf(
                "bookingStatus" to "in_progress",
                "advisorCalledAt" to Timestamp.now(),
                "callStartedAt" to Timestamp.now()
            )
            db.collection("instant_bookings").document(bookingId).update(updates).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun initiateCall(callId: String, callData: Map<String, Any>) {
        db.collection("videoCalls").document(callId).set(callData).await()
    }
    suspend fun updateBookingStatus(bookingId: String, status: String): Boolean {
        return try {
            val updates = mapOf(
                "bookingStatus" to status
            )
            db.collection("instant_bookings").document(bookingId).update(updates).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun markBookingAsCompleted(bookingId: String, callDuration: Long): Boolean {
        return try {
            val updates = mapOf(
                "bookingStatus" to "ended",
                "callEndedAt" to Timestamp.now(),
                "callDuration" to callDuration
            )
            db.collection("instant_bookings").document(bookingId).update(updates).await()
            true
        } catch (e: Exception) {
            false
        }
    }
}
