package com.example.associateconnect.ui.activity

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.associateconnect.AppConstants
import com.example.associateconnect.PreferencesHelper.ZegoCallManager
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityAdvisorAudioCallBinding
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import im.zego.zegoexpress.constants.ZegoPlayerState
import im.zego.zegoexpress.constants.ZegoRoomStateChangedReason
import im.zego.zegoexpress.constants.ZegoUpdateType
import im.zego.zegoexpress.entity.ZegoUser
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.*

class AdvisorAudioCallActivity : AppCompatActivity(), ZegoCallManager.ZegoEventListener {

    private val binding by lazy {
        ActivityAdvisorAudioCallBinding.inflate(layoutInflater)
    }

    private lateinit var zegoManager: ZegoCallManager
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private var currentCallId: String = ""
    private var channelName: String = ""
    private var callStartTime: Long = 0
    private var callTimer: Timer? = null
    private var isAudioMuted = false
    private var isSpeakerOn = false
    private var isCallActive = false
    private var isUserJoined = false
    private var userName: String = "User"
    private var userProfileImage: String? = null
    private var isAdvisor = true // Default true for Advisor App
    private var currentRate: Double = AppConstants.PAYMENT_RATE_PER_MINUTE // Default Fallback

    private var bookingCategory: String = "Instant"
    private var fixedSessionAmount: Double = 0.0
    private var sessionDurationSeconds: Long = 0
    private var studentId: String = ""

    // Permission launcher for Microphone only
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            initializeZego()
        } else {
            showError("Microphone permission is required for audio calls")
            Handler(Looper.getMainLooper()).postDelayed({
                finish()
            }, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        // Initialize Firebase
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        currentCallId = intent.getStringExtra("CALL_ID") ?: ""
        val bookingRequestId = intent.getStringExtra("BOOKING_REQUEST_ID") ?: ""
        channelName = intent.getStringExtra("CHANNEL_NAME") ?: AppConstants.DEFAULT_CHANNEL_NAME
        
        // Initial Intent Read (will be verified by fetch)
        bookingCategory = intent.getStringExtra("BOOKING_CATEGORY") ?: "Instant"
        fixedSessionAmount = intent.getDoubleExtra("SESSION_AMOUNT", 0.0)
        sessionDurationSeconds = intent.getLongExtra("SESSION_DURATION", 1800)
        
        // Identity: Retrieve User ID from Intent (Master Plan Phase 2A)
        studentId = intent.getStringExtra("RECEIVER_ID") ?: intent.getStringExtra("userId") ?: ""
        
        // ⚡ Urgency Level Rule: Immediate Client-Side Mode Check
        val urgencyLevel = intent.getStringExtra("urgencyLevel") ?: ""
        if (urgencyLevel == "Scheduled") {
             Log.d("AdvisorAudio", "Urgency Rule Applied: Detected Scheduled Booking via Intent")
             bookingCategory = "Scheduled"
             if (sessionDurationSeconds == 0L) sessionDurationSeconds = 1800
        }
        
        updateUIForBookingType() // ⚡ Apply UI Immediately

        if (currentCallId.isEmpty()) {
            Toast.makeText(this, "Call ID not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        initializeUI()
        checkPermissionsAndInitialize()
        fetchBookingDetailsAndStartService()
        setupCallControls()
        
        // Role Detection
        checkUserRole()
    }

    private fun checkUserRole() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("advisors").document(uid).get().addOnSuccessListener { doc ->
            if (doc.exists()) {
                 isAdvisor = true
                 
                 // Fetch Pricing Logic
                 val pricingMap = doc.get("pricingInfo") as? Map<String, Any>
                 // Check which rate to use (Scheduled vs Instant)
                 if (bookingCategory == "Scheduled") {
                     // Fixed
                 } else {
                     // Instant - Fetch Dynamic Rate
                     val fetchedRate = pricingMap?.get("instantAudioFee")?.toString()?.toDoubleOrNull()
                     if (fetchedRate != null) {
                         currentRate = fetchedRate
                         Log.d("AdvisorAudio", "Dynamic Audio Rate Set: ₹$currentRate")
                     }
                 }
                 
                 updateUIForBookingType() // Refresh UI with new rate
                 
                 // Update Rate in Firestore if call is active/starting
                 if (currentCallId.isNotEmpty()) {
                     db.collection("audioCalls").document(currentCallId) // Using audioCalls collection
                        .update("ratePerMinute", currentRate)
                        .addOnFailureListener { Log.e("AdvisorAudio", "Failed to update rate: ${it.message}") }
                 }
            } else {
                 isAdvisor = false
            }
        }.addOnFailureListener { isAdvisor = true }
    }

    private fun fetchBookingDetailsAndStartService() {
        val bookingRequestId = intent.getStringExtra("BOOKING_REQUEST_ID") ?: return
        
        // 1. Try Scheduled Booking FIRST
        db.collection("scheduled_bookings").document(bookingRequestId).get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    Log.d("AdvisorAudio", "Confirmed Scheduled Booking: $bookingRequestId")
                    bookingCategory = "Scheduled"
                    fixedSessionAmount = document.getDouble("sessionAmount") ?: 0.0
                    sessionDurationSeconds = document.getLong("sessionDuration") ?: 1800
                    studentId = document.getString("studentId") ?: ""
                    updateUIForBookingType()
                    fetchUserDetails(bookingRequestId)
                } else {
                    // STRICT MODE CHECK: If Intent said Scheduled, DO NOT Fallback
                    val urgencyLevel = intent.getStringExtra("urgencyLevel") ?: ""
                    if (urgencyLevel == "Scheduled") {
                        Log.e("AdvisorAudio", "CRITICAL: Scheduled Booking Not Found in DB. Strict Mode blocks fallback.")
                        Toast.makeText(this, "Error: Scheduled Booking not found.", Toast.LENGTH_LONG).show()
                        finish()
                        return@addOnSuccessListener
                    }
                    
                    // 2. Fallback to Instant
                    Log.d("AdvisorAudio", "Not scheduled. Treating as Instant: $bookingRequestId")
                    bookingCategory = "Instant"
                    updateUIForBookingType()
                    fetchUserDetails(bookingRequestId)
                }
            }
            .addOnFailureListener {
                 fetchUserDetails(bookingRequestId)
            }
    }

    private fun updateUIForBookingType() {
        if (bookingCategory == "Scheduled") {
            binding.tvRateInfo.text = "Prepaid Session"
            binding.tvEarningStatus.text = "Fixed Earning: ₹${fixedSessionAmount}"
        } else {
             binding.tvRateInfo.text = "Rate: ₹${currentRate}/min"
             binding.tvEarningStatus.text = "Earning per minute"
        }
    }

    private fun initializeUI() {
        binding.tvEarningStatus.text = "Initializing..."
        binding.tvTimer.text = "00:00"
        binding.tvUserName.text = "Connecting..."
        
        // Load profile image from intent immediately if available
        val profileImage = intent.getStringExtra("USER_PROFILE_IMAGE")
        if (!profileImage.isNullOrEmpty()) {
             Glide.with(this)
                .load(profileImage)
                .placeholder(R.drawable.user)
                .into(binding.ivUserProfile)
        }
    }

    private fun checkPermissionsAndInitialize() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            initializeZego()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun initializeZego() {
        binding.tvEarningStatus.text = "Connecting to audio..."
        
        try {
            zegoManager = ZegoCallManager(this, this)
            val initialized = zegoManager.initializeEngine(AppConstants.ZEGO_APP_ID, AppConstants.ZEGO_APP_SIGN)

            if (initialized) {
                // Audio configuration
                zegoManager.enableCamera(false) // Strictly disable camera
                zegoManager.muteMicrophone(false) // Unmute initially
                zegoManager.setSpeaker(false) // Default to Earpiece logic
                
                com.example.associateconnect.DialogUtils.showLoadingDialog(this, "Waiting for user to join...")

                binding.tvEarningStatus.text = "Waiting for user..."

                // Join the room
                val userID = auth.currentUser?.uid ?: "advisor_${System.currentTimeMillis()}"
                val myName = "Advisor"
                zegoManager.joinRoom(channelName, userID, myName)
                
                updateCallStatusInFirestore()
                
            } else {
                showError("Failed to initialize Audio Engine")
            }
        } catch (e: Exception) {
            showError("Audio initialization failed: ${e.message}")
        }
    }

    private fun fetchUserDetails(bookingRequestId: String) {
        if (bookingRequestId.isNotEmpty()) {
            val collection = if (bookingCategory == "Scheduled") "scheduled_bookings" else "instant_bookings"
            db.collection(collection).document(bookingRequestId).get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        userName = document.getString("userName") ?: "User"
                        userProfileImage = document.getString("userProfileImage")
                        // If studentId wasn't fetched from scheduled logic
                        if (studentId.isEmpty()) {
                            studentId = document.getString("studentId") ?: document.getString("userId") ?: ""
                        }

                        binding.tvUserName.text = userName
                        
                        userProfileImage?.let { imageUrl ->
                            if (imageUrl.isNotEmpty()) {
                                Glide.with(this)
                                    .load(imageUrl)
                                    .placeholder(R.drawable.user)
                                    .into(binding.ivUserProfile)
                            }
                        }
                    }
                }
        }
    }

    private fun updateCallStatusInFirestore() {
        val updates = hashMapOf<String, Any>(
            "status" to "ongoing",
            "callStartTime" to Timestamp.now(),
            "startTime" to Timestamp.now(), // Required for index.js payment calc
            "callType" to "AUDIO",
            "ratePerMinute" to currentRate, // Write Rate Snapshot
            "bookingId" to (intent.getStringExtra("BOOKING_REQUEST_ID") ?: intent.getStringExtra("BOOKING_ID") ?: ""), // 🔥 CRITICAL for User App
            "advisorId" to (auth.currentUser?.uid ?: ""), // 🔥 CRITICAL
            "userId" to studentId, // 🔥 CRITICAL - User ID must be present from start
            "advisorJoined" to true,
            "callerId" to (auth.currentUser?.uid ?: ""), // 🔥 CRITICAL for Notification
            "receiverId" to studentId // 🔥 CRITICAL for Notification
        )
        
        db.collection("audioCalls").document(currentCallId)
            .set(updates, com.google.firebase.firestore.SetOptions.merge()) // 🔥 CRITICAL: Use .set() not .update()
            .addOnSuccessListener {
                Log.d("AdvisorAudio", "Call document created/updated with bookingId")
            }
            .addOnFailureListener { e ->
                Log.e("AdvisorAudio", "Failed to create call document: ${e.message}")
            }
    }

    private fun setupCallControls() {
        binding.btnEndCall.setOnClickListener {
            showEndCallConfirmation()
        }

        binding.btnMute.setOnClickListener {
            toggleMute()
        }

        binding.btnSpeaker.setOnClickListener {
            toggleSpeaker()
        }
    }

    private fun toggleMute() {
        isAudioMuted = !isAudioMuted
        zegoManager.muteMicrophone(isAudioMuted)
        
        // Ensure background exists
        if (binding.btnMute.background == null) {
            binding.btnMute.setBackgroundResource(R.drawable.circle_bg)
        }

        if (isAudioMuted) {
            binding.btnMute.background?.setTint(ContextCompat.getColor(this, R.color.white))
            binding.btnMute.setColorFilter(ContextCompat.getColor(this, R.color.black))
        } else {
            binding.btnMute.background?.setTint(ContextCompat.getColor(this, android.R.color.transparent))
            binding.btnMute.setBackgroundResource(R.drawable.circle_bg) // Reset to remove tint effect logic if needed or just clear tint
            binding.btnMute.background?.setTintList(null) // Clear tint
            binding.btnMute.setColorFilter(ContextCompat.getColor(this, R.color.white))
        }
        
        Toast.makeText(this, if (isAudioMuted) "Muted" else "Unmuted", Toast.LENGTH_SHORT).show()
    }

    private fun toggleSpeaker() {
        isSpeakerOn = !isSpeakerOn
        zegoManager.setSpeaker(isSpeakerOn)
        
        if (binding.btnSpeaker.background == null) {
             binding.btnSpeaker.setBackgroundResource(R.drawable.circle_bg)
        }
        
        if (isSpeakerOn) {
            binding.btnSpeaker.background?.setTint(ContextCompat.getColor(this, R.color.white))
            binding.btnSpeaker.setColorFilter(ContextCompat.getColor(this, R.color.black))
        } else {
            binding.btnSpeaker.setBackgroundResource(R.drawable.circle_bg)
            binding.btnSpeaker.background?.setTintList(null)
            binding.btnSpeaker.setColorFilter(ContextCompat.getColor(this, R.color.white))
        }
        
        Toast.makeText(this, if (isSpeakerOn) "Speaker On" else "Speaker Off", Toast.LENGTH_SHORT).show()
    }

    private fun startCallTimer() {
        callTimer?.cancel()
        callStartTime = System.currentTimeMillis()
        
        // Scheduled Timer Logic Support (Optional but good for consistency)
        if (bookingCategory == "Scheduled" && sessionDurationSeconds > 0) {
            val timerTask = object : TimerTask() {
                 var remaining = sessionDurationSeconds
                 override fun run() {
                     remaining--
                     runOnUiThread {
                         val m = remaining / 60
                         val s = remaining % 60
                         binding.tvTimer.text = String.format("%02d:%02d", m, s)
                         if (remaining <= 0) {
                             cancel()
                             actuallyEndCall()
                         }
                     }
                 }
            }
            callTimer = Timer()
            callTimer?.scheduleAtFixedRate(timerTask, 1000, 1000)
        } else {
            // Instant
            callTimer = Timer()
            callTimer?.scheduleAtFixedRate(object : TimerTask() {
                override fun run() {
                    runOnUiThread {
                        updateCallTimer()
                    }
                }
            }, 1000, 1000)
        }
        Log.d("AdvisorAudio", "Timer started")
    }

    private fun updateCallTimer() {
        val elapsedSeconds = (System.currentTimeMillis() - callStartTime) / 1000
        val minutes = elapsedSeconds / 60
        val seconds = elapsedSeconds % 60
        binding.tvTimer.text = String.format("%02d:%02d", minutes, seconds)
    }

    private fun showEndCallConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("End Call")
            .setMessage("Are you sure you want to end the call?")
            .setPositiveButton("End") { _, _ -> actuallyEndCall() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun actuallyEndCall() {
        isCallActive = false
        isUserJoined = false
        
        // Save Call Data
        updateCallEndStatus()
        zegoManager.leaveRoom(channelName)
        
        Log.d("AdvisorAudio", "Call ended. Waiting for Cloud Function to process payment.")
             
        // Calculate Earnings
        var duration = 0L
        if (callStartTime > 0) duration = (System.currentTimeMillis() - callStartTime) / 1000
        
        val estimatedEarnings = if (bookingCategory == "Scheduled") {
             fixedSessionAmount
        } else {
             val minutes = Math.ceil(duration / 60.0).toInt()
             minutes * currentRate
        }
        
        // Show Dialog
        val earningsDialog = com.example.associateconnect.DialogUtils.showEarningsWaitDialog(this, estimatedEarnings)
                         
        // Listen
        listenForPaymentConfirmation(earningsDialog)
    }

    private fun listenForPaymentConfirmation(loadingDialog: android.app.Dialog) {
        val callListener = db.collection("audioCalls").document(currentCallId)
            .addSnapshotListener { snapshot, e ->
                if (snapshot != null && snapshot.exists()) {
                    val paymentStatus = snapshot.getString("paymentStatus") ?: ""
                    if (paymentStatus == "COMPLETED" || paymentStatus == "SUCCESS") {
                        loadingDialog.dismiss()
                        showSuccessDialogAndFinish()
                    }
                }
            }
            
        Handler(Looper.getMainLooper()).postDelayed({
            if (loadingDialog.isShowing) {
                loadingDialog.dismiss()
                 Toast.makeText(this, "Session Ended. Payment status will be updated in Wallet.", Toast.LENGTH_LONG).show()
                 finish()
            }
        }, 15000) 
    }
    
    private fun showSuccessDialogAndFinish() {
        if (isDestroyed) return
        com.example.associateconnect.DialogUtils.showStatusDialog(
            this,
            true,
            "Payment Received",
            "Session payment has been credited to your wallet."
        ) {
            finish()
        }
    }

    private fun updateCallEndStatus() {
        val endTime = Timestamp.now()
        val elapsedSeconds = if (callStartTime > 0) (System.currentTimeMillis() - callStartTime) / 1000 else 0L
        

        val updates = hashMapOf<String, Any>(
            "status" to "ended",
            "callEndTime" to endTime,
            "endTime" to endTime, // Redundancy
            "duration" to elapsedSeconds,
            "userJoined" to isUserJoined,
            // Vital for Index.js to find the booking:
            "bookingId" to (intent.getStringExtra("BOOKING_REQUEST_ID") ?: intent.getStringExtra("BOOKING_ID") ?: ""),
            "endReason" to "advisor_ended",
            "completedBy" to "advisor_app"
        )
        
        // Identity Fix
        if (isAdvisor) {
             updates["advisorId"] = auth.currentUser?.uid ?: ""
             updates["userId"] = studentId 
        } else {
             updates["userId"] = auth.currentUser?.uid ?: ""
        }

        // Using audioCalls collection
        db.collection("audioCalls").document(currentCallId).update(updates)
            .addOnSuccessListener {
                 Log.d("PAYMENT_DEBUG", "✅ [AUDIO] 'ended' status written. BookingID: ${updates["bookingId"]}. Cloud Function should trigger now.")
                 Toast.makeText(this, "Call Ended. Payment will be processed.", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Log.e("PAYMENT_DEBUG", "❌ [AUDIO] Failed to write 'ended' status. Payment WILL NOT trigger. Error: ${e.message}")
                // Fallback
                db.collection("audioCalls").document(currentCallId).set(updates, com.google.firebase.firestore.SetOptions.merge())
            }
    }
    
    // Zego Listeners
    override fun onRoomStateChanged(roomID: String, reason: ZegoRoomStateChangedReason, errorCode: Int, extendedData: JSONObject) {
        if (reason == ZegoRoomStateChangedReason.LOGINED) {
            isCallActive = true
            binding.tvEarningStatus.text = "Waiting for user to join..."
        }
    }

    override fun onRoomUserUpdate(roomID: String, updateType: ZegoUpdateType, userList: ArrayList<ZegoUser>) {
        runOnUiThread {
            if (updateType == ZegoUpdateType.ADD) {
                com.example.associateconnect.DialogUtils.hideLoadingDialog()
                isUserJoined = true
                binding.tvEarningStatus.text = "Connected"
                startCallTimer()
            } else if (updateType == ZegoUpdateType.DELETE) {
                isUserJoined = false
                binding.tvEarningStatus.text = "User disconnected"
                callTimer?.cancel()
                Handler(Looper.getMainLooper()).postDelayed({ actuallyEndCall() }, 2000)
            }
        }
    }

    override fun onRoomStreamUpdate(roomID: String, updateType: ZegoUpdateType, streamList: ArrayList<im.zego.zegoexpress.entity.ZegoStream>, extendedData: JSONObject) {
        if (updateType == ZegoUpdateType.ADD) {
            for (stream in streamList) {
                // Play audio ONLY (passing null canvas)
                zegoManager.startPlayingAudio(stream.streamID)
                Log.d("AdvisorAudio", "Started playing audio stream: ${stream.streamID}")
            }
        }
    }

    override fun onRemoteCameraStateUpdate(streamID: String, state: ZegoPlayerState, errorCode: Int, extendedData: JSONObject) {
        // Ignore video updates in Audio Call
    }
    
    override fun onDestroy() {
        super.onDestroy()
        callTimer?.cancel()
        if (::zegoManager.isInitialized) {
            zegoManager.destroy()
        }
    }
    
    private fun showError(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
    
    @SuppressLint("MissingSuperCall")
    override fun onBackPressed() {
        showEndCallConfirmation()
    }
}
