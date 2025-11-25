package com.example.associateconnect.Fragments


import android.content.Intent
import com.example.associateconnect.R
import android.content.SharedPreferences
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
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.associateconnect.Activitys.AdvisorOnboardingActivity
import com.example.associateconnect.Activitys.AdvisorVideoCallActivity
import com.example.associateconnect.Adapters.AdvisorBookingAdapter
import com.example.associateconnect.DataClass.AdvisorBookingDataClass
import com.example.associateconnect.DataClass.AdvisorStatusDataClass
import com.example.associateconnect.Notification.AdvisorAlertManager
import com.example.associateconnect.PreferencesHelper.AdvisorBookingManager
import com.example.associateconnect.databinding.FragmentHomeBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var notificationListener: AdvisorAlertManager
    private lateinit var db: FirebaseFirestore
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var bookingManager: AdvisorBookingManager
    private lateinit var bookingAdapter: AdvisorBookingAdapter

    private var currentAdvisorId: String = ""
    private var currentStatus: AdvisorStatusDataClass? = null
    private var statusListener: ListenerRegistration? = null
    private var bookingListener: ListenerRegistration? = null
    private var callResponseListener: ListenerRegistration? = null

    private val bookingsList = mutableListOf<AdvisorBookingDataClass>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return try {
            _binding = FragmentHomeBinding.inflate(inflater, container, false)
            binding.root
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error in onCreateView: ${e.message}")
            // Fallback view
            View(requireContext()).apply {
                setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        try {
            setupFirebase()
            setupBookingRecyclerView()
            setupClickListeners()
            loadCurrentStatus()
            setupRealTimeBookingListener()


            // Start notification listener
            notificationListener = AdvisorAlertManager(requireContext())
            notificationListener.startAlertMonitoring()

            handleNotificationIntent()



        } catch (e: Exception) {
            Log.e("HomeFragment", "Error in onViewCreated: ${e.message}")
            showToast("Error initializing app")
        }
    }

    private fun handleNotificationIntent() {
        activity?.intent?.extras?.let { extras ->  // ✅ activity?.intent use karein
            if (extras.containsKey("notification_type")) {
                val bookingId = extras.getString("booking_id")
                val userName = extras.getString("user_name")

                // Open booking details
                bookingId?.let {
                    showBookingNotificationDialog(it, userName)
                }
            }
        }
    }
    private fun showBookingNotificationDialog(bookingId: String, userName: String? = null) {
        try {
            android.app.AlertDialog.Builder(requireContext())
                .setTitle("📞 New Booking Request")
                .setMessage("${userName ?: "A user"} wants to book an instant session!\n\nBooking ID: $bookingId")
                .setPositiveButton("View Details") { dialog, which ->
                    // Handle view details
                    Log.d("MainActivity", "Opening booking: $bookingId")
                }
                .setNegativeButton("Dismiss", null)
                .show()
        } catch (e: Exception) {
            Log.e("MainActivity", "Error: ${e.message}")
        }
    }

    private fun setupFirebase() {
        try {
            db = FirebaseFirestore.getInstance()
            sharedPreferences = requireContext().getSharedPreferences("advisor_prefs", android.content.Context.MODE_PRIVATE)
            currentAdvisorId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
            bookingManager = AdvisorBookingManager(requireContext())

            if (currentAdvisorId.isEmpty()) {
                Log.w("HomeFragment", "No current user found")
                showToast("Please login again")
                // You might want to redirect to login here
            }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error setting up Firebase: ${e.message}")
            throw e
        }
    }

    private fun setupBookingRecyclerView() {
        try {
            bookingAdapter = AdvisorBookingAdapter(
                bookings = bookingsList,
                onItemClick = { booking ->
                    showBookingDetails(booking)
                },
                onCallClick = { booking ->
                    initiateVideoCallToStudent(booking)
                }
            )

            binding.recentBookingsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
            binding.recentBookingsRecyclerView.adapter = bookingAdapter

            binding.bookingSection.visibility = View.GONE
            binding.emptyBookingState.visibility = View.GONE
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error setting up recycler view: ${e.message}")
        }
    }

    private fun setupClickListeners() {
        try {
            binding.switch2.setOnCheckedChangeListener { _: CompoundButton?, isChecked: Boolean ->
                try {
                    if (isChecked) {
                        showStatusOptionsDialog()
                    } else {
                        goOffline()
                    }
                } catch (e: Exception) {
                    Log.e("HomeFragment", "Error in switch listener: ${e.message}")
                    binding.switch2.isChecked = !isChecked // Revert on error
                }
            }

            binding.profileImage.setOnClickListener {
                try {
                    startActivity(Intent(requireContext(), AdvisorOnboardingActivity::class.java))
                } catch (e: Exception) {
                    Log.e("HomeFragment", "Error starting activity: ${e.message}")
                    showToast("Cannot open profile")
                }
            }

            binding.wallet.setOnClickListener {
                // Handle notification click
            }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error setting up click listeners: ${e.message}")
        }
    }

    // 🔥 VIDEO CALL FEATURE IMPLEMENTATION

    private fun initiateVideoCallToStudent(booking: AdvisorBookingDataClass) {
        try {
            AlertDialog.Builder(requireContext())
                .setTitle("Start Video Call")
                .setMessage("Do you want to start a video call with ${booking.studentName}?")
                .setPositiveButton("Start Call") { dialog, _ ->
                    try {
                        startVideoCallWithStudent(booking)
                        dialog.dismiss()
                    } catch (e: Exception) {
                        Log.e("HomeFragment", "Error in start call: ${e.message}")
                        showToast("Failed to start call")
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error showing call dialog: ${e.message}")
            showToast("Cannot start call")
        }
    }

    private fun startVideoCallWithStudent(booking: AdvisorBookingDataClass) {
        try {
            val currentAdvisor = FirebaseAuth.getInstance().currentUser
            if (currentAdvisor == null) {
                showToast("Please login first")
                return
            }

            val callId = db.collection("videoCalls").document().id
            val channelName = "ASSOCIATE_${System.currentTimeMillis()}"

            val videoCallData = hashMapOf(
                "id" to callId,
                "advisorId" to currentAdvisor.uid,
                "userId" to booking.studentId,
                "userName" to booking.studentName,
                "channelName" to channelName,
                "status" to "initiated",
                "callStartTime" to FieldValue.serverTimestamp(),
                "createdBy" to "advisor",
                "bookingId" to booking.bookingId,
                "callType" to "video"
            )

            db.collection("videoCalls")
                .document(callId)
                .set(videoCallData)
                .addOnSuccessListener {
                    try {
                        bookingManager.markBookingAsInProgress(booking.bookingId) { success ->
                            if (success) {
                                updateLocalBookingStatus(booking.bookingId, "in_progress")

                                val intent = Intent(requireContext(), AdvisorVideoCallActivity::class.java).apply {
                                    putExtra("CALL_ID", callId)
                                    putExtra("CHANNEL_NAME", channelName)
                                    putExtra("USER_ID", booking.studentId)
                                    putExtra("USER_NAME", booking.studentName)
                                    putExtra("BOOKING_ID", booking.bookingId)
                                }
                                startActivity(intent)

                                sendCallNotificationToUser(booking.studentId, callId, currentAdvisor.displayName ?: "Advisor")
                                showToast("Calling ${booking.studentName}...")
                            } else {
                                showToast("Failed to update booking status")
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("HomeFragment", "Error in call success: ${e.message}")
                    }
                }
                .addOnFailureListener { e ->
                    Log.e("VideoCall", "Error starting video call", e)
                    showToast("Failed to start call: ${e.message}")
                }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error in startVideoCallWithStudent: ${e.message}")
            showToast("Error starting call")
        }
    }

    private fun sendCallNotificationToUser(userId: String, callId: String, advisorName: String) {
        try {
            val notificationData = hashMapOf(
                "type" to "incoming_video_call",
                "callId" to callId,
                "advisorName" to advisorName,
                "timestamp" to FieldValue.serverTimestamp(),
                "status" to "waiting",
                "message" to "$advisorName is calling you for video consultation"
            )

            db.collection("users")
                .document(userId)
                .collection("notifications")
                .add(notificationData)
                .addOnFailureListener { e ->
                    Log.e("VideoCall", "Failed to send notification: ${e.message}")
                }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error sending notification: ${e.message}")
        }
    }

    private fun updateLocalBookingStatus(bookingId: String, status: String) {
        try {
            val index = bookingsList.indexOfFirst { it.bookingId == bookingId }
            if (index != -1) {
                val updatedBooking = bookingsList[index].copy(bookingStatus = status)
                bookingsList[index] = updatedBooking
                bookingAdapter.notifyItemChanged(index)
            }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error updating local booking: ${e.message}")
        }
    }

    private fun setupCallResponseListener() {
        try {
            if (currentAdvisorId.isEmpty()) return

            callResponseListener = db.collection("videoCalls")
                .whereEqualTo("advisorId", currentAdvisorId)
                .whereIn("status", listOf("initiated", "accepted", "rejected"))
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Log.e("CallListener", "Error listening for call responses", error)
                        return@addSnapshotListener
                    }

                    try {
                        snapshots?.documents?.forEach { document ->
                            val callData = document.data
                            val callId = callData?.get("id") as? String
                            val status = callData?.get("status") as? String
                            val userName = callData?.get("userName") as? String

                            when (status) {
                                "accepted" -> {
                                    showToast("$userName accepted your call")
                                }
                                "rejected" -> {
                                    showToast("$userName rejected your call")
                                    val bookingId = callData["bookingId"] as? String
                                    bookingId?.let {
                                        updateLocalBookingStatus(it, "pending")
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("HomeFragment", "Error processing call response: ${e.message}")
                    }
                }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error setting up call response listener: ${e.message}")
        }
    }

    // 🔥 EXISTING FUNCTIONS (With try-catch)

    private fun loadCurrentStatus() {
        try {
            if (currentAdvisorId.isEmpty()) return

            db.collection("advisor_status")
                .document(currentAdvisorId)
                .get()
                .addOnCompleteListener { task ->
                    try {
                        if (task.isSuccessful) {
                            val document = task.result
                            if (document != null && document.exists()) {
                                currentStatus = document.toObject(AdvisorStatusDataClass::class.java)
                                currentStatus?.let { status ->
                                    updateUI(status)
                                    binding.switch2.isChecked = status.isActive

                                    if (status.isActive) {
                                        loadRecentBookings()
                                        setupCallResponseListener()
                                    }
                                }
                            } else {
                                createDefaultStatus()
                            }
                        } else {
                            Log.e("HomeFragment", "Error loading status", task.exception)
                            showToast("Error loading status")
                        }
                    } catch (e: Exception) {
                        Log.e("HomeFragment", "Error in loadCurrentStatus callback: ${e.message}")
                    }
                }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error in loadCurrentStatus: ${e.message}")
        }
    }

    private fun createDefaultStatus() {
        try {
            currentStatus = AdvisorStatusDataClass.createDefault(currentAdvisorId)
            currentStatus?.let { saveStatusToFirestore(it) }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error creating default status: ${e.message}")
        }
    }

    private fun showStatusOptionsDialog() {
        try {
            val statusOptions = arrayOf("Online - Available", "Online - Busy", "Online - Away")

            AlertDialog.Builder(requireContext())
                .setTitle("Select Your Status")
                .setItems(statusOptions) { _, which ->
                    try {
                        when (which) {
                            0 -> goOnline("online", "Available for bookings")
                            1 -> goOnline("busy", "Currently busy")
                            2 -> goOnline("away", "Away but available")
                        }
                    } catch (e: Exception) {
                        Log.e("HomeFragment", "Error in status selection: ${e.message}")
                        binding.switch2.isChecked = false
                    }
                }
                .setNegativeButton("Cancel") { dialog, _ ->
                    dialog.dismiss()
                    binding.switch2.isChecked = false
                }
                .setOnCancelListener {
                    binding.switch2.isChecked = false
                }
                .show()
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error showing status dialog: ${e.message}")
            binding.switch2.isChecked = false
        }
    }

    private fun goOnline(status: String, statusMessage: String) {
        try {
            binding.switch2.isEnabled = false

            if (currentStatus == null) {
                currentStatus = AdvisorStatusDataClass.createDefault(currentAdvisorId)
            }

            currentStatus?.startSession(status, statusMessage)
            currentStatus?.let { saveStatusToFirestore(it) }

            updateMainAdvisorDocument(true, status)
            loadRecentBookings()
            setupCallResponseListener()
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error going online: ${e.message}")
            binding.switch2.isEnabled = true
            binding.switch2.isChecked = false
        }
    }

    private fun goOffline() {
        try {
            binding.switch2.isEnabled = false

            currentStatus?.endSession()
            currentStatus?.let { saveStatusToFirestore(it) }

            updateMainAdvisorDocument(false, "offline")
            hideBookingSection()
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error going offline: ${e.message}")
            binding.switch2.isEnabled = true
            binding.switch2.isChecked = true
        }
    }

    private fun saveStatusToFirestore(status: AdvisorStatusDataClass) {
        try {
            db.collection("advisor_status")
                .document(currentAdvisorId)
                .set(status)
                .addOnSuccessListener {
                    try {
                        updateUI(status)
                        binding.switch2.isEnabled = true

                        val message = if (status.isActive) {
                            "You are now ${status.status}! ✅"
                        } else {
                            "You are now offline"
                        }
                        showToast(message)
                        updateAdditionalUI(status)
                    } catch (e: Exception) {
                        Log.e("HomeFragment", "Error in saveStatus success: ${e.message}")
                    }
                }
                .addOnFailureListener { e ->
                    binding.switch2.isEnabled = true
                    binding.switch2.isChecked = !status.isActive
                    showToast("Failed to update status: ${e.message}")
                    Log.e("HomeFragment", "Error saving status", e)
                }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error in saveStatusToFirestore: ${e.message}")
        }
    }

    private fun updateMainAdvisorDocument(isActive: Boolean, status: String) {
        try {
            val updates = hashMapOf<String, Any>(
                "isactive" to isActive,
                "updatedAt" to System.currentTimeMillis(),
                "lastActive" to FieldValue.serverTimestamp()
            )

            db.collection("advisors")
                .document(currentAdvisorId)
                .update(updates)
                .addOnFailureListener { e ->
                    Log.e("HomeFragment", "Error updating main advisor document", e)
                }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error in updateMainAdvisorDocument: ${e.message}")
        }
    }

    private fun updateUI(status: AdvisorStatusDataClass) {
        try {
            if (status.isActive) {
                binding.goliveTxt.text = "You are ${status.status}!"

                val colorRes = when (status.status) {
                    "busy" -> R.color.orange
                    "away" -> R.color.blue
                    else -> R.color.green
                }
                binding.goliveTxt.setTextColor(ContextCompat.getColor(requireContext(), colorRes))
            } else {
                binding.goliveTxt.text = "Go live!"
                binding.goliveTxt.setTextColor(ContextCompat.getColor(requireContext(), R.color.green))
            }

            updateAdditionalUI(status)
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error updating UI: ${e.message}")
        }
    }

    private fun updateAdditionalUI(status: AdvisorStatusDataClass) {
        try {
            binding.userName.text = ""
            binding.numberOfClint.text = ""
            binding.textView8.text = ""

            if (status.isActive) {
                binding.textView7.text = "Users can see you and book appointments"
            } else {
                binding.textView7.text = "So user can see you"
            }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error updating additional UI: ${e.message}")
        }
    }

    // BOOKING RELATED FUNCTIONS

    private fun loadRecentBookings() {
        try {
            if (currentAdvisorId.isEmpty()) return

            binding.emptyBookingState.visibility = View.VISIBLE

            bookingManager.getRecentBookings(currentAdvisorId) { bookings ->
                try {
                    binding.emptyBookingState.visibility = View.GONE
                    updateBookingsUI(bookings)
                } catch (e: Exception) {
                    Log.e("HomeFragment", "Error in loadRecentBookings callback: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error in loadRecentBookings: ${e.message}")
        }
    }

    private fun setupRealTimeBookingListener() {
        try {
            if (currentAdvisorId.isEmpty()) return

            bookingListener = bookingManager.setupBookingsListener(currentAdvisorId) { bookings ->
                try {
                    updateBookingsUI(bookings)
                } catch (e: Exception) {
                    Log.e("HomeFragment", "Error in booking listener callback: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error setting up booking listener: ${e.message}")
        }
    }

    private fun updateBookingsUI(bookings: List<AdvisorBookingDataClass>) {
        try {
            bookingsList.clear()
            bookingsList.addAll(bookings)
            bookingAdapter.notifyDataSetChanged()

            updateBookingStats(bookings)

            if (bookings.isEmpty()) {
                binding.bookingSection.visibility = View.GONE
                binding.emptyBookingState.visibility = View.VISIBLE
            } else {
                binding.bookingSection.visibility = View.VISIBLE
                binding.emptyBookingState.visibility = View.GONE
            }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error updating bookings UI: ${e.message}")
        }
    }

    private fun updateBookingStats(bookings: List<AdvisorBookingDataClass>) {
        try {
            val pendingCount = bookings.count { it.bookingStatus == "pending" }
            val completedCount = bookings.count { it.bookingStatus == "completed" }
            val totalCount = bookings.size

            binding.numberOfClint.text = totalCount.toString()
            binding.textView8.text = "Pending: $pendingCount"
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error updating booking stats: ${e.message}")
        }
    }

    private fun showBookingDetails(booking: AdvisorBookingDataClass) {
        try {
            val dialog = AlertDialog.Builder(requireContext())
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
                .create()
            dialog.show()
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error showing booking details: ${e.message}")
        }
    }

    private fun hideBookingSection() {
        try {
            binding.bookingSection.visibility = View.GONE
            binding.emptyBookingState.visibility = View.GONE
            bookingsList.clear()
            bookingAdapter.notifyDataSetChanged()
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error hiding booking section: ${e.message}")
        }
    }

    private fun setupRealTimeStatusListener() {
        try {
            if (currentAdvisorId.isEmpty()) return

            statusListener = db.collection("advisor_status")
                .document(currentAdvisorId)
                .addSnapshotListener { documentSnapshot, error ->
                    if (error != null) {
                        Log.e("HomeFragment", "Real-time listener error", error)
                        return@addSnapshotListener
                    }

                    try {
                        if (documentSnapshot != null && documentSnapshot.exists()) {
                            val updatedStatus = documentSnapshot.toObject(AdvisorStatusDataClass::class.java)
                            updatedStatus?.let { status ->
                                currentStatus = status
                                updateUI(status)

                                binding.switch2.setOnCheckedChangeListener(null)
                                binding.switch2.isChecked = status.isActive
                                binding.switch2.setOnCheckedChangeListener { _, isChecked ->
                                    try {
                                        if (isChecked) {
                                            showStatusOptionsDialog()
                                        } else {
                                            goOffline()
                                        }
                                    } catch (e: Exception) {
                                        Log.e("HomeFragment", "Error in real-time switch: ${e.message}")
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("HomeFragment", "Error in status listener callback: ${e.message}")
                    }
                }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error setting up real-time status listener: ${e.message}")
        }
    }

    private fun showToast(message: String) {
        try {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error showing toast: ${e.message}")
        }
    }

    override fun onStart() {
        super.onStart()
        try {
            if (currentAdvisorId.isNotEmpty()) {
                setupRealTimeStatusListener()
                setupRealTimeBookingListener()
                setupCallResponseListener()
            }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error in onStart: ${e.message}")
        }
    }

    override fun onStop() {
        super.onStop()
        try {
            statusListener?.remove()
            bookingListener?.remove()
            callResponseListener?.remove()
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error in onStop: ${e.message}")
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            if (currentAdvisorId.isNotEmpty()) {
                loadCurrentStatus()
            }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error in onResume: ${e.message}")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        try {
            notificationListener.stopAlertMonitoring()
            statusListener?.remove()
            bookingListener?.remove()
            callResponseListener?.remove()
            _binding = null
        } catch (e: Exception) {
            Log.e("HomeFragment", "Error in onDestroyView: ${e.message}")
        }
    }

    companion object {
        fun newInstance() = HomeFragment()
    }
}