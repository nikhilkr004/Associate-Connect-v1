package com.example.associateconnect.ui.activity

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.associateconnect.databinding.ActivityTermsConditionsBinding

class TermsConditionsActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityTermsConditionsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityTermsConditionsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val toolbarBinding = com.example.associateconnect.databinding.LayoutToolbarBinding.bind(binding.toolbar.root)
        toolbarBinding.btnBack.setOnClickListener {
            finish()
        }
        
        setupTermsContent()
    }
    
    private fun setupTermsContent() {
        binding.tvTitle.text = "Associate Connect Terms of Service"
        binding.tvLastUpdated.text = "Last Updated: Dec 30, 2025"
        
        val termsContent = buildString {
            // Section 1: Introduction
            append("1. Acceptance of Terms\n\n")
            append("By accessing and using Associate Connect, you accept and agree to be bound by the terms and provision of this agreement.\n\n\n")
            
            // Section 2: Service Description
            append("2. Service Description\n\n")
            append("Associate Connect provides a platform for advisors to connect with users for professional consultations via chat, audio, and video calls. We facilitate the booking, payment, and scheduling processes.\n\n\n")
            
            // Section 3: App Permissions & Privacy (CRITICAL FOR PLAY STORE)
            append("3. App Permissions & Data Usage\n\n")
            append("To provide our core services, Associate Connect requires specific device permissions. We are transparent about why we need them:\n\n")
            
            append("• Camera (CAMERA):\n")
            append("  Required for Video Calls with users and for capturing profile or document verification photos. We do not access your camera when not in an active session or upload flow.\n\n")
            
            append("• Microphone (RECORD_AUDIO):\n")
            append("  Required for Audio and Video consultations. Audio is transmitted in real-time and is not permanently recorded by the app unless explicitly stated for quality assurance.\n\n")
            
            append("• Notifications (POST_NOTIFICATIONS):\n")
            append("  Critical for alerting you to new Booking Requests, Incoming Calls, and Chat Messages. Disabling this may cause you to miss paid opportunities.\n\n")
            
            append("• Phone State (READ_PHONE_STATE):\n")
            append("  Used to manage call sessions efficiently (e.g., pausing an app call if a GSM phone call arrives) and network identity verification.\n\n")
            
            append("• Storage / Media:\n")
            append("  Used to allow you to upload Profile Pictures, Certification Documents, and share files in Chat. We only access files you explicitly select.\n\n")
            
            append("• Bluetooth (BLUETOOTH_CONNECT):\n")
            append("  Used to detect and route audio to your Bluetooth headsets or earbuds during calls.\n\n")
            
            append("• Full Screen Intent:\n")
            append("  Used to show a full-screen incoming call interface even when your phone is locked, ensuring you never miss a client call.\n\n\n")

            // Section 4: Advisor Responsibilities
            append("4. Advisor Responsibilities\n\n")
            append("• Provide accurate and verifiable professional information.\n")
            append("• Maintain professional conduct during all interactions.\n")
            append("• Respect user privacy and confidentiality.\n")
            append("• Adhere to scheduled booking times.\n\n\n")
            
            // Section 5: Payments and Earnings
            append("5. Payments and Earnings\n\n")
            append("Earnings are calculated based on session duration (Instant) or fixed fees (Scheduled). Payments are processed securely via our banking partners. We do not store sensitive credit card data on our servers; we use secure tokens.\n\n\n")
            
            // Section 6: Prohibited Conduct
            append("6. Prohibited Conduct\n\n")
            append("Users and Advisors are prohibited from:\n")
            append("• Harassment or abusive behavior.\n")
            append("• Sharing illegal content.\n")
            append("• Fraudulent activities.\n")
            append("• Taking transactions off-platform to avoid service fees.\n\n\n")
            
            // Section 7: Termination
            append("7. Termination\n\n")
            append("We reserve the right to terminate or suspend access to our service immediately, without prior notice or liability, for any reason whatsoever, including without limitation if you breach the Terms.")
        }
        
        binding.tvContent.text = termsContent
    }
}
