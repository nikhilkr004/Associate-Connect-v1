package com.example.associateconnect.Activitys

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.Adapters.CertificateAdapter
import com.example.associateconnect.DialogUtils
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityAdvisorInformationBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

class AdvisorInformationActivity : AppCompatActivity(), CertificateAdapter.OnImageRemoveListener {

    // View Binding
    private val binding by lazy { ActivityAdvisorInformationBinding.inflate(layoutInflater) }

    // Firebase Instances
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val storage by lazy { FirebaseStorage.getInstance() }
    private val storageRef by lazy { storage.reference }

    // UI Components
    private lateinit var englishCheckBox: CheckBox
    private lateinit var hindiCheckBox: CheckBox
    private lateinit var recyclerView: RecyclerView
    private lateinit var certificateAdapter: CertificateAdapter

    // Data Holders
    private val selectedLanguages = mutableListOf<String>()
    private val selectedSpecializations = mutableListOf<String>()
    private val certificationUris = mutableListOf<Uri>()
    private var selectedGender: String? = null

    // Activity Result Launchers
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) openGallery()
        else showToast("Permission denied")
    }

    private val pickImagesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.data?.let { uri ->
                certificationUris.add(uri)
                certificateAdapter.notifyItemInserted(certificationUris.size - 1)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)
        setupWindowInsets()
        initializeViews()
        setupListeners()
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    private fun initializeViews() {
        // Language Checkboxes
        englishCheckBox = binding.englishCheckBox
        hindiCheckBox = binding.hindiCheckBox

        // RecyclerView
        recyclerView = binding.recyclerview
        certificateAdapter = CertificateAdapter(certificationUris, this)
        recyclerView.apply {
            layoutManager = GridLayoutManager(this@AdvisorInformationActivity, 3)
            adapter = certificateAdapter
        }

        // Back Button
        binding.imageView3.setOnClickListener { onBackPressed() }
    }

    private fun setupListeners() {
        // Gender Selection
        binding.genderMale.setOnClickListener { setSelectedGender("Male") }
        binding.genderFemale.setOnClickListener { setSelectedGender("Female") }

        // Certificate Selection
        binding.selectCertificate.setOnClickListener { checkPermissionAndOpenGallery() }

        // Submit Button
        binding.submit.setOnClickListener { validateAndSubmit() }

        // Language Selection
        setupLanguageSelection()

        // Specialization Selection
        setupSpecializations()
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

    private fun setupLanguageSelection() {
        englishCheckBox.setOnCheckedChangeListener { _, isChecked ->
            updateLanguageSelection("english", isChecked)
        }

        hindiCheckBox.setOnCheckedChangeListener { _, isChecked ->
            updateLanguageSelection("hindi", isChecked)
        }
    }

    private fun updateLanguageSelection(language: String, isSelected: Boolean) {
        if (isSelected && !selectedLanguages.contains(language)) {
            selectedLanguages.add(language)
        } else if (!isSelected) {
            selectedLanguages.remove(language)
        }
        Log.d("LANG_SELECTION", "Selected languages: $selectedLanguages")
    }

    private fun setupSpecializations() {
        val chipContainer = binding.chipContainer
        val tvSelectionCount = binding.tvSelectionCount

        DialogUtils.ADVISOR_ALL_SPECIALIZATIONS.forEachIndexed { index, specialization ->
            // Create new row for every 2 items
            if (index % 2 == 0) {
                LinearLayout(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    orientation = LinearLayout.HORIZONTAL
                    chipContainer.addView(this)
                }
            }

            // Get the last added row
            val currentRow = chipContainer.getChildAt(chipContainer.childCount - 1) as? LinearLayout

            currentRow?.addView(CheckBox(this).apply {
                text = specialization
                textSize = 16f
                setPadding(16.dpToPx(), 8.dpToPx(), 16.dpToPx(), 8.dpToPx())

                setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) selectedSpecializations.add(specialization)
                    else selectedSpecializations.remove(specialization)

                    tvSelectionCount.text =
                        "Selected ${selectedSpecializations.size}/${DialogUtils.ADVISOR_ALL_SPECIALIZATIONS.size}"
                }
            })
        }
    }

    private fun checkPermissionAndOpenGallery() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            openGallery()
        } else {
            requestPermissionLauncher.launch(permission)
        }
    }

    private fun openGallery() {
        Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            pickImagesLauncher.launch(this)
        }
    }

    override fun onImageRemoved(position: Int) {
        certificationUris.removeAt(position)
        certificateAdapter.notifyItemRemoved(position)
    }

    private fun validateAndSubmit() {
        when {
            binding.userName.text.isNullOrEmpty() -> showError("Please enter your full name")
            binding.userEmail.text.isNullOrEmpty() -> showError("Please enter your email")
            !android.util.Patterns.EMAIL_ADDRESS.matcher(binding.userEmail.text.toString()).matches() ->
                showError("Please enter a valid email")
            binding.userCity.text.isNullOrEmpty() -> showError("Please enter your city")
            selectedGender == null -> showError("Please select your gender")
            binding.experience.text.isNullOrEmpty() -> showError("Please enter your experience")
            selectedLanguages.isEmpty() -> showError("Please select at least one language")
            selectedSpecializations.isEmpty() -> showError("Please select at least one specialization")
            certificationUris.isEmpty() -> showError("Please select at least one certification image")
            else -> uploadDataToFirebase()
        }
    }

    private fun uploadDataToFirebase() {
        binding.submit.isEnabled = false
        binding.submit.text = getString(R.string.uploading)

        val userId = auth.currentUser?.uid ?: run {
            showError("User not authenticated")
            binding.submit.isEnabled = true
            binding.submit.text = getString(R.string.submit)
            return
        }

        uploadCertificationImages(userId) { imageUrls ->
            val advisorData = hashMapOf(
                "status" to "pending",
                "name" to binding.userName.text.toString().trim(),
                "email" to binding.userEmail.text.toString().trim(),
                "city" to binding.userCity.text.toString().trim(),
                "gender" to selectedGender,
                "experience" to binding.experience.text.toString().trim().toInt(),
                "languages" to selectedLanguages,
                "specializations" to selectedSpecializations,
                "certifications" to imageUrls,
                "userId" to userId,
                "timestamp" to System.currentTimeMillis(),
                "profileimage" to "null"
            )

            db.collection("advisors").document(userId)
                .set(advisorData)
                .addOnSuccessListener {
                    DialogUtils.hideLoadingDialog()
                    showToast("Profile created successfully!")
                    finish()
                }
                .addOnFailureListener { e ->
                    DialogUtils.hideLoadingDialog()
                    showError("Failed to create profile: ${e.message}")
                    binding.submit.isEnabled = true
                    binding.submit.text = getString(R.string.submit)
                }
        }
    }

    private fun uploadCertificationImages(userId: String, onComplete: (List<String>) -> Unit) {
        val downloadUrls = mutableListOf<String>()
        val totalImages = certificationUris.size
        var uploadCount = 0

        certificationUris.forEach { uri ->
            val filename = "cert_${UUID.randomUUID()}"
            val ref = storageRef.child("users/$userId/certifications/$filename")

            ref.putFile(uri)
                .continueWithTask { task ->
                    if (!task.isSuccessful) task.exception?.let { throw it }
                    ref.downloadUrl
                }
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        downloadUrls.add(task.result.toString())
                        uploadCount++

                        if (uploadCount == totalImages) {
                            onComplete(downloadUrls)
                        }
                    } else {

                        DialogUtils.showStatusDialog(this,true,title="Error", message = "")
                        showError("Failed to upload image: ${task.exception?.message}")
                        binding.submit.isEnabled = true
                        binding.submit.text = getString(R.string.submit)
                    }
                }
        }
    }

    private fun showError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun Int.dpToPx(): Int = (this * resources.displayMetrics.density).toInt()
}