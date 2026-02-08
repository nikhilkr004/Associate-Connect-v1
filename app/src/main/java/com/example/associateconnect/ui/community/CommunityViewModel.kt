package com.example.associateconnect.ui.community

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.associateconnect.data.Post
import com.example.associateconnect.data.repository.CommunityRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CommunityViewModel : ViewModel() {

    private val repository = CommunityRepository()

    private val _posts = MutableStateFlow<List<Post>>(emptyList())
    val posts: StateFlow<List<Post>> = _posts.asStateFlow()

    private val _analytics = MutableStateFlow<Map<String, Int>>(emptyMap())
    val analytics: StateFlow<Map<String, Int>> = _analytics.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _uploadStatus = MutableStateFlow<Result<Boolean>?>(null)
    val uploadStatus: StateFlow<Result<Boolean>?> = _uploadStatus.asStateFlow()

    fun loadAdvisorPosts(advisorId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.getAdvisorPosts(advisorId)
            result.onSuccess {
                _posts.value = it
            }
            // Handle error state if needed
            _isLoading.value = false
        }
    }

    fun loadAnalytics(advisorId: String) {
        viewModelScope.launch {
            val result = repository.getAnalyticsSummary(advisorId)
            result.onSuccess {
                _analytics.value = it
            }
        }
    }

    fun createPost(post: Post, mediaUris: List<Uri>) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.createPost(post, mediaUris)
            _uploadStatus.value = result
            if (result.isSuccess) {
                // Refresh posts
                loadAdvisorPosts(post.advisorId)
            }
            _isLoading.value = false
        }
    }
    
    fun resetUploadStatus() {
        _uploadStatus.value = null
    }
}
