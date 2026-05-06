package com.example.associateconnect.ui.community

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.bumptech.glide.Glide
import com.example.associateconnect.R
import com.example.associateconnect.data.Post
import com.example.associateconnect.databinding.ActivityPostDetailBinding
import com.google.gson.Gson

class PostDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPostDetailBinding
    private var post: Post? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPostDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Status bar color
        window.statusBarColor = ContextCompat.getColor(this, R.color.white)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true

        // Get Data
        val postJson = intent.getStringExtra("post_data")
        post = Gson().fromJson(postJson, Post::class.java)

        setupUI()
        setupListeners()
    }

    private fun setupUI() {
        post?.let { p ->
            binding.tvAdvisorName.text = p.advisorName
            binding.tvCaption.text = p.caption
            binding.tvLikes.text = "${p.likesCount} Likes"
            binding.tvStats.text = "Analytics: ${p.viewCount} Views • ${p.profileConnectCount} Profile Visits"
            
            // Profile Image (Placeholder if empty)
            if (p.advisorProfileImage.isNotEmpty()) {
                Glide.with(this).load(p.advisorProfileImage).into(binding.ivProfileImage)
            }

            // Media
            val mediaList = if (p.mediaUrls.isNotEmpty()) p.mediaUrls else listOf(p.mediaUrl)
            val adapter = PostMediaAdapter(mediaList)
            binding.vpMedia.adapter = adapter
            
            // Format Timestamp (Simple)
            p.timestamp?.let { 
                binding.tvDate.text = it.toDate().toString() 
            }
        }
    }

    private fun setupListeners() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }
}
