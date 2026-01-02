package com.example.associateconnect.data.repository

import com.example.associateconnect.data.model.AdvisorStatusDataClass
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

class AdvisorRepository {

    private val db = FirebaseFirestore.getInstance()

    fun getAdvisorStatusFlow(advisorId: String): Flow<AdvisorStatusDataClass?> = callbackFlow {
        if (advisorId.isEmpty()) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val listener = db.collection("advisor_status")
            .document(advisorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    val status = snapshot.toObject(AdvisorStatusDataClass::class.java)
                    trySend(status)
                } else {
                    trySend(null)
                }
            }

        awaitClose { listener.remove() }
    }

    suspend fun getAdvisorStatus(advisorId: String): AdvisorStatusDataClass? {
        return try {
            val snapshot = db.collection("advisor_status").document(advisorId).get().await()
            snapshot.toObject(AdvisorStatusDataClass::class.java)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun saveStatus(advisorId: String, status: AdvisorStatusDataClass) {
        db.collection("advisor_status").document(advisorId).set(status).await()
    }

    suspend fun updateMainAdvisorStatus(advisorId: String, isActive: Boolean, status: String) {
        val updates = mapOf(
            "isactive" to isActive,
            "updatedAt" to System.currentTimeMillis(),
            "lastActive" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        db.collection("advisors").document(advisorId).update(updates).await()
    }

    fun getAdvisor(advisorId: String): Flow<com.example.associateconnect.utils.Resource<com.example.associateconnect.data.model.AdvisorDataClass>> = callbackFlow {
        trySend(com.example.associateconnect.utils.Resource.Loading())
        
        val docRef = db.collection("advisors").document(advisorId)
        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(com.example.associateconnect.utils.Resource.Error(error.message ?: "Unknown error"))
                return@addSnapshotListener
            }

            if (snapshot != null && snapshot.exists()) {
                // Use robust deserialization
                val advisor = deserializeAdvisorData(snapshot)
                if (advisor != null) {
                    trySend(com.example.associateconnect.utils.Resource.Success(advisor))
                } else {
                    // Fallback to simple toObject if manual fails, or error
                    val simpleAdvisor = snapshot.toObject(com.example.associateconnect.data.model.AdvisorDataClass::class.java)
                    if (simpleAdvisor != null) {
                         trySend(com.example.associateconnect.utils.Resource.Success(simpleAdvisor))
                    } else {
                         trySend(com.example.associateconnect.utils.Resource.Error("Failed to parse advisor data"))
                    }
                }
            } else {
                trySend(com.example.associateconnect.utils.Resource.Error("Advisor not found"))
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun updateAdvisor(advisorId: String, advisor: com.example.associateconnect.data.model.AdvisorDataClass): com.example.associateconnect.utils.Resource<Boolean> {
        return try {
            db.collection("advisors").document(advisorId).set(advisor).await()
            com.example.associateconnect.utils.Resource.Success(true)
        } catch (e: Exception) {
            com.example.associateconnect.utils.Resource.Error(e.message ?: "Update failed")
        }
    }
    
    // 🔥 ROBUST DESERIALIZATION LOGIC IMPORTED FROM LEGACY CODE
    private fun deserializeAdvisorData(document: com.google.firebase.firestore.DocumentSnapshot): com.example.associateconnect.data.model.AdvisorDataClass? {
        return try {
            // Using full package names to avoid import ambiguity if any
            val basicInfo = com.example.associateconnect.data.model.BasicInfo(
                id = safeGetString(document, "basicInfo.id").ifEmpty { safeGetString(document, "id") },
                name = safeGetString(document, "basicInfo.name").ifEmpty { safeGetString(document, "name") },
                email = safeGetString(document, "basicInfo.email").ifEmpty { safeGetString(document, "email") },
                phoneNumber = safeGetString(document, "basicInfo.phoneNumber").ifEmpty { safeGetString(document, "phoneNumber") },
                gender = safeGetString(document, "basicInfo.gender").ifEmpty { safeGetString(document, "gender") },
                city = safeGetString(document, "basicInfo.city").ifEmpty { safeGetString(document, "city") },
                profileImage = safeGetString(document, "basicInfo.profileImage").ifEmpty { safeGetString(document, "profileimage") },
                status = safeGetString(document, "basicInfo.status").ifEmpty { safeGetString(document, "status") }
            )

            val professionalInfo = com.example.associateconnect.data.model.ProfessionalInfo(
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
                specializationUrls = safeGetStringMap(document, "professionalInfo.specializationUrls")
            )

            val educationInfo = com.example.associateconnect.data.model.EducationInfo(
                highestQualification = safeGetString(document, "educationInfo.highestQualification").ifEmpty { safeGetString(document, "highestQualification") },
                qualificationField = safeGetString(document, "educationInfo.qualificationField").ifEmpty { safeGetString(document, "qualificationField") },
                university = safeGetString(document, "educationInfo.university").ifEmpty { safeGetString(document, "university") },
                highestQualificationUrl = safeGetString(document, "educationInfo.highestQualificationUrl")
            )

            val availabilityInfo = com.example.associateconnect.data.model.AvailabilityInfo(
                workingDays = safeGetStringList(document, "availabilityInfo.workingDays").ifEmpty { safeGetStringList(document, "workingDays") },
                workingHoursStart = safeGetString(document, "availabilityInfo.workingHoursStart").ifEmpty { safeGetString(document, "workingHoursStart") },
                workingHoursEnd = safeGetString(document, "availabilityInfo.workingHoursEnd").ifEmpty { safeGetString(document, "workingHoursEnd") },
                appointmentDuration = document.getLong("availabilityInfo.appointmentDuration")?.toInt() ?: document.getLong("appointmentDuration")?.toInt() ?: 30,
                maxDailyAppointments = document.getLong("availabilityInfo.maxDailyAppointments")?.toInt() ?: document.getLong("maxDailyAppointments")?.toInt() ?: 10,
                scheduledAvailability = safeGetScheduledAvailabilityConfig(document, "availabilityInfo.scheduledAvailability"),
                instantAvailability = safeGetInstantAvailabilityConfig(document, "availabilityInfo.instantAvailability"),
                virtualSchedule = safeGetAvailabilitySchedule(document, "availabilityInfo.virtualSchedule"),
                inPersonSchedule = safeGetAvailabilitySchedule(document, "availabilityInfo.inPersonSchedule")
            )

            val pricingInfo = safeGetPricingInfo(document, "pricingInfo")

            val contactPreferences = com.example.associateconnect.data.model.ContactPreferences(
                preferredContactMethod = safeGetString(document, "contactPreferences.preferredContactMethod").ifEmpty { safeGetString(document, "preferredContactMethod") },
                responseTime = safeGetString(document, "contactPreferences.responseTime").ifEmpty { safeGetString(document, "responseTime") }
            )

            val systemInfo = com.example.associateconnect.data.model.SystemInfo(
                userRole = safeGetString(document, "systemInfo.userRole").ifEmpty { safeGetString(document, "userRole") }.ifEmpty { "advisor" },
                accessLevel = safeGetString(document, "systemInfo.accessLevel").ifEmpty { safeGetString(document, "accessLevel") }.ifEmpty { "basic" },
                canGenerateReports = document.getBoolean("systemInfo.canGenerateReports") ?: document.getBoolean("canGenerateReports") ?: false,
                canManageResources = document.getBoolean("systemInfo.canManageResources") ?: document.getBoolean("canManageResources") ?: false
            )

            val performanceInfo = com.example.associateconnect.data.model.PerformanceInfo(
                totalStudentsAdvised = document.getLong("performanceInfo.totalStudentsAdvised")?.toInt() ?: document.getLong("totalStudentsAdvised")?.toInt() ?: 0,
                rating = document.getDouble("performanceInfo.rating") ?: document.getDouble("rating") ?: 0.0,
                reviewCount = document.getLong("performanceInfo.reviewCount")?.toInt() ?: document.getLong("reviewCount")?.toInt() ?: 0
            )

            val resources = com.example.associateconnect.data.model.Resources(
                linkedinProfile = safeGetString(document, "resources.linkedinProfile").ifEmpty { safeGetString(document, "linkedinProfile") },
                website = safeGetString(document, "resources.website").ifEmpty { safeGetString(document, "website") },
                documentUrls = safeGetStringMap(document, "resources.documentUrls").ifEmpty { safeGetStringMap(document, "documentUrls") }
            )
            
            val timeInfo = com.example.associateconnect.data.model.TimeInfo(
                createdAt = getTimestampOrLong(document, "timeInfo.createdAt") ?: getTimestampOrLong(document, "createdAt") ?: com.google.firebase.Timestamp.now(),
                updatedAt = getTimestampOrLong(document, "timeInfo.updatedAt") ?: getTimestampOrLong(document, "updatedAt") ?: com.google.firebase.Timestamp.now(),
                lastLogin = getTimestampOrLong(document, "timeInfo.lastLogin") ?: getTimestampOrLong(document, "lastLogin") ?: com.google.firebase.Timestamp.now()
            )

            val earningsInfo = safeGetEarningsInfo(document, "earningsInfo")
            val bankAccounts = safeGetBankAccounts(document)

            com.example.associateconnect.data.model.AdvisorDataClass(
                basicInfo = basicInfo,
                professionalInfo = professionalInfo,
                educationInfo = educationInfo,
                availabilityInfo = availabilityInfo,
                pricingInfo = pricingInfo,
                contactPreferences = contactPreferences,
                systemInfo = systemInfo,
                performanceInfo = performanceInfo,
                resources = resources,
                timeInfo = timeInfo,
                earningsInfo = earningsInfo,
                bankAccounts = bankAccounts
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun safeGetString(document: com.google.firebase.firestore.DocumentSnapshot, field: String): String {
        return try {
            val valStr = document.getString(field)
            if (!valStr.isNullOrEmpty()) return valStr
            
            val valObj = document.get(field)
            if (valObj != null) return valObj.toString()

            if (field.contains(".")) {
                val parts = field.split(".")
                if (parts.size == 2) {
                    val map = document.get(parts[0]) as? Map<*, *>
                    val res = map?.get(parts[1])?.toString() ?: ""
                    return res
                }
            }
            ""
        } catch (e: Exception) { "" }
    }

    private fun safeGetStringList(document: com.google.firebase.firestore.DocumentSnapshot, field: String): List<String> {
        return try {
            val parts = field.split(".")
            var data: Any? = null
            if (parts.size == 2) {
                 val map = document.get(parts[0]) as? Map<*, *>
                 data = map?.get(parts[1])
            } else {
                 data = document.get(field)
            }
            
            when (data) {
                is List<*> -> data.filterIsInstance<String>()
                is ArrayList<*> -> data.filterIsInstance<String>()
                else -> emptyList()
            }
        } catch (e: Exception) { emptyList() }
    }

    private fun safeGetStringMap(document: com.google.firebase.firestore.DocumentSnapshot, field: String): Map<String, String> {
        return try {
            val parts = field.split(".")
            var data: Any? = null
             if (parts.size == 2) {
                 val map = document.get(parts[0]) as? Map<*, *>
                 data = map?.get(parts[1])
            } else {
                 data = document.get(field)
            }
            
            val map = data as? Map<*, *>
            val resultMap = mutableMapOf<String, String>()
            map?.forEach { (key, value) ->
                if (key is String && value is String) resultMap[key] = value
            }
            resultMap
        } catch (e: Exception) { emptyMap() }
    }

    private fun safeGetScheduledAvailabilityConfig(document: com.google.firebase.firestore.DocumentSnapshot, field: String): com.example.associateconnect.data.model.ScheduledAvailabilityConfig {
        return try {
            val map = document.get(field) as? Map<String, Any>
            if (map != null) {
                com.example.associateconnect.data.model.ScheduledAvailabilityConfig(
                    isChatEnabled = map["chatEnabled"] as? Boolean ?: false,
                    isAudioCallEnabled = map["audioCallEnabled"] as? Boolean ?: false,
                    isVideoCallEnabled = map["videoCallEnabled"] as? Boolean ?: false,
                    isInPersonEnabled = map["inPersonEnabled"] as? Boolean ?: false,
                    isOfficeVisitEnabled = map["officeVisitEnabled"] as? Boolean ?: false
                )
            } else com.example.associateconnect.data.model.ScheduledAvailabilityConfig()
        } catch (e: Exception) { com.example.associateconnect.data.model.ScheduledAvailabilityConfig() }
    }

    private fun safeGetInstantAvailabilityConfig(document: com.google.firebase.firestore.DocumentSnapshot, field: String): com.example.associateconnect.data.model.InstantAvailabilityConfig {
        return try {
            val map = document.get(field) as? Map<String, Any>
            if (map != null) {
                com.example.associateconnect.data.model.InstantAvailabilityConfig(
                    isChatEnabled = map["chatEnabled"] as? Boolean ?: false,
                    isAudioCallEnabled = map["audioCallEnabled"] as? Boolean ?: false,
                    isVideoCallEnabled = map["videoCallEnabled"] as? Boolean ?: false
                )
            } else com.example.associateconnect.data.model.InstantAvailabilityConfig()
        } catch (e: Exception) { com.example.associateconnect.data.model.InstantAvailabilityConfig() }
    }

    private fun safeGetAvailabilitySchedule(document: com.google.firebase.firestore.DocumentSnapshot, field: String): com.example.associateconnect.data.model.AvailabilitySchedule {
        return try {
            val rawObj = document.get(field)
            val map = rawObj as? Map<String, Any>
            if (map != null) {
                val slotsList = when (val rawSlots = map["generatedSlots"]) {
                    is List<*> -> rawSlots.mapNotNull { it?.toString() }
                    else -> emptyList()
                }
                val activeDaysList = when (val rawDays = map["activeDays"]) {
                    is List<*> -> rawDays.mapNotNull { it?.toString() }
                    else -> emptyList()
                }
                com.example.associateconnect.data.model.AvailabilitySchedule(
                    startTime = map["startTime"] as? String ?: "",
                    endTime = map["endTime"] as? String ?: "",
                    activeDays = activeDaysList,
                    duration = (map["duration"] as? Long)?.toInt() ?: 15,
                    generatedSlots = slotsList
                )
            } else com.example.associateconnect.data.model.AvailabilitySchedule()
        } catch (e: Exception) { com.example.associateconnect.data.model.AvailabilitySchedule() }
    }

    private fun safeGetPricingInfo(document: com.google.firebase.firestore.DocumentSnapshot, field: String): com.example.associateconnect.data.model.PricingInfo {
        return try {
            val map = document.get(field) as? Map<String, Any>
             if (map != null) {
                 com.example.associateconnect.data.model.PricingInfo(
                     instantChatFee = (map["instantChatFee"] as? Long)?.toInt() ?: 0,
                     instantAudioFee = (map["instantAudioFee"] as? Long)?.toInt() ?: 0,
                     instantVideoFee = (map["instantVideoFee"] as? Long)?.toInt() ?: 0,
                     scheduledChatFee = (map["scheduledChatFee"] as? Long)?.toInt() ?: 0,
                     scheduledAudioFee = (map["scheduledAudioFee"] as? Long)?.toInt() ?: 0,
                     scheduledVideoFee = (map["scheduledVideoFee"] as? Long)?.toInt() ?: 0,
                     scheduledInPersonFee = (map["scheduledInPersonFee"] as? Long)?.toInt() ?: 0
                 )
             } else com.example.associateconnect.data.model.PricingInfo()
        } catch (e: Exception) { com.example.associateconnect.data.model.PricingInfo() }
    }

    private fun getTimestampOrLong(document: com.google.firebase.firestore.DocumentSnapshot, field: String): com.google.firebase.Timestamp? {
        return try {
            val value = document.get(field)
            when (value) {
                is com.google.firebase.Timestamp -> value
                is Long -> com.google.firebase.Timestamp(java.util.Date(value))
                else -> null
            }
        } catch (e: Exception) { null }
    }

    private fun safeGetEarningsInfo(document: com.google.firebase.firestore.DocumentSnapshot, field: String): com.example.associateconnect.data.model.EarningsInfo {
        return try {
            val map = document.get(field) as? Map<String, Any>
            if (map != null) {
                com.example.associateconnect.data.model.EarningsInfo(
                    totalLifetimeEarnings = (map["totalLifetimeEarnings"] as? Number)?.toDouble() ?: 0.0,
                    todayEarnings = (map["todayEarnings"] as? Number)?.toDouble() ?: 0.0,
                    thisWeekEarnings = (map["thisWeekEarnings"] as? Number)?.toDouble() ?: 0.0,
                    thisMonthEarnings = (map["thisMonthEarnings"] as? Number)?.toDouble() ?: 0.0,
                    pendingBalance = (map["pendingBalance"] as? Number)?.toDouble() ?: 0.0,
                    pendingWithdrawals = (map["pendingWithdrawals"] as? Number)?.toDouble() ?: 0.0,
                    totalWithdrawn = (map["totalWithdrawn"] as? Number)?.toDouble() ?: 0.0
                )
            } else com.example.associateconnect.data.model.EarningsInfo()
        } catch (e: Exception) { com.example.associateconnect.data.model.EarningsInfo() }
    }

    private fun safeGetBankAccounts(document: com.google.firebase.firestore.DocumentSnapshot): List<com.example.associateconnect.data.model.BankDetails> {
        return try {
            // Priority 1: Check for "bankAccounts" list
            val rawList = document.get("bankAccounts")
            if (rawList is List<*>) {
                val list = rawList.mapNotNull { item ->
                    val map = item as? Map<String, Any>
                    map?.let { mapToBankDetails(it) }
                }
                if (list.isNotEmpty()) return list
            }
            
            // Priority 2: Fallback to old "bankDetails" map
            val map = document.get("bankDetails") as? Map<String, Any>
            if (map != null) {
                val bank = mapToBankDetails(map)
                if (bank.accountNumber.isNotEmpty()) return listOf(bank)
            }
            
            emptyList()
        } catch (e: Exception) { emptyList() }
    }

    private fun mapToBankDetails(map: Map<String, Any>): com.example.associateconnect.data.model.BankDetails {
        return com.example.associateconnect.data.model.BankDetails(
            accountHolderName = map["accountHolderName"] as? String ?: "",
            accountNumber = map["accountNumber"] as? String ?: "",
            ifscCode = map["ifscCode"] as? String ?: "",
            bankName = map["bankName"] as? String ?: "",
            branchName = map["branchName"] as? String ?: "",
            accountType = map["accountType"] as? String ?: "Savings",
            panNumber = map["panNumber"] as? String ?: "",
            upiId = map["upiId"] as? String ?: "",
            linkedMobile = map["linkedMobile"] as? String ?: "",
            isVerified = map["verified"] as? Boolean ?: false
            // timestamp defaults
        )
    }
}
