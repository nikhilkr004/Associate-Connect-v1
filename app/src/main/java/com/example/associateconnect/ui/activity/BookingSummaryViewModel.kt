package com.example.associateconnect.ui.activity

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.associateconnect.data.model.AdvisorBookingDataClass
import com.example.associateconnect.data.repository.BookingRepository
import com.example.associateconnect.data.model.UserDataClass
import com.example.associateconnect.data.repository.UserRepository
import com.example.associateconnect.ui.home.CallInfo
import com.example.associateconnect.utils.Resource
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class BookingSummaryViewModel(
    private val bookingRepository: BookingRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _userData = MutableLiveData<Resource<UserDataClass>>()
    val userData: LiveData<Resource<UserDataClass>> = _userData

    private val _navigateToCall = MutableLiveData<CallInfo?>()
    val navigateToCall: LiveData<CallInfo?> = _navigateToCall

    private val _operationStatus = MutableLiveData<Resource<String>>()
    val operationStatus: LiveData<Resource<String>> = _operationStatus
    
    fun fetchUserDetails(uid: String) {
        if (uid.isEmpty()) return
        viewModelScope.launch {
            // _userData.value = Resource.Loading() // Optional, might flash
            val user = userRepository.getUser(uid)
            if (user != null) {
                _userData.value = Resource.Success(user)
            }
        }
    }

    fun acceptBooking(booking: AdvisorBookingDataClass) {
        viewModelScope.launch {
            _operationStatus.value = Resource.Loading()
            val isInstant = booking.bookingCategory == "Instant"
            val success = bookingRepository.updateBookingStatus(booking.bookingId, "accepted", isInstant)
            if (success) {
                _operationStatus.value = Resource.Success("Booking Accepted")
            } else {
                _operationStatus.value = Resource.Error("Failed to accept booking")
            }
        }
    }

    fun rejectBooking(booking: AdvisorBookingDataClass) {
        viewModelScope.launch {
            _operationStatus.value = Resource.Loading()
            val isInstant = booking.bookingCategory == "Instant"
            val success = bookingRepository.updateBookingStatus(booking.bookingId, "rejected", isInstant)
             if (success) {
                _operationStatus.value = Resource.Success("Booking Rejected")
            } else {
                _operationStatus.value = Resource.Error("Failed to reject booking")
            }
        }
    }

    private var currentAdvisorAvatar: String = ""
    private val advisorRepository = com.example.associateconnect.data.repository.AdvisorRepository()

    fun fetchAdvisorDetails(advisorId: String) {
        viewModelScope.launch {
            advisorRepository.getAdvisor(advisorId).collectLatest { resource ->
                if (resource is Resource.Success<*> && resource.data != null) {
                    val data = resource.data as? com.example.associateconnect.data.model.AdvisorDataClass
                    if (data != null) {
                        currentAdvisorAvatar = data.basicInfo.profileImage ?: ""
                    }
                }
            }
        }
    }

    fun initiateCall(booking: AdvisorBookingDataClass, currentAdvisorId: String, advisorName: String) {
        viewModelScope.launch {
            val callId = java.util.UUID.randomUUID().toString()
            val channelName = "call_$callId"
            
            // Ensure avatar is fetched if empty (fallback or relies on earlier fetch)
            if (currentAdvisorAvatar.isEmpty()) {
                 // Try one-shot fetch (blocking-ish) or proceed empty. 
                 // Best effort: Assume it was fetched or will be fetched.
                 // Ideally fetchAdvisorDetails is called in init/onCreate.
            }

            val callType = booking.bookingType ?: "VIDEO" // Default to VIDEO
            
            val callData = mapOf(
                "id" to callId,
                "callerId" to currentAdvisorId,
                "receiverId" to booking.studentId,
                "advisorName" to advisorName,
                "advisorAvatar" to currentAdvisorAvatar, // Added Avatar
                "channelName" to channelName,
                "status" to "initiated",
                "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "type" to "call_offer",
                "notificationType" to if (callType.equals("AUDIO", ignoreCase = true)) "audio_call" else "video_call",
                "priority" to "high",
                "callType" to callType,
                "urgencyLevel" to if (booking.bookingCategory.equals("Scheduled", ignoreCase = true)) "Scheduled" else "Medium",
                "bookingId" to booking.bookingId,
                "participants" to java.util.Arrays.asList(currentAdvisorId, booking.studentId)
            )

            android.util.Log.d("BookingSummaryVM", "Initiating Call: Category=${booking.bookingCategory}, Urgency=${callData["urgencyLevel"]}")

            bookingRepository.initiateCall(callId, callData, callType)
            val isInstant = booking.bookingCategory == "Instant"
            bookingRepository.markBookingAsInProgress(booking.bookingId, isInstant, channelName)

            _navigateToCall.value = CallInfo(
                callId, 
                channelName, 
                currentAdvisorId, 
                booking.studentId, 
                advisorName, 
                booking.bookingId,
                booking.bookingCategory,
                booking.bookingType,
                if (booking.bookingCategory.equals("Scheduled", ignoreCase = true)) "Scheduled" else "Medium"
            )
        }
    }
    
    fun onCallNavigationHandled() {
        _navigateToCall.value = null
    }
}

class BookingSummaryViewModelFactory(
    private val bookingRepository: BookingRepository,
    private val userRepository: UserRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BookingSummaryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BookingSummaryViewModel(bookingRepository, userRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
