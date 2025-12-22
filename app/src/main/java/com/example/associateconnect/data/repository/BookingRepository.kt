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

    suspend fun markBookingAsInProgress(bookingId: String, isInstant: Boolean): Boolean {
        val collection = if (isInstant) "instant_bookings" else "scheduled_bookings"
        return try {
            val updates = mapOf(
                "bookingStatus" to "in_progress",
                "advisorCalledAt" to Timestamp.now(),
                "callStartedAt" to Timestamp.now()
            )
            db.collection(collection).document(bookingId).update(updates).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun initiateCall(callId: String, callData: Map<String, Any>) {
        db.collection("videoCalls").document(callId).set(callData).await()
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

    suspend fun completeBookingWithTransaction(
        bookingId: String,
        userId: String,
        advisorId: String,
        callDurationSeconds: Long,
        totalCost: Double,
        isInstant: Boolean
    ): Boolean {
        return try {
            db.runTransaction { transaction ->
                // 1. References
                val userRef = db.collection("users").document(userId)
                val advisorRef = db.collection("advisors").document(advisorId)
                val bookingRef = db.collection(if (isInstant) "instant_bookings" else "scheduled_bookings").document(bookingId)

                // 2. Read (Lock)
                val userSnapshot = transaction.get(userRef)
                val advisorSnapshot = transaction.get(advisorRef)

                // 3. Logic
                val currentWallet = userSnapshot.getDouble("walletBalance") ?: 0.0
                
                val newStudentBalance = currentWallet - totalCost

                // Advisor Earnings Logic
                // Note: Accessing nested fields via map in Snapshot can be tricky if they don't exist yet.
                // Ideally, robust parsing. Here assuming structure exists or using safe defaults.
                val earningsInfoMap = advisorSnapshot.get("earningsInfo") as? Map<String, Any> ?: emptyMap()
                val currentLifetime = (earningsInfoMap["totalLifetimeEarnings"] as? Number)?.toDouble() ?: 0.0
                val currentToday = (earningsInfoMap["todayEarnings"] as? Number)?.toDouble() ?: 0.0
                val currentPending = (earningsInfoMap["pendingBalance"] as? Number)?.toDouble() ?: 0.0

                val newLifetime = currentLifetime + totalCost
                val newToday = currentToday + totalCost
                val newPending = currentPending + totalCost

                // 4. Writes
                // Update Student
                transaction.update(userRef, "walletBalance", newStudentBalance)

                // Update Advisor
                val earningsUpdates = mapOf(
                    "earningsInfo.totalLifetimeEarnings" to newLifetime,
                    "earningsInfo.todayEarnings" to newToday,
                    "earningsInfo.pendingBalance" to newPending
                )
                transaction.update(advisorRef, earningsUpdates)

                // Update Booking
                transaction.update(bookingRef, mapOf(
                    "bookingStatus" to "completed",
                    "paymentStatus" to "paid",
                    "callDuration" to callDurationSeconds,
                    "sessionAmount" to totalCost,
                    "callEndedAt" to com.google.firebase.Timestamp.now()
                ))

                // Create Transactions
                // User Debit
                val userTxRef = userRef.collection("transactions").document()
                val userTx = hashMapOf(
                    "id" to userTxRef.id,
                    "amount" to totalCost,
                    "type" to "DEBIT",
                    "category" to "BOOKING",
                    "description" to "Call with Advisor",
                    "timestamp" to com.google.firebase.Timestamp.now(),
                    "bookingId" to bookingId,
                    "advisorId" to advisorId
                )
                transaction.set(userTxRef, userTx)

                // Advisor Credit
                val advisorTxRef = advisorRef.collection("transactions").document()
                val advisorTx = hashMapOf(
                    "id" to advisorTxRef.id,
                    "amount" to totalCost,
                    "type" to "CREDIT", // Earning
                    "category" to "BOOKING",
                    "description" to "Session Earning",
                    "timestamp" to com.google.firebase.Timestamp.now(),
                    "bookingId" to bookingId,
                    "studentId" to userId
                )
                transaction.set(advisorTxRef, advisorTx)

            }.await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
