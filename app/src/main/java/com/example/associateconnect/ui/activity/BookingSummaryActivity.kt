package com.example.associateconnect.ui.activity

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.bumptech.glide.Glide
import com.example.associateconnect.DialogUtils
import com.example.associateconnect.R
import com.example.associateconnect.data.model.AdvisorBookingDataClass
import com.example.associateconnect.data.repository.BookingRepository
import com.example.associateconnect.databinding.ActivityBookingSummaryBinding
import com.example.associateconnect.utils.Resource
import com.google.firebase.auth.FirebaseAuth

import com.example.associateconnect.data.repository.UserRepository

class BookingSummaryActivity : AppCompatActivity() {

    private val binding by lazy {
        ActivityBookingSummaryBinding.inflate(layoutInflater)
    }

    private lateinit var viewModel: BookingSummaryViewModel
    private lateinit var booking: AdvisorBookingDataClass

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        // Initialize ViewModel
        val bookingRepository = BookingRepository()
        val userRepository = UserRepository()
        val factory = BookingSummaryViewModelFactory(bookingRepository, userRepository)
        viewModel = ViewModelProvider(this, factory)[BookingSummaryViewModel::class.java]

        // Get Data
        @Suppress("DEPRECATION")
        booking = intent.getParcelableExtra("BOOKING_DATA") ?: return run {
            Toast.makeText(this, "Error loading booking details", Toast.LENGTH_SHORT).show()
            finish()
        }

        setupUI()
        setupObservers()
        setupClicks()
        
        // Fetch fresh user details
        viewModel.fetchUserDetails(booking.studentId)
    }

    private fun setupUI() {
        binding.apply {
            // Initial binding from Booking Data
            tvStudentName.text = booking.studentName.ifEmpty { "Student" }
            tvStudentEmail.text = "Loading..." 
            // tvStudentGender // will be set when user data loads

            tvBookingId.text = booking.bookingId.toString()

            if (booking.studentProfileImage.isNotEmpty()) {
                Glide.with(this@BookingSummaryActivity)
                    .load(booking.studentProfileImage)
                    .placeholder(R.drawable.user)
                    .into(ivUserProfile)
            }

            // Booking Info
            tvDate.text = booking.getFormattedDate()
            tvTime.text = booking.getFormattedBookingTime()
            tvBookingType.text = booking.bookingType


            // Details
            // Handle Category Specific UI
            if (booking.bookingCategory.equals("Scheduled", ignoreCase = true)) {
                layoutInstantBooking.visibility = View.GONE
                layoutScheduleBooking.visibility = View.VISIBLE
                
                // Populate Scheduled Data
                tvBookingMode.text = if (booking.bookingType == "VIDEO") "Video Call" else "Audio Call"
                meetingDate.text = booking.bookingDate
                meetingSlot.text = booking.bookingSlot
                meetingAgenda.text = booking.additionalNotes.toString()
            } else {
                layoutInstantBooking.visibility = View.VISIBLE
                layoutScheduleBooking.visibility = View.GONE
                
                // Populate Instant Data
                tvProblem.text = booking.purpose.ifEmpty { "No details provided" }
                tvNotes.text = booking.additionalNotes.ifEmpty { "None" }
            }



            updateActionButtons()
        }
        startTimer()
    }
    
    private var timerHandler: android.os.Handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var timerRunnable: Runnable = object : Runnable {
        override fun run() {
            updateRemainingTime()
            timerHandler.postDelayed(this, 1000)
        }
    }

    private fun startTimer() {
        timerHandler.post(timerRunnable)
    }

    private fun updateRemainingTime() {
         binding.apply {
             if (booking.bookingStatus == "pending") {
                 val deadline = booking.getAdvisorResponseDeadlineAsLong()
                 val remaining = deadline - System.currentTimeMillis()
                 
                 if (remaining <= 0) {
                     // Timer Expired
                     if (layoutPendingActions.visibility == View.VISIBLE) {
                        updateActionButtons() // This will refresh UI to show 'Expired'
                     }
                      tvRemainingTime.text = "Request Expired"
                      tvRemainingTime.setTextColor(ContextCompat.getColor(this@BookingSummaryActivity, R.color.red))
                 } else {
                     val minutes = (remaining / (60 * 1000)).toInt()
                     val seconds = ((remaining % (60 * 1000)) / 1000).toInt()
                     tvRemainingTime.text = String.format("Respond in: %02d:%02d", minutes, seconds)
                     tvRemainingTime.setTextColor(ContextCompat.getColor(this@BookingSummaryActivity, R.color.red))
                 }
             } else if (booking.bookingStatus == "accepted" || booking.bookingStatus == "confirmed") {
                 val startTime = booking.getBookingTimestampAsLong()
                 val timeDiff = startTime - System.currentTimeMillis()

                 if (timeDiff > 0) {
                     // Future
                     val minutes = (timeDiff / (1000 * 60)) % 60
                     val hours = (timeDiff / (1000 * 60 * 60))
                     val days = (timeDiff / (1000 * 60 * 60 * 24))

                     if (days > 0) {
                          tvRemainingTime.text = "Starts in: $days days ${hours}h"
                     } else if (hours > 0) {
                          tvRemainingTime.text = "Starts in: ${hours}h ${minutes}m ${ (timeDiff / 1000) % 60 }s"
                     } else {
                          tvRemainingTime.text = String.format("Starts in: %02d:%02d", minutes, (timeDiff / 1000) % 60)
                     }
                      tvRemainingTime.setTextColor(ContextCompat.getColor(this@BookingSummaryActivity, R.color.black))

                 } else {
                     // Past/Now - Hide timer/text as per user request
                     tvRemainingTime.visibility = View.GONE
                 }
             }
         }
    }

    private fun updateActionButtons() {
        binding.apply {
             when (booking.bookingStatus) {
                "pending" -> {
                    if (booking.isResponseExpired()) {
                        layoutPendingActions.visibility = View.GONE
                        btnStartCall.visibility = View.GONE
                        tvStatusOnly.visibility = View.VISIBLE
                        tvStatusOnly.text = "Expired"
                        tvStatusOnly.setTextColor(ContextCompat.getColor(this@BookingSummaryActivity, R.color.gray))
                        tvRemainingTime.visibility = View.VISIBLE
                    } else {
                        layoutPendingActions.visibility = View.VISIBLE
                        btnStartCall.visibility = View.GONE
                        tvStatusOnly.visibility = View.GONE
                        tvRemainingTime.visibility = View.VISIBLE
                    }
                }
                "accepted", "confirmed" -> {
                    layoutPendingActions.visibility = View.GONE
                    tvStatusOnly.visibility = View.GONE
                    btnStartCall.visibility = View.VISIBLE
                    btnStartCall.text = when(booking.bookingType.uppercase()) {
                         "VIDEO" -> "Start Video Call"
                         "AUDIO" -> "Start Audio Call"
                         "CHAT" -> "Start Chat"
                         else -> "Start Call"
                    }
                    tvRemainingTime.visibility = View.VISIBLE
                }
                "rejected" -> {
                    layoutPendingActions.visibility = View.GONE
                    btnStartCall.visibility = View.GONE
                    tvStatusOnly.visibility = View.VISIBLE
                    tvStatusOnly.text = "Rejected"
                    tvStatusOnly.setTextColor(ContextCompat.getColor(this@BookingSummaryActivity, R.color.red))
                    tvRemainingTime.visibility = View.GONE
                }
                 "cancelled" -> {
                     layoutPendingActions.visibility = View.GONE
                     btnStartCall.visibility = View.GONE
                     tvStatusOnly.visibility = View.VISIBLE
                     tvStatusOnly.text = "Cancelled"
                     tvStatusOnly.setTextColor(ContextCompat.getColor(this@BookingSummaryActivity, R.color.red))
                     tvRemainingTime.visibility = View.GONE
                 }
                "completed", "ended" -> {
                    layoutPendingActions.visibility = View.GONE
                     btnStartCall.visibility = View.GONE
                    tvStatusOnly.visibility = View.VISIBLE
                    tvStatusOnly.text = "Completed"
                    tvStatusOnly.setTextColor(ContextCompat.getColor(this@BookingSummaryActivity, R.color.green))
                    tvRemainingTime.visibility = View.GONE
                }
                else -> {
                     layoutPendingActions.visibility = View.GONE
                     btnStartCall.visibility = View.GONE
                     tvStatusOnly.visibility = View.VISIBLE
                     tvStatusOnly.text = booking.bookingStatus
                     tvRemainingTime.visibility = View.GONE
                }
            }
        }
    }

    private fun setupObservers() {
        viewModel.userData.observe(this) { resource ->
            if (resource is Resource.Success) {
                val user = resource.data
                if (user != null) {
                    binding.tvStudentEmail.text = user.email.ifEmpty { "Email not available" }
                    binding.tvStudentGender.text = "Gender: ${user.gender.ifEmpty { "Not specified" }}"
                    
                    // If image was missing in booking data, update it here
                    if (binding.ivUserProfile.drawable == null || booking.studentProfileImage.isEmpty()) {
                         if (!user.profilePhotoUrl.isNullOrEmpty()) {
                            Glide.with(this@BookingSummaryActivity)
                                .load(user.profilePhotoUrl)
                                .placeholder(R.drawable.user)
                                .into(binding.ivUserProfile)
                        }
                    }
                }
            } else if (resource is Resource.Error) {
                binding.tvStudentEmail.text = "Email unavailable"
                binding.tvStudentGender.text = "Gender: Unknown"
            }
        }

        viewModel.operationStatus.observe(this) { resource ->
            when (resource) {
                is Resource.Loading -> DialogUtils.showLoadingDialog(this, "Please wait...")
                is Resource.Success -> {
                    DialogUtils.hideLoadingDialog()
                    Toast.makeText(this, resource.data, Toast.LENGTH_SHORT).show()
                    
                    // Update local object status to reflect in UI immediately
                    if (resource.data == "Booking Accepted") {
                        booking.bookingStatus = "accepted"
                        updateActionButtons() // Refresh UI state
                    } else if (resource.data == "Booking Rejected") {
                         booking.bookingStatus = "rejected"
                         updateActionButtons() // Refresh UI state
                    }
                }
                is Resource.Error -> {
                    DialogUtils.hideLoadingDialog()
                    Toast.makeText(this, resource.message ?: "An error occurred", Toast.LENGTH_SHORT).show()
                }
            }
        }

        viewModel.navigateToCall.observe(this) { callInfo ->
            if (callInfo != null) {
                val targetActivity = when {
                    booking.bookingType.equals("AUDIO", ignoreCase = true) -> AdvisorAudioCallActivity::class.java
                    booking.bookingType.equals("CHAT", ignoreCase = true) -> com.example.associateconnect.ChatActivity::class.java
                    else -> AdvisorVideoCallActivity::class.java
                }

                val intent = Intent(this, targetActivity).apply {
                    putExtra("CALL_ID", callInfo.id)
                    putExtra("CHANNEL_NAME", callInfo.channelName)
                    putExtra("ADVISOR_NAME", callInfo.advisorName)
                    putExtra("CALLER_ID", callInfo.callerId)
                    putExtra("RECEIVER_ID", callInfo.receiverId)
                    putExtra("BOOKING_REQUEST_ID", callInfo.bookingId)
                    putExtra("CALL_TYPE", booking.bookingType) // "AUDIO" or "VIDEO"
                    putExtra("USER_PROFILE_IMAGE", booking.studentProfileImage)
                    putExtra("BOOKING_CATEGORY", callInfo.bookingCategory)
                }
                startActivity(intent)
                viewModel.onCallNavigationHandled()
            }
        
            viewModel.callLoading.observe(this) { isLoading ->
                if (isLoading) {
                    com.example.associateconnect.DialogUtils.showLoadingDialog(this, "Calling... Waiting for user to accept.")
                } else {
                    com.example.associateconnect.DialogUtils.hideLoadingDialog()
                }
            }
        }
    }

    private fun setupClicks() {
        val toolbarBinding = com.example.associateconnect.databinding.LayoutToolbarBinding.bind(binding.toolbar.root)
        toolbarBinding.btnBack.setOnClickListener { finish() }

        binding.btnAccept.setOnClickListener {
            viewModel.acceptBooking(booking)
        }

        binding.btnReject.setOnClickListener {
            viewModel.rejectBooking(booking)
        }
        
        binding.btnAddCalendar.setOnClickListener {
             val times = parseBookingStartEndTime()
             if (times != null) {
                 val (start, end) = times
                 val intent = Intent(Intent.ACTION_INSERT).apply {
                     data = android.provider.CalendarContract.Events.CONTENT_URI
                     putExtra(android.provider.CalendarContract.Events.TITLE, "Session with ${booking.studentName}")
                     putExtra(android.provider.CalendarContract.Events.DESCRIPTION, "Purpose: ${booking.purpose}\nNotes: ${booking.additionalNotes}")
                     putExtra(android.provider.CalendarContract.Events.EVENT_LOCATION, "Associate Connect App")
                     putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                     putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, end)
                 }
                 try {
                     startActivity(intent)
                 } catch (e: Exception) {
                     Toast.makeText(this, "Calendar app not found", Toast.LENGTH_SHORT).show()
                 }
             } else {
                 Toast.makeText(this, "Could not parse date/time", Toast.LENGTH_SHORT).show()
             }
        }

        binding.btnStartCall.setOnClickListener {
             val currentAdvisorId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
             
             // Restriction Check for Scheduled Bookings
             if (booking.bookingCategory.equals("Scheduled", ignoreCase = true)) {
                 val times = parseBookingStartEndTime()
                 if (times != null) {
                     val (start, end) = times
                     val now = System.currentTimeMillis()
                     val tenMinutesBefore = start - (10 * 60 * 1000)
                     
                     if (now < tenMinutesBefore) {
                         Toast.makeText(this, "You can start the call 10 minutes before the scheduled time.", Toast.LENGTH_LONG).show()
                         return@setOnClickListener
                     }
                      // Optional: Restrict late joining? Usually not strict, but user asked for "when slot time is there".
                      // If call is over (now > end), technically they shouldn't start, but maybe allow for wrap up.
                      // Let's stick to start restriction for now.
                 }
             }
             
             viewModel.initiateCall(booking, currentAdvisorId, booking.advisorName)
        }
    }

    private fun parseBookingStartEndTime(): Pair<Long, Long>? {
        return try {
            // Raw bookingDate is "dd/MM/yyyy" (e.g., 31/01/2026) based on screenshot
            // Slot is "hh:mm a - hh:mm a" (e.g., 02:24 pm)
            val dateStr = booking.bookingDate
            val slotStr = booking.bookingSlot.uppercase(java.util.Locale.getDefault()) // Normalize am/pm to AM/PM
            
            if (dateStr.isEmpty() || slotStr.isEmpty()) return null
            
            val times = slotStr.split("-")
            if (times.size != 2) return null
            
            val startTimeStr = times[0].trim()
            val endTimeStr = times[1].trim()
            
            // Try dd/MM/yyyy first (most likely based on screenshot)
            var dateFormat = java.text.SimpleDateFormat("dd/MM/yyyy hh:mm a", java.util.Locale.getDefault())
            
            var startFullStr = "$dateStr $startTimeStr"
            var endFullStr = "$dateStr $endTimeStr"
            
            var startDate = try { dateFormat.parse(startFullStr) } catch (e: Exception) { null }
            var endDate = try { dateFormat.parse(endFullStr) } catch (e: Exception) { null }
            
            // Fallback to dd MMM yyyy if first attempt fails
            if (startDate == null || endDate == null) {
                 dateFormat = java.text.SimpleDateFormat("dd MMM yyyy hh:mm a", java.util.Locale.getDefault())
                 startDate = try { dateFormat.parse(startFullStr) } catch (e: Exception) { null }
                 endDate = try { dateFormat.parse(endFullStr) } catch (e: Exception) { null }
            }

            if (startDate != null && endDate != null) {
                Pair(startDate.time, endDate.time)
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        timerHandler.removeCallbacks(timerRunnable)
    }
}
