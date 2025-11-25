package com.example.associateconnect.Activitys

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MotionEvent
import android.view.SurfaceView
import android.view.View
import android.widget.RelativeLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.example.associateconnect.AppConstants
import com.example.associateconnect.PreferencesHelper.AgoraManager
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityAdvisorVideoCallBinding
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import io.agora.rtc2.IRtcEngineEventHandler.RtcStats
import java.util.*

class AdvisorVideoCallActivity : AppCompatActivity(), AgoraManager.AgoraEventListener {

    private val binding by lazy {
        ActivityAdvisorVideoCallBinding.inflate(layoutInflater)
    }

    private lateinit var agoraManager: AgoraManager
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private var currentCallId: String = ""
    private var channelName: String = ""
    private var callStartTime: Long = 0
    private var callTimer: Timer? = null
    private var isAudioMuted = false
    private var isVideoEnabled = true
    private var userName: String = "User"
    private var userProfileImage: String? = null // NEW: Store user profile image
    private var localSurfaceView: SurfaceView? = null
    private var remoteSurfaceView: SurfaceView? = null
    private var isCallActive = false
    private var isUserJoined = false // NEW: Track if user has joined
    private var localUid: Int = 0
    private var remoteUid: Int? = null // NEW: Track remote user ID
    private var draggableLocalVideoContainer: RelativeLayout? = null
    private var dX = 0f
    private var dY = 0f
    private var lastAction = 0

    // Modern permission request
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            initializeAgora()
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

        if (currentCallId.isEmpty()) {
            Toast.makeText(this, "Call ID not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        initializeUI()
        setupDraggableLocalVideo()
        checkPermissionsAndInitialize()
        fetchUserDetails(bookingRequestId) // This will fetch both name and profile image
        setupCallControls()

        // NEW: Setup profile image view
        setupProfileImageView()
    }

    private fun initializeUI() {
        binding.tvCallStatus.text = "Waiting for user to join..."
        binding.tvTimer.text = "00:00"
        binding.tvUserInfo.text = "Waiting for user..."
        binding.tvEarningInfo.text = "Earning: ₹60 per minute - Timer will start when user joins"
        binding.tvConnectionStatus.text = "Initializing..."

        // Set initial button states
        binding.btnMute.setBackgroundColor(Color.parseColor("#4CAF50"))
        binding.btnVideoToggle.setBackgroundColor(Color.parseColor("#4CAF50"))

        // Make only local video visible initially
        binding.localVideoView.visibility = android.view.View.VISIBLE
        binding.remoteVideoView.visibility = android.view.View.GONE // Hide until user joins

        // NEW: Hide profile image initially
        binding.ivUserProfile.visibility = android.view.View.GONE
    }

    // NEW: Setup profile image view
    private fun setupProfileImageView() {
        binding.ivUserProfile.visibility = android.view.View.GONE
    }

    private fun checkPermissionsAndInitialize() {
        if (hasPermissions()) {
            initializeAgora()
        } else {
            requestPermissions()
        }
    }

    private fun initializeAgora() {
        updateConnectionStatus("Initializing video call...")
        Log.d("AdvisorCall", "Initializing Agora with App ID: ${AppConstants.AGORA_APP_ID}")
        Log.d("AdvisorCall", "Joining channel: $channelName")

        try {
            agoraManager = AgoraManager(this, this)
            val initialized = agoraManager.initializeAgoraEngine(AppConstants.AGORA_APP_ID)

            if (initialized) {
                updateConnectionStatus("Setting up video...")
                Log.d("AdvisorCall", "Agora engine initialized successfully")

                // Setup local video FIRST
                binding.localVideoView.removeAllViews()

                // Create and setup surface view
                val surfaceView = agoraManager.setupLocalVideo(binding.localVideoView)
                Log.d("AdvisorCall", "Local video setup completed")

                // Make sure the draggable container is visible
                findViewById<RelativeLayout>(R.id.draggableLocalVideoContainer).visibility = View.VISIBLE
//                localSurfaceView = agoraManager.setupLocalVideo(binding.localVideoView)
                Log.d("AdvisorCall", "Local video setup completed")

                // Join the SAME channel as user
                val result = agoraManager.joinChannel(channelName)
                Log.d("AdvisorCall", "Join channel result: $result")

                if (result == 0) {
                    updateConnectionStatus("Waiting for user to join...")
                    updateCallStatusInFirestore()

                    // Enable speakerphone for better audio
                    agoraManager.setEnableSpeakerphone(true)
                    Log.d("AdvisorCall", "Speakerphone enabled")
                } else {
                    showError("Failed to join call: Error $result")
                    Log.e("AdvisorCall", "Join channel failed with error: $result")
                }
            } else {
                showError("Failed to initialize Agora engine")
                Log.e("AdvisorCall", "Agora engine initialization failed")
            }
        } catch (e: Exception) {
            Log.e("AdvisorCall", "Agora initialization error: ${e.message}", e)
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
                        // This was a click, not a drag - you can add click behavior here if needed
                        Log.d("LocalVideo", "Local video clicked")
                    }
                    true
                }
                else -> false
            }
        }
    }


    // NEW: Enhanced user details fetching with profile image
    private fun fetchUserDetails(bookingRequestId: String) {
        if (bookingRequestId.isNotEmpty()) {
            db.collection("bookingRequests").document(bookingRequestId).get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        userName = document.getString("userName") ?: "User"
                        userProfileImage = document.getString("userProfileImage") // Get profile image

                        binding.tvUserInfo.text = "Waiting for: $userName"
                        Log.d("AdvisorCall", "User details fetched: $userName, Profile Image: $userProfileImage")

                        // Pre-load profile image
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
            "callStartTime" to Timestamp.now(),
            "advisorJoined" to true
        )

        db.collection("videoCalls").document(currentCallId)
            .update(updates)
            .addOnSuccessListener {
                Log.d("AdvisorCall", "Call status updated to ongoing")
            }
            .addOnFailureListener { e ->
                Log.e("AdvisorCall", "Failed to update call status: ${e.message}")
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

        binding.btnSwitchCamera.setOnClickListener {
            switchCamera()
        }
    }

    private fun toggleAudio() {
        if (!isCallActive || !isUserJoined) { // NEW: Check if user has joined
            Toast.makeText(this, "Wait for user to join", Toast.LENGTH_SHORT).show()
            return
        }

        isAudioMuted = !isAudioMuted
        val result = agoraManager.muteLocalAudio(isAudioMuted)

        if (result == 0) {
            binding.btnMute.setBackgroundColor(
                if (isAudioMuted) Color.RED else Color.parseColor("#4CAF50")
            )

            Toast.makeText(
                this,
                if (isAudioMuted) "Microphone muted" else "Microphone unmuted",
                Toast.LENGTH_SHORT
            ).show()
            Log.d("AdvisorCall", "Audio ${if (isAudioMuted) "muted" else "unmuted"}")
        } else {
            Log.e("AdvisorCall", "Failed to toggle audio: Error $result")
        }
    }

    private fun toggleVideo() {
        if (!isCallActive || !isUserJoined) {
            Toast.makeText(this, "Wait for user to join", Toast.LENGTH_SHORT).show()
            return
        }

        isVideoEnabled = !isVideoEnabled
        val result = agoraManager.enableLocalVideo(isVideoEnabled)

        if (result == 0) {
            binding.btnVideoToggle.setBackgroundColor(
                if (isVideoEnabled) Color.parseColor("#4CAF50") else Color.RED
            )

            // Show/hide local video view AND draggable container
            val draggableContainer = findViewById<RelativeLayout>(R.id.draggableLocalVideoContainer)
            if (isVideoEnabled) {
                binding.localVideoView.visibility = View.VISIBLE
                draggableContainer.visibility = View.VISIBLE
            } else {
                binding.localVideoView.visibility = View.GONE
                draggableContainer.visibility = View.GONE
            }

            // Update button icon
            val videoIcon = if (isVideoEnabled) R.drawable.video_off else R.drawable.video
            binding.btnVideoToggle.setImageResource(videoIcon)

            Toast.makeText(
                this,
                if (isVideoEnabled) "Video enabled" else "Video disabled",
                Toast.LENGTH_SHORT
            ).show()
            Log.d("AdvisorCall", "Video ${if (isVideoEnabled) "enabled" else "disabled"}")
        } else {
            Log.e("AdvisorCall", "Failed to toggle video: Error $result")
        }
    }

    private fun switchCamera() {
        if (!isCallActive || !isUserJoined) { // NEW: Check if user has joined
            Toast.makeText(this, "Wait for user to join", Toast.LENGTH_SHORT).show()
            return
        }

        val result = agoraManager.switchCamera()
        if (result == 0) {
            Toast.makeText(this, "Camera switched", Toast.LENGTH_SHORT).show()
            Log.d("AdvisorCall", "Camera switched successfully")
        } else {
            Log.e("AdvisorCall", "Failed to switch camera: Error $result")
        }
    }

    // NEW: Modified timer to start only when user joins
    private fun startCallTimer() {
        callTimer?.cancel()
        callStartTime = System.currentTimeMillis() // Start timing when user joins
        callTimer = Timer()
        callTimer?.scheduleAtFixedRate(object : TimerTask() {
            override fun run() {
                runOnUiThread {
                    updateCallTimer()
                }
            }
        }, 1000, 1000)

        binding.tvEarningInfo.text = "Earning: ₹60 per minute - Call in progress"
        Log.d("AdvisorCall", "Call timer started - User joined the call")
    }

    private fun updateCallTimer() {
        val elapsedSeconds = (System.currentTimeMillis() - callStartTime) / 1000
        val minutes = elapsedSeconds / 60
        val seconds = elapsedSeconds % 60
        binding.tvTimer.text = String.format("%02d:%02d", minutes, seconds)

        // Update earning info
        val totalEarnings = (elapsedSeconds / 60) * AppConstants.PAYMENT_RATE_PER_MINUTE
        binding.tvEarningInfo.text =
            "Earning: ₹${String.format("%.2f", totalEarnings)} | Duration: ${minutes}m ${seconds}s"
    }

    private fun endCall() {
        if (!isCallActive) {
            finish()
            return
        }

        Log.d("AdvisorCall", "Ending call...")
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

        // Update call status in Firestore
        updateCallEndStatus()

        // End Agora call
        agoraManager.leaveChannel()

        // Show completion message only if user had joined
        if (callStartTime > 0) {
            val elapsedSeconds = (System.currentTimeMillis() - callStartTime) / 1000
            val totalEarnings = (elapsedSeconds / 60) * AppConstants.PAYMENT_RATE_PER_MINUTE

            Toast.makeText(
                this,
                "Call completed! Duration: ${elapsedSeconds / 60}m ${elapsedSeconds % 60}s | Earnings: ₹${String.format("%.2f", totalEarnings)}",
                Toast.LENGTH_LONG
            ).show()
        } else {
            Toast.makeText(this, "Call ended - User didn't join", Toast.LENGTH_SHORT).show()
        }

        Handler(Looper.getMainLooper()).postDelayed({
            finish()
        }, 2000)
    }

    private fun updateCallEndStatus() {
        val endTime = Timestamp.now()
        val elapsedSeconds = if (callStartTime > 0) {
            (System.currentTimeMillis() - callStartTime) / 1000
        } else {
            0L
        }
        val totalAmount = (elapsedSeconds / 60) * AppConstants.PAYMENT_RATE_PER_MINUTE

        val updates = hashMapOf<String, Any>(
            "status" to "ended",
            "callEndTime" to endTime,
            "totalAmount" to totalAmount,
            "duration" to elapsedSeconds,
            "userJoined" to isUserJoined // Track if user actually joined
        )

        db.collection("videoCalls")
            .document(currentCallId)
            .update(updates)
            .addOnSuccessListener {
                Log.d("AdvisorCall", "Call end status updated successfully")
            }
            .addOnFailureListener { e ->
                Log.e("AdvisorCall", "Failed to update call end status: ${e.message}")
            }
    }

    // Agora Event Listeners - MODIFIED
    override fun onJoinChannelSuccess(channel: String, uid: Int, elapsed: Int) {
        runOnUiThread {
            isCallActive = true
            localUid = uid
            // DON'T start timer here - wait for user to join
            updateCallStatus("Waiting for user to join...")
            updateCallStatusInFirestore()
            binding.tvConnectionStatus.visibility = android.view.View.GONE

            // Make sure local video is visible
            binding.localVideoView.visibility = android.view.View.VISIBLE

            Log.d("AdvisorCall", "Advisor joined channel: $channel, UID: $uid - Waiting for user...")
            Toast.makeText(this, "Waiting for user to join...", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onUserJoined(uid: Int) {
        runOnUiThread {
            Log.d("AdvisorCall", "Remote user joined: $uid - Starting call timer")
            remoteUid = uid
            isUserJoined = true // MARK: User has joined

            // Setup remote video
            remoteSurfaceView = agoraManager.setupRemoteVideo(binding.remoteVideoView, uid)
            updateCallStatus("User joined the call - UID: $uid")
            binding.tvUserInfo.text = "In call with: $userName"
            binding.remoteVideoView.visibility = android.view.View.VISIBLE

            // START TIMER ONLY WHEN USER JOINS
            startCallTimer()

            Toast.makeText(this, "User joined the call! Timer started.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onUserOffline(uid: Int, reason: Int) {
        runOnUiThread {
            updateCallStatus("User left the call")
            isUserJoined = false
            Log.d("AdvisorCall", "User offline: $uid, reason: $reason")

            // Stop timer
            callTimer?.cancel()

            // End call after delay
            Handler(Looper.getMainLooper()).postDelayed({
                actuallyEndCall()
            }, 2000)
        }
    }

    override fun onLeaveChannel(stats: RtcStats) {
        Log.d("AdvisorCall", "Left channel: duration=${stats.totalDuration}ms")
    }

    override fun onError(err: Int) {
        runOnUiThread {
            val errorMsg = when (err) {
                io.agora.rtc2.Constants.ERR_NOT_INITIALIZED -> "SDK not initialized"
                io.agora.rtc2.Constants.ERR_INVALID_ARGUMENT -> "Invalid argument"
                io.agora.rtc2.Constants.ERR_JOIN_CHANNEL_REJECTED -> "Join channel rejected"
                io.agora.rtc2.Constants.ERR_LEAVE_CHANNEL_REJECTED -> "Leave channel rejected"
                else -> "Error code: $err"
            }
            showError("Video call error: $errorMsg")
            Log.e("AdvisorCall", "Agora error: $errorMsg ($err)")
        }
    }

    // NEW: Enhanced remote video state handling with profile image
    override fun onRemoteVideoStateChanged(uid: Int, state: Int, reason: Int, elapsed: Int) {
        runOnUiThread {
            Log.d("AdvisorCall", "Remote video state changed - UID: $uid, State: $state, Reason: $reason")

            when (state) {
                io.agora.rtc2.Constants.REMOTE_VIDEO_STATE_STARTING -> {
                    updateCallStatus("User video starting...")
                    binding.remoteVideoView.visibility = android.view.View.VISIBLE
                    binding.ivUserProfile.visibility = android.view.View.GONE // Hide profile when video starts
                }
                io.agora.rtc2.Constants.REMOTE_VIDEO_STATE_DECODING -> {
                    updateCallStatus("User video active")
                    binding.remoteVideoView.visibility = android.view.View.VISIBLE
                    binding.ivUserProfile.visibility = android.view.View.GONE // Hide profile
                    Toast.makeText(this, "User video is now active", Toast.LENGTH_SHORT).show()
                }
                io.agora.rtc2.Constants.REMOTE_VIDEO_STATE_FROZEN -> {
                    updateCallStatus("User video frozen")
                }
                io.agora.rtc2.Constants.REMOTE_VIDEO_STATE_STOPPED -> {
                    updateCallStatus("User video stopped")
                    binding.remoteVideoView.visibility = android.view.View.GONE

                    // SHOW PROFILE IMAGE WHEN VIDEO IS STOPPED
                    if (userProfileImage != null) {
                        binding.ivUserProfile.visibility = android.view.View.VISIBLE
                        Glide.with(this)
                            .load(userProfileImage)
                            .placeholder(R.drawable.user)
                            .into(binding.ivUserProfile)
                        Toast.makeText(this, "User turned off video - Showing profile", Toast.LENGTH_SHORT).show()
                    } else {
                        binding.ivUserProfile.visibility = android.view.View.GONE
                    }
                }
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

    override fun onDestroy() {
        super.onDestroy()

        // Clean up timers
        callTimer?.cancel()
        callTimer = null

        // Clean up views
        localSurfaceView?.let {
            binding.localVideoView.removeView(it)
        }
        remoteSurfaceView?.let {
            binding.remoteVideoView.removeView(it)
        }

        // Clean up draggable container
        draggableLocalVideoContainer?.setOnTouchListener(null)

        // Destroy Agora engine
        try {
            agoraManager.destroy()
        } catch (e: Exception) {
            Log.e("AdvisorCall", "Error destroying Agora: ${e.message}")
        }

        if (callStartTime > 0) {
            Log.d("AdvisorCall", "AdvisorVideoCallActivity destroyed - Call duration: ${(System.currentTimeMillis() - callStartTime) / 1000}s")
        } else {
            Log.d("AdvisorCall", "AdvisorVideoCallActivity destroyed - User never joined")
        }
    }

}