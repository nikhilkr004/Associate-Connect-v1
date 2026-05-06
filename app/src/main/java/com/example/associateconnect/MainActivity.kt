package com.example.associateconnect

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.associateconnect.ui.home.HomeFragment
import com.example.associateconnect.ui.profile.ProfileFragment
import com.example.associateconnect.Notification.FCMTokenManager
import com.example.associateconnect.databinding.ActivityMainBinding
import com.qamar.curvedbottomnaviagtion.CurvedBottomNavigation

class MainActivity : AppCompatActivity() {
    private val binding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)

        // Handle Window Insets
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Setup Navigation
        setupCurvedBottomNavigation()

        // Notification Setup
        createNotificationChannel()
        checkAndRequestNotificationPermission()
        registerFCMToken()
        
        // Handle notification intent if app launched from notification
        handleNotificationIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channelId = "advisor_session_alerts"
            val channelName = "Session Alerts"
            val channelDescription = "Notifications for new session bookings"
            val importance = android.app.NotificationManager.IMPORTANCE_HIGH
            val channel = android.app.NotificationChannel(channelId, channelName, importance).apply {
                description = channelDescription
                enableLights(true)
                enableVibration(true)
            }
            val notificationManager = getSystemService(android.app.NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun checkAndRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
    }

    private fun registerFCMToken() {
        FCMTokenManager.registerFCMToken(
            onSuccess = {
                Log.d("MainActivity", "✅ FCM Token registered successfully")
            },
            onFailure = { e ->
                Log.e("MainActivity", "❌ Failed to register FCM token: ${e.message}")
            }
        )
    }

    private fun handleNotificationIntent(intent: Intent?) {
        intent?.let {
            val type = it.getStringExtra("notification_type")
            val studentName = it.getStringExtra("student_name")
            
            if (type != null) {
                Log.d("MainActivity", "🔔 Notification clicked: Type=$type, Student=$studentName")
                
                when (type) {
                    "instant_booking", "booking_request" -> {
                        // Navigate to Home or specific booking details
                        replaceFragment(HomeFragment())
                        Toast.makeText(this, "New Request from $studentName", Toast.LENGTH_LONG).show()
                    }
                    "session_reminder" -> {
                        replaceFragment(HomeFragment())
                        Toast.makeText(this, "Session Reminder: $studentName", Toast.LENGTH_LONG).show()
                    }
                    else -> {
                        // Default navigation
                    }
                }
            }
        }
    }

    private fun setupCurvedBottomNavigation() {
        val bottomNavigation = findViewById<CurvedBottomNavigation>(R.id.bottomNavigation)

        // Add menu items
        bottomNavigation.add(
            CurvedBottomNavigation.Model(
                id = 1,
                title = "",
                icon = R.drawable.home
            )
        )

        bottomNavigation.add(
            CurvedBottomNavigation.Model(
                id = 3,
                title = "",
                icon = R.drawable.dashboard
            )
        )

        bottomNavigation.add(
            CurvedBottomNavigation.Model(
                id = 4,
                title = "",
                icon = R.drawable.money
            )
        )

        bottomNavigation.add(
            CurvedBottomNavigation.Model(
                id = 5,
                title = "",
                icon = R.drawable.ic_clock
            )
        )

        bottomNavigation.add(
            CurvedBottomNavigation.Model(
                id = 2,
                title = "",
                icon = R.drawable.user
            )
        )

        // Set click listener
        bottomNavigation.setOnClickMenuListener { model ->
            when (model.id) {
                1 -> replaceFragment(HomeFragment())
                2 -> replaceFragment(ProfileFragment())
                3 -> replaceFragment(com.example.associateconnect.ui.Dashboard.DashboardFragment())
                4 -> replaceFragment(com.example.associateconnect.ui.earnings.EarningsFragment())
                5 -> replaceFragment(com.example.associateconnect.ui.chatlist.ChatListFragment())
            }
        }

        // Set default selected item
        bottomNavigation.show(1)
        replaceFragment(HomeFragment())
    }

    private lateinit var notificationListener: com.example.associateconnect.Notification.AdvisorAlertManager
    private var isMonitoring = false

    override fun onStart() {
        super.onStart()
        if (!isMonitoring) {
        checkUserRoleAndStartMonitoring()
        }
    }

    private fun checkUserRoleAndStartMonitoring() {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        
        // Check if Advisor
        com.google.firebase.firestore.FirebaseFirestore.getInstance()
            .collection("advisors").document(uid).get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    // Is Advisor -> Start Advisor Alerts
                    val prefs = com.example.associateconnect.PreferencesHelper.PreferencesHelper(this)
                    prefs.saveUserRole(true)
                    
                    notificationListener = com.example.associateconnect.Notification.AdvisorAlertManager(this)
                    notificationListener.startAlertMonitoring()
                    Log.d("MainActivity", "Started Advisor Alert Monitoring")
                } else {
                    // Not an Advisor - potentially handle error or show empty state? 
                    // Since this is Advisor App, maybe just log or do nothing.
                    Log.w("MainActivity", "User is not in advisors collection.")
                }
                isMonitoring = true
            }
            .addOnFailureListener {
                 // Fallback or retry?
                 Log.e("MainActivity", "Failed to check role for monitoring")
            }
    }

    override fun onStop() {
        super.onStop()
        // Stop monitoring based on what was initialized
        if (::notificationListener.isInitialized) {
            notificationListener.stopAlertMonitoring()
        }
        isMonitoring = false
    }

    private fun replaceFragment(fragment: Fragment) {
        supportFragmentManager
            .beginTransaction()
            .replace(R.id.fragment, fragment)
            .commit()
    }
}