package com.example.associateconnect.data.repository

import android.net.Uri
import android.util.Log
import com.example.associateconnect.data.Post
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CommunityRepository {

    private val firestore = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()
    private val postsCollection = firestore.collection("community_posts")

    suspend fun createPost(post: Post, mediaUris: List<Uri>): Result<Boolean> {
        return try {
            val uploadedUrls = mutableListOf<String>()
            
            // Upload each media file
            for (uri in mediaUris) {
                val fileName = "${UUID.randomUUID()}_${System.currentTimeMillis()}"
                val storageRef = storage.reference.child("community_content/${post.advisorId}/$fileName")
                
                storageRef.putFile(uri).await()
                val downloadUrl = storageRef.downloadUrl.await().toString()
                uploadedUrls.add(downloadUrl)
            }

            // Update Post with URLs
            // Use first URL as primary for backward compatibility
            val newPost = post.copy(
                mediaUrl = uploadedUrls.firstOrNull() ?: "",
                mediaUrls = uploadedUrls
            )
            
            // Save to Firestore
            postsCollection.document(newPost.postId).set(newPost).await()
            Result.success(true)
        } catch (e: Exception) {
            Log.e("CommunityRepository", "Error creating post", e)
            Result.failure(e)
        }
    }

    suspend fun getAdvisorPosts(advisorId: String): Result<List<Post>> {
        return try {
            val snapshot = postsCollection
                .whereEqualTo("advisorId", advisorId)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .await()
            
            val posts = snapshot.toObjects(Post::class.java)
            Result.success(posts)
        } catch (e: Exception) {
            Log.e("CommunityRepository", "Error fetching posts", e)
            Result.failure(e)
        }
    }

    // Analytics Summary
    suspend fun getAnalyticsSummary(advisorId: String): Result<Map<String, Int>> {
        return try {
            val snapshot = postsCollection
                .whereEqualTo("advisorId", advisorId)
                .get()
                .await()

            var totalViews = 0
            var totalLikes = 0
            var totalProfileVisits = 0

            for (doc in snapshot.documents) {
                val post = doc.toObject(Post::class.java)
                post?.let {
                    totalViews += it.viewCount
                    totalLikes += it.likesCount
                    totalProfileVisits += it.profileConnectCount
                }
            }
            
            val summary = mapOf(
                "views" to totalViews,
                "likes" to totalLikes,
                "profile_visits" to totalProfileVisits
            )
            Result.success(summary)
        } catch (e: Exception) {
             Log.e("CommunityRepository", "Error fetching analytics", e)
             Result.failure(e)
        }
    }
}
