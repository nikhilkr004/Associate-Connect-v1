package com.example.associateconnect.ui.activity

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.associateconnect.databinding.ActivityTermsConditionsBinding

class PrivacyPolicyActivity : AppCompatActivity() {
    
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
        
        setupPrivacyContent()
    }
    
    private fun setupPrivacyContent() {
        binding.tvToolbarTitle.text = "Privacy Policy"
        binding.tvTitle.text = "Associate Connect Privacy Policy"
        binding.tvLastUpdated.text = "Last Updated: May 06, 2026"
        
        val privacyContent = buildString {
            append("This Privacy Policy describes how Associate Connect (\"we\", \"us\", or \"our\") collects, uses, and shares your personal information when you use our mobile application.\n\n\n")
            
            append("1. Information We Collect\n\n")
            append("• Personal Information: When you register as an advisor or user, we collect your name, email address, phone number, and professional credentials.\n")
            append("• Financial Information: For payment processing, we collect bank account details or payment token information. We do not store full credit card details.\n")
            append("• Media and Content: We collect images, documents, and messages you share through our platform.\n")
            append("• Device Information: We collect technical data including device model, OS version, and unique device identifiers.\n\n\n")
            
            append("2. How We Use Information\n\n")
            append("We use the collected data for various purposes:\n")
            append("• To provide and maintain our Service.\n")
            append("• To notify you about changes to our Service.\n")
            append("• To provide customer support.\n")
            append("• To process payments and payouts.\n")
            append("• To monitor the usage of our Service and prevent fraud.\n\n\n")
            
            append("3. Data Storage and Security\n\n")
            append("Your data is stored securely using Google Firebase services. We implement industry-standard security measures to protect your personal information. However, no method of transmission over the internet or electronic storage is 100% secure.\n\n\n")
            
            append("4. Third-Party Services\n\n")
            append("We use third-party service providers to facilitate our Service:\n")
            append("• Firebase (Authentication, Database, Storage, Analytics, Cloud Messaging)\n")
            append("• ZegoCloud (Real-time Audio and Video Communication)\n")
            append("These third parties have access to your Personal Information only to perform these tasks on our behalf and are obligated not to disclose or use it for any other purpose.\n\n\n")
            
            append("5. Permissions Disclosure\n\n")
            append("In compliance with Play Store policies, we explicitly disclose the use of sensitive permissions:\n")
            append("• Microphone & Camera: Used exclusively for real-time consultation sessions initiated by the user.\n")
            append("• Notifications: Used to alert users of session requests and messages.\n")
            append("• Phone State: Used to handle incoming system calls during active sessions.\n\n\n")
            
            append("6. Your Data Rights\n\n")
            append("You have the right to access, update, or delete the information we have on you. You can perform most of these actions within the App settings or by contacting our support team.\n\n\n")
            
            append("7. Changes to This Policy\n\n")
            append("We may update our Privacy Policy from time to time. We will notify you of any changes by posting the new Privacy Policy on this page and updating the \"Last Updated\" date.\n\n\n")
            
            append("8. Contact Us\n\n")
            append("If you have any questions about this Privacy Policy, please contact us via the Help & Support section in the app.")
        }
        
        binding.tvContent.text = privacyContent
    }
}
