package com.example.associateconnect.DataClass

import com.google.firebase.Timestamp
import java.util.Date

// 🔹 1. Basic Info
data class BasicInfo(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val gender: String = "",
    val city: String = "",
    val profileImage: String = "",
    val status: String = ""
)

// 🔹 2. Professional Info
data class ProfessionalInfo(
    val designation: String = "",
    val department: String = "",
    val experience: Int = 0,
    val yearsInOrganization: Int = 0,
    val employeeId: String = "",
    val bio: String = "",
    val officeLocation: String = "",
    val specializations: List<String> = emptyList(),
    val certifications: List<String> = emptyList(),
    val languages: List<String> = emptyList()
)

// 🔹 3. Education
data class EducationInfo(
    val highestQualification: String = "",
    val qualificationField: String = "",
    val university: String = ""
)

// 🔹 4. Availability & Scheduling
data class AvailabilityInfo(
    val workingDays: List<String> = emptyList(),
    val workingHoursStart: String = "",
    val workingHoursEnd: String = "",
    val appointmentDuration: Int = 30,
    val maxDailyAppointments: Int = 10,
    val scheduledAvailability: ScheduledAvailabilityConfig = ScheduledAvailabilityConfig(),
    val instantAvailability: InstantAvailabilityConfig = InstantAvailabilityConfig()
)

// 🔹 5. Communication Preferences
data class ContactPreferences(
    val preferredContactMethod: String = "",
    val responseTime: String = ""
)

// 🔹 6. System & Permissions
data class SystemInfo(
    val userRole: String = "advisor",
    val accessLevel: String = "basic",
    val canGenerateReports: Boolean = false,
    val canManageResources: Boolean = false
)

// 🔹 7. Performance & Reviews
data class PerformanceInfo(
    val totalStudentsAdvised: Int = 0,
    val rating: Double = 0.0,
    val reviewCount: Int = 0
)

// 🔹 8. Links & Documents
data class Resources(
    val linkedinProfile: String = "",
    val website: String = "",
    val documentUrls: Map<String, String> = emptyMap()
)

// 🔹 9. Timestamps
// 🔹 9. Timestamps
data class TimeInfo(
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now(),
    val lastLogin: Timestamp = Timestamp.now()
)

// 🚀 Final Advisor Data Class (MINIMUM NODES)
data class AdvisorDataClass(
    val basicInfo: BasicInfo = BasicInfo(),
    val professionalInfo: ProfessionalInfo = ProfessionalInfo(),
    val educationInfo: EducationInfo = EducationInfo(),
    val availabilityInfo: AvailabilityInfo = AvailabilityInfo(),
    val contactPreferences: ContactPreferences = ContactPreferences(),
    val systemInfo: SystemInfo = SystemInfo(),
    val performanceInfo: PerformanceInfo = PerformanceInfo(),
    val resources: Resources = Resources(),
    val timeInfo: TimeInfo = TimeInfo()
) {
    // Get full professional title
    fun getProfessionalTitle(): String {
        return "${professionalInfo.designation} - ${professionalInfo.department}"
    }
}
