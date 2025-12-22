package com.example.associateconnect.ui.activity

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityNotificationBinding
import com.example.associateconnect.data.model.NotificationItem
import com.example.associateconnect.ui.adapters.NotificationAdapter
import java.util.UUID

class NotificationActivity : AppCompatActivity() {
    
    private val binding by lazy {
        ActivityNotificationBinding.inflate(layoutInflater)
    }
    
    private lateinit var adapter: NotificationAdapter
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)
        
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        
        setupUI()
        loadDummyData()
    }
    
    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }
        

        
        adapter = NotificationAdapter(emptyList()) { item ->
            // Handle click
        }
        binding.rvNotifications.layoutManager = LinearLayoutManager(this)
        binding.rvNotifications.adapter = adapter
    }
    
    private fun loadDummyData() {
        // As per user request "UI like this image", using static data
        val list = listOf(
            NotificationItem(
                id = UUID.randomUUID().toString(),
                message = "Your profile image was removed since it might not be original. Learn more",
                timestamp = System.currentTimeMillis() - 32000 // 32s ago
            ),
            NotificationItem(
                id = UUID.randomUUID().toString(),
                message = "Tell us about your business and we'll give you personalized recommendations",
                timestamp = System.currentTimeMillis() - 3600000 // 1h ago
            ),
             NotificationItem(
                id = UUID.randomUUID().toString(),
                message = "New Student Booking Request from Rahul",
                timestamp = System.currentTimeMillis() - 7200000 
            )
        )
        adapter.updateList(list)
    }
}
