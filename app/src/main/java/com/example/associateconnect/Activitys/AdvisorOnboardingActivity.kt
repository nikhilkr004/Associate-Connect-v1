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
import com.example.associateconnect.DataClass.BasicInfo
import com.example.associateconnect.DataClass.ProfessionalInfo
import com.example.associateconnect.DataClass.EducationInfo
import com.example.associateconnect.DataClass.AvailabilityInfo
import com.example.associateconnect.DataClass.PricingInfo
import com.example.associateconnect.DataClass.ContactPreferences
import com.example.associateconnect.DataClass.SystemInfo
import com.example.associateconnect.DataClass.PerformanceInfo
import com.example.associateconnect.DataClass.Resources
import com.example.associateconnect.DataClass.TimeInfo
import com.example.associateconnect.DataClass.InstantAvailabilityConfig
import com.example.associateconnect.DataClass.ScheduledAvailabilityConfig
import com.example.associateconnect.MainActivity
import com.example.associateconnect.OnboardingFragments.AvailabilityFragment
import com.example.associateconnect.OnboardingFragments.PersonalDetailsFragment
import com.example.associateconnect.OnboardingFragments.ProfessionalDetailsFragment
import com.example.associateconnect.OnboardingFragments.AvailabilitySlotsFragment
import com.example.associateconnect.OnboardingFragments.PricingFragment
import com.example.associateconnect.DataClass.AvailabilitySchedule
import com.example.associateconnect.PreferencesHelper.PreferencesHelper
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityAdvisorOnboardingBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import java.util.Date

class AdvisorOnboardingActivity : AppCompatActivity() {
    private val binding by lazy {
        ActivityAdvisorOnboardingBinding.inflate(layoutInflater)
    }

    private lateinit var preferencesHelper: PreferencesHelper
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var currentStep = 1
    private val totalSteps = 5 // Reduced to 5 (Removed ReviewFragment)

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
        // UI initialization deferred to startOnboarding() called after data load
    }

    private fun startOnboarding() {
        Log.d(TAG, "🚀 Starting Onboarding at step $currentStep")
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
            startOnboarding()
            return
        }

        com.example.associateconnect.DialogUtils.showLoadingDialog(this, "Loading Profile...")

        firestore.collection("advisors")
            .document(currentUser.uid)
            .get()
            .addOnSuccessListener { document ->
                com.example.associateconnect.DialogUtils.hideLoadingDialog()
                try {
                    if (document.exists()) {
                        // 🔥 MANUAL DESERIALIZATION use karo error avoid karne ke liye
                        val existingData = manualDeserializeAdvisorData(document)
                        existingData?.let { data ->
                            preferencesHelper.saveAdvisorData(data)
                            Log.d(TAG, "✅ Existing data loaded successfully")
                            Log.d(TAG, "📁 Documents count: ${data.resources.documentUrls.size}")
                            Log.d(TAG, "🖼️ Profile image: ${data.basicInfo.profileImage}")
                            Log.d(TAG, "📚 Specializations: ${data.professionalInfo.specializations.size}")
                            Log.d(TAG, "📍 Office Location: '${data.professionalInfo.officeLocation}'")
                            Log.d(TAG, "📅 Virtual Slots: ${data.availabilityInfo.virtualSchedule.generatedSlots.size}")
                            Log.d(TAG, "📅 In-Person Slots: ${data.availabilityInfo.inPersonSchedule.generatedSlots.size}")
                            Log.d(TAG, "🔤 Languages: ${data.professionalInfo.languages.size}")
                            Log.d(TAG, "📜 Certifications: ${data.professionalInfo.certifications.size}")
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
                // Always start onboarding after attempt
                startOnboarding()
            }
            .addOnFailureListener { exception ->
                com.example.associateconnect.DialogUtils.hideLoadingDialog()
                // Error case - registration data se initialize karo
                initializeWithRegistrationData(currentUser)
                Log.e(TAG, "❌ Failed to load data: ${exception.message}")
                Toast.makeText(this, "Using registration data", Toast.LENGTH_SHORT).show()
                startOnboarding()
            }
    }
// ... (skip manualDeserializeAdvisorData and other helpers)

    private fun setupClickListeners() {
        binding.btnNext.setOnClickListener {
            if (validateCurrentStep()) {
                if (currentStep < totalSteps) {
                    currentStep++
                    preferencesHelper.setCurrentStep(currentStep)
                    loadStepFragment(currentStep)
                    updateUI()
                } else {
                    completeOnboarding()
                }
            }
        }

        binding.btnPrevious.setOnClickListener {
            // Validate and Save current step data before going back
            if (validateCurrentStep()) {
                if (currentStep > 1) {
                    currentStep--
                    preferencesHelper.setCurrentStep(currentStep)
                    loadStepFragment(currentStep)
                    updateUI()
                }
            } else {
                Toast.makeText(this, "Please fix errors to save changes", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun loadStepFragment(step: Int) {
        val fragment = when (step) {
            1 -> PersonalDetailsFragment()
            2 -> ProfessionalDetailsFragment()
            3 -> AvailabilityFragment()
            4 -> AvailabilitySlotsFragment()
            5 -> PricingFragment()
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
            is AvailabilitySlotsFragment -> currentFragment.saveData()
            is PricingFragment -> currentFragment.saveData()
            else -> true
        }
    }

    private fun updateUI() {
        // Update Step Indicators
        updateStepIndicator(binding.step1Indicator, 1)
        updateStepIndicator(binding.step2Indicator, 2)
        updateStepIndicator(binding.step3Indicator, 3)
        updateStepIndicator(binding.step4Indicator, 4)
        updateStepIndicator(binding.step5Indicator, 5)

        // Update Title
        binding.stepTitle.text = when (currentStep) {
            1 -> "Personal Details"
            2 -> "Professional Details"
            3 -> "Availability Configuration"
            4 -> "Set Availability Slots"
            5 -> "Set Advising Fees"
            else -> "Onboarding"
        }

        // Update Buttons
        if (currentStep == 1) {
            binding.btnPrevious.visibility = View.GONE
        } else {
            binding.btnPrevious.visibility = View.VISIBLE
        }

        if (currentStep == totalSteps) {
            binding.btnNext.text = "Submit Profile"
        } else {
            binding.btnNext.text = "Next"
        }
    }
    // 🔥 Helper function for safe string retrieval - Prioritizes native Firestore paths
    private fun safeGetString(document: DocumentSnapshot, field: String): String {
        return try {
            // 1. Try native retrieval (handles "parent.child" dot notation automatically)
            val valStr = document.getString(field)
            if (!valStr.isNullOrEmpty()) return valStr
            
            val valObj = document.get(field)
            if (valObj != null) return valObj.toString()

            // 2. Manual fallback for Map structures if native fails (Rare, prevents regression)
            if (field.contains(".")) {
                val parts = field.split(".")
                if (parts.size == 2) {
                    val map = document.get(parts[0]) as? Map<*, *>
                    val res = map?.get(parts[1])?.toString() ?: ""
                    return res
                }
            }
            ""
        } catch (e: Exception) {
            Log.e(TAG, "Error safeGetString $field: ${e.message}")
            ""
        }
    }

    // 🔥 MANUAL DESERIALIZATION function to handle data format issues
    private fun manualDeserializeAdvisorData(document: DocumentSnapshot): AdvisorDataClass? {
        return try {
            val basicInfo = BasicInfo(
                id = safeGetString(document, "basicInfo.id").ifEmpty { safeGetString(document, "id") },
                name = safeGetString(document, "basicInfo.name").ifEmpty { safeGetString(document, "name") },
                email = safeGetString(document, "basicInfo.email").ifEmpty { safeGetString(document, "email") },
                phoneNumber = safeGetString(document, "basicInfo.phoneNumber").ifEmpty { safeGetString(document, "phoneNumber") },
                gender = safeGetString(document, "basicInfo.gender").ifEmpty { safeGetString(document, "gender") },
                city = safeGetString(document, "basicInfo.city").ifEmpty { safeGetString(document, "city") },
                profileImage = safeGetString(document, "basicInfo.profileImage").ifEmpty { safeGetString(document, "profileimage") },
                status = safeGetString(document, "basicInfo.status").ifEmpty { safeGetString(document, "status") }
            )

            val professionalInfo = ProfessionalInfo(
                designation = safeGetString(document, "professionalInfo.designation").ifEmpty { safeGetString(document, "designation") },
                department = safeGetString(document, "professionalInfo.department").ifEmpty { safeGetString(document, "department") },
                experience = document.getLong("professionalInfo.experience")?.toInt() ?: document.getLong("experience")?.toInt() ?: 0,
                yearsInOrganization = document.getLong("professionalInfo.yearsInOrganization")?.toInt() ?: document.getLong("yearsInOrganization")?.toInt() ?: 0,
                employeeId = safeGetString(document, "professionalInfo.employeeId").ifEmpty { safeGetString(document, "employeeId") },
                bio = safeGetString(document, "professionalInfo.bio").ifEmpty { safeGetString(document, "bio") },
                officeLocation = safeGetString(document, "professionalInfo.officeLocation").ifEmpty { safeGetString(document, "officeLocation") },
                specializations = safeGetStringList(document, "professionalInfo.specializations").ifEmpty { safeGetStringList(document, "specializations") },
                certifications = safeGetStringList(document, "professionalInfo.certifications").ifEmpty { safeGetStringList(document, "certifications") },
                languages = safeGetStringList(document, "professionalInfo.languages").ifEmpty { safeGetStringList(document, "languages") },
                specializationUrls = safeGetStringMap(document, "professionalInfo.specializationUrls") // New Field
            )

            val educationInfo = EducationInfo(
                highestQualification = safeGetString(document, "educationInfo.highestQualification").ifEmpty { safeGetString(document, "highestQualification") },
                qualificationField = safeGetString(document, "educationInfo.qualificationField").ifEmpty { safeGetString(document, "qualificationField") },
                university = safeGetString(document, "educationInfo.university").ifEmpty { safeGetString(document, "university") },
                highestQualificationUrl = safeGetString(document, "educationInfo.highestQualificationUrl") // New Field
            )

            val availabilityInfo = AvailabilityInfo(
                workingDays = safeGetStringList(document, "availabilityInfo.workingDays").ifEmpty { safeGetStringList(document, "workingDays") },
                workingHoursStart = safeGetString(document, "availabilityInfo.workingHoursStart").ifEmpty { safeGetString(document, "workingHoursStart") },
                workingHoursEnd = safeGetString(document, "availabilityInfo.workingHoursEnd").ifEmpty { safeGetString(document, "workingHoursEnd") },
                appointmentDuration = document.getLong("availabilityInfo.appointmentDuration")?.toInt() ?: document.getLong("appointmentDuration")?.toInt() ?: 30,
                maxDailyAppointments = document.getLong("availabilityInfo.maxDailyAppointments")?.toInt() ?: document.getLong("maxDailyAppointments")?.toInt() ?: 10,
                scheduledAvailability = safeGetScheduledAvailabilityConfig(document, "availabilityInfo.scheduledAvailability"), // Simplified check, assumes new structure or empty
                instantAvailability = safeGetInstantAvailabilityConfig(document, "availabilityInfo.instantAvailability"), // Simplified check
                virtualSchedule = safeGetAvailabilitySchedule(document, "availabilityInfo.virtualSchedule"),
                inPersonSchedule = safeGetAvailabilitySchedule(document, "availabilityInfo.inPersonSchedule")
            )
            
            // ... (rest is same)
            val pricingInfo = safeGetPricingInfo(document, "pricingInfo")

            val contactPreferences = ContactPreferences(
                preferredContactMethod = safeGetString(document, "contactPreferences.preferredContactMethod").ifEmpty { safeGetString(document, "preferredContactMethod") },
                responseTime = safeGetString(document, "contactPreferences.responseTime").ifEmpty { safeGetString(document, "responseTime") }
            )

            val systemInfo = SystemInfo(
                userRole = safeGetString(document, "systemInfo.userRole").ifEmpty { safeGetString(document, "userRole") }.ifEmpty { "advisor" },
                accessLevel = safeGetString(document, "systemInfo.accessLevel").ifEmpty { safeGetString(document, "accessLevel") }.ifEmpty { "basic" },
                canGenerateReports = document.getBoolean("systemInfo.canGenerateReports") ?: document.getBoolean("canGenerateReports") ?: false,
                canManageResources = document.getBoolean("systemInfo.canManageResources") ?: document.getBoolean("canManageResources") ?: false
            )
            
            // ... (performanceInfo, resources, timeInfo same)
            val performanceInfo = PerformanceInfo(
                totalStudentsAdvised = document.getLong("performanceInfo.totalStudentsAdvised")?.toInt() ?: document.getLong("totalStudentsAdvised")?.toInt() ?: 0,
                rating = document.getDouble("performanceInfo.rating") ?: document.getDouble("rating") ?: 0.0,
                reviewCount = document.getLong("performanceInfo.reviewCount")?.toInt() ?: document.getLong("reviewCount")?.toInt() ?: 0
            )

            val resources = Resources(
                linkedinProfile = safeGetString(document, "resources.linkedinProfile").ifEmpty { safeGetString(document, "linkedinProfile") },
                website = safeGetString(document, "resources.website").ifEmpty { safeGetString(document, "website") },
                documentUrls = safeGetStringMap(document, "resources.documentUrls").ifEmpty { safeGetStringMap(document, "documentUrls") }
            )

            val timeInfo = TimeInfo(
                createdAt = getTimestampOrLong(document, "timeInfo.createdAt") ?: getTimestampOrLong(document, "createdAt") ?: Timestamp.now(),
                updatedAt = getTimestampOrLong(document, "timeInfo.updatedAt") ?: getTimestampOrLong(document, "updatedAt") ?: Timestamp.now(),
                lastLogin = getTimestampOrLong(document, "timeInfo.lastLogin") ?: getTimestampOrLong(document, "lastLogin") ?: Timestamp.now()
            )

            AdvisorDataClass(
                basicInfo = basicInfo,
                professionalInfo = professionalInfo,
                educationInfo = educationInfo,
                availabilityInfo = availabilityInfo,
                pricingInfo = pricingInfo,
                contactPreferences = contactPreferences,
                systemInfo = systemInfo,
                performanceInfo = performanceInfo,
                resources = resources,
                timeInfo = timeInfo
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ Manual deserialization failed: ${e.message}")
            null
        }
    }

    // 🔥 Helper to get Timestamp from either Timestamp or Long
    private fun getTimestampOrLong(document: DocumentSnapshot, field: String): com.google.firebase.Timestamp? {
        return try {
            val value = document.get(field)
            when (value) {
                is com.google.firebase.Timestamp -> value
                is Long -> com.google.firebase.Timestamp(java.util.Date(value))
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    // 🔥 SAFE function to get String List from Firestore - Updated for nested or flat
    private fun safeGetStringList(document: DocumentSnapshot, field: String): List<String> {
        return try {
// ... existing safeGetStringList implementation ...
            // Support dot notation for nested fields e.g. "professionalInfo.languages"
            val parts = field.split(".")
            var data: Any? = null
            if (parts.size == 2) {
                 val map = document.get(parts[0]) as? Map<*, *>
                 data = map?.get(parts[1])
            } else {
                 data = document.get(field)
            }
            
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
// ... existing safeGetStringMap ...
// ... existing safeGetScheduledAvailabilityConfig ...
// ... existing safeGetInstantAvailabilityConfig ...
// ... existing initializeWithRegistrationData ...
// ... existing initializeWithDefaultData ...
// ... existing createCleanOnboardingData ...

    // 🔥 Existing aur new data ko merge karne ka function - ALL PROTECTED FIELDS PRESERVED
    private fun mergeAdvisorData(
        existing: AdvisorDataClass,
        new: AdvisorDataClass
    ): AdvisorDataClass {
        return existing.copy(
            basicInfo = existing.basicInfo.copy(
                name = if (new.basicInfo.name.isNotEmpty()) new.basicInfo.name else existing.basicInfo.name,
                email = if (new.basicInfo.email.isNotEmpty()) new.basicInfo.email else existing.basicInfo.email,
                city = if (new.basicInfo.city.isNotEmpty()) new.basicInfo.city else existing.basicInfo.city,
                gender = if (new.basicInfo.gender.isNotEmpty()) new.basicInfo.gender else existing.basicInfo.gender,
                phoneNumber = existing.basicInfo.phoneNumber, // PROTECTED
                profileImage = existing.basicInfo.profileImage // PROTECTED
            ),
            professionalInfo = existing.professionalInfo.copy(
                designation = if (new.professionalInfo.designation.isNotEmpty()) new.professionalInfo.designation else existing.professionalInfo.designation,
                department = if (new.professionalInfo.department.isNotEmpty()) new.professionalInfo.department else existing.professionalInfo.department,
                employeeId = if (new.professionalInfo.employeeId.isNotEmpty()) new.professionalInfo.employeeId else existing.professionalInfo.employeeId,
                experience = if (new.professionalInfo.experience > 0) new.professionalInfo.experience else existing.professionalInfo.experience,
                bio = if (new.professionalInfo.bio.isNotEmpty()) new.professionalInfo.bio else existing.professionalInfo.bio,
                // Allow overriding lists if new data is provided
                specializations = if (new.professionalInfo.specializations.isNotEmpty()) new.professionalInfo.specializations else existing.professionalInfo.specializations,
                specializationUrls = if (new.professionalInfo.specializationUrls.isNotEmpty()) new.professionalInfo.specializationUrls else existing.professionalInfo.specializationUrls,
                certifications = if (new.professionalInfo.certifications.isNotEmpty()) new.professionalInfo.certifications else existing.professionalInfo.certifications,
                languages = if (new.professionalInfo.languages.isNotEmpty()) new.professionalInfo.languages else existing.professionalInfo.languages
            ),
            educationInfo = existing.educationInfo.copy(
                highestQualification = if (new.educationInfo.highestQualification.isNotEmpty()) new.educationInfo.highestQualification else existing.educationInfo.highestQualification,
                highestQualificationUrl = if (new.educationInfo.highestQualificationUrl.isNotEmpty()) new.educationInfo.highestQualificationUrl else existing.educationInfo.highestQualificationUrl,
                university = if (new.educationInfo.university.isNotEmpty()) new.educationInfo.university else existing.educationInfo.university
            ),
            availabilityInfo = existing.availabilityInfo.copy(
                 workingDays = if (new.availabilityInfo.workingDays.isNotEmpty()) new.availabilityInfo.workingDays else existing.availabilityInfo.workingDays,
                 workingHoursStart = if (new.availabilityInfo.workingHoursStart.isNotEmpty()) new.availabilityInfo.workingHoursStart else existing.availabilityInfo.workingHoursStart,
                 workingHoursEnd = if (new.availabilityInfo.workingHoursEnd.isNotEmpty()) new.availabilityInfo.workingHoursEnd else existing.availabilityInfo.workingHoursEnd,
                 appointmentDuration = if (new.availabilityInfo.appointmentDuration > 0) new.availabilityInfo.appointmentDuration else existing.availabilityInfo.appointmentDuration,
                 maxDailyAppointments = if (new.availabilityInfo.maxDailyAppointments > 0) new.availabilityInfo.maxDailyAppointments else existing.availabilityInfo.maxDailyAppointments,
                 scheduledAvailability = new.availabilityInfo.scheduledAvailability,
                 instantAvailability = new.availabilityInfo.instantAvailability,
                 virtualSchedule = new.availabilityInfo.virtualSchedule,
                 inPersonSchedule = new.availabilityInfo.inPersonSchedule
            ),
            pricingInfo = if (new.pricingInfo.instantChatFee != 0 || new.pricingInfo.scheduledChatFee != 0) new.pricingInfo else existing.pricingInfo, // Simple check if new data has any values
            resources = existing.resources.copy(
                documentUrls = existing.resources.documentUrls // PROTECTED
            ),
            timeInfo = existing.timeInfo.copy(
                updatedAt = Timestamp.now()
            )
        )
    }

    private fun saveMergedData(mergedData: AdvisorDataClass, userId: String) {
        // Final data ko save karo with user ID
        val finalData = mergedData.copy(
            basicInfo = mergedData.basicInfo.copy(id = userId),
            timeInfo = mergedData.timeInfo.copy(updatedAt = Timestamp.now())
        )

        // 🔥 LOGGING: Check what's being saved
        Log.d(TAG, "=== 🚀 SAVING DATA ===")
        Log.d(TAG, "✅ Documents preserved: ${finalData.resources.documentUrls.size}")
        Log.d(TAG, "✅ Profile image preserved: ${finalData.basicInfo.profileImage.isNotEmpty()}")

        firestore.collection("advisors")
            .document(userId)
            .set(finalData)
            .addOnSuccessListener {
                preferencesHelper.setOnboardingComplete(true)
                preferencesHelper.saveAdvisorData(finalData)

                Log.d(TAG, "=== ✅ DATA SAVED SUCCESSFULLY ===")
                startActivity(Intent(this, MainActivity::class.java))
                finish()

                Toast.makeText(this, "✅ Profile updated!", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { exception ->
                Log.e(TAG, "❌ Failed to save data: ${exception.message}")
                Toast.makeText(this, "❌ Failed: ${exception.message}", Toast.LENGTH_SHORT).show()
            }
    }



    private fun updateStepIndicator(view: android.widget.TextView, step: Int) {
        if (currentStep >= step) {
            view.setBackgroundResource(R.drawable.step_indicator_active)
            view.setTextColor(android.graphics.Color.WHITE)
        } else {
            view.setBackgroundResource(R.drawable.step_indicator_inactive)
            view.setTextColor(android.graphics.Color.parseColor("#666666"))
        }
    }

    private fun getCurrentAdvisorData(): AdvisorDataClass {
        return preferencesHelper.getAdvisorData() ?: AdvisorDataClass()
    }

    private fun completeOnboarding() {
        val newData = getCurrentAdvisorData()
        val userId = auth.currentUser?.uid
        
        if (userId == null) {
            Toast.makeText(this, "User not authenticated", Toast.LENGTH_SHORT).show()
            return
        }
        
        binding.btnNext.isEnabled = false
        binding.btnNext.text = "Saving..."

        firestore.collection("advisors").document(userId).get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val existingData = manualDeserializeAdvisorData(document) ?: AdvisorDataClass()
                    val mergedData = mergeAdvisorData(existingData, newData)
                    saveMergedData(mergedData, userId)
                } else {
                    saveMergedData(newData, userId)
                }
            }
            .addOnFailureListener { e ->
                 Log.e(TAG, "Failed to fetch for merge: ${e.message}")
                 Toast.makeText(this, "Error syncing data. Retrying...", Toast.LENGTH_SHORT).show()
                 saveMergedData(newData, userId)
                 binding.btnNext.isEnabled = true
                 binding.btnNext.text = "Submit Profile"
            }
    }

    // Alias for legacy calls
    private fun saveToFirebase(data: AdvisorDataClass) {
        val userId = auth.currentUser?.uid ?: return
        saveMergedData(data, userId)
    }

    private fun initializeWithDefaultData() {
        val defaultData = createCleanOnboardingData()
        preferencesHelper.saveAdvisorData(defaultData)
    }

    private fun initializeWithRegistrationData(user: com.google.firebase.auth.FirebaseUser?) {
        val defaultData = createCleanOnboardingData()
        
        // If user is available, pre-fill basic info
        val initializedData = if (user != null) {
            defaultData.copy(
                basicInfo = defaultData.basicInfo.copy(
                    id = user.uid,
                    name = user.displayName ?: "",
                    email = user.email ?: "",
                    phoneNumber = user.phoneNumber ?: ""
                )
            )
        } else {
            defaultData
        }
        
        preferencesHelper.saveAdvisorData(initializedData)
    }

    private fun createCleanOnboardingData(): AdvisorDataClass {
        return AdvisorDataClass(
             basicInfo = BasicInfo(),
             professionalInfo = ProfessionalInfo(),
             educationInfo = EducationInfo(),
             availabilityInfo = AvailabilityInfo(),
             pricingInfo = PricingInfo(),
             contactPreferences = ContactPreferences(),
             systemInfo = SystemInfo(),
             performanceInfo = PerformanceInfo(),
             resources = Resources(),
             timeInfo = TimeInfo()
        )
    }

    private fun safeGetStringMap(document: DocumentSnapshot, field: String): Map<String, String> {
        return try {
            val map = document.get(field) as? Map<*, *>
            val resultMap = mutableMapOf<String, String>()
            map?.forEach { (key, value) ->
                if (key is String && value is String) {
                    resultMap[key] = value
                }
            }
            resultMap
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun safeGetScheduledAvailabilityConfig(document: DocumentSnapshot, field: String): ScheduledAvailabilityConfig {
        return try {
            val map = document.get(field) as? Map<String, Any>
            if (map != null) {
                ScheduledAvailabilityConfig(
                    isChatEnabled = map["chatEnabled"] as? Boolean ?: false,
                    isAudioCallEnabled = map["audioCallEnabled"] as? Boolean ?: false,
                    isVideoCallEnabled = map["videoCallEnabled"] as? Boolean ?: false,
                    isInPersonEnabled = map["inPersonEnabled"] as? Boolean ?: false,
                    isOfficeVisitEnabled = map["officeVisitEnabled"] as? Boolean ?: false
                )
            } else {
                ScheduledAvailabilityConfig()
            }
        } catch (e: Exception) {
            ScheduledAvailabilityConfig()
        }
    }

    private fun safeGetInstantAvailabilityConfig(document: DocumentSnapshot, field: String): InstantAvailabilityConfig {
        return try {
            val map = document.get(field) as? Map<String, Any>
            if (map != null) {
                InstantAvailabilityConfig(
                    isChatEnabled = map["chatEnabled"] as? Boolean ?: false,
                    isAudioCallEnabled = map["audioCallEnabled"] as? Boolean ?: false,
                    isVideoCallEnabled = map["videoCallEnabled"] as? Boolean ?: false
                )
            } else {
                InstantAvailabilityConfig()
            }
        } catch (e: Exception) {
            InstantAvailabilityConfig()
        }
    }

    private fun safeGetAvailabilitySchedule(document: DocumentSnapshot, field: String): AvailabilitySchedule {
        return try {
            // Log what we found
            val rawObj = document.get(field)
            Log.d(TAG, "🔍 Parsing Schedule '$field'. Found type: ${rawObj?.javaClass?.simpleName}")

            val map = rawObj as? Map<String, Any>
            if (map != null) {
                // Safely cast generatedSlots
                val slotsList = when (val rawSlots = map["generatedSlots"]) {
                    is List<*> -> rawSlots.mapNotNull { it?.toString() }
                    else -> emptyList()
                }
                
                // Safely cast activeDays
                val activeDaysList = when (val rawDays = map["activeDays"]) {
                    is List<*> -> rawDays.mapNotNull { it?.toString() }
                    else -> emptyList()
                }
                
                Log.d(TAG, "   ✅ Days: $activeDaysList, Slots: ${slotsList.size}")

                AvailabilitySchedule(
                    startTime = map["startTime"] as? String ?: "",
                    endTime = map["endTime"] as? String ?: "",
                    activeDays = activeDaysList,
                    duration = (map["duration"] as? Long)?.toInt() ?: 15,
                    generatedSlots = slotsList
                )
            } else {
                Log.w(TAG, "   ⚠️ Map is null for $field")
                AvailabilitySchedule()
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error parsing schedule for $field: ${e.message}")
            AvailabilitySchedule()
        }
    }

    private fun safeGetPricingInfo(document: DocumentSnapshot, field: String): PricingInfo {
        return try {
             val map = document.get(field) as? Map<String, Any>
             if (map != null) {
                 PricingInfo(
                     instantChatFee = (map["instantChatFee"] as? Long)?.toInt() ?: 0,
                     instantAudioFee = (map["instantAudioFee"] as? Long)?.toInt() ?: 0,
                     instantVideoFee = (map["instantVideoFee"] as? Long)?.toInt() ?: 0,
                     scheduledChatFee = (map["scheduledChatFee"] as? Long)?.toInt() ?: 0,
                     scheduledAudioFee = (map["scheduledAudioFee"] as? Long)?.toInt() ?: 0,
                     scheduledVideoFee = (map["scheduledVideoFee"] as? Long)?.toInt() ?: 0,
                     scheduledInPersonFee = (map["scheduledInPersonFee"] as? Long)?.toInt() ?: 0
                 )
             } else {
                 PricingInfo()
             }
        } catch (e: Exception) {
            PricingInfo()
        }
    }


}