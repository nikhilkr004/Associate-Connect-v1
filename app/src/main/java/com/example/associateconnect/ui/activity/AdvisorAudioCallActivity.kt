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

        if (currentCallId.isEmpty()) {
            Toast.makeText(this, "Call ID not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        initializeUI()
        checkPermissionsAndInitialize()
        fetchUserDetails(bookingRequestId)
        setupCallControls()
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
                zegoManager.setSpeaker(false) // Default to Earpiece logic, or Speaker? Usually earpiece for calls, speaker for video.
                // Let's default to Speaker for "Audio Call UI" style or Earpiece? 
                // Phones usually default to Earpiece. Let's start with Speaker OFF (Earpiece).
                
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
            db.collection("bookingRequests").document(bookingRequestId).get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        userName = document.getString("userName") ?: "User"
                        userProfileImage = document.getString("userProfileImage")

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
            "advisorJoined" to true,
            "callType" to "AUDIO"
        )
        db.collection("videoCalls").document(currentCallId).update(updates)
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
        callTimer = Timer()
        callTimer?.scheduleAtFixedRate(object : TimerTask() {
            override fun run() {
                runOnUiThread {
                    updateCallTimer()
                }
            }
        }, 1000, 1000)
        Log.d("AdvisorAudio", "Timer started")
    }

    private fun updateCallTimer() {
        val elapsedSeconds = (System.currentTimeMillis() - callStartTime) / 1000
        val minutes = elapsedSeconds / 60
        val seconds = elapsedSeconds % 60
        binding.tvTimer.text = String.format("%02d:%02d", minutes, seconds)
        
        // Calculate dynamic earnings if needed to show
        val earnings = (elapsedSeconds / 60.0) * AppConstants.PAYMENT_RATE_PER_MINUTE
        // binding.tvEarningStatus.text = "Earned: ₹${String.format("%.2f", earnings)}"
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
        
        if (callStartTime > 0) {
            val elapsedSeconds = (System.currentTimeMillis() - callStartTime) / 1000
            val totalEarnings = (elapsedSeconds / 60.0) * AppConstants.PAYMENT_RATE_PER_MINUTE
            Toast.makeText(this, "Call Ended. Earned: ₹${String.format("%.2f", totalEarnings)}", Toast.LENGTH_LONG).show()
        } else {
             Toast.makeText(this, "Call Ended", Toast.LENGTH_SHORT).show()
        }

        Handler(Looper.getMainLooper()).postDelayed({ finish() }, 1000)
    }

    private fun updateCallEndStatus() {
        val endTime = Timestamp.now()
        val elapsedSeconds = if (callStartTime > 0) (System.currentTimeMillis() - callStartTime) / 1000 else 0L
        val totalAmount = (elapsedSeconds / 60.0) * AppConstants.PAYMENT_RATE_PER_MINUTE

        val updates = hashMapOf<String, Any>(
            "status" to "ended",
            "callEndTime" to endTime,
            "totalAmount" to totalAmount,
            "duration" to elapsedSeconds,
            "userJoined" to isUserJoined
        )

        db.collection("videoCalls").document(currentCallId).update(updates)
        
        // Update Booking
        val bookingRequestId = intent.getStringExtra("BOOKING_REQUEST_ID") ?: ""
        val bookingCategory = intent.getStringExtra("BOOKING_CATEGORY") ?: "Instant"
        if (bookingRequestId.isNotEmpty()) {
             val bookingRepository = com.example.associateconnect.data.repository.BookingRepository()
             lifecycleScope.launch {
                 val isInstant = bookingCategory == "Instant"
                 bookingRepository.markBookingAsCompleted(bookingRequestId, elapsedSeconds, isInstant)
             }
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
