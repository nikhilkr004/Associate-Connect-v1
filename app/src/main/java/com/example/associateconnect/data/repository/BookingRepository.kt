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

    fun getBookingsFlow(advisorId: String): Flow<List<AdvisorBookingDataClass>> {
        val instantFlow = callbackFlow {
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
                                bookingCategory = "Instant"
                            }
                        } ?: emptyList()

                        // Enrich
                        val enriched = bookings.map { booking ->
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
                        trySend(enriched)
                    }
                }
            awaitClose { listener.remove() }
        }

        val scheduledFlow = callbackFlow {
            val listener = db.collection("scheduled_bookings")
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
                                bookingCategory = "Scheduled"
                            }
                        } ?: emptyList()

                        // Enrich
                        val enriched = bookings.map { booking ->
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
                        trySend(enriched)
                    }
                }
            awaitClose { listener.remove() }
        }

        return kotlinx.coroutines.flow.combine(instantFlow, scheduledFlow) { instant, scheduled ->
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
        db.collection(collectionName).document(callId).set(callData).await()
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
                val bookingCollection = if (isInstant) "instant_bookings" else "scheduled_bookings"
                var bookingRef = db.collection(bookingCollection).document(bookingId)
                
                // 🔥 FORCE CHECK: If it's claimed as "Instant" but exists in "scheduled_bookings", treat as Scheduled (Prepaid)
                if (isInstant) {
                     android.util.Log.d("BookingRepository", "Client claims Instant. Checking Scheduled existence for ID: $bookingId")
                     val scheduledRef = db.collection("scheduled_bookings").document(bookingId)
                     try {
                        val scheduledSnapshot = transaction.get(scheduledRef)
                        if (scheduledSnapshot.exists()) {
                             android.util.Log.w("BookingRepository", "Force-Correcting to Scheduled (Prepaid) - Found in scheduled_bookings")
                             bookingRef = scheduledRef
                        } else {
                             android.util.Log.d("BookingRepository", "Not found in scheduled_bookings. Proceeding as Instant.")
                        }
                     } catch (e: Exception) {
                         android.util.Log.e("BookingRepository", "Error checking scheduled_bookings: ${e.message}")
                     }
                }
                
                val userSnapshot = transaction.get(userRef)
                val advisorSnapshot = transaction.get(advisorRef)
                
                // Ensure booking doc is read early for txn consistency rules
                val bookingSnapshot = transaction.get(bookingRef)
                
                // 🛑 SAFETY: If booking doesn't exist, DO NOT DEDUCT.
                if (!bookingSnapshot.exists()) {
                     android.util.Log.e("BookingRepository", "Booking Document NOT FOUND at ${bookingRef.path}. Aborting transaction to prevent double/ghost deduction.")
                     throw com.google.firebase.firestore.FirebaseFirestoreException("Booking not found", com.google.firebase.firestore.FirebaseFirestoreException.Code.ABORTED)
                }
                
                val currentPath = bookingSnapshot.reference.path
                val isReallyScheduled = currentPath.contains("scheduled_bookings")
                val shouldDeductFromUser = !isReallyScheduled
                android.util.Log.d("BookingRepository", "Transaction Decision -> Path: $currentPath, isReallyScheduled: $isReallyScheduled, shouldDeduct: $shouldDeductFromUser")
                
                // 1. Calculate Costs
                val totalCost = if (shouldDeductFromUser) {
                     // INSTANT: Dynamic Cost (Duration * Rate)
                     (callDurationSeconds / 60.0) * ratePerMinute
                } else {
                     // SCHEDULED: Fixed Cost (Prepaid)
                     // Read 'sessionAmount' or 'price' from the booking document itself to be secure
                     bookingSnapshot.getDouble("sessionAmount") ?: bookingSnapshot.getDouble("price") ?: ratePerMinute
                }
                
                // Round to 2 decimals
                val finalCost = java.math.BigDecimal(totalCost).setScale(2, java.math.RoundingMode.HALF_UP).toDouble()
                val walletRef = db.collection("wallets").document(userId)
                
                // Read wallet instead of user doc for balance
                val walletSnapshot = transaction.get(walletRef)
                
                // 2. User Deduction
                // IF INSTANT: Deduct now. IF SCHEDULED: Already deducted (Prepaid), so skip deduction.
                if (shouldDeductFromUser) {
                     android.util.Log.d("BookingRepository", "DEDUCTING FROM USER: $finalCost")
                    val currentBalance = if (walletSnapshot.exists()) {
                        walletSnapshot.getDouble("balance") ?: 0.0
                    } else {
                        0.0
                    }
                    val newBalance = currentBalance - finalCost
                    
                    if (walletSnapshot.exists()) {
                        transaction.update(walletRef, "balance", newBalance)
                        val totalSpent = walletSnapshot.getDouble("totalSpent") ?: 0.0
                        val count = walletSnapshot.getLong("transactionCount") ?: 0L
                        transaction.update(walletRef, "totalSpent", totalSpent + finalCost)
                        transaction.update(walletRef, "transactionCount", count + 1)
                    } else {
                        val newWallet = hashMapOf(
                            "userId" to userId,
                            "balance" to newBalance,
                            "totalSpent" to finalCost,
                            "transactionCount" to 1,
                            "lastUpdated" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                        )
                        transaction.set(walletRef, newWallet)
                    }
                    
                    // 5a. Transaction History (User) - Only for Instant Deduction
                    val userTransactionRef = userRef.collection("transactions").document()
                    val userTx = hashMapOf(
                        "amount" to finalCost,
                        "type" to "DEBIT",
                        "description" to "Call Fee",
                        "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                        "relatedBookingId" to bookingId
                    )
                    transaction.set(userTransactionRef, userTx)
                }
                
                // 3. Advisor Credit
                val earningsInfo = advisorSnapshot.get("earningsInfo") as? Map<String, Any> ?: emptyMap()
                val currentLifetime = (earningsInfo["totalLifetimeEarnings"] as? Number)?.toDouble() ?: 0.0
                val currentToday = (earningsInfo["todayEarnings"] as? Number)?.toDouble() ?: 0.0
                val currentPending = (earningsInfo["pendingBalance"] as? Number)?.toDouble() ?: 0.0
                
                transaction.update(advisorRef, "earningsInfo.totalLifetimeEarnings", currentLifetime + finalCost)
                transaction.update(advisorRef, "earningsInfo.todayEarnings", currentToday + finalCost)
                transaction.update(advisorRef, "earningsInfo.pendingBalance", currentPending + finalCost)
                
                // 4. Update Booking (Only if exists)
                if (bookingSnapshot.exists()) {
                    transaction.update(bookingRef, mapOf(
                        "bookingStatus" to "completed",
                        "paymentStatus" to "paid",
                        "sessionAmount" to finalCost,
                        "callDuration" to callDurationSeconds,
                        "callEndedAt" to com.google.firebase.Timestamp.now()
                    ))
                }
                
                // 6. Transaction History (Advisor)
                val advisorTransactionRef = advisorRef.collection("transactions").document()
                val advisorTx = hashMapOf(
                    "amount" to finalCost,
                    "type" to "CREDIT",
                    "description" to "Session Earning",
                    "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    "relatedBookingId" to bookingId
                )
                transaction.set(advisorTransactionRef, advisorTx)
            }.await()
            true
        } catch (e: Exception) {
            android.util.Log.e("BookingRepository", "Transaction failed: ${e.message}", e)
            false
        }
    }
}
