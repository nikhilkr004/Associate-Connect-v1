package com.example.associateconnect.ui.fragments

import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.ui.adapters.ChatAdapter
import com.example.associateconnect.data.model.ChatMessage
import com.example.associateconnect.R
import com.example.associateconnect.data.repository.StorageRepository
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import java.util.UUID

class ChatBottomSheetFragment(
    private val callId: String,
    private val currentAdvisorId: String
) : BottomSheetDialogFragment() {

    private lateinit var rvChatMessages: RecyclerView
    private lateinit var etMessageInput: EditText
    private lateinit var btnSendMessage: ImageButton
    private lateinit var btnAttachImage: ImageButton
    private lateinit var btnAttachDoc: ImageButton
    private lateinit var tvEmptyChat: TextView
    private lateinit var chatAdapter: ChatAdapter

    private lateinit var firestore: FirebaseFirestore
    private lateinit var storageRepository: StorageRepository
    private var messagesListener: ListenerRegistration? = null
    
    // Pick Image
    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            uploadFile(uri, "image")
        }
    }

    // Pick Document
    private val pickDocument = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            uploadFile(uri, "document")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_chat_bottom_sheet, container, false)
        
        firestore = FirebaseFirestore.getInstance()
        storageRepository = StorageRepository(requireContext())
        
        initViews(view)
        setupRecyclerView()
        setupListeners()
        listenForMessages()
        
        return view
    }

    override fun onStart() {
        super.onStart()
        // Expand to 80% height
        val dialog = dialog as BottomSheetDialog
        val bottomSheet = dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        if (bottomSheet != null) {
            val behavior = BottomSheetBehavior.from(bottomSheet)
            val displayMetrics = resources.displayMetrics
            val height = (displayMetrics.heightPixels * 0.8).toInt()
            behavior.peekHeight = height
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            
            // Optional: Set max height
            bottomSheet.layoutParams.height = height
        }
    }

    private fun initViews(view: View) {
        rvChatMessages = view.findViewById(R.id.rvChatMessages)
        etMessageInput = view.findViewById(R.id.etMessageInput)
        btnSendMessage = view.findViewById(R.id.btnSendMessage)
        btnAttachImage = view.findViewById(R.id.btnAttachImage)
        btnAttachDoc = view.findViewById(R.id.btnAttachDoc)
        tvEmptyChat = view.findViewById(R.id.tvEmptyChat)
    }

    private fun setupRecyclerView() {
        chatAdapter = ChatAdapter(requireContext(), currentAdvisorId) { message ->
            // Long click listener for deleting messages
            if (message.senderId == currentAdvisorId) {
                showDeleteConfirmation(message)
            }
        }
        rvChatMessages.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true // Start from bottom
        }
        rvChatMessages.adapter = chatAdapter
    }

    private fun setupListeners() {
        btnSendMessage.setOnClickListener {
            val content = etMessageInput.text.toString().trim()
            if (content.isNotEmpty()) {
                sendMessage(content, "text")
                etMessageInput.text.clear()
            }
        }

        btnAttachImage.setOnClickListener {
            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        btnAttachDoc.setOnClickListener {
            pickDocument.launch("application/pdf") // Or "*/*" for any file
        }
    }

    private fun sendMessage(content: String, type: String, name: String = "") {
        val messageId = UUID.randomUUID().toString()
        val message = ChatMessage(
            messageId = messageId,
            senderId = currentAdvisorId,
            content = content,
            type = type,
            name = name,
            timestamp = Timestamp.now()
        )

        firestore.collection("videoCalls")
            .document(callId)
            .collection("messages")
            .document(messageId)
            .set(message)
            .addOnFailureListener {
                Toast.makeText(context, "Failed to send message", Toast.LENGTH_SHORT).show()
            }
    }

    private fun uploadFile(uri: Uri, type: String) {
        Toast.makeText(context, "Uploading...", Toast.LENGTH_SHORT).show()
        
        storageRepository.uploadFile(uri, type) { downloadUrl ->
            if (downloadUrl != null) {
                val name = if (type == "document") getFileName(uri) else ""
                sendMessage(downloadUrl, type, name)
            } else {
                Toast.makeText(context, "Upload failed", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun getFileName(uri: Uri): String {
        // Simple fallback name, the repository actually handles name extraction for unique path, 
        // but here we want a display name. We can query content resolver again or pass it back from repo.
        // For simplicity, let's just get last segment or "Document"
        return uri.lastPathSegment ?: "Document"
    }

    private fun listenForMessages() {
        messagesListener = firestore.collection("videoCalls")
            .document(callId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshots, e ->
                if (e != null) {
                    return@addSnapshotListener
                }

                if (snapshots != null && !snapshots.isEmpty) {
                    val messages = snapshots.toObjects(ChatMessage::class.java)
                    chatAdapter.setMessages(messages)
                    tvEmptyChat.visibility = View.GONE
                    rvChatMessages.scrollToPosition(messages.size - 1)
                } else {
                    chatAdapter.setMessages(emptyList())
                    tvEmptyChat.visibility = View.VISIBLE
                }
            }
    }

    private fun showDeleteConfirmation(message: ChatMessage) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete Message")
            .setMessage("Are you sure you want to delete this message?")
            .setPositiveButton("Delete") { _, _ ->
                firestore.collection("videoCalls")
                    .document(callId)
                    .collection("messages")
                    .document(message.messageId)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(context, "Message deleted", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "Failed to delete", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        messagesListener?.remove()
    }
}
