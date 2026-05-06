package com.example.associateconnect.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.associateconnect.data.model.AdvisorBookingDataClass
import com.example.associateconnect.data.model.AdvisorStatusDataClass
import com.example.associateconnect.data.repository.AdvisorRepository
import com.example.associateconnect.data.repository.BookingRepository
import com.example.associateconnect.utils.Resource
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.Serializable

data class CallInfo(
    val id: String,
    val channelName: String,
    val callerId: String,
    val receiverId: String,
    val advisorName: String,
    val bookingId: String,
    val bookingCategory: String,
    val callType: String,
    val urgencyLevel: String
) : Serializable

class HomeViewModel(
    private val advisorRepository: AdvisorRepository,
    private val bookingRepository: BookingRepository
) : ViewModel() {

    private val _advisorStatus = MutableLiveData<Resource<AdvisorStatusDataClass>>()
    val advisorStatus: LiveData<Resource<AdvisorStatusDataClass>> = _advisorStatus

    private val _advisorProfile = MutableLiveData<Resource<com.example.associateconnect.data.model.AdvisorDataClass>>()
    val advisorProfile: LiveData<Resource<com.example.associateconnect.data.model.AdvisorDataClass>> = _advisorProfile

    private val _bookings = MutableLiveData<Resource<List<AdvisorBookingDataClass>>>()
    val bookings: LiveData<Resource<List<AdvisorBookingDataClass>>> = _bookings

    private val _bookingStats = MutableLiveData<Pair<Int, Int>>() // Total, Pending
    val bookingStats: LiveData<Pair<Int, Int>> = _bookingStats
    
    private val _navigateToCall = MutableLiveData<CallInfo?>()
    val navigateToCall: LiveData<CallInfo?> = _navigateToCall
    
    private val _callLoading = MutableLiveData<Boolean>()
    val callLoading: LiveData<Boolean> = _callLoading

    private var currentAdvisorAvatar: String = ""

    fun monitorStatus(advisorId: String) {
        viewModelScope.launch {
            _advisorStatus.value = Resource.Loading()
            // Fetch Avatar and Profile
             launch {
                advisorRepository.getAdvisor(advisorId).collectLatest { resource ->
                    if (resource is Resource.Success && resource.data != null) {
                        currentAdvisorAvatar = resource.data.basicInfo.profileImage ?: ""
                        _advisorProfile.value = resource // Expose full profile
                    } else if (resource is Resource.Error) {
                         _advisorProfile.value = resource
                    }
                }
            }
            
            advisorRepository.getAdvisorStatusFlow(advisorId).collectLatest { status ->
                if (status != null) {
                    _advisorStatus.value = Resource.Success(status)
                } else {
                    _advisorStatus.value = Resource.Error("Status not found")
                }
            }
        }
    }

    private var allBookings: List<AdvisorBookingDataClass> = emptyList()
    private var currentFilter: String = "All"

    fun setFilter(category: String) {
        currentFilter = category
        applyFilter()
    }

    private fun applyFilter() {
        val filtered = if (currentFilter == "All") {
            allBookings
        } else {
            allBookings.filter { it.bookingCategory == currentFilter }
        }
        _bookings.value = Resource.Success(filtered)
        updateStats(allBookings) // Calculate stats on ALL bookings, not just filtered ones
    }

    fun monitorBookings(advisorId: String) {
        viewModelScope.launch {
            _bookings.value = Resource.Loading()
            try {
                bookingRepository.getBookingsFlow(advisorId).collectLatest { bookingList ->
                    android.util.Log.d("HomeViewModel", "Received ${bookingList.size} bookings from repository")
                    allBookings = bookingList
                    applyFilter()
                }
            } catch (e: Exception) {
                android.util.Log.e("HomeViewModel", "Error monitoring bookings", e)
                _bookings.value = Resource.Error(e.message ?: "Unknown error")
            }
        }
    }

    private fun updateStats(bookings: List<AdvisorBookingDataClass>) {
        val total = bookings.size
        val pending = bookings.count { it.bookingStatus == "pending" }
        _bookingStats.value = Pair(total, pending)
    }

    fun goOnline(advisorId: String, status: String, message: String) {
        viewModelScope.launch {
            try {
                // First get current or create default
                var currentStatus = advisorRepository.getAdvisorStatus(advisorId)
                if (currentStatus == null) {
                    currentStatus = AdvisorStatusDataClass.createDefault(advisorId)
                }
                
                currentStatus.startSession(status, message)
                advisorRepository.saveStatus(advisorId, currentStatus)
                advisorRepository.updateMainAdvisorStatus(advisorId, true, status)
            } catch (e: Exception) {
                _advisorStatus.value = Resource.Error(e.message)
            }
        }
    }

    fun goOffline(advisorId: String) {
        viewModelScope.launch {
            try {
                val currentStatus = advisorRepository.getAdvisorStatus(advisorId)
                currentStatus?.let {
                    it.endSession()
                    advisorRepository.saveStatus(advisorId, it)
                    advisorRepository.updateMainAdvisorStatus(advisorId, false, "offline")
                }
            } catch (e: Exception) {
               _advisorStatus.value = Resource.Error(e.message)
            }
        }
    }

    fun initiateCall(booking: AdvisorBookingDataClass, currentAdvisorId: String, advisorName: String) {
        viewModelScope.launch {
            val callId = booking.bookingId
            val channelName = "call_$callId"
            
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
                "notificationType" to "video_call",
                "priority" to "high",
                "callType" to booking.bookingType,
                "urgencyLevel" to if (booking.bookingCategory.equals("Scheduled", ignoreCase = true)) "Scheduled" else "Medium",
                "bookingId" to booking.bookingId,
                "participants" to java.util.Arrays.asList(currentAdvisorId, booking.studentId)
            )
            
            android.util.Log.d("HomeViewModel", "Initiating Call: Category=${booking.bookingCategory}, Urgency=${callData["urgencyLevel"]}")
            
            
            bookingRepository.initiateCall(callId, callData, booking.bookingType)
            val isInstant = booking.bookingCategory == "Instant"
            bookingRepository.markBookingAsInProgress(booking.bookingId, isInstant, channelName)
            
            // Show Loading
            _callLoading.postValue(true)
            
            // Listen for Acceptance (User Joined)
            val collectionName = when (booking.bookingType.lowercase()) {
                "video", "video_call" -> "videoCalls"
                "audio", "audio_call" -> "audioCalls"
                "chat", "message" -> "chats"
                else -> "videoCalls"
            }
            
            val docRef = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection(collectionName).document(callId)
                
            var listener: com.google.firebase.firestore.ListenerRegistration? = null
            
            listener = docRef.addSnapshotListener { snapshot, e ->
                if (e != null) {
                    _callLoading.postValue(false)
                    listener?.remove()
                    return@addSnapshotListener
                }
                
                if (snapshot != null && snapshot.exists()) {
                    val userJoined = snapshot.getBoolean("userJoined") == true
                    val status = snapshot.getString("status")
                    
                    android.util.Log.d("HomeViewModel", "Call Status Update: ID=$callId, Status=$status, UserJoined=$userJoined")

                    if (userJoined || status == "accepted" || status == "ongoing" || status == "connected") {
                        // User Accepted!
                        listener?.remove()
                        _callLoading.postValue(false)
                        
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
                    } else if (status == "rejected" || status == "ended" || status == "cancelled") {
                        // User Rejected
                        listener?.remove()
                        _callLoading.postValue(false)
                        // Optional: Show error via another LiveData
                    }
                }
            }
            
            // Optional: Backup Timeout (e.g., 60 seconds)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (_callLoading.value == true) {
                    listener?.remove()
                    _callLoading.postValue(false)
                    // _errorMessage.value = "Call request timed out"
                }
            }, 60000)
        }
    }
    
    fun onCallNavigationHandled() {
        _navigateToCall.value = null
    }

    fun acceptBooking(booking: AdvisorBookingDataClass) {
        viewModelScope.launch {
            val isInstant = booking.bookingCategory == "Instant"
            bookingRepository.updateBookingStatus(booking.bookingId, "accepted", isInstant)
        }
    }

    fun rejectBooking(booking: AdvisorBookingDataClass) {
         viewModelScope.launch {
            val isInstant = booking.bookingCategory == "Instant"
            bookingRepository.updateBookingStatus(booking.bookingId, "rejected", isInstant)
        }
    }
}

class HomeViewModelFactory(
    private val advisorRepository: AdvisorRepository,
    private val bookingRepository: BookingRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return HomeViewModel(advisorRepository, bookingRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
