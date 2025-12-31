package com.example.associateconnect.data.repository

import android.util.Log
import com.example.associateconnect.data.model.WithdrawalRequest
import com.example.associateconnect.utils.Resource
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

class WithdrawalRepository {
    
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    
    /**
     * Create a new withdrawal request with atomic balance deduction
     */
    suspend fun createWithdrawalRequest(request: WithdrawalRequest): Resource<String> {
        return try {
            val userId = auth.currentUser?.uid ?: return Resource.Error("User not authenticated")
            
            Log.d("WithdrawalRepo", "🔄 Creating withdrawal request for ₹${request.requestedAmount}")
            
            // 1. Check for duplicate pending requests (Done outside transaction)
            val pendingRequests = db.collection("withdrawal_requests")
                .whereEqualTo("advisorId", userId)
                .whereEqualTo("status", "PENDING")
                .get()
                .await()
            
            if (!pendingRequests.isEmpty) {
                return Resource.Error("You already have a pending withdrawal request")
            }

            // Use Firestore transaction for atomicity
            db.runTransaction { transaction ->
                // 2. Get current advisor data
                val advisorRef = db.collection("advisors").document(userId)
                val advisorSnapshot = transaction.get(advisorRef)
                
                if (!advisorSnapshot.exists()) {
                    throw Exception("Advisor not found")
                }
                
                // 3. Check current balance
                val currentBalance = advisorSnapshot.getDouble("earningsInfo.pendingBalance") ?: 0.0
                val pendingWithdrawals = advisorSnapshot.getDouble("earningsInfo.pendingWithdrawals") ?: 0.0
                val availableBalance = currentBalance - pendingWithdrawals
                
                Log.d("WithdrawalRepo", "💰 Current balance: ₹$currentBalance, Available: ₹$availableBalance")
                
                // 4. Validate sufficient balance
                if (request.requestedAmount > availableBalance) {
                    throw Exception("Insufficient balance. Available: ₹$availableBalance")
                }
                
                // 5. Update advisor earnings (lock the amount)
                transaction.update(advisorRef, mapOf(
                    "earningsInfo.pendingWithdrawals" to FieldValue.increment(request.requestedAmount)
                ))
                
                // 6. Create withdrawal request document
                val requestRef = db.collection("withdrawal_requests").document(request.requestId)
                transaction.set(requestRef, request)
                
                request.requestId
            }.await()
            
            Log.d("WithdrawalRepo", "✅ Withdrawal request created: ${request.requestId}")
            Resource.Success(request.requestId)
            
        } catch (e: Exception) {
            Log.e("WithdrawalRepo", "❌ Failed to create withdrawal: ${e.message}", e)
            Resource.Error(e.message ?: "Failed to create withdrawal request")
        }
    }
    
    /**
     * Get all withdrawal requests for current advisor
     */
    suspend fun getAdvisorWithdrawals(userId: String): Resource<List<WithdrawalRequest>> {
        return try {
            val snapshot = db.collection("withdrawal_requests")
                .whereEqualTo("advisorId", userId)
                // .orderBy("requestedAt", Query.Direction.DESCENDING) // Removed temporarily to bypass index requirement
                .get()
                .await()
            
            val requests = snapshot.documents.mapNotNull { doc ->
                try {
                    doc.toObject(WithdrawalRequest::class.java)
                } catch (e: Exception) {
                    Log.e("WithdrawalRepo", "Error parsing request: ${e.message}")
                    null
                }
            }
            
            Resource.Success(requests)
        } catch (e: Exception) {
            Log.e("WithdrawalRepo", "Failed to fetch withdrawals: ${e.message}")
            Resource.Error(e.message ?: "Failed to fetch withdrawal history")
        }
    }
    
    /**
     * Cancel a pending withdrawal request
     */
    suspend fun cancelWithdrawal(requestId: String): Resource<Boolean> {
        return try {
            val userId = auth.currentUser?.uid ?: return Resource.Error("User not authenticated")
            
            db.runTransaction { transaction ->
                // 1. Get request
                val requestRef = db.collection("withdrawal_requests").document(requestId)
                val requestSnapshot = transaction.get(requestRef)
                
                if (!requestSnapshot.exists()) {
                    throw Exception("Request not found")
                }
                
                val request = requestSnapshot.toObject(WithdrawalRequest::class.java)
                    ?: throw Exception("Invalid request data")
                
                // 2. Validate ownership and status
                if (request.advisorId != userId) {
                    throw Exception("Unauthorized")
                }
                
                if (request.status != "PENDING") {
                    throw Exception("Only pending requests can be cancelled")
                }
                
                // 3. Update request status
                transaction.update(requestRef, mapOf(
                    "status" to "CANCELLED",
                    "completedAt" to Timestamp.now()
                ))
                
                // 4. Release locked amount
                val advisorRef = db.collection("advisors").document(userId)
                transaction.update(advisorRef, mapOf(
                    "earningsInfo.pendingWithdrawals" to FieldValue.increment(-request.requestedAmount)
                ))
                
                true
            }.await()
            
            Resource.Success(true)
        } catch (e: Exception) {
            Log.e("WithdrawalRepo", "Failed to cancel withdrawal: ${e.message}")
            Resource.Error(e.message ?: "Failed to cancel request")
        }
    }
    
    /**
     * Check if user has any pending withdrawal
     */
    suspend fun hasPendingRequest(userId: String): Boolean {
        return try {
            val snapshot = db.collection("withdrawal_requests")
                .whereEqualTo("advisorId", userId)
                .whereEqualTo("status", "PENDING")
                .limit(1)
                .get()
                .await()
            
            !snapshot.isEmpty
        } catch (e: Exception) {
            false
        }
    }
}
