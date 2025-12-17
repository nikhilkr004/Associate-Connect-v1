package com.example.associateconnect.Fragments

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.bumptech.glide.Glide
import com.example.associateconnect.DataClass.AdvisorDataClass
import com.example.associateconnect.R
import com.example.associateconnect.databinding.FragmentProfileBinding
import com.google.android.material.chip.Chip
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val storage = FirebaseStorage.getInstance()

    private var currentAdvisor: AdvisorDataClass? = null

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data: Intent? = result.data
            val imageUri: Uri? = data?.data
            if (imageUri != null) {
                uploadImageToFirebase(imageUri)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupClickListeners()
        loadAdvisorData()
    }

    private fun setupClickListeners() {
        binding.ivEditImage.setOnClickListener {
            openImagePicker()
        }
        
        binding.btnEditProfile.setOnClickListener {
            Toast.makeText(requireContext(), "Edit Profile Clicked", Toast.LENGTH_SHORT).show()
            // Navigate to Edit Profile Activity/Fragment
        }

        binding.btnShare.setOnClickListener {
            shareProfile()
        }
    }

    private fun loadAdvisorData() {
        val userId = auth.currentUser?.uid ?: return

        db.collection("advisors").document(userId).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    currentAdvisor = document.toObject(AdvisorDataClass::class.java)
                    currentAdvisor?.let { updateUI(it) }
                } else {
                    Toast.makeText(requireContext(), "Advisor profile not found", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener { e ->
                Log.e("ProfileFragment", "Error loading profile", e)
                Toast.makeText(requireContext(), "Failed to load profile", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateUI(advisor: AdvisorDataClass) {
        binding.apply {
            tvName.text = advisor.basicInfo.name.ifEmpty { "Advisor Name" }
            tvDesignation.text = if (advisor.professionalInfo.designation.isNotEmpty()) advisor.professionalInfo.designation else "Professional Advisor"
            
            // Bio
            tvBio.text = if (advisor.professionalInfo.bio.isNotEmpty()) advisor.professionalInfo.bio else "No bio available. Add a bio to let students know more about you."

            // Stats
            tvRating.text = String.format("%.1f", advisor.performanceInfo.rating)
            tvSessions.text = advisor.performanceInfo.totalStudentsAdvised.toString() // Using totalStudentsAdvised as proxy for sessions/credits
            tvStudents.text = advisor.performanceInfo.reviewCount.toString() // Using reviewCount or connections

            // Profile Image
            if (advisor.basicInfo.profileImage.isNotEmpty()) {
                Glide.with(requireContext())
                    .load(advisor.basicInfo.profileImage)
                    .placeholder(R.drawable.user)
                    .into(ivProfileImage)
            }

            // Expertise Chips
            chipGroupExpertise.removeAllViews()
            advisor.professionalInfo.specializations.forEach { specialization ->
                val chip = Chip(requireContext()).apply {
                    text = specialization
                    setChipBackgroundColorResource(R.color.light_gray)
                    setTextColor(resources.getColor(R.color.black, null))
                }
                chipGroupExpertise.addView(chip)
            }
            
            if (advisor.professionalInfo.specializations.isEmpty()) {
                val chip = Chip(requireContext()).apply {
                    text = "No Specializations Added"
                }
                chipGroupExpertise.addView(chip)
            }

            // Clear previous details to avoid duplication if called multiple times
            personalDetails.removeAllViews()
            professionalDetails.removeAllViews()

            // Personal Details
            addDetailItem(personalDetails, "Name", advisor.basicInfo.name)
            addDetailItem(personalDetails, "Email", advisor.basicInfo.email)
            addDetailItem(personalDetails, "Phone", advisor.basicInfo.phoneNumber)
            addDetailItem(personalDetails, "City", advisor.basicInfo.city)
            addDetailItem(personalDetails, "Gender", advisor.basicInfo.gender)

            // Professional Details
            addDetailItem(professionalDetails, "Designation", advisor.professionalInfo.designation)
            addDetailItem(professionalDetails, "Department", advisor.professionalInfo.department)
            addDetailItem(professionalDetails, "Employee ID", advisor.professionalInfo.employeeId)
            addDetailItem(professionalDetails, "Experience", "${advisor.professionalInfo.experience} years")
            addDetailItem(professionalDetails, "Qualification", advisor.educationInfo.highestQualification)
            addDetailItem(professionalDetails, "University", advisor.educationInfo.university)
            addDetailItem(professionalDetails, "Bio", advisor.professionalInfo.bio.takeIf { it.isNotEmpty() } ?: "Not provided")
        }
    }

    private fun addDetailItem(container: android.widget.LinearLayout, label: String, value: String) {
        if (value.isEmpty()) return

        val context = requireContext()
        val itemLayout = android.widget.LinearLayout(context).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, 16) // Bottom margin
            }
        }

        val labelView = android.widget.TextView(context).apply {
            text = label
            textSize = 12f // sp
            setTextColor(androidx.core.content.ContextCompat.getColor(context, R.color.dark_gray))
            layoutParams = android.widget.LinearLayout.LayoutParams(
                0,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                1f // Weight
            )
        }

        val valueView = android.widget.TextView(context).apply {
            text = value
            textSize = 14f // sp
            setTextColor(androidx.core.content.ContextCompat.getColor(context, R.color.black))
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = android.widget.LinearLayout.LayoutParams(
                0,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                2f // Weight
            )
        }

        itemLayout.addView(labelView)
        itemLayout.addView(valueView)
        container.addView(itemLayout)
    }

    private fun openImagePicker() {
        val intent = Intent()
        intent.type = "image/*"
        intent.action = Intent.ACTION_GET_CONTENT
        pickImageLauncher.launch(Intent.createChooser(intent, "Select Profile Image"))
    }

    private fun uploadImageToFirebase(imageUri: Uri) {
        val userId = auth.currentUser?.uid ?: return
        val fileName = "profile_images/${userId}_${UUID.randomUUID()}.jpg"
        val ref = storage.reference.child(fileName)

        Toast.makeText(requireContext(), "Uploading image...", Toast.LENGTH_SHORT).show()

        ref.putFile(imageUri)
            .addOnSuccessListener {
                ref.downloadUrl.addOnSuccessListener { uri ->
                    updateProfileImageUrl(uri.toString())
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Upload failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateProfileImageUrl(url: String) {
        val userId = auth.currentUser?.uid ?: return
        
        // Update both nested path and root path for compatibility if needed
        val updates = mapOf(
            "basicInfo.profileImage" to url,
            "profileimage" to url // Keep root sync for safety
        )

        db.collection("advisors").document(userId)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Profile image updated", Toast.LENGTH_SHORT).show()
                // Reload data to refresh UI
                loadAdvisorData()
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Failed to update database", Toast.LENGTH_SHORT).show()
            }
    }

    private fun shareProfile() {
        val shareIntent = Intent(Intent.ACTION_SEND)
        shareIntent.type = "text/plain"
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Check out my Advisor Profile")
        shareIntent.putExtra(Intent.EXTRA_TEXT, "Hey, check out my profile on Associate Connect! Name: ${currentAdvisor?.basicInfo?.name}")
        startActivity(Intent.createChooser(shareIntent, "Share via"))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance() = ProfileFragment()
    }
}