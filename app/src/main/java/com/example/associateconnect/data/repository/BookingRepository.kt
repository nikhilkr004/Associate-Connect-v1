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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class BookingRepository {

    private val db = FirebaseFirestore.getInstance()
    private val userRepository = UserRepository()

    fun getBookingsFlow(advisorId: String): Flow<List<AdvisorBookingDataClass>> {
        val instantFlow = callbackFlow {
            val listener = db.collection("instant_bookings")
                .whereEqualTo("advisorId", advisorId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        try { close(error) } catch (e: Exception) {}
                        return@addSnapshotListener
                    }
                    launch {
                        try {
                            val bookings = snapshot?.documents?.mapNotNull { doc ->
                                doc.toObject(AdvisorBookingDataClass::class.java)?.apply {
                                    bookingId = doc.id
                                    bookingCategory = "Instant"
                                }
                            } ?: emptyList()
                            android.util.Log.d("BookingRepo", "Instant raw bookings found: ${bookings.size}")

                            // Enrich
                            val enriched = bookings.map { booking ->
                                async {
                                    try {
                                        if (booking.studentId.isNotEmpty()) {
                                            val user = userRepository.getUser(booking.studentId)
                                            if (user != null) {
                                                booking.studentName = user.name
                                                booking.studentProfileImage = user.profilePhotoUrl.toString()
                                            }
                                        }
                                    } catch (e: Exception) {
                                        android.util.Log.e("BookingRepo", "Error enriching instant booking ${booking.bookingId}", e)
                                    }
                                    booking
                                }
                            }.awaitAll()
                            trySend(enriched)
                        } catch (e: Exception) {
                            android.util.Log.e("BookingRepo", "Error processing instant bookings snapshot", e)
                        }
                    }
                }
            awaitClose { listener.remove() }
        }

        val scheduledFlow = callbackFlow {
            val listener = db.collection("scheduled_bookings")
                .whereEqualTo("advisorId", advisorId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        try { close(error) } catch (e: Exception) {}
                        return@addSnapshotListener
                    }
                    launch {
                        try {
                            val bookings = snapshot?.documents?.mapNotNull { doc ->
                                doc.toObject(AdvisorBookingDataClass::class.java)?.apply {
                                    bookingId = doc.id
                                    bookingCategory = "Scheduled"
                                }
                            } ?: emptyList()
                             android.util.Log.d("BookingRepo", "Scheduled raw bookings found: ${bookings.size}")

                            // Enrich
                            val enriched = bookings.map { booking ->
                                async {
                                    try {
                                        if (booking.studentId.isNotEmpty()) {
                                            val user = userRepository.getUser(booking.studentId)
                                            if (user != null) {
                                                booking.studentName = user.name
                                                booking.studentProfileImage = user.profilePhotoUrl.toString()
                                            }
                                        }
                                    } catch (e: Exception) {
                                         android.util.Log.e("BookingRepo", "Error enriching scheduled booking ${booking.bookingId}", e)
                                    }
                                    booking
                                }
                            }.awaitAll()
                            trySend(enriched)
                        } catch (e: Exception) {
                             android.util.Log.e("BookingRepo", "Error processing scheduled bookings snapshot", e)
                        }
                    }
                }
            awaitClose { listener.remove() }
        }

        return kotlinx.coroutines.flow.combine(
            instantFlow.onStart { android.util.Log.d("BookingRepo", "Starting instant flow") }
                .catch { e -> 
                    android.util.Log.e("BookingRepo", "Error in instant flow", e)
                    emit(emptyList<AdvisorBookingDataClass>()) 
                },
            scheduledFlow.onStart { android.util.Log.d("BookingRepo", "Starting scheduled flow") }
                .catch { e -> 
                    android.util.Log.e("BookingRepo", "Error in scheduled flow", e)
                    emit(emptyList<AdvisorBookingDataClass>()) 
                }
        ) { instant, scheduled ->
            android.util.Log.d("BookingRepo", "Combining flows: Instant=${instant.size}, Scheduled=${scheduled.size}")
            (instant + scheduled).sortedByDescending { it.getBookingTimestampAsLong() }
        }
    }

    fun getTransactionsFlow(advisorId: String): Flow<List<com.example.associateconnect.data.model.TransactionDataClass>> = callbackFlow {
        val listener = db.collection("advisors").document(advisorId).collection("transactions")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                
                val transactions = snapshot?.toObjects(com.example.associateconnect.data.model.TransactionDataClass::class.java) ?: emptyList()
                trySend(transactions)
            }
        awaitClose { listener.remove() }
    }

    suspend fun getRecentBookings(advisorId: String): List<AdvisorBookingDataClass> {
        // Only instant for generic recent? Or both?
        // For now keep as is or just instant, as this might be used for something specific.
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

    suspend fun markBookingAsInProgress(bookingId: String, isInstant: Boolean, roomId: String = ""): Boolean {
        val collection = if (isInstant) "instant_bookings" else "scheduled_bookings"
        return try {
            val updates = mutableMapOf<String, Any>(
                "bookingStatus" to "in_progress",
                "advisorCalledAt" to Timestamp.now(),
                "callStartedAt" to Timestamp.now()
            )
            
            if (roomId.isNotEmpty()) {
                updates["roomId"] = roomId
            }
            
            // 🔥 CRITICAL FIX: Use .set() with merge to create document if missing
            db.collection(collection).document(bookingId)
                .set(updates, com.google.firebase.firestore.SetOptions.merge())
                .await()
            android.util.Log.d("BookingRepo", "Booking marked in progress: $bookingId")
            true
        } catch (e: Exception) {
            android.util.Log.e("BookingRepo", "Failed to mark booking in progress: ${e.message}")
            false
        }
    }

    suspend fun initiateCall(callId: String, callData: Map<String, Any>, callType: String) {
        val collectionName = when (callType.lowercase()) {
            "video", "video_call", "video call" -> "videoCalls"
            "audio", "audio_call", "audio call" -> "audioCalls"
            "chat", "message" -> "chats"
            else -> "videoCalls"
        }
        android.util.Log.d("BookingRepo", "initiateCall: Starting call initiation. ID=$callId, Type=$callType, Collection=$collectionName")
        try {
            db.collection(collectionName).document(callId).set(callData).await()
            android.util.Log.d("BookingRepo", "initiateCall: Successfully wrote call document to Firestore.")
        } catch (e: Exception) {
            android.util.Log.e("BookingRepo", "initiateCall: Failed to write call document.", e)
            throw e
        }
    }
    
    suspend fun updateBookingStatus(bookingId: String, status: String, isInstant: Boolean): Boolean {
        val collection = if (isInstant) "instant_bookings" else "scheduled_bookings"
        return try {
            val updates = mapOf(
                "bookingStatus" to status
            )
            db.collection(collection).document(bookingId).update(updates).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun markBookingAsCompleted(bookingId: String, callDuration: Long, isInstant: Boolean): Boolean {
        val collection = if (isInstant) "instant_bookings" else "scheduled_bookings"
        return try {
            val updates = mapOf(
                "bookingStatus" to "ended",
                "callEndedAt" to Timestamp.now(),
                "callDuration" to callDuration
            )
            db.collection(collection).document(bookingId).update(updates).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Completes a booking with a secure atomic transaction.
     * Deducts from User Wallet, Credits Advisor Wallet, Updates Booking, and Adds Transaction History.
     */
    suspend fun completeBookingWithTransaction(
        bookingId: String,
        userId: String,
        advisorId: String,
        callDurationSeconds: Long,
        ratePerMinute: Double,
        isInstant: Boolean
    ): Boolean {
        return try {
            db.runTransaction { transaction ->
                val userRef = db.collection("users").document(userId)
                val advisorRef = db.collection("advisors").document(advisorId)
                
                // Get Documents
                val userSnapshot = transaction.get(userRef)
                val advisorSnapshot = transaction.get(advisorRef)
                
                // Calculate Amount
                // Round up to nearest minute or precise? Usually per minute means ceil or floor?
                // Let's use exact fraction for fairness or standard "per minute" logic. 
                // Assuming pro-rated by minute:
                val durationMinutes = callDurationSeconds.toDouble() / 60.0
                val amount = durationMinutes * ratePerMinute
                
                // Check User Balance
                // Note: If field is missing, we assume 0.0. 
                // In a production app, we should check this before call starts, but here we must settle.
                // If balance < amount, we deduct what we can or go negative? 
                // Going negative is safer for advisor payment (debt), or we stop.
                // For now, allow negative to ensure advisor gets paid? 
                // Or better: Deduct full amount, let wallet go negative.
                val userBalance = userSnapshot.getDouble("walletBalance") ?: 0.0
                val newUserBalance = userBalance - amount
                
                // Deduct from User
                transaction.update(userRef, "walletBalance", newUserBalance)
                
                // Add to User Transactions
                val userTxRef = userRef.collection("transactions").document()
                val userTx = hashMapOf(
                    "id" to userTxRef.id,
                    "amount" to amount,
                    "type" to "DEBIT",
                    "category" to "CALL_PAYMENT",
                    "description" to "Payment for session",
                    "timestamp" to Timestamp.now(),
                    "bookingId" to bookingId,
                    "advisorId" to advisorId
                )
                transaction.set(userTxRef, userTx)
                
                // Credit Advisor
                // We use dot notation for nested fields in update
                val currentPending = advisorSnapshot.getDouble("earningsInfo.pendingBalance") ?: 0.0
                val currentLifetime = advisorSnapshot.getDouble("earningsInfo.totalLifetimeEarnings") ?: 0.0
                
                transaction.update(advisorRef, 
                    "earningsInfo.pendingBalance", currentPending + amount,
                    "earningsInfo.totalLifetimeEarnings", currentLifetime + amount
                )
                
                // Add to Advisor Transactions
                val advisorTxRef = advisorRef.collection("transactions").document()
                val advisorTx = hashMapOf(
                    "id" to advisorTxRef.id,
                    "amount" to amount,
                    "type" to "CREDIT",
                    "category" to "CALL_EARNING",
                    "description" to "Earning from session",
                    "timestamp" to Timestamp.now(),
                    "bookingId" to bookingId,
                    "userId" to userId
                )
                transaction.set(advisorTxRef, advisorTx)
                
                // Update Booking Status
                val collection = if (isInstant) "instant_bookings" else "scheduled_bookings"
                val bookingRef = db.collection(collection).document(bookingId)
                transaction.update(bookingRef, 
                    "bookingStatus", "completed",
                    "paymentStatus", "completed",
                    "amount", amount,
                    "callDuration", callDurationSeconds
                )
                
            }.await()
            android.util.Log.d("BookingRepository", "Transaction success for $bookingId")
            true
        } catch (e: Exception) {
            android.util.Log.e("BookingRepository", "Transaction failed: ${e.message}", e)
            false
        }
    }
}
