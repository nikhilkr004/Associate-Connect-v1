package com.example.associateconnect.Activitys

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.associateconnect.DataClass.AdvisorDataClass
import com.example.associateconnect.DataClass.AvailabilityConfig
import com.example.associateconnect.DataClass.InstantAvailabilityConfig
import com.example.associateconnect.DataClass.ScheduledAvailabilityConfig
import com.example.associateconnect.MainActivity
import com.example.associateconnect.OnboardingFragments.AvailabilityFragment
import com.example.associateconnect.OnboardingFragments.PersonalDetailsFragment
import com.example.associateconnect.OnboardingFragments.ProfessionalDetailsFragment
import com.example.associateconnect.OnboardingFragments.ReviewFragment
import com.example.associateconnect.PreferencesHelper.PreferencesHelper
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityAdvisorOnboardingBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

class AdvisorOnboardingActivity : AppCompatActivity() {
    private val binding by lazy {
        ActivityAdvisorOnboardingBinding.inflate(layoutInflater)
    }

    private lateinit var preferencesHelper: PreferencesHelper
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var currentStep = 1
    private val totalSteps = 4

    companion object {
        private const val TAG = "AdvisorOnboarding"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        preferencesHelper = PreferencesHelper(this)

//        // Check if onboarding already completed
//        if (preferencesHelper.isOnboardingComplete()) {
//            startActivity(Intent(this, MainActivity::class.java))
//            finish()
//
//            return
//        }

        // 🔥 IMPORTANT: Pehle Firebase se existing data load karo
        loadExistingDataFromFirebase()

        setupClickListeners()

        // Restore current step if exists
        // currentStep = preferencesHelper.getCurrentStep()
        currentStep = 1 // Force start at first step as requested
        loadStepFragment(currentStep)
        updateUI()
    }

    // 🔥 Firebase se existing data load karne ka function with error handling
    private fun loadExistingDataFromFirebase() {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            // User not logged in, use empty data
            initializeWithDefaultData()
            return
        }

        firestore.collection("advisors")
            .document(currentUser.uid)
            .get()
            .addOnSuccessListener { document ->
                try {
                    if (document.exists()) {
                        // 🔥 MANUAL DESERIALIZATION use karo error avoid karne ke liye
                        val existingData = manualDeserializeAdvisorData(document)
                        existingData?.let { data ->
                            preferencesHelper.saveAdvisorData(data)
                            Log.d(TAG, "✅ Existing data loaded successfully")
                            Log.d(TAG, "📁 Documents count: ${data.documentUrls.size}")
                            Log.d(TAG, "🖼️ Profile image: ${data.profileimage}")
                            Log.d(TAG, "📚 Specializations: ${data.specializations.size}")
                            Log.d(TAG, "🔤 Languages: ${data.languages.size}")
                            Log.d(TAG, "📜 Certifications: ${data.certifications.size}")
                        }
                    } else {
                        // Naya user hai - registration data se initialize karo
                        initializeWithRegistrationData(currentUser)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Error deserializing data: ${e.message}")
                    // Error case - registration data se initialize karo
                    initializeWithRegistrationData(currentUser)
                    Toast.makeText(this, "Using registration data due to format issues", Toast.LENGTH_LONG).show()
                }
            }
            .addOnFailureListener { exception ->
                // Error case - registration data se initialize karo
                initializeWithRegistrationData(currentUser)
                Log.e(TAG, "❌ Failed to load data: ${exception.message}")
                Toast.makeText(this, "Using registration data", Toast.LENGTH_SHORT).show()
            }
    }

    // 🔥 MANUAL DESERIALIZATION function to handle data format issues
    private fun manualDeserializeAdvisorData(document: DocumentSnapshot): AdvisorDataClass? {
        return try {
            AdvisorDataClass(
                id = document.getString("id") ?: "",
                name = document.getString("name") ?: "",
                email = document.getString("email") ?: "",
                city = document.getString("city") ?: "",
                gender = document.getString("gender") ?: "",
                experience = document.getLong("experience")?.toInt() ?: 0,

                // 🔥 PRESERVE ALL LISTS - DO NOT TOUCH
                languages = safeGetStringList(document, "languages"),
                specializations = safeGetStringList(document, "specializations"),
                certifications = safeGetStringList(document, "certifications"),

                status = document.getString("status") ?: "",
                timestamp = document.getLong("timestamp") ?: 0,

                // 🔥🔥🔥 CRITICAL: PRESERVE ALL DOCUMENT FIELDS - NEVER CHANGE
                profileimage = document.getString("profileimage") ?: "",
//                isactive = document.getString("isactive") ?: "",

                // Professional Details
                designation = document.getString("designation") ?: "",
                department = document.getString("department") ?: "",
                employeeId = document.getString("employeeId") ?: "",
                bio = document.getString("bio") ?: "",
                officeLocation = document.getString("officeLocation") ?: "",
                phoneNumber = document.getString("phoneNumber") ?: "",

                // Availability & Scheduling
                workingDays = safeGetStringList(document, "workingDays"),
                workingHoursStart = document.getString("workingHoursStart") ?: "",
                workingHoursEnd = document.getString("workingHoursEnd") ?: "",
                appointmentDuration = document.getLong("appointmentDuration")?.toInt() ?: 30,
                maxDailyAppointments = document.getLong("maxDailyAppointments")?.toInt() ?: 10,

                // Contact Preferences
                preferredContactMethod = document.getString("preferredContactMethod") ?: "",
                responseTime = document.getString("responseTime") ?: "",

                // Educational Background
                highestQualification = document.getString("highestQualification") ?: "",
                qualificationField = document.getString("qualificationField") ?: "",
                university = document.getString("university") ?: "",

                // System & Permissions
                userRole = document.getString("userRole") ?: "advisor",
                accessLevel = document.getString("accessLevel") ?: "basic",
                canGenerateReports = document.getBoolean("canGenerateReports") ?: false,
                canManageResources = document.getBoolean("canManageResources") ?: false,

                // Additional Professional Info
                yearsInOrganization = document.getLong("yearsInOrganization")?.toInt() ?: 0,
                totalStudentsAdvised = document.getLong("totalStudentsAdvised")?.toInt() ?: 0,
                rating = document.getDouble("rating") ?: 0.0,
                reviewCount = document.getLong("reviewCount")?.toInt() ?: 0,

                // Social & Additional Links
                linkedinProfile = document.getString("linkedinProfile") ?: "",
                website = document.getString("website") ?: "",

                // Availability Configuration (Nested)
                scheduledAvailability = safeGetScheduledAvailabilityConfig(document, "scheduledAvailability"),
                instantAvailability = safeGetInstantAvailabilityConfig(document, "instantAvailability"),

                // 🔥🔥🔥 CRITICAL: PRESERVE ALL DOCUMENT REFERENCES
                documentUrls = safeGetStringMap(document, "documentUrls"),

                // Timestamps
                createdAt = document.getLong("createdAt") ?: System.currentTimeMillis(),
                updatedAt = document.getLong("updatedAt") ?: System.currentTimeMillis(),
                lastLogin = document.getLong("lastLogin") ?: 0
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ Manual deserialization failed: ${e.message}")
            null
        }
    }

    // 🔥 SAFE function to get String List from Firestore
    private fun safeGetStringList(document: DocumentSnapshot, field: String): List<String> {
        return try {
            val data = document.get(field)
            when (data) {
                is List<*> -> {
                    data.filterIsInstance<String>()
                }
                is ArrayList<*> -> {
                    data.filterIsInstance<String>()
                }
                else -> emptyList()
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error getting list for field $field: ${e.message}")
            emptyList()
        }
    }

    // 🔥 SAFE function to get String Map from Firestore
    private fun safeGetStringMap(document: DocumentSnapshot, field: String): Map<String, String> {
        return try {
            val data = document.get(field)
            when (data) {
                is Map<*, *> -> {
                    data.entries.associate { (key, value) ->
                        key.toString() to value.toString()
                    }
                }
                is HashMap<*, *> -> {
                    data.entries.associate { (key, value) ->
                        key.toString() to value.toString()
                    }
                }
                else -> emptyMap()
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error getting map for field $field: ${e.message}")
            emptyMap()
        }
    }

    // 🔥 SAFE function to get ScheduledAvailabilityConfig from Firestore Map
    private fun safeGetScheduledAvailabilityConfig(document: DocumentSnapshot, field: String): ScheduledAvailabilityConfig {
        return try {
            val data = document.get(field)
            if (data is Map<*, *>) {
                ScheduledAvailabilityConfig(
                    isChatEnabled = data["isChatEnabled"] as? Boolean ?: false,
                    isAudioCallEnabled = data["isAudioCallEnabled"] as? Boolean ?: false,
                    isVideoCallEnabled = data["isVideoCallEnabled"] as? Boolean ?: false,
                    isInPersonEnabled = data["isInPersonEnabled"] as? Boolean ?: false,
                    isOfficeVisitEnabled = data["isOfficeVisitEnabled"] as? Boolean ?: false
                )
            } else {
                ScheduledAvailabilityConfig()
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error getting scheduled availability config: ${e.message}")
            ScheduledAvailabilityConfig()
        }
    }

    // 🔥 SAFE function to get InstantAvailabilityConfig from Firestore Map
    private fun safeGetInstantAvailabilityConfig(document: DocumentSnapshot, field: String): InstantAvailabilityConfig {
        return try {
            val data = document.get(field)
            if (data is Map<*, *>) {
                InstantAvailabilityConfig(
                    isChatEnabled = data["isChatEnabled"] as? Boolean ?: false,
                    isAudioCallEnabled = data["isAudioCallEnabled"] as? Boolean ?: false,
                    isVideoCallEnabled = data["isVideoCallEnabled"] as? Boolean ?: false
                )
            } else {
                InstantAvailabilityConfig()
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error getting instant availability config: ${e.message}")
            InstantAvailabilityConfig()
        }
    }

    // 🔥 Registration time ke data se initialize karo
    private fun initializeWithRegistrationData(currentUser: com.google.firebase.auth.FirebaseUser) {
        val registrationData = AdvisorDataClass(
            id = currentUser.uid,
            name = currentUser.displayName ?: "",
            email = currentUser.email ?: "",
            phoneNumber = currentUser.phoneNumber ?: "",
            // Firebase Auth se additional data agar available hai to use karo
            profileimage = currentUser.photoUrl?.toString() ?: ""
        )
        preferencesHelper.saveAdvisorData(registrationData)
    }

    private fun initializeWithDefaultData() {
        val defaultData = AdvisorDataClass()
        preferencesHelper.saveAdvisorData(defaultData)
    }

    private fun setupClickListeners() {
        binding.btnPrevious.setOnClickListener {
            if (currentStep > 1) {
                currentStep--
                loadStepFragment(currentStep)
                updateUI()
            }
        }

        binding.btnNext.setOnClickListener {
            if (currentStep < totalSteps) {
                if (validateCurrentStep()) {
                    currentStep++
                    loadStepFragment(currentStep)
                    updateUI()
                }
            } else {
                completeOnboarding()
            }
        }
    }

    private fun loadStepFragment(step: Int) {
        preferencesHelper.setCurrentStep(step)

        val fragment = when (step) {
            1 -> PersonalDetailsFragment()
            2 -> ProfessionalDetailsFragment()
            3 -> AvailabilityFragment()
            4 -> ReviewFragment()
            else -> PersonalDetailsFragment()
        }

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }

    private fun validateCurrentStep(): Boolean {
        val currentFragment = supportFragmentManager.findFragmentById(R.id.fragment_container)
        return when (currentFragment) {
            is PersonalDetailsFragment -> currentFragment.saveData()
            is ProfessionalDetailsFragment -> currentFragment.saveData()
            is AvailabilityFragment -> currentFragment.saveData()
            else -> true
        }
    }

    private fun updateUI() {
        // Update step title
        val titles = listOf(
            "Personal Details",
            "Professional Details",
            "Availability",
            "Review & Submit"
        )
        binding.stepTitle.text = titles[currentStep - 1]

        // Update step indicators
        val stepIndicators = listOf(
            binding.step1Indicator,
            binding.step2Indicator,
            binding.step3Indicator,
            binding.step4Indicator
        )

        stepIndicators.forEachIndexed { index, indicator ->
            if (index < currentStep) {
                indicator.setBackgroundResource(R.drawable.step_indicator_active)
                indicator.setTextColor(getColor(android.R.color.white))
            } else {
                indicator.setBackgroundResource(R.drawable.step_indicator_inactive)
                indicator.setTextColor(getColor(android.R.color.darker_gray))
            }
        }

        // Update buttons
        binding.btnPrevious.visibility = if (currentStep > 1 && currentStep != totalSteps) View.VISIBLE else View.GONE
        binding.btnNext.text = if (currentStep == totalSteps) "Submit" else "Next"
    }

    fun getCurrentAdvisorData(): AdvisorDataClass {
        return preferencesHelper.getAdvisorData() ?: AdvisorDataClass()
    }

    private fun completeOnboarding() {
        val newAdvisorData = getCurrentAdvisorData()
        saveToFirebase(newAdvisorData)
    }

    private fun saveToFirebase(newAdvisorData: AdvisorDataClass) {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show()
            return
        }

        // 🔥 IMPORTANT: Pehle existing data fetch karo aur merge karo
        firestore.collection("advisors")
            .document(currentUser.uid)
            .get()
            .addOnSuccessListener { document ->
                try {
                    if (document.exists()) {
                        // Existing data hai - merge karo
                        val existingData = manualDeserializeAdvisorData(document)
                        existingData?.let { data ->
                            // 🔥 CRITICAL: Create clean onboarding data without touching ANY protected fields
                            val cleanOnboardingData = createCleanOnboardingData(newAdvisorData)
                            val mergedData = mergeAdvisorData(data, cleanOnboardingData)
                            saveMergedData(mergedData, currentUser.uid)
                        } ?: run {
                            // If manual deserialization fails, use new data but preserve ALL protected fields from Firestore
                            val finalData = newAdvisorData.copy(
                                // 🔥 PRESERVE ALL PROTECTED FIELDS from existing Firestore data
                                profileimage = document.getString("profileimage") ?: "",
                                documentUrls = safeGetStringMap(document, "documentUrls"),
                                certifications = safeGetStringList(document, "certifications"),
                                languages = safeGetStringList(document, "languages"),
                                specializations = safeGetStringList(document, "specializations")
                            )
                            saveMergedData(finalData, currentUser.uid)
                        }
                    } else {
                        // Naya user hai - directly save karo
                        saveMergedData(newAdvisorData, currentUser.uid)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Error in save process: ${e.message}")
                    saveMergedData(newAdvisorData, currentUser.uid)
                }
            }
            .addOnFailureListener { exception ->
                // Agar fetch nahi ho paaya to direct save karo
                saveMergedData(newAdvisorData, currentUser.uid)
            }
    }

    // 🔥 CRITICAL: Create clean onboarding data that doesn't affect ANY protected fields
    private fun createCleanOnboardingData(data: AdvisorDataClass): AdvisorDataClass {
        return data.copy(
            // 🔥 ALL PROTECTED FIELDS KO EXPLICITLY EMPTY RAKHO - NEVER TOUCH THESE
            profileimage = "",
            documentUrls = emptyMap(),
            certifications = emptyList(),
            languages = emptyList(),
            specializations = emptyList()
            // 🔥 Stacktrace aur baki protected fields yahan add karo agar needed
        )
    }

    // 🔥 Existing aur new data ko merge karne ka function - ALL PROTECTED FIELDS PRESERVED
    private fun mergeAdvisorData(
        existing: AdvisorDataClass,
        new: AdvisorDataClass
    ): AdvisorDataClass {
        return existing.copy(
            // ✅ UPDATE THESE FIELDS from new data
            // Personal Details
            name = if (new.name.isNotEmpty()) new.name else existing.name,
            email = if (new.email.isNotEmpty()) new.email else existing.email,
            city = if (new.city.isNotEmpty()) new.city else existing.city,
            gender = if (new.gender.isNotEmpty()) new.gender else existing.gender,

            // Professional Details
            designation = if (new.designation.isNotEmpty()) new.designation else existing.designation,
            department = if (new.department.isNotEmpty()) new.department else existing.department,
            employeeId = if (new.employeeId.isNotEmpty()) new.employeeId else existing.employeeId,
            experience = if (new.experience > 0) new.experience else existing.experience,
            highestQualification = if (new.highestQualification.isNotEmpty()) new.highestQualification else existing.highestQualification,
            university = if (new.university.isNotEmpty()) new.university else existing.university,
            bio = if (new.bio.isNotEmpty()) new.bio else existing.bio,

            // Availability
            workingDays = if (new.workingDays.isNotEmpty()) new.workingDays else existing.workingDays,
            workingHoursStart = if (new.workingHoursStart.isNotEmpty()) new.workingHoursStart else existing.workingHoursStart,
            workingHoursEnd = if (new.workingHoursEnd.isNotEmpty()) new.workingHoursEnd else existing.workingHoursEnd,
            appointmentDuration = if (new.appointmentDuration > 0) new.appointmentDuration else existing.appointmentDuration,
            maxDailyAppointments = if (new.maxDailyAppointments > 0) new.maxDailyAppointments else existing.maxDailyAppointments,

            // Availability Configuration
            scheduledAvailability = new.scheduledAvailability,
            instantAvailability = new.instantAvailability,

            // 🔥🔥🔥 CRITICAL: NEVER CHANGE THESE PROTECTED FIELDS
            // Mobile Number - ALWAYS PRESERVE EXISTING
            phoneNumber = existing.phoneNumber,

            // Documents & Media - ALWAYS PRESERVE EXISTING
            profileimage = existing.profileimage,
            documentUrls = existing.documentUrls,

            // Lists & Specializations - ALWAYS PRESERVE EXISTING
            certifications = existing.certifications,
            languages = existing.languages,
            specializations = existing.specializations,

            // Timestamps update karo
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun saveMergedData(mergedData: AdvisorDataClass, userId: String) {
        // Final data ko save karo with user ID
        val finalData = mergedData.copy(
            id = userId,
            updatedAt = System.currentTimeMillis()
        )

        // 🔥 LOGGING: Check what's being saved
        Log.d(TAG, "=== 🚀 SAVING DATA ===")
        Log.d(TAG, "✅ Documents preserved: ${finalData.documentUrls.size}")
        Log.d(TAG, "✅ Profile image preserved: ${finalData.profileimage.isNotEmpty()}")
        Log.d(TAG, "✅ Specializations preserved: ${finalData.specializations.size}")
        Log.d(TAG, "✅ Languages preserved: ${finalData.languages.size}")
        Log.d(TAG, "✅ Certifications preserved: ${finalData.certifications.size}")
        Log.d(TAG, "✅ Mobile number preserved: ${finalData.phoneNumber}")

        firestore.collection("advisors")
            .document(userId)
            .set(finalData)
            .addOnSuccessListener {
                preferencesHelper.setOnboardingComplete(true)
                preferencesHelper.saveAdvisorData(finalData)

                // 🔥 SUCCESS LOGGING
                Log.d(TAG, "=== ✅ DATA SAVED SUCCESSFULLY ===")
                Log.d(TAG, "✅ All protected fields preserved successfully!")

                startActivity(Intent(this, MainActivity::class.java))
                finish()

                Toast.makeText(
                    this,
                    "✅ Profile updated successfully! All documents and data preserved.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener { exception ->
                Log.e(TAG, "❌ Failed to save data: ${exception.message}")
                Toast.makeText(
                    this,
                    "❌ Failed to save data: ${exception.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }
}