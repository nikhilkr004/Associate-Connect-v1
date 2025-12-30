package com.example.associateconnect.ui.profile

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.associateconnect.data.model.AdvisorDataClass
import com.example.associateconnect.data.repository.AdvisorRepository
import com.example.associateconnect.data.repository.StorageRepository
import com.example.associateconnect.utils.Resource
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ProfileViewModel(
    application: Application,
    private val advisorRepository: AdvisorRepository
) : AndroidViewModel(application) {

    private val auth = FirebaseAuth.getInstance()
    private val _advisorData = MutableLiveData<Resource<AdvisorDataClass>>()
    val advisorData: LiveData<Resource<AdvisorDataClass>> = _advisorData

    private val storageRepository = StorageRepository(application)

    init {
        loadProfile()
    }

    fun loadProfile() {
        val userId = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            advisorRepository.getAdvisor(userId).collectLatest { resource ->
                _advisorData.value = resource
            }
        }
    }

    fun updateProfile(advisor: AdvisorDataClass) {
        val userId = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            _advisorData.value = Resource.Loading()
            val result = advisorRepository.updateAdvisor(userId, advisor)
             if (result is Resource.Error) {
                 _advisorData.postValue(Resource.Error(result.toString(), _advisorData.value?.data))
             }
             // Success triggers snapshot listener automatically
        }
    }

    fun uploadProfileImage(uri: Uri) {
        val userId = auth.currentUser?.uid ?: return
        
        viewModelScope.launch {
            try {
                _advisorData.value = Resource.Loading()
                
                android.util.Log.d("ProfileViewModel", "🔄 Starting profile image upload for user: $userId")
                
                // Upload to correct path: advisors/{userId}/profile.jpg
                val result = storageRepository.uploadAdvisorProfileImage(userId, uri)
                
                if (result is Resource.Success && result.data != null) {
                    android.util.Log.d("ProfileViewModel", "✅ Upload successful, URL: ${result.data}")
                    updateProfileImageUrl(result.data)
                } else {
                    android.util.Log.e("ProfileViewModel", "❌ Upload failed: $result")
                    _advisorData.postValue(Resource.Error("Image upload failed"))
                }
            } catch (e: Exception) {
                android.util.Log.e("ProfileViewModel", "❌ Upload exception: ${e.message}", e)
                _advisorData.postValue(Resource.Error("Image upload failed: ${e.message}"))
            }
        }
    }

    private fun updateProfileImageUrl(url: String) {
        val userId = auth.currentUser?.uid ?: return
        val current = _advisorData.value?.data ?: return

        android.util.Log.d("ProfileViewModel", "📝 Updating profile image URL in Firestore")
        
        // Update local object and sync to Firestore
        val updatedBasicInfo = current.basicInfo.copy(profileImage = url)
        val updatedAdvisor = current.copy(basicInfo = updatedBasicInfo)
        
        updateProfile(updatedAdvisor)
    }
}

class ProfileViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ProfileViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ProfileViewModel(application, AdvisorRepository()) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
