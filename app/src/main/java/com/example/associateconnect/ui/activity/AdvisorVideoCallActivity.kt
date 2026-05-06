package com.example.associateconnect.ui.activity

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.widget.RelativeLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.example.associateconnect.AppConstants
import com.example.associateconnect.PreferencesHelper.ZegoCallManager
import com.example.associateconnect.R
import com.example.associateconnect.ui.fragments.ChatBottomSheetFragment
import com.example.associateconnect.databinding.ActivityAdvisorVideoCallBinding
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import im.zego.zegoexpress.constants.ZegoPlayerState
import im.zego.zegoexpress.constants.ZegoRoomStateChangedReason
import im.zego.zegoexpress.constants.ZegoUpdateType
import im.zego.zegoexpress.entity.ZegoUser
import org.json.JSONObject
import java.util.*

class AdvisorVideoCallActivity : AppCompatActivity(), ZegoCallManager.ZegoEventListener {

    private val binding by lazy {
        ActivityAdvisorVideoCallBinding.inflate(layoutInflater)
    }

    private lateinit var zegoManager: ZegoCallManager
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private var currentCallId: String = ""
    private var channelName: String = ""
    private var callStartTime: Long = 0
    private var callTimer: Timer? = null
    private var isAudioMuted = false
    private var isVideoEnabled = true
    private var isFrontCamera = true
    private var userName: String = "User"
    private var userProfileImage: String? = null
    private var localView: View? = null
    private var remoteView: View? = null
    private var isCallActive = false
    private var isUserJoined = false
    private var draggableLocalVideoContainer: RelativeLayout? = null
    private var dX = 0f
    private var dY = 0f
    private var lastAction = 0
    private var callType: String = "VIDEO" // Default to VIDEO
    private var bookingCategory: String = "Instant"
    private var sessionDurationSeconds: Long = 0
    private var fixedSessionAmount: Double = 0.0
    private var studentId: String = ""
    private var remainingSeconds: Long = 0
    private var isAdvisor = true // Default to true for Advisor App, but verify
    
    // Dynamic Pricing
    private var currentRate: Double = AppConstants.PAYMENT_RATE_PER_MINUTE // Default Fallback

    // Modern permission request
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            initializeZego()
        } else {
            showError("Camera and microphone permissions are required for video calls")
            Handler(Looper.getMainLooper()).postDelayed({
                finish()
            }, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Initialize Firebase
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        currentCallId = intent.getStringExtra("CALL_ID") ?: ""
        val bookingRequestId = intent.getStringExtra("BOOKING_REQUEST_ID") ?: ""
        channelName = intent.getStringExtra("CHANNEL_NAME") ?: AppConstants.DEFAULT_CHANNEL_NAME
        callType = intent.getStringExtra("CALL_TYPE") ?: "VIDEO"
        bookingCategory = intent.getStringExtra("BOOKING_CATEGORY") ?: "Instant"
        sessionDurationSeconds = intent.getLongExtra("SESSION_DURATION", 1800)
        fixedSessionAmount = intent.getDoubleExtra("SESSION_AMOUNT", 0.0)
        
        // Identity: Retrieve User ID from Intent (Master Plan Phase 2A)
        studentId = intent.getStringExtra("RECEIVER_ID") ?: intent.getStringExtra("userId") ?: ""
        
        // Retrieve Advisor Details (for User view)
        val advisorName = intent.getStringExtra("advisorName")
        val advisorAvatar = intent.getStringExtra("advisorAvatar")
        
        // ⚡ BK RULE: Immediate Client-Side Mode Check
        // ⚡ Urgency Level Rule: Immediate Client-Side Mode Check
        val urgencyLevel = intent.getStringExtra("urgencyLevel") ?: ""
        if (urgencyLevel == "Scheduled") {
             Log.d("AdvisorCall", "Urgency Rule Applied: Detected Scheduled Booking via Intent")
             bookingCategory = "Scheduled"
             if (sessionDurationSeconds == 0L) sessionDurationSeconds = 1800 // Default 30 min if missing
        }

        updateUIForBookingType() // Apply UI immediately based on Intent/BK Rule

        if (currentCallId.isEmpty()) {
            Toast.makeText(this, "Call ID not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        initializeUI()
        
        setupDraggableLocalVideo()
        fetchBookingDetailsAndStartService()
        setupCallControls()
        setupProfileImageView()
        
        if (!advisorAvatar.isNullOrEmpty()) {
             Glide.with(this).load(advisorAvatar).placeholder(R.drawable.user).into(binding.ivUserProfile)
             binding.ivUserProfile.visibility = View.VISIBLE
        }

        checkUserRole() // This will trigger initialization after role is determined
    }

    private fun initializeUI() {
        binding.tvCallStatus.text = "Waiting for user to join..."
        binding.tvTimer.text = "00:00"
        binding.tvUserInfo.text = "Waiting for user..."
        binding.tvEarningInfo.text = "Earning: ₹60 per minute - Timer will start when user joins"
        binding.tvEarningInfo.visibility = View.GONE // Hidden until role check confirms
        binding.tvConnectionStatus.text = "Initializing..."

        // Make only local video visible initially
        binding.localVideoView.visibility = View.VISIBLE
        binding.remoteVideoView.visibility = View.GONE // Hide until user joins

        // Hide profile image initially (Remote)
        binding.ivUserProfile.visibility = View.GONE
        
        // Hide local profile image initially
        binding.ivLocalProfile.visibility = View.GONE

        // VIDEO Call Mode Default
        binding.localVideoView.visibility = View.VISIBLE
        binding.remoteVideoView.visibility = View.GONE
        
        binding.btnVideoToggle.visibility = View.VISIBLE
        binding.btnSwitchCamera.visibility = View.VISIBLE
    }

    private fun setupProfileImageView() {
        binding.ivUserProfile.visibility = View.GONE
    }

    private fun fetchAdvisorProfileImage() {
        val advisorId = auth.currentUser?.uid ?: return
        db.collection("advisors").document(advisorId).get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    // Try both common field names
                    val profileImageUrl = document.getString("profileimage") ?: document.getString("profilePhotoUrl")
                    if (!profileImageUrl.isNullOrEmpty()) {
                        Glide.with(this)
                            .load(profileImageUrl)
                            .placeholder(R.drawable.user)
                            .into(binding.ivLocalProfile)
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.e("AdvisorCall", "Failed to fetch advisor profile: ${e.message}")
            }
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
                     // Scheduled is fixed, usually pre-paid or fixed per session.
                     // But for 'rate' display purposes, we might want to show session fee.
                     // Rate is less relevant for Scheduled if it's fixed price.
                 } else {
                     // Instant - Fetch Dynamic Rate
                     val fetchedRate = pricingMap?.get("instantVideoFee")?.toString()?.toDoubleOrNull()
                     if (fetchedRate != null) {
                         currentRate = fetchedRate
                         Log.d("AdvisorCall", "Dynamic Video Rate Set: ₹$currentRate")
                     }
                 }

                 binding.tvEarningInfo.text = "You are earning: ₹$currentRate/min"
                 binding.tvEarningInfo.visibility = View.VISIBLE
                 
                 // Update Rate in Firestore if call is active/starting
                 if (currentCallId.isNotEmpty()) {
                     db.collection("videoCalls").document(currentCallId)
                        .update("ratePerMinute", currentRate)
                        .addOnFailureListener { Log.e("AdvisorCall", "Failed to update rate: ${it.message}") }
                 }
            } else {
                 isAdvisor = false
                 binding.tvEarningInfo.visibility = View.GONE
                 
                 // If Student, use Advisor Name passed in Intent
                 val advisorName = intent.getStringExtra("advisorName")
                 if (!advisorName.isNullOrEmpty()) {
                     this.userName = advisorName 
                     binding.tvUserInfo.text = "Connecting with $advisorName..."
                 }
            }
            checkPermissionsAndInitialize() // Proceed to init
        }.addOnFailureListener { 
            isAdvisor = true // Default
            checkPermissionsAndInitialize() // Proceed to init
        } 
    }

    private fun checkPermissionsAndInitialize() {
        if (hasPermissions()) {
            initializeZego()
        } else {
            requestPermissions()
        }
    }

    private fun initializeZego() {
        updateConnectionStatus("Initializing video call...")
        Log.d("AdvisorCall", "Initializing Zego with App ID: ${AppConstants.ZEGO_APP_ID}")
        Log.d("AdvisorCall", "Joining room: $channelName")
        
        com.example.associateconnect.DialogUtils.showLoadingDialog(this, "Waiting for user to join...")

        try {
            zegoManager = ZegoCallManager(this, this)
            val initialized = zegoManager.initializeEngine(AppConstants.ZEGO_APP_ID, AppConstants.ZEGO_APP_SIGN)

            if (initialized) {
                // Configure for Audio or Video
                if (callType == "AUDIO") {
                     zegoManager.enableCamera(false)
                } else {
                     zegoManager.enableCamera(true)
                }

                updateConnectionStatus("Setting up video...")
                Log.d("AdvisorCall", "Zego engine initialized successfully")

                // Setup local video FIRST
                binding.localVideoView.removeAllViews()

                // Create and setup local view
                localView = zegoManager.setupLocalVideo(binding.localVideoView)
                Log.d("AdvisorCall", "Local video setup completed")

                // Make sure the draggable container is visible
                findViewById<RelativeLayout>(R.id.draggableLocalVideoContainer).visibility = View.VISIBLE

                // Join the SAME room as user
                val userID = auth.currentUser?.uid ?: "advisor_${System.currentTimeMillis()}"
                val userName = "Advisor" // You might want to fetch real name
                zegoManager.joinRoom(channelName, userID, userName)
                
                updateConnectionStatus("Waiting for user to join...")
                updateCallStatusInFirestore()
                
            } else {
                showError("Failed to initialize Zego engine")
                Log.e("AdvisorCall", "Zego engine initialization failed")
            }
        } catch (e: Exception) {
            Log.e("AdvisorCall", "Zego initialization error: ${e.message}", e)
            showError("Video call initialization failed: ${e.message}")
        }
    }


     @SuppressLint("ClickableViewAccessibility")
    fun setupDraggableLocalVideo() {
        draggableLocalVideoContainer = findViewById(R.id.draggableLocalVideoContainer)

        draggableLocalVideoContainer?.setOnTouchListener { view, event ->
            val parentView = view.parent as View
            val containerWidth = parentView.width
            val containerHeight = parentView.height

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dX = view.x - event.rawX
                    dY = view.y - event.rawY
                    lastAction = MotionEvent.ACTION_DOWN
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    var newX = event.rawX + dX
                    var newY = event.rawY + dY

                    // Boundary checks to keep view within screen
                    if (newX < 0) newX = 0f
                    if (newY < 0) newY = 0f
                    if (newX + view.width > containerWidth) newX = (containerWidth - view.width).toFloat()
                    if (newY + view.height > containerHeight) newY = (containerHeight - view.height).toFloat()

                    view.animate()
                        .x(newX)
                        .y(newY)
                        .setDuration(0)
                        .start()

                    lastAction = MotionEvent.ACTION_MOVE
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (lastAction == MotionEvent.ACTION_DOWN) {
                        Log.d("LocalVideo", "Local video clicked")
                    }
                    true
                }
                else -> false
            }
        }
    }


    private fun fetchUserDetails(bookingRequestId: String) {
        if (bookingRequestId.isNotEmpty()) {
            val collectionName = if (bookingCategory == "Scheduled") "scheduled_bookings" else "instant_bookings"
            db.collection(collectionName).document(bookingRequestId).get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        userName = document.getString("userName") ?: "User"
                        userProfileImage = document.getString("userProfileImage")
                        studentId = document.getString("studentId") ?: document.getString("userId") ?: ""

                        binding.tvUserInfo.text = "Waiting for: $userName"
                        Log.d("AdvisorCall", "User details fetched: $userName, Profile Image: $userProfileImage")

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
                .addOnFailureListener { e ->
                    Log.e("AdvisorCall", "Failed to fetch user details: ${e.message}")
                }
        }
    }

    private fun updateCallStatusInFirestore() {
        val updates = hashMapOf<String, Any>(
            "status" to "ongoing",
            // "callStartTime" to Timestamp.now(), // Only set if not exists? Or update is okay.
            // "startTime" to Timestamp.now(), 
            "ratePerMinute" to currentRate,
            "bookingId" to (intent.getStringExtra("BOOKING_REQUEST_ID") ?: intent.getStringExtra("BOOKING_ID") ?: ""),
            "callType" to "VIDEO"
        )
        
        if (isAdvisor) {
            updates["advisorId"] = auth.currentUser?.uid ?: ""
            updates["advisorJoined"] = true
            updates["callerId"] = auth.currentUser?.uid ?: ""
            if (studentId.isNotEmpty()) {
                updates["userId"] = studentId
                updates["receiverId"] = studentId
            }
        } else {
             // Client is Student
             updates["userId"] = auth.currentUser?.uid ?: ""
             updates["userJoined"] = true
             // Do not overwrite advisorId
        }
        
        // Merge updates
        db.collection("videoCalls").document(currentCallId)
            .set(updates, com.google.firebase.firestore.SetOptions.merge()) // 🔥 CRITICAL: Use .set() not .update()
            .addOnSuccessListener {
                Log.d("AdvisorCall", "Call document created/updated with bookingId")
            }
            .addOnFailureListener { e ->
                Log.e("AdvisorCall", "Failed to create call document: ${e.message}")
            }
    }

    private fun setupCallControls() {
        binding.btnEndCall.setOnClickListener {
            showEndCallConfirmation()
        }

        binding.btnMute.setOnClickListener {
            toggleAudio()
        }

        binding.btnVideoToggle.setOnClickListener {
            toggleVideo()
        }

        if (callType == "AUDIO") {
             binding.btnVideoToggle.visibility = View.GONE
        }

        binding.btnSwitchCamera.setOnClickListener {
            switchCamera()
        }

        binding.chat.setOnClickListener {
            val advisorId = auth.currentUser?.uid ?: ""
            if (currentCallId.isNotEmpty() && advisorId.isNotEmpty()) {
                val chatFragment = ChatBottomSheetFragment(currentCallId, advisorId)
                chatFragment.show(supportFragmentManager, "ChatBottomSheet")
            } else {
                Toast.makeText(this, "Cannot open chat: Missing Call ID or User ID", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun toggleAudio() {
        if (!isCallActive || !isUserJoined) {
            Toast.makeText(this, "Wait for user to join", Toast.LENGTH_SHORT).show()
            return
        }

        isAudioMuted = !isAudioMuted
        zegoManager.muteMicrophone(isAudioMuted)

        // Change icon based on state
        val muteIcon = if (isAudioMuted) R.drawable.mic else R.drawable.mutemicrophone // Placeholder for mic on
        binding.btnMute.setImageResource(muteIcon)

        Toast.makeText(
            this,
            if (isAudioMuted) "Microphone muted" else "Microphone unmuted",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun toggleVideo() {
        if (!isCallActive || !isUserJoined) {
            Toast.makeText(this, "Wait for user to join", Toast.LENGTH_SHORT).show()
            return
        }

        isVideoEnabled = !isVideoEnabled
        zegoManager.enableCamera(isVideoEnabled)

        // Show/hide local video view AND draggable container
        val draggableContainer = findViewById<RelativeLayout>(R.id.draggableLocalVideoContainer)
        if (isVideoEnabled) {
            binding.localVideoView.visibility = View.VISIBLE
            draggableContainer.visibility = View.VISIBLE
        } else {
            binding.localVideoView.visibility = View.GONE
            draggableContainer.visibility = View.GONE
        }

        val videoIcon = if (isVideoEnabled) R.drawable.camera_turnon else R.drawable.camera_turnoff
        binding.btnVideoToggle.setImageResource(videoIcon)

        Toast.makeText(
            this,
            if (isVideoEnabled) "Video enabled" else "Video disabled",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun switchCamera() {
        if (!isCallActive || !isUserJoined) {
            Toast.makeText(this, "Wait for user to join", Toast.LENGTH_SHORT).show()
            return
        }
        
        isFrontCamera = !isFrontCamera
        zegoManager.useFrontCamera(isFrontCamera)
        Toast.makeText(this, "Camera switched", Toast.LENGTH_SHORT).show()
    }

    private fun startCallTimer() {
        callTimer?.cancel()
        callStartTime = System.currentTimeMillis()
        
        if (bookingCategory == "Scheduled" && sessionDurationSeconds > 0) {
            Log.d("AdvisorCall", "Starting Scheduled Timer: $sessionDurationSeconds seconds")
            remainingSeconds = sessionDurationSeconds
            
            callTimer = Timer()
            callTimer?.scheduleAtFixedRate(object : TimerTask() {
                override fun run() {
                    remainingSeconds--
                    runOnUiThread {
                        val minutes = remainingSeconds / 60
                        val seconds = remainingSeconds % 60
                        binding.tvTimer.text = String.format("%02d:%02d", minutes, seconds)
                        
                        if (remainingSeconds <= 0) {
                            callTimer?.cancel()
                            Toast.makeText(this@AdvisorVideoCallActivity, "Session Ended", Toast.LENGTH_LONG).show()
                            actuallyEndCall()
                        }
                    }
                }
            }, 1000, 1000)
        } else {
             // Instant (CountUp) Logic
            callTimer = Timer()
            callTimer?.scheduleAtFixedRate(object : TimerTask() {
                override fun run() {
                    runOnUiThread {
                         updateCallTimer()
                    }
                }
            }, 1000, 1000)
        }
        
        Log.d("AdvisorCall", "Call timer started - User joined")
    }

    private fun updateCallTimer() {
        val elapsedSeconds = (System.currentTimeMillis() - callStartTime) / 1000
        val minutes = elapsedSeconds / 60
        val seconds = elapsedSeconds % 60
        binding.tvTimer.text = String.format("%02d:%02d", minutes, seconds)
    }

    private fun endCall() {
        if (!isCallActive) {
            finish()
            return
        }
        showEndCallConfirmation()
    }

    private fun showEndCallConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("End Call")
            .setMessage("Are you sure you want to end the call?")
            .setPositiveButton("End Call") { dialog, which ->
                actuallyEndCall()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun actuallyEndCall() {
        isCallActive = false
        isUserJoined = false

        updateCallEndStatus()
        zegoManager.leaveRoom(channelName)

        Log.d("AdvisorCall", "Call ended. Waiting for Cloud Function to process payment.")
        
        // Calculate Earnings Locally for UX
        var duration = 0L
        if (callStartTime > 0) duration = (System.currentTimeMillis() - callStartTime) / 1000
        
        val estimatedEarnings = if (bookingCategory == "Scheduled") {
             fixedSessionAmount
        } else {
             val minutes = Math.ceil(duration / 60.0).toInt()
             minutes * currentRate
        }
        
        // Show Earnings Dialog
        val earningsDialog = com.example.associateconnect.DialogUtils.showEarningsWaitDialog(this, estimatedEarnings)
        
        // Listen for Payment
        listenForPaymentConfirmation(earningsDialog)
    }

    private fun listenForPaymentConfirmation(loadingDialog: android.app.Dialog) {
        val callListener = db.collection("videoCalls").document(currentCallId)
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

    private fun fetchBookingDetailsAndStartService() {
        val bookingRequestId = intent.getStringExtra("BOOKING_REQUEST_ID") ?: return
        
        // 1. Try Scheduled Booking FIRST (Pre-paid has priority check)
        db.collection("scheduled_bookings").document(bookingRequestId).get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    Log.d("AdvisorCall", "Confirmed Scheduled Booking: $bookingRequestId")
                    bookingCategory = "Scheduled"
                    fixedSessionAmount = document.getDouble("sessionAmount") ?: 0.0
                    sessionDurationSeconds = document.getLong("sessionDuration") ?: 1800
                    
                    // Proceed with initialization
                    updateUIForBookingType()
                    fetchUserDetails(bookingRequestId)
                } else {
                    // STRICT MODE CHECK: If Intent said Scheduled, DO NOT Fallback
                    val urgencyLevel = intent.getStringExtra("urgencyLevel") ?: ""
                    if (urgencyLevel == "Scheduled") {
                        Log.e("AdvisorCall", "CRITICAL: Scheduled Booking Not Found in DB. Strict Mode blocks fallback.")
                        Toast.makeText(this, "Error: Scheduled Booking not found.", Toast.LENGTH_LONG).show()
                        finish()
                        return@addOnSuccessListener
                    }

                    // 2. Fallback to Instant (using correct collection)
                    Log.d("AdvisorCall", "Not scheduled. Treating as Instant: $bookingRequestId")
                    bookingCategory = "Instant"
                    updateUIForBookingType()
                    fetchUserDetails(bookingRequestId)
                }
            }
            .addOnFailureListener { e ->
                 Log.e("AdvisorCall", "Error checking booking type: ${e.message}")
                 // Fallback logic for error - also respect strict mode? 
                 // For safety, if error, we might just try to fetch user details with current category assumption
                 fetchUserDetails(bookingRequestId)
            }
    }

    private fun updateUIForBookingType() {
        if (bookingCategory == "Scheduled") {
            binding.tvCallStatus.text = "Scheduled Session (Prepaid)"
        } else {
            binding.tvCallStatus.text = "Instant Video Call"
        }
    }

    private fun updateCallEndStatus() {
        val endTime = Timestamp.now()
        
        var duration = 0L
        
        if (bookingCategory == "Scheduled") {
             duration = if (callStartTime > 0) (System.currentTimeMillis() - callStartTime) / 1000 else 0L
        } else {
             // Instant
             duration = if (callStartTime > 0) (System.currentTimeMillis() - callStartTime) / 1000 else 0L
        }

        val updates = hashMapOf<String, Any>(
            "status" to "ended",
            "callEndTime" to endTime,
            "endTime" to endTime, // Redundancy
            "duration" to duration,
            "userJoined" to isUserJoined,
            // Vital for Index.js to find the booking:
            "bookingId" to (intent.getStringExtra("BOOKING_REQUEST_ID") ?: intent.getStringExtra("BOOKING_ID") ?: ""),
            "endReason" to "advisor_ended",
            "completedBy" to "advisor_app"
        )
        
        // Identity Fix for End Status
        if (isAdvisor) {
             updates["advisorId"] = auth.currentUser?.uid ?: ""
             updates["userId"] = studentId // Ensure we keep the student ID
        } else {
             updates["userId"] = auth.currentUser?.uid ?: ""
        }

        db.collection("videoCalls")
            .document(currentCallId)
            .update(updates)
            .addOnSuccessListener {
                Log.d("AdvisorCall", "Call end status updated successfully")
                Log.d("PAYMENT_DEBUG", "✅ [VIDEO] 'ended' status written. BookingID: ${updates["bookingId"]}. Cloud Function should trigger now.")
                Toast.makeText(this, "Call Ended. Payment will be processed.", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Log.e("AdvisorCall", "Failed to update call end status: ${e.message}")
                Log.e("PAYMENT_DEBUG", "❌ [VIDEO] Failed to write 'ended' status. Payment WILL NOT trigger. Error: ${e.message}")
                // Fallback: Try Set if Update fails (rare but possible if doc missing)
                 db.collection("videoCalls").document(currentCallId).set(updates)
            }
    }

    // Zego Event Listeners
    override fun onRoomStateChanged(
        roomID: String,
        reason: ZegoRoomStateChangedReason,
        errorCode: Int,
        extendedData: JSONObject
    ) {
        runOnUiThread {
            if (reason == ZegoRoomStateChangedReason.LOGINED) {
                isCallActive = true
                updateCallStatus("Waiting for user to join...")
                updateCallStatusInFirestore()
                binding.tvConnectionStatus.visibility = View.GONE
                binding.localVideoView.visibility = View.VISIBLE
                Log.d("AdvisorCall", "Joined room: $roomID")
                Toast.makeText(this, "Waiting for user to join...", Toast.LENGTH_SHORT).show()
            } else if (reason == ZegoRoomStateChangedReason.LOGIN_FAILED) {
                showError("Failed to join room: Error $errorCode")
            }
        }
    }

    override fun onRoomUserUpdate(
        roomID: String,
        updateType: ZegoUpdateType,
        userList: ArrayList<ZegoUser>
    ) {
        runOnUiThread {
            if (updateType == ZegoUpdateType.ADD) {
                for (user in userList) {
                    Log.d("AdvisorCall", "User joined: ${user.userID}")
                    isUserJoined = true
                    updateCallStatus("User joined the call")
                    binding.tvUserInfo.text = "In call with: $userName"
                    binding.remoteVideoView.visibility = View.VISIBLE
                    
                    com.example.associateconnect.DialogUtils.hideLoadingDialog()

                    startCallTimer()
                    Toast.makeText(this, "User joined! Timer started.", Toast.LENGTH_SHORT).show()
                }
            } else if (updateType == ZegoUpdateType.DELETE) {
                for (user in userList) {
                    Log.d("AdvisorCall", "User left: ${user.userID}")
                    updateCallStatus("User left the call")
                    isUserJoined = false
                    callTimer?.cancel()
                    
                    Handler(Looper.getMainLooper()).postDelayed({
                        actuallyEndCall()
                    }, 2000)
                }
            }
        }
    }

    override fun onRoomStreamUpdate(
        roomID: String,
        updateType: ZegoUpdateType,
        streamList: ArrayList<im.zego.zegoexpress.entity.ZegoStream>,
        extendedData: JSONObject
    ) {
        runOnUiThread {
            if (updateType == ZegoUpdateType.ADD) {
                for (stream in streamList) {
                    Log.d("AdvisorCall", "Stream added: ${stream.streamID}")
                    // Play the stream
                    remoteView = zegoManager.setupRemoteVideo(binding.remoteVideoView, stream.streamID)
                    
                    // Ensure remote view is visible
                    binding.remoteVideoView.visibility = View.VISIBLE
                    binding.ivUserProfile.visibility = View.GONE
                }
            } else if (updateType == ZegoUpdateType.DELETE) {
                for (stream in streamList) {
                    Log.d("AdvisorCall", "Stream deleted: ${stream.streamID}")
                    // Stop playing is handled by Zego internally usually when stream stops, or we can explicitly stop/remove view
                    // For now, let's just update UI
                }
            }
        }
    }

    override fun onRemoteCameraStateUpdate(
        streamID: String,
        state: ZegoPlayerState,
        errorCode: Int,
        extendedData: JSONObject
    ) {
        runOnUiThread {
            when (state) {
                ZegoPlayerState.PLAYING -> {
                    updateCallStatus("User video active")
                    binding.remoteVideoView.visibility = View.VISIBLE
                    binding.ivUserProfile.visibility = View.GONE
                }
                ZegoPlayerState.NO_PLAY -> {
                    updateCallStatus("User video stopped")
                    binding.remoteVideoView.visibility = View.GONE
                    if (userProfileImage != null) {
                        binding.ivUserProfile.visibility = View.VISIBLE
                        Glide.with(this)
                            .load(userProfileImage)
                            .placeholder(R.drawable.user)
                            .into(binding.ivUserProfile)
                    }
                }
                else -> {}
            }
        }
    }

    private fun updateCallStatus(status: String) {
        binding.tvCallStatus.text = status
        Log.d("AdvisorCall", "Call status: $status")
    }

    private fun updateConnectionStatus(status: String) {
        binding.tvConnectionStatus.text = status
    }

    private fun showError(message: String) {
        Log.e("AdvisorCall", message)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()

        Handler(Looper.getMainLooper()).postDelayed({
            finish()
        }, 3000)
    }

    private fun hasPermissions(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPermissions() {
        requestPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO
            )
        )
    }

    override fun onBackPressed() {
        super.onBackPressed()
        showEndCallConfirmation()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            try {
                // Enter PiP mode with 9:16 aspect ratio (portrait)
                val aspectRatio = android.util.Rational(9, 16)
                val params = android.app.PictureInPictureParams.Builder()
                    .setAspectRatio(aspectRatio)
                    .build()
                enterPictureInPictureMode(params)
            } catch (e: Exception) {
                Log.e("AdvisorCall", "Failed to enter PiP: ${e.message}")
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        }
        
        if (isInPictureInPictureMode) {
            // Hide UI controls for immersive PiP window
            binding.btnMute.visibility = View.GONE
            binding.btnEndCall.visibility = View.GONE
            binding.btnVideoToggle.visibility = View.GONE
            binding.btnSwitchCamera.visibility = View.GONE
            binding.chat.visibility = View.GONE
            
            binding.tvCallStatus.visibility = View.GONE
            binding.tvTimer.visibility = View.GONE
            binding.tvUserInfo.visibility = View.GONE
            binding.tvConnectionStatus.visibility = View.GONE
            
            // Hide local video preview to focus on remote user
            findViewById<RelativeLayout>(R.id.draggableLocalVideoContainer).visibility = View.GONE
            
        } else {
            // Restore UI controls
            binding.btnMute.visibility = View.VISIBLE
            binding.btnEndCall.visibility = View.VISIBLE
            binding.chat.visibility = View.VISIBLE
            
            if (callType != "AUDIO") {
                 binding.btnVideoToggle.visibility = View.VISIBLE
                 binding.btnSwitchCamera.visibility = View.VISIBLE
            }
            
            // Restore info views based on state
            binding.tvUserInfo.visibility = View.VISIBLE
            if (isCallActive) {
                binding.tvTimer.visibility = View.VISIBLE
                if (isVideoEnabled) {
                     findViewById<RelativeLayout>(R.id.draggableLocalVideoContainer).visibility = View.VISIBLE
                }
            } else {
                binding.tvCallStatus.visibility = View.VISIBLE
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        com.example.associateconnect.DialogUtils.hideLoadingDialog()
        callTimer?.cancel()
        callTimer = null
        
        // Clean up views
        binding.localVideoView.removeAllViews()
        binding.remoteVideoView.removeAllViews()
        
        draggableLocalVideoContainer?.setOnTouchListener(null)
        
        if (::zegoManager.isInitialized) {
            zegoManager.destroy()
        }
        
        if (callStartTime > 0) {
            Log.d("AdvisorCall", "AdvisorVideoCallActivity destroyed - Call duration: ${(System.currentTimeMillis() - callStartTime) / 1000}s")
        }
    }
}