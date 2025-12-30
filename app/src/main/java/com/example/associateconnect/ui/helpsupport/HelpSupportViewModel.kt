package com.example.associateconnect.ui.helpsupport

import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.associateconnect.data.model.SupportTicket
import com.example.associateconnect.data.repository.SupportRepository
import kotlinx.coroutines.launch

class HelpSupportViewModel : ViewModel() {

    private val repository = SupportRepository()
    
    private val _ticketSubmissionState = MutableLiveData<TicketSubmissionState>()
    val ticketSubmissionState: LiveData<TicketSubmissionState> = _ticketSubmissionState
    
    private val _photoUploadProgress = MutableLiveData<Int>()
    val photoUploadProgress: LiveData<Int> = _photoUploadProgress
    
    fun submitTicket(
        category: String,
        subject: String,
        description: String,
        photoUris: List<Uri>
    ) {
        viewModelScope.launch {
            _ticketSubmissionState.value = TicketSubmissionState.Loading
            
            try {
                // Determine priority
                val priority = when (category) {
                    "Payment & Wallet Issues", "Call & Connection Issues" -> "high"
                    "Booking & Scheduling Issues", "Profile & Account Issues" -> "medium"
                    else -> "low"
                }
                
                // Upload photos if any
                val photoUrls = if (photoUris.isNotEmpty()) {
                    repository.uploadPhotos(photoUris) { progress ->
                        _photoUploadProgress.postValue(progress)
                    }
                } else {
                    emptyList()
                }
                
                // Create ticket
                val success = repository.createTicket(
                    category = category,
                    subject = subject,
                    description = description,
                    photoUrls = photoUrls,
                    priority = priority
                )
                
                if (success) {
                    _ticketSubmissionState.value = TicketSubmissionState.Success
                } else {
                    _ticketSubmissionState.value = TicketSubmissionState.Error("Failed to submit ticket")
                }
            } catch (e: Exception) {
                _ticketSubmissionState.value = TicketSubmissionState.Error(e.message ?: "Unknown error")
            }
        }
    }
    
    fun resetState() {
        _ticketSubmissionState.value = TicketSubmissionState.Idle
    }
}

sealed class TicketSubmissionState {
    object Idle : TicketSubmissionState()
    object Loading : TicketSubmissionState()
    object Success : TicketSubmissionState()
    data class Error(val message: String) : TicketSubmissionState()
}
