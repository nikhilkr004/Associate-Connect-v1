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
import com.example.associateconnect.OnboardingFragments.ReviewFragment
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
    private val totalSteps = 6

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
                            Log.d(TAG, "📁 Documents count: ${data.resources.documentUrls.size}")
                            Log.d(TAG, "🖼️ Profile image: ${data.basicInfo.profileImage}")
                            Log.d(TAG, "📚 Specializations: ${data.professionalInfo.specializations.size}")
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
            val basicInfo = BasicInfo(
                id = document.getString("basicInfo.id") ?: document.getString("id") ?: "",
                name = document.getString("basicInfo.name") ?: document.getString("name") ?: "",
                email = document.getString("basicInfo.email") ?: document.getString("email") ?: "",
                phoneNumber = document.getString("basicInfo.phoneNumber") ?: document.getString("phoneNumber") ?: "",
                gender = document.getString("basicInfo.gender") ?: document.getString("gender") ?: "",
                city = document.getString("basicInfo.city") ?: document.getString("city") ?: "",
                profileImage = document.getString("basicInfo.profileImage") ?: document.getString("profileimage") ?: "",
                status = document.getString("basicInfo.status") ?: document.getString("status") ?: ""
            )

            val professionalInfo = ProfessionalInfo(
                designation = document.getString("professionalInfo.designation") ?: document.getString("designation") ?: "",
                department = document.getString("professionalInfo.department") ?: document.getString("department") ?: "",
                experience = document.getLong("professionalInfo.experience")?.toInt() ?: document.getLong("experience")?.toInt() ?: 0,
                yearsInOrganization = document.getLong("professionalInfo.yearsInOrganization")?.toInt() ?: document.getLong("yearsInOrganization")?.toInt() ?: 0,
                employeeId = document.getString("professionalInfo.employeeId") ?: document.getString("employeeId") ?: "",
                bio = document.getString("professionalInfo.bio") ?: document.getString("bio") ?: "",
                officeLocation = document.getString("professionalInfo.officeLocation") ?: document.getString("officeLocation") ?: "",
                specializations = safeGetStringList(document, "professionalInfo.specializations").ifEmpty { safeGetStringList(document, "specializations") },
                certifications = safeGetStringList(document, "professionalInfo.certifications").ifEmpty { safeGetStringList(document, "certifications") },
                languages = safeGetStringList(document, "professionalInfo.languages").ifEmpty { safeGetStringList(document, "languages") },
                specializationUrls = safeGetStringMap(document, "professionalInfo.specializationUrls") // New Field
            )

            val educationInfo = EducationInfo(
                highestQualification = document.getString("educationInfo.highestQualification") ?: document.getString("highestQualification") ?: "",
                qualificationField = document.getString("educationInfo.qualificationField") ?: document.getString("qualificationField") ?: "",
                university = document.getString("educationInfo.university") ?: document.getString("university") ?: "",
                highestQualificationUrl = document.getString("educationInfo.highestQualificationUrl") ?: "" // New Field
            )

            val availabilityInfo = AvailabilityInfo(
                workingDays = safeGetStringList(document, "availabilityInfo.workingDays").ifEmpty { safeGetStringList(document, "workingDays") },
                workingHoursStart = document.getString("availabilityInfo.workingHoursStart") ?: document.getString("workingHoursStart") ?: "",
                workingHoursEnd = document.getString("availabilityInfo.workingHoursEnd") ?: document.getString("workingHoursEnd") ?: "",
                appointmentDuration = document.getLong("availabilityInfo.appointmentDuration")?.toInt() ?: document.getLong("appointmentDuration")?.toInt() ?: 30,
                maxDailyAppointments = document.getLong("availabilityInfo.maxDailyAppointments")?.toInt() ?: document.getLong("maxDailyAppointments")?.toInt() ?: 10,
                scheduledAvailability = safeGetScheduledAvailabilityConfig(document, "availabilityInfo.scheduledAvailability"), // Simplified check, assumes new structure or empty
                instantAvailability = safeGetInstantAvailabilityConfig(document, "availabilityInfo.instantAvailability"), // Simplified check
                virtualSchedule = safeGetAvailabilitySchedule(document, "availabilityInfo.virtualSchedule"),
                inPersonSchedule = safeGetAvailabilitySchedule(document, "availabilityInfo.inPersonSchedule")
            )

            // If needed, we could check document.get("scheduledAvailability") if the above returns default.
            
            val pricingInfo = safeGetPricingInfo(document, "pricingInfo")

            val contactPreferences = ContactPreferences(
                preferredContactMethod = document.getString("contactPreferences.preferredContactMethod") ?: document.getString("preferredContactMethod") ?: "",
                responseTime = document.getString("contactPreferences.responseTime") ?: document.getString("responseTime") ?: ""
            )

            val systemInfo = SystemInfo(
                userRole = document.getString("systemInfo.userRole") ?: document.getString("userRole") ?: "advisor",
                accessLevel = document.getString("systemInfo.accessLevel") ?: document.getString("accessLevel") ?: "basic",
                canGenerateReports = document.getBoolean("systemInfo.canGenerateReports") ?: document.getBoolean("canGenerateReports") ?: false,
                canManageResources = document.getBoolean("systemInfo.canManageResources") ?: document.getBoolean("canManageResources") ?: false
            )

            val performanceInfo = PerformanceInfo(
                totalStudentsAdvised = document.getLong("performanceInfo.totalStudentsAdvised")?.toInt() ?: document.getLong("totalStudentsAdvised")?.toInt() ?: 0,
                rating = document.getDouble("performanceInfo.rating") ?: document.getDouble("rating") ?: 0.0,
                reviewCount = document.getLong("performanceInfo.reviewCount")?.toInt() ?: document.getLong("reviewCount")?.toInt() ?: 0
            )

            val resources = Resources(
                linkedinProfile = document.getString("resources.linkedinProfile") ?: document.getString("linkedinProfile") ?: "",
                website = document.getString("resources.website") ?: document.getString("website") ?: "",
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
            if (currentStep > 1) {
                currentStep--
                preferencesHelper.setCurrentStep(currentStep)
                loadStepFragment(currentStep)
                updateUI()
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
            6 -> ReviewFragment()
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
            is ReviewFragment -> true 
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
        updateStepIndicator(binding.step6Indicator, 6)
        // Note: Assuming there is a step6Indicator in layout or we reuse one? 
        // If layout doesn't have step6, we might need to add it or just support 6 steps logically.
        // For now, I will not update step6Indicator as it doesn't exist in XML yet.

        // Update Title
        binding.stepTitle.text = when (currentStep) {
            1 -> "Personal Details"
            2 -> "Professional Details"
            3 -> "Availability Configuration"
            4 -> "Set Availability Slots"
            5 -> "Set Advising Fees"
            6 -> "Review & Submit"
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
            val map = document.get(field) as? Map<String, Any>
            if (map != null) {
                AvailabilitySchedule(
                    startTime = map["startTime"] as? String ?: "",
                    endTime = map["endTime"] as? String ?: "",
                    activeDays = (map["activeDays"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                    duration = (map["duration"] as? Long)?.toInt() ?: 15,
                    generatedSlots = (map["generatedSlots"] as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                )
            } else {
                AvailabilitySchedule()
            }
        } catch (e: Exception) {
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