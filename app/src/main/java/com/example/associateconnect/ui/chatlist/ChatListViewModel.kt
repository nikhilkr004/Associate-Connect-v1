package com.example.associateconnect.ui.chatlist

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Date

data class ChatListItem(
    val callId: String = "",
    val channelName: String = "",
    val advisorId: String = "",
    val studentId: String = "", 
    val studentName: String = "User",
    val studentImage: String = "",
    val lastMessage: String = "",
    val lastMessageTime: Date? = null,
    val unreadCount: Int = 0,
    val totalAmount: Double = 0.0,
    val type: String = "VIDEO" // Track origin: VIDEO/AUDIO/CHAT
)

class ChatListViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val _chatList = MutableLiveData<List<ChatListItem>>()
    val chatList: LiveData<List<ChatListItem>> = _chatList
    
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    // Store separate lists
    private var videoChats = listOf<ChatListItem>()
    private var audioChats = listOf<ChatListItem>()
    private var messageChats = listOf<ChatListItem>()

    fun loadChats() {
        _isLoading.value = true
        val currentUserId = auth.currentUser?.uid ?: return
        
        val collections = listOf("videoCalls", "audioCalls", "chats")
        
        collections.forEach { collection ->
            db.collection(collection)
                .whereArrayContains("participants", currentUserId)
                .addSnapshotListener { snapshots, e ->
                    if (e != null) {
                        android.util.Log.e("ChatListViewModel", "Error fetching $collection: ${e.message}", e)
                        return@addSnapshotListener
                    }
                    
                    if (snapshots != null) {
                        val list = ArrayList<ChatListItem>()
                        for (doc in snapshots) {
                            val callId = doc.id
                            val channelName = doc.getString("channelName") ?: ""
                            val advisorId = doc.getString("advisorId") ?: ""
                            val studentId = doc.getString("receiverId") ?: ""
                            val lastMessage = doc.getString("lastMessage") ?: ""
                            val lastMessageTime = doc.getTimestamp("lastMessageTime")?.toDate()
                            val totalAmount = doc.getDouble("totalAmount") ?: 0.0
                            val type = if (collection == "chats") "CHAT" else if (collection == "audioCalls") "AUDIO" else "VIDEO"

                            list.add(ChatListItem(
                                callId, channelName, advisorId, studentId, "Loading...", "", lastMessage, lastMessageTime, 0, totalAmount, type
                            ))
                        }
                        
                        // Update specific list
                        when(collection) {
                            "videoCalls" -> videoChats = list
                            "audioCalls" -> audioChats = list
                            "chats" -> messageChats = list
                        }
                        
                        mergeAndPost()
                    }
                }
        }
    }
    
    private fun mergeAndPost() {
        val merged = (videoChats + audioChats + messageChats)
            .sortedByDescending { it.lastMessageTime ?: Date(0) }
            
        _chatList.value = merged
        _isLoading.value = false
        
        // Optimistic fetching of user details for visible items
        fetchUserDetails(merged)
    }
    
    private fun fetchUserDetails(currentList: List<ChatListItem>) {
        // Only fetch for items that still have default name "Loading..."
        // To avoid excessive reads, one might want to cache more smartly. 
        // For now, simple loop as before.
        val needUpdateList = ArrayList(currentList)
        var hasUpdates = false
        
        for ((index, item) in currentList.withIndex()) {
            if (item.studentName == "Loading..." && item.studentId.isNotEmpty()) {
                db.collection("users").document(item.studentId).get().addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        val name = doc.getString("name") ?: "User"
                        val image = doc.getString("profileImage") ?: ""
                        
                        // We can't update 'merged' directly as it might have changed.
                        // Ideally we update a user cache and invalidate. 
                        // But for simplicity, we trigger a re-post if we find data.
                        
                        // Actually, 'currentList' is a snapshot. We should update the source lists?
                        // Too complex for this snippet. Let's just post a modified copy of THIS list.
                        // A better way: Cache map.
                    }
                }
            }
        }
        
        // Revised Strategy: Just fetch and update the LiveData list directly if needed
        // Or better: The list items are data classes. 
        // Let's iterate and update localized cache map, then re-emit?
        // For this task, let's keep the user fetch simpler or rely on the fact that existing code did it N+1.
        // I will re-implement the N+1 but directly updating the livedata for now (carefully).
        
        currentList.forEachIndexed { index, item ->
             if (item.studentName == "Loading..." && item.studentId.isNotEmpty()) {
                db.collection("users").document(item.studentId).get().addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        val name = doc.getString("name") ?: "User"
                        val image = doc.getString("profileImage") ?: ""
                        
                        // Modify the item in the list
                        val newItem = item.copy(studentName = name, studentImage = image)
                        
                        // Find this item in our source lists and update it there too so it persists on re-merge
                        updateSourceItem(newItem)
                    }
                }
             }
        }
    }
    
    private fun updateSourceItem(item: ChatListItem) {
        // Helper to update the backing lists
        videoChats = videoChats.map { if (it.callId == item.callId) item else it }
        audioChats = audioChats.map { if (it.callId == item.callId) item else it }
        messageChats = messageChats.map { if (it.callId == item.callId) item else it }
        
        mergeAndPost()
    }
}
