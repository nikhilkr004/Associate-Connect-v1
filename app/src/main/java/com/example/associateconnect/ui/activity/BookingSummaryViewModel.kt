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

    fun initiateCall(booking: AdvisorBookingDataClass, currentAdvisorId: String, advisorName: String) {
        viewModelScope.launch {
            val callId = java.util.UUID.randomUUID().toString()
            val channelName = "call_$callId"

            val callType = booking.bookingType ?: "VIDEO" // Default to VIDEO
            
            val callData = mapOf(
                "id" to callId,
                "callerId" to currentAdvisorId,
                "receiverId" to booking.studentId,
                "advisorName" to advisorName,
                "channelName" to channelName,
                "status" to "initiated",
                "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "type" to "call_offer",
                "notificationType" to if (callType.equals("AUDIO", ignoreCase = true)) "audio_call" else "video_call",
                "priority" to "high",
                "callType" to callType
            )

            bookingRepository.initiateCall(callId, callData)
            val isInstant = booking.bookingCategory == "Instant"
            bookingRepository.markBookingAsInProgress(booking.bookingId, isInstant)

            _navigateToCall.value = CallInfo(callId, channelName, currentAdvisorId, booking.studentId, advisorName, booking.bookingId, booking.bookingCategory)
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
