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
        binding.tvToolbarTitle.text = "Terms & Conditions"
        binding.tvTitle.text = "Associate Connect Terms of Service"
        binding.tvLastUpdated.text = "Last Updated: May 06, 2026"
        
        val termsContent = buildString {
            append("Please read these Terms of Service (\"Terms\") carefully before using the Associate Connect mobile application.\n\n\n")
            
            append("1. Agreement to Terms\n\n")
            append("By accessing or using our Service, you agree to be bound by these Terms and our Privacy Policy. If you disagree with any part of the terms, you may not access the Service.\n\n\n")
            
            append("2. Description of Service\n\n")
            append("Associate Connect is a professional consultation platform connecting verified advisors with users. We provide the technical infrastructure for scheduling, real-time communication (audio/video/chat), and secure payment processing.\n\n\n")
            
            append("3. Advisor Eligibility and Conduct\n\n")
            append("Advisors must:\n")
            append("• Provide accurate, current, and complete professional information.\n")
            append("• Maintain the confidentiality of their account credentials.\n")
            append("• Conduct sessions in a professional manner and according to industry ethics.\n")
            append("• Not solicit users to take transactions off-platform.\n\n\n")
            
            append("4. User Privacy and Data\n\n")
            append("Your use of the Service is also governed by our Privacy Policy, which is incorporated into these Terms by reference. We respect the privacy of all our participants and handle data in accordance with modern standards and Play Store policies.\n\n\n")
            
            append("5. Payments, Fees, and Payouts\n\n")
            append("• Users agree to pay the fees specified at the time of booking.\n")
            append("• Advisors agree to the platform's commission structure.\n")
            append("• Payouts are processed based on completed sessions and are subject to verification for fraud prevention.\n")
            append("• We use secure third-party payment processors and do not store sensitive payment card details.\n\n\n")
            
            append("6. Intellectual Property\n\n")
            append("The Service and its original content (excluding content provided by users), features, and functionality are and will remain the exclusive property of Associate Connect and its licensors.\n\n\n")
            
            append("7. Limitation of Liability\n\n")
            append("In no event shall Associate Connect, nor its directors, employees, or partners, be liable for any indirect, incidental, special, consequential or punitive damages resulting from your use of the service.\n\n\n")
            
            append("8. Termination\n\n")
            append("We may terminate or suspend your account immediately, without prior notice or liability, for any reason whatsoever, including without limitation if you breach the Terms.\n\n\n")
            
            append("9. Contact Us\n\n")
            append("If you have any questions about these Terms, please contact us via the Help & Support section.")
        }
        
        binding.tvContent.text = termsContent
    }
}
