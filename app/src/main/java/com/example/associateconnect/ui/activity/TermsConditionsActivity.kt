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

        binding.btnBack.setOnClickListener {
            finish()
        }
        
        setupTermsContent()
    }
    
    private fun setupTermsContent() {
        binding.tvTitle.text = "Associate Connect Terms of Service"
        binding.tvLastUpdated.text = "Last Updated: Dec 30, 2025"
        
        val termsContent = buildString {
            // Section 1
            append("1. Acceptance of Terms\n\n")
            append("By accessing and using Associate Connect, you accept and agree to be bound by the terms and provision of this agreement.\n\n\n")
            
            // Section 2
            append("2. Service Description\n\n")
            append("Associate Connect provides a platform for advisors to connect with users for professional consultations via chat, audio, and video calls. We facilitate the booking, payment, and scheduling processes.\n\n\n")
            
            // Section 3
            append("3. Advisor Responsibilities\n\n")
            append("• Provide accurate and verifiable professional information.\n")
            append("• Maintain professional conduct during all interactions.\n")
            append("• Respect user privacy and confidentiality.\n")
            append("• Adhere to scheduled booking times.\n\n\n")
            
            // Section 4
            append("4. Payments and Earnings\n\n")
            append("Earnings are calculated based on the session duration and rate. Associate Connect deducts a service fee from each transaction. Payouts are processed according to the payment schedule.\n\n\n")
            
            // Section 5
            append("5. Prohibited Conduct\n\n")
            append("Users and Advisors are prohibited from:\n")
            append("• Harassment or abusive behavior.\n")
            append("• Sharing illegal content.\n")
            append("• Fraudulent activities.\n")
            append("• Circumventing the platform for payments.\n\n\n")
            
            // Section 6
            append("6. Termination\n\n")
            append("We reserve the right to terminate or suspend access to our service immediately, without prior notice or liability, for any reason whatsoever, including without limitation if you breach the Terms.")
        }
        
        binding.tvContent.text = termsContent
    }
}
