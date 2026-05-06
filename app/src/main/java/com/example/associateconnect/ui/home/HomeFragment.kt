package com.example.associateconnect.ui.home

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.associateconnect.ui.activity.AdvisorOnboardingActivity
import com.example.associateconnect.ui.activity.AdvisorVideoCallActivity
import com.example.associateconnect.ui.adapters.AdvisorBookingAdapter
import com.example.associateconnect.R
import com.example.associateconnect.data.model.AdvisorBookingDataClass
import com.example.associateconnect.data.model.AdvisorStatusDataClass
import com.example.associateconnect.data.repository.AdvisorRepository
import com.example.associateconnect.data.repository.BookingRepository
import com.example.associateconnect.databinding.FragmentHomeBinding
import com.example.associateconnect.utils.Resource
import com.google.firebase.auth.FirebaseAuth
import kotlin.collections.isNotEmpty

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var viewModel: HomeViewModel
    private lateinit var bookingAdapter: AdvisorBookingAdapter
    private var currentAdvisorId: String = ""

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        currentAdvisorId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        if (currentAdvisorId.isEmpty()) {
            Toast.makeText(requireContext(), "Please login again", Toast.LENGTH_SHORT).show()
            return
        }

        setupViewModel()
        setupRecyclerView()
        setupObservers()
        setupListeners()
        setupTabs()
    }

    private fun setupTabs() {
        // Default to All or Instant? User asked for All.
        updateTabUI("All")
        viewModel.setFilter("All")

        binding.tabAll.setOnClickListener {
            updateTabUI("All")
            viewModel.setFilter("All")
        }

        binding.tabInstant.setOnClickListener {
            updateTabUI("Instant")
            viewModel.setFilter("Instant")
        }

        binding.tabScheduled.setOnClickListener {
            updateTabUI("Scheduled")
            viewModel.setFilter("Scheduled")
        }
    }

    private fun updateTabUI(filter: String) {
        val context = requireContext()
        val unselectedColor = android.graphics.Color.DKGRAY
        val selectedColor = ContextCompat.getColor(context, R.color.black)
        val selectedBg = R.drawable.bg_tab_selected

        // Reset all
        binding.tabAll.setBackgroundResource(0)
        binding.tabAll.setTextColor(unselectedColor)
        
        binding.tabInstant.setBackgroundResource(0)
        binding.tabInstant.setTextColor(unselectedColor)
        
        binding.tabScheduled.setBackgroundResource(0)
        binding.tabScheduled.setTextColor(unselectedColor)

        // Set selected
        when (filter) {
            "All" -> {
                binding.tabAll.setBackgroundResource(selectedBg)
                binding.tabAll.setTextColor(selectedColor)
            }
            "Instant" -> {
                binding.tabInstant.setBackgroundResource(selectedBg)
                binding.tabInstant.setTextColor(selectedColor)
            }
            "Scheduled" -> {
                binding.tabScheduled.setBackgroundResource(selectedBg)
                binding.tabScheduled.setTextColor(selectedColor)
            }
        }
    }

    private fun setupViewModel() {
        val advisorRepo = AdvisorRepository()
        val bookingRepo = BookingRepository()
        val factory = HomeViewModelFactory(advisorRepo, bookingRepo)
        viewModel = ViewModelProvider(this, factory)[HomeViewModel::class.java]
        
        // Start monitoring
        viewModel.monitorStatus(currentAdvisorId)
        viewModel.monitorBookings(currentAdvisorId)
    }

    private fun setupRecyclerView() {
        bookingAdapter = AdvisorBookingAdapter(
            bookings = emptyList(),
            onItemClick = { booking ->
                // Navigate to Details Activity
                val intent = Intent(requireContext(), com.example.associateconnect.ui.activity.BookingSummaryActivity::class.java)
                intent.putExtra("BOOKING_DATA", booking)
                startActivity(intent)
            },
            onCallClick = { booking ->
                // "Start Video Call" button Logic from Card (if kept)
                val currentAdvisorId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
                val advisorName = FirebaseAuth.getInstance().currentUser?.displayName ?: "Advisor"
                viewModel.initiateCall(booking, currentAdvisorId, advisorName)
            },
            onAcceptClick = { booking ->
                viewModel.acceptBooking(booking)
            },
            onRejectClick = { booking ->
                viewModel.rejectBooking(booking)
            }
        )
        binding.recentBookingsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recentBookingsRecyclerView.adapter = bookingAdapter
    }

    private fun setupObservers() {
        viewModel.advisorProfile.observe(viewLifecycleOwner) { resource ->
            if (resource is Resource.Success) {
                resource.data?.let { data ->
                    binding.userName.text = data.basicInfo.name
                    if (data.basicInfo.profileImage.isNotEmpty()) {
                        com.bumptech.glide.Glide.with(requireContext())
                            .load(data.basicInfo.profileImage)
                            .placeholder(R.drawable.user)
                            .into(binding.profileImage)
                    }
                }
            }
        }

        viewModel.advisorStatus.observe(viewLifecycleOwner) { resource ->
            when (resource) {
                is Resource.Success -> {
                    resource.data?.let { status ->
                        updateStatusUI(status)
                        binding.switch2.setOnCheckedChangeListener(null)
                        binding.switch2.isChecked = status.isActive
                        binding.switch2.setOnCheckedChangeListener { _, isChecked ->
                             handleSwitchChange(isChecked)
                        }
                    }
                }
                is Resource.Error -> {
                    // Toast.makeText(requireContext(), resource.message, Toast.LENGTH_SHORT).show()
                }
                is Resource.Loading -> { }
            }
        }

        viewModel.bookings.observe(viewLifecycleOwner) { resource ->
            when (resource) {
                is Resource.Success -> {
                    val list = resource.data ?: emptyList()
                    bookingAdapter.updateBookings(list)
                    
// Always keep the section (tabs) visible
                    binding.bookingSection.visibility = View.VISIBLE
                    
                    if (list.isEmpty()) {
                        binding.emptyBookingState.visibility = View.VISIBLE
                        binding.recentBookingsRecyclerView.visibility = View.GONE
                    } else {
                        binding.emptyBookingState.visibility = View.GONE
                        binding.recentBookingsRecyclerView.visibility = View.VISIBLE
                    }
                }
                is Resource.Error -> {
                    Toast.makeText(requireContext(), "Error loading bookings", Toast.LENGTH_SHORT).show()
                }
                is Resource.Loading -> { }
            }
        }

        viewModel.bookingStats.observe(viewLifecycleOwner) { (total, pending) ->
            binding.numberOfClint.text = total.toString()
            binding.textView8.text = "Pending: $pending"
        }
        
        viewModel.navigateToCall.observe(viewLifecycleOwner) { callInfo ->
            callInfo?.let { info ->
                val targetClass = when {
                    info.callType.equals("AUDIO", ignoreCase = true) -> com.example.associateconnect.ui.activity.AdvisorAudioCallActivity::class.java
                    info.callType.equals("VIDEO", ignoreCase = true) -> com.example.associateconnect.ui.activity.AdvisorVideoCallActivity::class.java
                    else -> com.example.associateconnect.ChatActivity::class.java
                }

                val intent = Intent(requireContext(), targetClass).apply {
                    putExtra("CALL_ID", info.id)
                    putExtra("CHANNEL_NAME", info.channelName)
                    putExtra("BOOKING_REQUEST_ID", info.bookingId)
                    putExtra("userId", info.callerId)
                    putExtra("receiverId", info.receiverId)
                    putExtra("advisorName", info.advisorName)
                    putExtra("BOOKING_CATEGORY", info.bookingCategory)
                    putExtra("CALL_TYPE", info.callType)
                    putExtra("urgencyLevel", info.urgencyLevel) // Pass urgency level
                }
                startActivity(intent)
                viewModel.onCallNavigationHandled()
            }
        }
        
        viewModel.callLoading.observe(viewLifecycleOwner) { isLoading ->
            if (isLoading) {
                com.example.associateconnect.DialogUtils.showLoadingDialog(requireContext(), "Calling... Waiting for user to accept.")
            } else {
                com.example.associateconnect.DialogUtils.hideLoadingDialog()
            }
        }
    }

    private fun setupListeners() {
        binding.profileImage.setOnClickListener {
             startActivity(Intent(requireContext(), AdvisorOnboardingActivity::class.java))
        }
        
        binding.notificationIcon.setOnClickListener {
             startActivity(Intent(requireContext(), com.example.associateconnect.ui.activity.NotificationActivity::class.java))
        }
        
        binding.switch2.setOnCheckedChangeListener { _, isChecked ->
            handleSwitchChange(isChecked)
        }
    }

    private fun handleSwitchChange(isChecked: Boolean) {
        if (isChecked) {
            showStatusOptionsDialog()
        } else {
            viewModel.goOffline(currentAdvisorId)
        }
    }

    private fun showStatusOptionsDialog() {
        val statusOptions = arrayOf("Online - Available", "Online - Busy", "Online - Away")
        AlertDialog.Builder(requireContext())
            .setTitle("Select Your Status")
            .setItems(statusOptions) { _, which ->
                when (which) {
                    0 -> viewModel.goOnline(currentAdvisorId, "online", "Available for bookings")
                    1 -> viewModel.goOnline(currentAdvisorId, "busy", "Currently busy")
                    2 -> viewModel.goOnline(currentAdvisorId, "away", "Away but available")
                }
            }
            .setNegativeButton("Cancel") { _, _ ->
                binding.switch2.isChecked = false
            }
            .setOnCancelListener {
                 binding.switch2.isChecked = false
            }
            .show()
    }

    private fun updateStatusUI(status: AdvisorStatusDataClass) {
        if (status.isActive) {
            binding.goliveTxt.text = "You are ${status.status}!"
            val colorRes = when (status.status) {
                "busy" -> R.color.orange
                "away" -> R.color.blue
                else -> R.color.green
            }
            binding.goliveTxt.setTextColor(ContextCompat.getColor(requireContext(), colorRes))
            binding.textView7.text = "Users can see you and book appointments"
        } else {
            binding.goliveTxt.text = "Go live!"
            binding.goliveTxt.setTextColor(ContextCompat.getColor(requireContext(), R.color.green))
            binding.textView7.text = "So user can see you"
        }
    }

    private fun initiateVideoCallToStudent(booking: AdvisorBookingDataClass) {
        AlertDialog.Builder(requireContext())
            .setTitle("Start Video Call")
            .setMessage("Do you want to start a video call with ${booking.studentName}?")
            .setPositiveButton("Start Call") { dialog, _ ->
                val advisorName = FirebaseAuth.getInstance().currentUser?.displayName ?: "Advisor"
                viewModel.initiateCall(booking, currentAdvisorId, advisorName)
                Toast.makeText(requireContext(), "Starting Call...", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showBookingDetails(booking: AdvisorBookingDataClass) {
         AlertDialog.Builder(requireContext())
            .setTitle("Booking Details")
            .setMessage(
                """
                Student: ${booking.studentName}
                Purpose: ${booking.purpose}
                Language: ${booking.preferredLanguage}
                Status: ${booking.bookingStatus}
                Time: ${booking.getFormattedBookingTime()}
                ${if (booking.additionalNotes.isNotEmpty()) "Notes: ${booking.additionalNotes}" else ""}
                """.trimIndent()
            )
            .setPositiveButton("OK", null)
            .show()
    }
}
