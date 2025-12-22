package com.example.associateconnect.ui.activity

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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.ui.adapters.CertificateAdapter
import com.example.associateconnect.DialogUtils
import com.example.associateconnect.MainActivity
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityAdvisorInformationBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

class AdvisorInformationActivity : AppCompatActivity(), CertificateAdapter.OnPdfRemoveListener {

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
    private lateinit var pdfCertificateAdapter: CertificateAdapter

    // Data Holders
    private val selectedLanguages = mutableListOf<String>()
    private val selectedSpecializations = mutableListOf<String>()
    private val pdfUris = mutableListOf<Uri>()
    private val pdfNames = mutableListOf<String>()
    private var selectedGender: String? = null

    // Certification options
    private val certificationOptions = listOf(
        "NACADA Global Career Advising Certificate",
        "Academic Advising Certificate Program",
        "Certified Academic Advisor (CAA)",
        "Master Advisor Certification",
        "Global Career Development Facilitator (GCDF)",
        "Licensed Professional Counselor (LPC)",
        "Education Abroad Advisor Certification",
        "Financial Aid Advisor Certification",
        "First Aid & CPR Certified",
        "Diversity & Inclusion Certified"
    )

    // Activity Result Launchers - UPDATED FOR PDF
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.all { it.value }) {
            showCertificationSelectionDialog()
        } else {
            showToast("Permission denied. Cannot access files.")
        }
    }

    private val pickPdfLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.data?.let { uri ->
                try {
                    // Take persistent permission to access the file
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )

                    // Check if file is PDF
                    val mimeType = contentResolver.getType(uri)
                    if (mimeType == "application/pdf" || uri.toString().endsWith(".pdf", ignoreCase = true)) {
                        // Get the certification name that was selected before file picker opened
                        val selectedCertName = pdfNames.getOrNull(pdfUris.size) ?: "Certificate_${System.currentTimeMillis()}"

                        pdfUris.add(uri)
                        pdfNames.add(selectedCertName)
                        pdfCertificateAdapter.notifyItemInserted(pdfUris.size - 1)
                        showToast("PDF certificate added successfully!")
                    } else {
                        showToast("Please select PDF files only")
                    }
                } catch (e: Exception) {
                    Log.e("PDF_ERROR", "Error handling PDF: ${e.message}")
                    showToast("Error handling PDF file")
                }
            }
        } else {
            // User cancelled the file picker
            // Remove the certification name that was added before file selection
            if (pdfNames.size > pdfUris.size) {
                pdfNames.removeAt(pdfNames.size - 1)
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

        // RecyclerView - UPDATED FOR PDF
        recyclerView = binding.recyclerview
        pdfCertificateAdapter = CertificateAdapter(pdfUris, pdfNames, this)
        recyclerView.apply {
            layoutManager = LinearLayoutManager(this@AdvisorInformationActivity)
            adapter = pdfCertificateAdapter
        }

        // Update certificate text to show PDF
        binding.selectCertificate.text = "Upload Certifications (PDF)"

        // Back Button
//        binding.imageView3.setOnClickListener { onBackPressed() }
    }

    private fun setupListeners() {
        // Gender Selection
        binding.genderMale.setOnClickListener { setSelectedGender("Male") }
        binding.genderFemale.setOnClickListener { setSelectedGender("Female") }

        // Certificate Selection - UPDATED FOR PDF
        binding.selectCertificate.setOnClickListener {
            checkPermissionsForPdf()
        }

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
            updateLanguageSelection("English", isChecked)
        }

        hindiCheckBox.setOnCheckedChangeListener { _, isChecked ->
            updateLanguageSelection("Hindi", isChecked)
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

            val currentRow = chipContainer.getChildAt(chipContainer.childCount - 1) as? LinearLayout

            currentRow?.addView(CheckBox(this).apply {
                text = specialization
                textSize = 16f
                setPadding(16.dpToPx(), 8.dpToPx(), 16.dpToPx(), 8.dpToPx())

                setOnCheckedChangeListener { buttonView, isChecked ->
                    if (isChecked && selectedSpecializations.size >= 8) {
                        // Prevent checking if limit reached
                        buttonView.isChecked = false
                        showToast("Maximum 8 specializations allowed")
                        return@setOnCheckedChangeListener
                    }

                    if (isChecked) {
                        selectedSpecializations.add(specialization)
                    } else {
                        selectedSpecializations.remove(specialization)
                    }

                    tvSelectionCount.text =
                        "Selected ${selectedSpecializations.size}/${DialogUtils.ADVISOR_ALL_SPECIALIZATIONS.size}"
                }
            })
        }
    }

    // UPDATED: Simple permission check for PDF - Use ACTION_OPEN_DOCUMENT
    private fun checkPermissionsForPdf() {
        // For Android 10+ (API 29+), we can use ACTION_OPEN_DOCUMENT without permissions
        // For older devices, we'll use a fallback method
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ - Use ACTION_OPEN_DOCUMENT (no permissions needed)
            showCertificationSelectionDialog()
        } else {
            // Android 9 and below - Check for permissions
            checkLegacyPermissions()
        }
    }

    // For Android 9 and below
    private fun checkLegacyPermissions() {
        val permissions = arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )

        val shouldRequestPermissions = permissions.any { permission ->
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED
        }

        if (shouldRequestPermissions) {
            requestPermissionLauncher.launch(permissions)
        } else {
            showCertificationSelectionDialog()
        }
    }

    private fun showCertificationSelectionDialog() {
        DialogUtils.showCertificationSelectionDialog(this, certificationOptions) { selectedCertification ->
            // Store the selected certification name first
            pdfNames.add(selectedCertification)
            // Then open file picker for PDF
            openPdfPicker()
        }
    }

    // UPDATED: Open PDF file picker with ACTION_OPEN_DOCUMENT (No permissions needed)
    private fun openPdfPicker() {
        try {
            // Use ACTION_OPEN_DOCUMENT which doesn't require storage permissions
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/pdf"
                // Add flags for persistent access
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            pickPdfLauncher.launch(intent)
        } catch (e: Exception) {
            Log.e("PDF_PICKER", "Error with OPEN_DOCUMENT: ${e.message}")

            // Fallback to old method if OPEN_DOCUMENT fails
            try {
                Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "application/pdf"
                    addCategory(Intent.CATEGORY_OPENABLE)
                    pickPdfLauncher.launch(this)
                }
            } catch (e2: Exception) {
                Log.e("PDF_PICKER", "Error with GET_CONTENT: ${e2.message}")
                showToast("Cannot open file picker: ${e2.message}")
            }
        }
    }

    override fun onPdfRemoved(position: Int) {
        if (position in 0 until pdfUris.size) {
            pdfUris.removeAt(position)
            pdfNames.removeAt(position)
            pdfCertificateAdapter.notifyItemRemoved(position)
        }
    }

    private fun validateAndSubmit() {
        when {
            binding.userName.text.isNullOrEmpty() -> showError("Please enter your full name")
            binding.userEmail.text.isNullOrEmpty() -> showError("Please enter your email")
            !android.util.Patterns.EMAIL_ADDRESS.matcher(binding.userEmail.text.toString()).matches() ->
                showError("Please enter a valid email address")
            binding.userCity.text.isNullOrEmpty() -> showError("Please enter your city")
            binding.employeeId.text.isNullOrEmpty() -> showError("Please enter your employee ID")
            selectedGender == null -> showError("Please select your gender")
            binding.experience.text.isNullOrEmpty() -> showError("Please enter your experience in years")
            binding.experience.text.toString().toIntOrNull() == null -> showError("Please enter valid experience number")
            binding.experience.text.toString().toInt() < 0 -> showError("Experience cannot be negative")
            selectedLanguages.isEmpty() -> showError("Please select at least one language")
            selectedSpecializations.isEmpty() -> showError("Please select at least one specialization")
            pdfUris.isEmpty() -> showError("Please upload at least one certification PDF")
            else -> uploadDataToFirebase()
        }
    }

    private fun uploadDataToFirebase() {
        binding.submit.isEnabled = false
        binding.submit.text = getString(R.string.uploading)

        val userId = auth.currentUser?.uid ?: run {
            showError("User not authenticated. Please login again.")
            resetSubmitButton()
            return
        }

        DialogUtils.showLoadingDialog(this, "Uploading PDF certificates...")

        uploadPdfCertificates(userId) { pdfUrls ->
            // Create certification objects with names and PDF URLs
            val certificationsList = mutableListOf<Map<String, String>>()
            for (i in pdfUrls.indices) {
                certificationsList.add(mapOf(
                    "name" to pdfNames.getOrElse(i) { "Unnamed Certification" },
                    "url" to pdfUrls[i],
                    "type" to "pdf"
                ))
            }

            val advisorData = hashMapOf(
                "id" to userId,
                "status" to "pending",
                "name" to binding.userName.text.toString().trim(),
                "email" to binding.userEmail.text.toString().trim(),
                "city" to binding.userCity.text.toString().trim(),
                "employeeId" to binding.employeeId.text.toString().trim(),
                "gender" to selectedGender,
                "experience" to binding.experience.text.toString().trim().toInt(),
                "languages" to selectedLanguages,
                "specializations" to selectedSpecializations,
                "certifications" to certificationsList,
                "userId" to userId,
                "timestamp" to System.currentTimeMillis(),
                "profileimage" to "",
                "isactive" to "true",
                "designation" to "",
                "department" to "",
                "rating" to 0.0,
                "reviewCount" to 0,
                "phoneNumber" to (intent.getStringExtra("phoneNumber") ?: "")
            )

            db.collection("advisors").document(userId)
                .set(advisorData)
                .addOnSuccessListener {
                    DialogUtils.hideLoadingDialog()
                    showToast("Profile created successfully! Waiting for approval.")
                    // Navigate to home or waiting screen
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                }
                .addOnFailureListener { e ->
                    DialogUtils.hideLoadingDialog()
                    showError("Failed to create profile: ${e.message}")
                    resetSubmitButton()
                }
        }
    }

    private fun resetSubmitButton() {
        binding.submit.isEnabled = true
        binding.submit.text = getString(R.string.submit)
    }

    // UPDATED: PDF upload function
    private fun uploadPdfCertificates(userId: String, onComplete: (List<String>) -> Unit) {
        if (pdfUris.isEmpty()) {
            onComplete(emptyList())
            return
        }

        val downloadUrls = mutableListOf<String>()
        val totalPdfs = pdfUris.size
        var uploadCount = 0
        var hasError = false

        pdfUris.forEachIndexed { index, uri ->
            if (hasError) return@forEachIndexed

            val filename = "cert_${UUID.randomUUID()}.pdf"
            val ref = storageRef.child("users/$userId/certifications/$filename")

            ref.putFile(uri)
                .addOnProgressListener { taskSnapshot ->
                    val progress = (100.0 * taskSnapshot.bytesTransferred / taskSnapshot.totalByteCount)
                    Log.d("UPLOAD", "PDF Upload progress: $progress%")
                }
                .continueWithTask { task ->
                    if (!task.isSuccessful) task.exception?.let { throw it }
                    ref.downloadUrl
                }
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        downloadUrls.add(task.result.toString())
                        uploadCount++
                        Log.d("UPLOAD", "Successfully uploaded PDF ${index + 1}/$totalPdfs")

                        if (uploadCount == totalPdfs) {
                            onComplete(downloadUrls)
                        }
                    } else {
                        hasError = true
                        DialogUtils.hideLoadingDialog()
                        showError("Failed to upload PDF ${index + 1}: ${task.exception?.message}")
                        resetSubmitButton()
                    }
                }
        }
    }

    private fun showError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun Int.dpToPx(): Int = (this * resources.displayMetrics.density).toInt()
}