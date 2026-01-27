package com.example.associateconnect.ui.activity

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.associateconnect.DialogUtils
import com.example.associateconnect.MainActivity
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityAdvisorInformationBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AdvisorInformationActivity : AppCompatActivity() {

    // View Binding
    private val binding by lazy { ActivityAdvisorInformationBinding.inflate(layoutInflater) }

    // Firebase Instances
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }

    // Data Holders
    private var selectedGender: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)
        setupWindowInsets()
        setupListeners()
        
        // Pre-fill phone number if available
        val phone = intent.getStringExtra("phoneNumber")
        // logic to use phone if needed, but not requested in UI
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    private fun setupListeners() {
        // Toolbar Back Button
        val toolbarBinding = com.example.associateconnect.databinding.LayoutToolbarBinding.bind(binding.toolbar.root)
        toolbarBinding.btnBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        // Gender Selection
        binding.genderMale.setOnClickListener { setSelectedGender("Male") }
        binding.genderFemale.setOnClickListener { setSelectedGender("Female") }

        // Submit Button
        binding.submit.setOnClickListener { validateAndSubmit() }
    }

    private fun setSelectedGender(gender: String) {
        selectedGender = gender
        binding.genderMale.setBackgroundResource(
            if (gender == "Male") R.drawable.male_female_selected_bg else R.drawable.male_female_bg
        )
        binding.genderFemale.setBackgroundResource(
            if (gender == "Female") R.drawable.male_female_selected_bg else R.drawable.male_female_bg
        )
    }

    private fun validateAndSubmit() {
        val name = binding.userName.text.toString().trim()
        val email = binding.userEmail.text.toString().trim()
        val city = binding.userCity.text.toString().trim()

        when {
            name.isEmpty() -> showError("Please enter your full name")
            email.isEmpty() -> showError("Please enter your email")
            !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                showError("Please enter a valid email address")
            city.isEmpty() -> showError("Please enter your city")
            selectedGender == null -> showError("Please select your gender")
            else -> uploadDataToFirebase(name, email, city, selectedGender!!)
        }
    }

    private fun uploadDataToFirebase(name: String, email: String, city: String, gender: String) {
        binding.submit.isEnabled = false
        binding.submit.text = "Uploading..." // Hardcoded string as resource might be missing

        val userId = auth.currentUser?.uid ?: run {
            showError("User not authenticated. Please login again.")
            resetSubmitButton()
            return
        }

        DialogUtils.showLoadingDialog(this, "Creating Profile...")

        val advisorData = hashMapOf(
            "id" to userId,
            "status" to "pending",
            "name" to name,
            "email" to email,
            "city" to city,
            "gender" to gender,
            "userId" to userId,
            "timestamp" to System.currentTimeMillis(),
            "profileimage" to "",
            "isactive" to "true",
            "rating" to 0.0,
            "reviewCount" to 0,
            "phoneNumber" to (intent.getStringExtra("phoneNumber") ?: ""),
             // Default empty fields to prevent potential crashes if reused elsewhere
            "employeeId" to "",
            "experience" to 0,
            "languages" to emptyList<String>(),
            "specializations" to emptyList<String>(),
            "certifications" to emptyList<Map<String, String>>()
        )

        db.collection("advisors").document(userId)
            .set(advisorData)
            .addOnSuccessListener {
                DialogUtils.hideLoadingDialog()
                Toast.makeText(this, "Profile created successfully!", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
            .addOnFailureListener { e ->
                DialogUtils.hideLoadingDialog()
                showError("Failed to create profile: ${e.message}")
                resetSubmitButton()
            }
    }

    private fun resetSubmitButton() {
        binding.submit.isEnabled = true
        binding.submit.text = "Submit" 
    }

    private fun showError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}