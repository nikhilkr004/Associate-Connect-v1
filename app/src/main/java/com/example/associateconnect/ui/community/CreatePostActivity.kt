package com.example.associateconnect.ui.community

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.core.widget.addTextChangedListener
import com.example.associateconnect.R
import com.example.associateconnect.data.Post
import com.example.associateconnect.databinding.ActivityCreatePostBinding
import com.example.associateconnect.utils.ImageCompressor
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class CreatePostActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreatePostBinding
    private lateinit var viewModel: CommunityViewModel
    private var selectedMediaUris: MutableList<Uri> = mutableListOf()
    private var selectedMediaType: String = "IMAGE"
    private var selectedSentiment: String = "BULLISH" // Default
    private var selectedCategory: String = "Mutual Funds" // Default

    private val mediaPickerLauncher = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            selectedMediaUris = uris.toMutableList()
            updateUIForSelection()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreatePostBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Status Bar
        window.statusBarColor = ContextCompat.getColor(this, android.R.color.white)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true

        viewModel = ViewModelProvider(this)[CommunityViewModel::class.java]

        setupUI()
        setupRecyclerView()
        setupListeners()
        setupObservers()
    }
    
    private fun setupUI() {
        // Set Advisor Info (Mock or from Auth)
        val user = FirebaseAuth.getInstance().currentUser
        user?.let {
            binding.tvAdvisorName.text = it.displayName ?: "Advisor"
            if (it.photoUrl != null) {
                // Glide.with(this).load(it.photoUrl).into(binding.ivProfileImage) 
                // Using placeholder or existing binding logic
            }
        }
        
        // Defaults
        updateSentimentUI()
        
        // Character count setup
        binding.etCaption.addTextChangedListener {
            val count = it?.length ?: 0
            binding.tvCharCount.text = "$count / 500 characters"
            // binding.btnPost.isEnabled = count > 0 // Maybe optional?
        }
    }
    
    private fun setupRecyclerView() {
        binding.rvMediaPreview.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
    }

    private fun updateUIForSelection() {
        if (selectedMediaUris.isNotEmpty()) {
            binding.rvMediaPreview.visibility = View.VISIBLE
            
            // Determine type from first item
            val mimeType = contentResolver.getType(selectedMediaUris[0])
            selectedMediaType = if (mimeType?.startsWith("video") == true) "VIDEO" else "IMAGE"
            
            binding.rvMediaPreview.adapter = MediaPreviewAdapter(selectedMediaUris, selectedMediaType == "VIDEO")
        }
    }

    private fun updateSentimentUI() {
        if (selectedSentiment == "BULLISH") {
            binding.tvBullish.setBackgroundResource(R.drawable.bg_bullish_selected)
            binding.tvBullish.setTextColor(ContextCompat.getColor(this, android.R.color.white))
            
            binding.tvBearish.background = null
            binding.tvBearish.setTextColor(ContextCompat.getColor(this, R.color.secondaryText)) // Gray
        } else {
            binding.tvBearish.setBackgroundResource(R.drawable.bg_bearish_selected)
            binding.tvBearish.setTextColor(ContextCompat.getColor(this, android.R.color.white))
            
            binding.tvBullish.background = null
            binding.tvBullish.setTextColor(ContextCompat.getColor(this, R.color.secondaryText))
        }
    }

    private fun setupListeners() {
        // Close
        binding.ivClose.setOnClickListener { finish() }
        
        // Chips
        binding.chipGroupCategories.setOnCheckedChangeListener { group, checkedId ->
             val chip = group.findViewById<com.google.android.material.chip.Chip>(checkedId)
             selectedCategory = chip?.text.toString() ?: ""
        }
        
        // Media Cards
        binding.cardPhotoVideo.setOnClickListener {
            mediaPickerLauncher.launch("*/*")
        }
        
        binding.cardPhotoVideo.setOnClickListener {
             // For now, same picker, maybe different logic later
            mediaPickerLauncher.launch("*/*")
        }

        // Sentiment Toggle
        binding.tvBullish.setOnClickListener {
            selectedSentiment = "BULLISH"
            updateSentimentUI()
        }
        
        binding.tvBearish.setOnClickListener {
            selectedSentiment = "BEARISH"
            updateSentimentUI()
        }

        // Post Button
        binding.btnPost.setOnClickListener {
            val caption = binding.etCaption.text.toString().trim()
            val user = FirebaseAuth.getInstance().currentUser
            
            if (user != null) {
                // Allow post without media if text is present? "Post Insight" often implies text first.
                // But let's keep it robust.
                
                binding.progressBar.visibility = View.VISIBLE
                binding.btnPost.isEnabled = false
                
                lifecycleScope.launch(Dispatchers.IO) {
                    val compressedUris = if (selectedMediaType == "IMAGE" && selectedMediaUris.isNotEmpty()) {
                        selectedMediaUris.mapNotNull { uri ->
                            ImageCompressor.compressImage(this@CreatePostActivity, uri)
                        }
                    } else {
                        selectedMediaUris 
                    }
                    
                    val newPost = Post(
                        postId = UUID.randomUUID().toString(),
                        advisorId = user.uid,
                        advisorName = user.displayName ?: "Advisor", 
                        mediaType = if (selectedMediaUris.isNotEmpty()) selectedMediaType else "",
                        caption = caption,
                        timestamp = Timestamp.now(),
                        category = selectedCategory,
                        marketSentiment = selectedSentiment
                    )
                    
                    withContext(Dispatchers.Main) {
                         viewModel.createPost(newPost, compressedUris)
                    }
                }
            }
        }
    }

    private fun setupObservers() {
        lifecycleScope.launch {
            viewModel.isLoading.collectLatest { isLoading ->
                binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
                binding.btnPost.isEnabled = !isLoading
            }
        }

        lifecycleScope.launch {
            viewModel.uploadStatus.collectLatest { result ->
                result?.let {
                    if (it.isSuccess) {
                        Toast.makeText(this@CreatePostActivity, "Posted successfully!", Toast.LENGTH_SHORT).show()
                        finish()
                    } else {
                        Toast.makeText(this@CreatePostActivity, "Failed to create post.", Toast.LENGTH_SHORT).show()
                        viewModel.resetUploadStatus()
                    }
                }
            }
        }
    }
}
