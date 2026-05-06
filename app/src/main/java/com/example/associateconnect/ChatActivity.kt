package com.example.associateconnect

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.bumptech.glide.Glide
import com.example.associateconnect.AppConstants
import com.example.associateconnect.PreferencesHelper.ZegoCallManager
import com.example.associateconnect.R
import com.example.associateconnect.data.model.ChatMessage
import com.example.associateconnect.data.repository.StorageRepository
import com.example.associateconnect.databinding.ActivityChatBinding
import com.example.associateconnect.ui.adapters.ChatAdapter
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import im.zego.zegoexpress.constants.ZegoPlayerState
import im.zego.zegoexpress.constants.ZegoRoomStateChangedReason
import im.zego.zegoexpress.constants.ZegoUpdateType
import im.zego.zegoexpress.entity.ZegoUser
import org.json.JSONObject
import java.io.File
import java.util.Timer
import java.util.TimerTask
import java.util.UUID

class ChatActivity : AppCompatActivity(), ZegoCallManager.ZegoEventListener {

    private val binding by lazy { ActivityChatBinding.inflate(layoutInflater) }
    
    // Firebase
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var storageRepository: StorageRepository
    
    // Call Data
    private var currentCallId: String = ""
    private var collectionName: String = "videoCalls"
    private var channelName: String = ""
    private var advisorId: String = ""
    private var studentId: String = ""
    private var userName: String = ""
    private var userProfileImage: String? = null
    private var isAdvisor = false // Role Detection Flag
    private var remoteUserId: String = ""
    private var callType: String = "VIDEO" // "AUDIO" or "VIDEO"
    private var bookingCategory: String = "Instant"
    private var advisorProfileImage: String? = null // To cache in chat doc
    private var sessionDurationSeconds: Long = 0
    private var fixedSessionAmount: Double = 0.0
    private val bookingRepository by lazy { com.example.associateconnect.data.repository.BookingRepository() }
    private var bookingId: String = ""
    
    // History Mode
    private var isHistoryMode = false
    
    // Zego & Timer
    private lateinit var zegoManager: ZegoCallManager
    private var callStartTime: Long = 0
    private var callTimer: Timer? = null
    private var heartbeatTimer: Timer? = null
    private var isUserJoined = false
    private var isCallActive = false
    private var remainingSeconds: Long = 0
    
    // Chat
    private lateinit var chatAdapter: ChatAdapter
    private var messagesListener: ListenerRegistration? = null
    private var typingHandler = Handler(Looper.getMainLooper())
    private var isTyping = false

    // Audio Recording
    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null
    private var isRecording = false

    // Pick Image
    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) uploadFile(uri, "image")
    }

    // Pick Document
    private val pickDocument = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadFile(uri, "document")
    }
    
    // Permission
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.all { it }) {
            initializeZego()
        } else {
             Toast.makeText(this, "Permissions required for call", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        advisorId = auth.currentUser?.uid ?: ""
        storageRepository = StorageRepository(this)
        
        // Get Intent Data
        currentCallId = intent.getStringExtra("CALL_ID") ?: ""
        channelName = intent.getStringExtra("CHANNEL_NAME") ?: AppConstants.DEFAULT_CHANNEL_NAME
        studentId = intent.getStringExtra("receiverId") ?: "" // User ID
        bookingCategory = intent.getStringExtra("BOOKING_CATEGORY") ?: "Instant"
        callType = intent.getStringExtra("CALL_TYPE") ?: "VIDEO"
        sessionDurationSeconds = intent.getLongExtra("SESSION_DURATION", 1800)
        fixedSessionAmount = intent.getDoubleExtra("SESSION_AMOUNT", 0.0)
        // Robust ID check
        bookingId = intent.getStringExtra("BOOKING_ID") ?: intent.getStringExtra("BOOKING_REQUEST_ID") ?: currentCallId
        
        // Determine Collection Name
        collectionName = when (callType.lowercase()) {
            "video", "video_call", "video call" -> "videoCalls"
            "audio", "audio_call", "audio call" -> "audioCalls"
            "chat", "message" -> "chats"
            else -> "videoCalls"
        }
        
        // History Mode Check
        isHistoryMode = intent.getBooleanExtra("IS_HISTORY", false)
        
        // Urgency / Scheduled Rule
        val urgencyLevel = intent.getStringExtra("urgencyLevel") ?: ""
        if (urgencyLevel == "Scheduled") {
             bookingCategory = "Scheduled"
             if (sessionDurationSeconds == 0L) sessionDurationSeconds = 1800
        }

        userName = intent.getStringExtra("advisorName") ?: "User"
        
        // Fetch current advisor's image for caching
        val currentAdvisor = auth.currentUser
        if (currentAdvisor != null) {
            db.collection("advisors").document(currentAdvisor.uid).get().addOnSuccessListener { doc ->
                if (doc.exists()) {
                     advisorProfileImage = doc.getString("profileImage")    
                }
            }
        }
        
        // Role Detection & User Details Fetch
        checkUserRoleAndFetchDetails()


        if (currentCallId.isEmpty()) {
            Toast.makeText(this, "Error: Missing Call ID", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupUI()
        setupListeners()
        setupRecyclerView()
        
        // Only init Zego if NOT history mode
        if (!isHistoryMode) {
            checkPermissionsAndInitialize()
            listenForTypingStatus()
        } else {
            // History Mode specific setup
            binding.layoutInput.visibility = View.GONE
            binding.tvUserStatus.text = "Chat History"
            
            // Try extracting totalAmount if passed, or fetch
            val totalAmount = intent.getDoubleExtra("TOTAL_AMOUNT", 0.0)
            if (totalAmount > 0) {
                 binding.tvTimer.visibility = View.VISIBLE
                 binding.tvTimer.text = "Earnings: ₹${String.format("%.2f", totalAmount)}"
            } else {
                 // Fetch amount if needed logic here or just hide
                 binding.tvTimer.visibility = View.GONE 
            }
        }
        
        // Listeners for Chat (Always listen to load messages)
        listenForMessages()
        
        // Force Status Bar Visible (White Icons on Black)
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.statusBarColor = android.graphics.Color.BLACK
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
    }
    
    private fun setupUI() {
        if (!isHistoryMode) {
             binding.tvUserStatus.text = "Waiting for user..."
             if (bookingCategory == "Scheduled") {
                  binding.tvTimer.visibility = View.VISIBLE
                  binding.tvTimer.text = "Scheduled"
             }
             com.example.associateconnect.DialogUtils.showLoadingDialog(this, "Waiting for user to join...")
        }
    }

    private fun checkUserRoleAndFetchDetails() {
        val uid = auth.currentUser?.uid ?: return
        
        // Check if current user is an Advisor
        db.collection("advisors").document(uid).get().addOnSuccessListener { doc ->
            isAdvisor = doc.exists()
            Log.d("ChatActivity", "Role Identity: isAdvisor=$isAdvisor")
            
            // Now fetch call details
            fetchCallDetails()
        }.addOnFailureListener {
            // Default to Student if check fails (Safety)
            isAdvisor = false
            fetchCallDetails()
        }
    }

    private fun fetchCallDetails() {
         db.collection(collectionName).document(currentCallId).get().addOnSuccessListener { doc ->
             if (doc.exists()) {
                  // Resolve ID based on Role
                  if (isAdvisor) {
                      remoteUserId = doc.getString("userId") ?: ""
                      if (remoteUserId.isEmpty()) remoteUserId = studentId // Fallback to Intent Data
                      
                      // Ensure UI shows Earnings
                      if (isHistoryMode) {
                        val amount = doc.getDouble("totalAmount") ?: 0.0
                        binding.tvTimer.text = "Earnings: ₹${String.format("%.2f", amount)}"
                      }
                  } else {
                      remoteUserId = doc.getString("advisorId") ?: ""
                      if (remoteUserId.isEmpty()) remoteUserId = advisorId // Fallback
                      // Ensure UI shows Spending (or hidden)
                  }
                  
                  Log.d("ChatActivity", "Fetching details for Remote User ID: $remoteUserId (Role: ${if(isAdvisor) "Advisor" else "User"})")

                  if (remoteUserId.isNotEmpty()) {
                       fetchRemoteUserDetails()
                  } else {
                      Log.e("ChatActivity", "Remote User ID is empty! Cannot fetch details.")
                  }
                  
                  // Also start listener here just in case user details fetch is slow but document exists
                  if (!isHistoryMode) {
                       listenForCallStatus()
                  }
             } else {
                 Log.d("ChatActivity", "Document does not exist. Creating new chat document.")
                 // Document missing! We must create it to avoid infinite loading.
                 // Use Intent data primarily
                 remoteUserId = if (isAdvisor) studentId else advisorId
                 
                 if (remoteUserId.isNotEmpty()) {
                     fetchRemoteUserDetails()
                 }
                 
                 // Create Document Immediately
                 if (!isHistoryMode) {
                     updateCallStatusInFirestore() // This creates the doc and sets status
                     listenForCallStatus() // Start listening
                 }
             }
         }
    }

    private fun fetchRemoteUserDetails() {
       val collection = if (isAdvisor) "users" else "advisors"
       db.collection(collection).document(remoteUserId).get().addOnSuccessListener { userDoc ->
           if (userDoc.exists()) {
                 // Robust Name Fetching
                 val fetchedName = userDoc.getString("name") 
                     ?: userDoc.getString("basicInfo.name") 
                     ?: userDoc.getString("userName") 
                     ?: "User"
                     
                 userName = fetchedName

                 // Robust Image Fetching
                 val fetchedImage = userDoc.getString("profileImage") 
                     ?: userDoc.getString("basicInfo.profileImage")
                     ?: userDoc.getString("userProfileImage")
                     
                 userProfileImage = fetchedImage
                 
                 Log.d("ChatActivity", "Fetched User Details - Name: $userName, Image: $userProfileImage")
                 
                 binding.tvUserName.text = userName
                 
                 if (!userProfileImage.isNullOrEmpty()) {
                     Glide.with(this)
                         .load(userProfileImage)
                         .placeholder(R.drawable.user)
                         .into(binding.ivUserProfile)
                 }
                 
                 updateAdapterProfileImages()
                 
                 // Ensure session is tracked for payment even if Zego fails
                 if (!isHistoryMode) {
                    // We might not need to call this AGAIN if we just created it, but it updates join status safest
                    updateCallStatusInFirestore()
                 }
           } else {
               Log.e("ChatActivity", "User document does not exist for ID: $remoteUserId")
           }
       }.addOnFailureListener { e ->
           Log.e("ChatActivity", "Failed to fetch user details: ${e.message}")
       }
    }


      

    private fun updateAdapterProfileImages() {
        if (::chatAdapter.isInitialized) {
            chatAdapter = ChatAdapter(
                context = this,
                currentUserId = advisorId,
                senderProfileImage = advisorProfileImage ?: "",
                receiverProfileImage = userProfileImage ?: ""
            ) { message ->
                // Long click actions
            }
            binding.rvChatMessages.adapter = chatAdapter
            listenForMessages()
        }
    }

    private fun setupListeners() {
        // Back Button
        binding.btnBack.setOnClickListener {
             onBackPressed()
        }

        if (isHistoryMode) return // No listeners needed for input

        binding.btnSendMessage.setOnClickListener {
            val text = binding.etMessageInput.text.toString().trim()
            if (text.isNotEmpty()) {
                sendMessage(text, "text")
                binding.etMessageInput.text.clear()
            }
        }
        
        binding.btnAttach.setOnClickListener { showAttachmentOptions() }

        binding.btnMic.setOnTouchListener { _, event ->
             when (event.action) {
                 MotionEvent.ACTION_DOWN -> {
                     startRecording()
                     true
                 }
                 MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                     stopRecordingAndSend()
                     true
                 }
                 else -> false
             }
        }
        
        binding.etMessageInput.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val hasText = !s.isNullOrEmpty()
                binding.btnMic.visibility = if (hasText) View.GONE else View.VISIBLE
                binding.btnSendMessage.visibility = if (hasText) View.VISIBLE else View.GONE
                
                updateTypingStatus(true)
                typingHandler.removeCallbacksAndMessages(null)
                typingHandler.postDelayed({ updateTypingStatus(false) }, 2000)
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }
    
    private fun showAttachmentOptions() {
        val options = arrayOf("Image", "Document (PDF)")
        AlertDialog.Builder(this)
            .setTitle("Send Attachment")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    1 -> pickDocument.launch("application/pdf")
                }
            }
            .show()
    }
    
    private fun setupRecyclerView() {
        chatAdapter = ChatAdapter(
            context = this,
            currentUserId = advisorId,
            senderProfileImage = advisorProfileImage ?: "",
            receiverProfileImage = userProfileImage ?: ""
        ) { message ->
             // Long click actions
        }
        binding.rvChatMessages.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        binding.rvChatMessages.adapter = chatAdapter
    }

    // --- Zego / Call Logic ---
    
    private fun checkPermissionsAndInitialize() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            initializeZego()
        } else {
             requestPermissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA))
        }
    }

    private fun initializeZego() {
        try {
            zegoManager = ZegoCallManager(this, this)
            val initialized = zegoManager.initializeEngine(AppConstants.ZEGO_APP_ID, AppConstants.ZEGO_APP_SIGN)
            if (initialized) {
                 zegoManager.enableCamera(false)
                 zegoManager.muteMicrophone(false)
                 
                 val userId = advisorId
                 val name = "Advisor"
                 zegoManager.joinRoom(channelName, userId, name)
                 
                 updateCallStatusInFirestore()
            }
        } catch (e: Exception) {
            Log.e("ChatActivity", "Zego Init Failed: ${e.message}")
        }
    }
    
    private fun updateCallStatusInFirestore() {
        // Determine rate based on booking category
        val ratePerMinute = if (bookingCategory == "Scheduled") {
            fixedSessionAmount
        } else {
            AppConstants.PAYMENT_RATE_PER_MINUTE
        }
        
        val updates = hashMapOf<String, Any>(
            "status" to "ongoing",
            "callStartTime" to Timestamp.now(),
            "startTime" to Timestamp.now(),
            "lastHeartbeat" to Timestamp.now(),
            "bookingId" to bookingId, // 🔥 CRITICAL
            "ratePerMinute" to ratePerMinute,
            "advisorId" to (if (isAdvisor) auth.currentUser?.uid ?: "" else advisorId), 
            "userId" to studentId, // Ensure student ID is preserved or set
            "callerId" to (auth.currentUser?.uid ?: ""), // 🔥 CRITICAL for Notification
            "receiverId" to studentId // 🔥 CRITICAL for Notification
        )

        // Conditional Join Status
        if (isAdvisor) {
            updates["advisorJoined"] = true
        } else {
            updates["userJoined"] = true
        }

        db.collection(collectionName).document(currentCallId)
            .set(updates, com.google.firebase.firestore.SetOptions.merge()) // 🔥 CRITICAL: Use .set() not .update()
            .addOnSuccessListener {
                Log.d("ChatActivity", "Chat document created/updated with bookingId & join status")
            }
            .addOnFailureListener { e ->
                Log.e("ChatActivity", "Failed to create chat document: ${e.message}")
            }
        
        // Start heartbeat timer
        startHeartbeat()
    }
    
    private fun startHeartbeat() {
        heartbeatTimer?.cancel()
        heartbeatTimer = Timer()
        heartbeatTimer?.scheduleAtFixedRate(object : TimerTask() {
            override fun run() {
                db.collection(collectionName).document(currentCallId)
                    .update("lastHeartbeat", com.google.firebase.firestore.FieldValue.serverTimestamp())
                    .addOnFailureListener { e ->
                        Log.e("ChatActivity", "Heartbeat failed: ${e.message}")
                    }
            }
        }, 30000, 30000) // Every 30 seconds
    }

    private fun listenForCallStatus() {
        if (isHistoryMode) return

        db.collection(collectionName).document(currentCallId)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e("ChatActivity", "Listen failed: ${e.message}")
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    // Check if the OTHER party has joined
                    val otherPartyJoined = if (isAdvisor) {
                        snapshot.getBoolean("userJoined") == true
                    } else {
                        snapshot.getBoolean("advisorJoined") == true
                    }

                    if (otherPartyJoined && !isUserJoined) {
                        isUserJoined = true
                        runOnUiThread {
                            binding.tvUserStatus.text = "Online"
                            binding.tvUserStatus.setTextColor(android.graphics.Color.parseColor("#4CAF50"))
                            com.example.associateconnect.DialogUtils.hideLoadingDialog() // Dismiss dialog!
                            Toast.makeText(this, "Connected!", Toast.LENGTH_SHORT).show()
                            startCallTimer()
                        }
                    }
                    
                    // Also update status text if needed based on "status" field
                    val status = snapshot.getString("status")
                    if (status == "ended") {
                         if (isCallActive) {
                             Toast.makeText(this, "Session ended by other user", Toast.LENGTH_LONG).show()
                             finish()
                         }
                    }
                }
            }
    }

    // --- Chat Logic ---

    private fun sendMessage(content: String, type: String, name: String = "") {
        val messageId = UUID.randomUUID().toString()
        val timestamp = Timestamp.now()
        val message = ChatMessage(
            messageId = messageId,
            senderId = advisorId,
            content = content,
            type = type,
            name = name,
            timestamp = timestamp
        )
        
        // 1. Add Message to Subcollection
        db.collection(collectionName).document(currentCallId)
            .collection("messages").document(messageId)
            .set(message)
            
        // 2. Update Parent Document (videoCalls) for List View
        // We set lastMessage, lastMessageTime, and maybe participant info if missing
        val lastMsgContent = if (type == "text") content else if (type == "image") "Sent an image" else if (type == "audio") "Sent an audio" else "Sent a file"
        
        val updates = hashMapOf<String, Any>(
            "lastMessage" to lastMsgContent,
            "lastMessageTime" to timestamp,
            "participants" to listOf(advisorId, studentId) // Ensure participants are set for querying
        )
        
        if (!advisorProfileImage.isNullOrEmpty()) {
            updates["advisorImage"] = advisorProfileImage ?: ""
            updates["advisorName"] = "Advisor" // Or fetch name too if needed, but usually known
        }
        db.collection(collectionName).document(currentCallId).update(updates)
    }
    
    private fun uploadFile(uri: Uri, type: String) {
        Toast.makeText(this, "Uploading...", Toast.LENGTH_SHORT).show()
        storageRepository.uploadFile(uri, type) { url ->
            if (url != null) {
                val name = if (type == "document") "Document" else ""
                sendMessage(url, type, name)
            } else {
                Toast.makeText(this, "Upload Failed", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun listenForMessages() {
        messagesListener = db.collection(collectionName).document(currentCallId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshots, e ->
                if (e != null) {
                    Log.e("ChatActivity", "Listen failed: ${e.message}")
                    return@addSnapshotListener
                }
                
                if (snapshots != null) {
                    val messages = snapshots.toObjects(ChatMessage::class.java)
                    chatAdapter.setMessages(messages)
                    if (messages.isNotEmpty()) {
                        binding.rvChatMessages.scrollToPosition(messages.size - 1)
                    }
                }
            }
    }
    
    private fun updateTypingStatus(isTyping: Boolean) {
         if (this.isTyping != isTyping) {
             this.isTyping = isTyping
         }
    }
    
    private fun listenForTypingStatus() {
    }

    // --- Audio Recording ---
    
    private fun startRecording() {
         try {
             audioFile = File(externalCacheDir, "audio_message_${System.currentTimeMillis()}.3gp")
             mediaRecorder = MediaRecorder().apply {
                 setAudioSource(MediaRecorder.AudioSource.MIC)
                 setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                 setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                 setOutputFile(audioFile?.absolutePath)
                 prepare()
                 start()
             }
             isRecording = true
             Toast.makeText(this, "Recording...", Toast.LENGTH_SHORT).show()
         } catch (e: Exception) {
             Log.e("ChatActivity", "Recording failed: ${e.message}")
         }
    }
    
    private fun stopRecordingAndSend() {
        if (!isRecording) return
        
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
            mediaRecorder = null
            isRecording = false
            
            audioFile?.let { file ->
                val uri = Uri.fromFile(file)
                uploadFile(uri, "audio")
            }
            
        } catch (e: Exception) {
             Log.e("ChatActivity", "Stop Recording failed: ${e.message}")
        }
    }

    // --- Timer & Zego Events ---
    
    override fun onRoomUserUpdate(roomID: String, updateType: ZegoUpdateType, userList: ArrayList<ZegoUser>) {
         runOnUiThread {
             if (updateType == ZegoUpdateType.ADD) {
                 if (userList.isNotEmpty()) {
                     isUserJoined = true
                     binding.tvUserStatus.text = "Online"
                     startCallTimer()
                     com.example.associateconnect.DialogUtils.hideLoadingDialog()
                     Toast.makeText(this, "User joined!", Toast.LENGTH_SHORT).show()
                 }
             } else if (updateType == ZegoUpdateType.DELETE) {
                  isUserJoined = false
                  binding.tvUserStatus.text = "User left"
             }
         }
    }
    
    private fun startCallTimer() {
        if (isHistoryMode) return 
        
        callTimer?.cancel()
        callStartTime = System.currentTimeMillis()
        binding.tvTimer.visibility = View.VISIBLE
        
        callTimer = Timer()
        if (bookingCategory == "Scheduled" && sessionDurationSeconds > 0) {
            var remaining = sessionDurationSeconds
            callTimer?.scheduleAtFixedRate(object : TimerTask() {
                override fun run() {
                    remaining--
                    runOnUiThread {
                        if (isDestroyed) return@runOnUiThread
                        val text = if (remaining > 60) (remaining / 60).toString() else remaining.toString()
                        binding.tvTimer.text = text
                        if (remaining <= 0L) {
                            cancel()
                            showEndCallConfirmation("Session Time Completed")
                        }
                    }
                }
            }, 1000, 1000)
        } else {
            callTimer?.scheduleAtFixedRate(object : TimerTask() {
                override fun run() {
                    runOnUiThread {
                        if (isDestroyed) return@runOnUiThread
                        val elapsed = (System.currentTimeMillis() - callStartTime) / 1000
                        val min = elapsed / 60
                        val sec = elapsed % 60
                        binding.tvTimer.text = String.format("%02d:%02d", min, sec)
                    }
                }
            }, 1000, 1000)
        }
    }

    override fun onRoomStateChanged(roomID: String, reason: ZegoRoomStateChangedReason, errorCode: Int, extendedData: JSONObject) {}
    override fun onRoomStreamUpdate(roomID: String, updateType: ZegoUpdateType, streamList: ArrayList<im.zego.zegoexpress.entity.ZegoStream>, extendedData: JSONObject) {}
    override fun onRemoteCameraStateUpdate(streamID: String, state: ZegoPlayerState, errorCode: Int, extendedData: JSONObject) {}

    // --- Cleanup ---
    
    override fun onDestroy() {
        super.onDestroy()
        messagesListener?.remove()
        callTimer?.cancel()
        heartbeatTimer?.cancel()
        if (::zegoManager.isInitialized && !isHistoryMode) {
             zegoManager.leaveRoom(channelName)
        }
    }
    
    override fun onBackPressed() {
        if (isUserJoined && !isHistoryMode) {
            showEndCallConfirmation()
        } else {
            super.onBackPressed()
        }
    }
    
    private fun showEndCallConfirmation(message: String = "Are you sure you want to end this session?") {
         com.example.associateconnect.DialogUtils.showEndSessionDialog(this) {
             endCallLogic()
         }
    }
    
    private fun endCallLogic() {
         isCallActive = false
         val endTime = Timestamp.now()
         var duration = 0L
         if (callStartTime > 0) duration = (System.currentTimeMillis() - callStartTime) / 1000
         
         // Calculate Earnings Locally for UX (Server is source of truth)
         // Check if Scheduled (Fixed) or Instant (Rate * Time)
         val estimatedEarnings = if (bookingCategory == "Scheduled") {
             fixedSessionAmount
         } else {
             val minutes = Math.ceil(duration / 60.0).toInt()
             // Use locally stored rate or default
             val rate = AppConstants.PAYMENT_RATE_PER_MINUTE // We might want to use 'fixedSessionAmount' as rate holder if Instant
             val rateToUse = if (fixedSessionAmount > 0 && bookingCategory != "Scheduled") fixedSessionAmount else AppConstants.PAYMENT_RATE_PER_MINUTE 
             minutes * rateToUse
         }

         // Update call status (Cloud Function will process payment)
         val updates = hashMapOf<String, Any>(
            "status" to "ended",
            "endTime" to endTime,
            "duration" to duration,
            "endReason" to "advisor_ended",
            "completedBy" to "advisor_app",
            // Critical Fields for Payment Trigger
            "bookingId" to bookingId,
            "advisorId" to advisorId,
            "userId" to studentId
         )
         
         db.collection(collectionName).document(currentCallId)
             .update(updates)
             .addOnSuccessListener {
                 Log.d("ChatActivity", "Call ended. Cloud Function will process payment.")
                 Log.d("PAYMENT_DEBUG", "✅ [CHAT] 'ended' status written. BookingID: ${bookingId}. Cloud Function should trigger now.")
                 
                 // Show Waiting Dialog
                 val earningsDialog = com.example.associateconnect.DialogUtils.showEarningsWaitDialog(this, estimatedEarnings)
                 
                 // Start Listening for Payment Confirmation
                 listenForPaymentConfirmation(earningsDialog)
             }
             .addOnFailureListener { e ->
                 Log.e("ChatActivity", "Failed to end call: ${e.message}")
                 Log.e("PAYMENT_DEBUG", "❌ [CHAT] Failed to write 'ended' status. Payment WILL NOT trigger. Error: ${e.message}")
                 Toast.makeText(this, "Error ending session. Please check connection.", Toast.LENGTH_LONG).show()
                 // Don't finish if error, let user try again
             }

        if (::zegoManager.isInitialized) {
            zegoManager.leaveRoom(channelName)
        }
    }

    private fun listenForPaymentConfirmation(loadingDialog: android.app.Dialog) {
        // 1. Listen to Call Document for 'paymentStatus' (Preferred if Cloud Function updates it)
        val callListener = db.collection(collectionName).document(currentCallId)
            .addSnapshotListener { snapshot, e ->
                if (snapshot != null && snapshot.exists()) {
                    val paymentStatus = snapshot.getString("paymentStatus") ?: ""
                    if (paymentStatus == "COMPLETED" || paymentStatus == "SUCCESS") {
                        loadingDialog.dismiss()
                        showSuccessDialogAndFinish()
                    }
                }
            }
            
        // 2. Fallback: Listen to Transactions (Only if above fails or is slow, but usually redundant)
        // For simplicity, we'll rely on Call Document update first. 
        // Force close after 15 seconds if no response (Timeout safety)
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
}
