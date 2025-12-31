package com.example.associateconnect.data.repository

import android.net.Uri
import android.util.Log
import com.example.associateconnect.data.model.SupportTicket
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SupportRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()
    
    suspend fun uploadPhotos(photoUris: List<Uri>, onProgress: (Int) -> Unit): List<String> {
        val photoUrls = mutableListOf<String>()
        
        photoUris.forEachIndexed { index, uri ->
            try {
                // Compress image before upload with maximum compression
                val compressedUri = com.example.associateconnect.utils.ImageCompressor.compressImage(
                    context = com.example.associateconnect.MyApplication.applicationContext(),
                    imageUri = uri,
                    maxWidth = 800,   // Reduced from 1024 for more compression
                    maxHeight = 800,  // Reduced from 1024 for more compression
                    quality = 60      // Reduced from 80 for more compression
                )
                
                val uploadUri = compressedUri ?: uri
                
                val fileName = "support_${UUID.randomUUID()}.jpg"
                val storageRef = storage.reference.child("support_tickets/${auth.currentUser?.uid}/$fileName")
                
                storageRef.putFile(uploadUri).await()
                val downloadUrl = storageRef.downloadUrl.await()
                photoUrls.add(downloadUrl.toString())
                
                // Update progress
                val progress = ((index + 1) * 100) / photoUris.size
                onProgress(progress)
            } catch (e: Exception) {
                Log.e("SupportRepository", "Photo upload failed: ${e.message}")
            }
        }
        
        return photoUrls
    }
    
    suspend fun createTicket(
        category: String,
        subject: String,
        description: String,
        photoUrls: List<String>,
        priority: String
    ): Boolean {
        return try {
            val currentUser = auth.currentUser ?: return false
            val ticketId = "ticket_${System.currentTimeMillis()}"
            
            // Fetch user details
            val userDoc = db.collection("advisors").document(currentUser.uid).get().await()
            
            // Access nested basicInfo fields safely
            val basicInfo = userDoc.get("basicInfo") as? Map<String, Any>
            val userName = basicInfo?.get("name") as? String ?: "Unknown"
            val userEmail = basicInfo?.get("email") as? String ?: currentUser.email ?: "No email"
            
            val ticket = SupportTicket(
                ticketId = ticketId,
                userId = currentUser.uid,
                userType = "advisor",
                userName = userName,
                userEmail = userEmail,
                category = category,
                subject = subject,
                description = description,
                photoUrls = photoUrls,
                status = "open",
                priority = priority,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            
            db.collection("support_tickets").document(ticketId).set(ticket).await()
            true
        } catch (e: Exception) {
            Log.e("SupportRepository", "Ticket creation failed: ${e.message}")
            false
        }
    }
    
    suspend fun getUserTickets(): List<SupportTicket> {
        val currentUser = auth.currentUser ?: throw Exception("User not logged in")
        
        val snapshot = db.collection("support_tickets")
            .whereEqualTo("userId", currentUser.uid)
            .get()
            .await()
        
        // Sort client-side to avoid needing a Firestore Composite Index
        return snapshot.toObjects(SupportTicket::class.java)
            .sortedByDescending { it.createdAt }
    }
}
