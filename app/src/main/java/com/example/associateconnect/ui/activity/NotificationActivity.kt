package com.example.associateconnect.ui.activity

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityNotificationBinding
import com.example.associateconnect.data.model.NotificationItem
import com.example.associateconnect.data.repository.NotificationRepository
import com.example.associateconnect.ui.adapters.NotificationAdapter
import kotlinx.coroutines.launch

class NotificationActivity : AppCompatActivity() {
    
    private val binding by lazy {
        ActivityNotificationBinding.inflate(layoutInflater)
    }
    
    private lateinit var adapter: NotificationAdapter
    private val repository = NotificationRepository()
    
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
        loadNotifications()
    }
    
    private fun setupUI() {
        val toolbarBinding = com.example.associateconnect.databinding.LayoutToolbarBinding.bind(binding.toolbar.root)
        toolbarBinding.btnBack.setOnClickListener {
            finish()
        }
        
        adapter = NotificationAdapter(emptyList()) { item ->
            // Mark as read when clicked
            lifecycleScope.launch {
                repository.markAsRead(item.id)
                // Reload to update UI
                loadNotifications()
            }
        }
        binding.rvNotifications.layoutManager = LinearLayoutManager(this)
        binding.rvNotifications.adapter = adapter
    }
    
    private fun loadNotifications() {
        android.util.Log.d("NotificationActivity", "🔄 Loading notifications...")
        
        // Show loading
        binding.progressBar?.visibility = View.VISIBLE
        binding.tvEmptyState?.visibility = View.GONE
        
        lifecycleScope.launch {
            try {
                val notifications = repository.getAdvisorNotifications()
                
                android.util.Log.d("NotificationActivity", "📬 Received ${notifications.size} notifications")
                
                binding.progressBar?.visibility = View.GONE
                
                if (notifications.isEmpty()) {
                    android.util.Log.w("NotificationActivity", "⚠️ No notifications to display")
                    // Show empty state
                    binding.tvEmptyState?.visibility = View.VISIBLE
                    binding.tvEmptyState?.text = "No notifications yet"
                } else {
                    android.util.Log.d("NotificationActivity", "✅ Updating adapter with notifications")
                    binding.tvEmptyState?.visibility = View.GONE
                    adapter.updateList(notifications)
                }
            } catch (e: Exception) {
                android.util.Log.e("NotificationActivity", "❌ Error loading notifications: ${e.message}", e)
                binding.progressBar?.visibility = View.GONE
                com.example.associateconnect.DialogUtils.showStatusDialog(
                    this@NotificationActivity,
                    false,
                    "Error",
                    "Failed to load notifications: ${e.message}"
                )
                binding.tvEmptyState?.visibility = View.VISIBLE
                binding.tvEmptyState?.text = "Failed to load notifications"
            }
        }
    }
    
    override fun onResume() {
        super.onResume()
        // Refresh notifications when activity resumes
        loadNotifications()
    }
}

