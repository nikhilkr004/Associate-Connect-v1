package com.example.associateconnect.ui.activity.onboarding

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.associateconnect.data.model.AdvisorDataClass
import com.example.associateconnect.data.model.BasicInfo
import com.example.associateconnect.data.model.ProfessionalInfo
import com.example.associateconnect.data.model.EducationInfo
import com.example.associateconnect.data.model.AvailabilityInfo
import com.example.associateconnect.data.model.PricingInfo
import com.example.associateconnect.data.model.ContactPreferences
import com.example.associateconnect.data.model.SystemInfo
import com.example.associateconnect.data.model.PerformanceInfo
import com.example.associateconnect.data.model.Resources
import com.example.associateconnect.data.model.TimeInfo
import com.example.associateconnect.data.repository.AdvisorRepository
import com.example.associateconnect.utils.Resource
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class OnboardingViewModel(
    application: Application,
    private val advisorRepository: AdvisorRepository,
    private val storageRepository: com.example.associateconnect.data.repository.StorageRepository
) : AndroidViewModel(application) {

    private val auth = FirebaseAuth.getInstance()
    
    private val _advisorData = MutableLiveData<Resource<AdvisorDataClass>>()
    val advisorData: LiveData<Resource<AdvisorDataClass>> = _advisorData

    private val _saveResult = MutableLiveData<Resource<Boolean>>()
    val saveResult: LiveData<Resource<Boolean>> = _saveResult
    
    private val _uploadStatus = MutableLiveData<Resource<String>>() // For showing toast/progress
    val uploadStatus: LiveData<Resource<String>> = _uploadStatus

    private var currentStep = 1

    fun startOnboarding() {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            // New user or not logged in, initialize default
            _advisorData.value = Resource.Success(createDefaultData())
            return
        }

        viewModelScope.launch {
            _advisorData.value = Resource.Loading()
            advisorRepository.getAdvisor(userId).collectLatest { resource ->
                if (resource is Resource.Success && resource.data != null) {
                    // Check if phone number is empty in Firestore but available in Auth
                    var data = resource.data
                    if (data.basicInfo.phoneNumber.isEmpty() && auth.currentUser?.phoneNumber != null) {
                        data = data.copy(
                            basicInfo = data.basicInfo.copy(phoneNumber = auth.currentUser?.phoneNumber!!)
                        )
                    }
                    _advisorData.value = Resource.Success(data)
                } else if (resource is Resource.Error) {
                    // If error or not found, maybe initialize with default but keep basic info from Auth
                    val defaultWithAuth = createDataFromAuth(auth.currentUser)
                    _advisorData.value = Resource.Success(defaultWithAuth)
                }
            }
        }
    }

    fun updateAdvisorData(newData: AdvisorDataClass) {
        val current = _advisorData.value?.data ?: createDefaultData()
        val merged = mergeAdvisorData(current, newData)
        _advisorData.value = Resource.Success(merged)
    }
    
    // Partial updates from Fragments
    fun updateBasicInfo(info: BasicInfo) {
        val current = _advisorData.value?.data ?: createDefaultData()
        _advisorData.value = Resource.Success(current.copy(basicInfo = info))
    }
    
    fun updateProfessionalInfo(info: ProfessionalInfo) {
        val current = _advisorData.value?.data ?: createDefaultData()
        _advisorData.value = Resource.Success(current.copy(professionalInfo = info))
    }
    
    fun updateEducationInfo(info: EducationInfo) {
        val current = _advisorData.value?.data ?: createDefaultData()
        _advisorData.value = Resource.Success(current.copy(educationInfo = info))
    }

    fun updateAvailabilityInfo(info: AvailabilityInfo) {
        val current = _advisorData.value?.data ?: createDefaultData()
        _advisorData.value = Resource.Success(current.copy(availabilityInfo = info))
    }
    
    fun updatePricingInfo(info: PricingInfo) {
        val current = _advisorData.value?.data ?: createDefaultData()
        _advisorData.value = Resource.Success(current.copy(pricingInfo = info))
    }
    
    fun uploadEducationCertificate(uri: android.net.Uri) {
        val userId = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            _uploadStatus.value = Resource.Loading()
            val result = storageRepository.uploadAdvisorDocument(userId, uri, "education")
            if (result is Resource.Success && result.data != null) {
                // Update Education Info
                val current = _advisorData.value?.data ?: createDefaultData()
                val updatedEd = current.educationInfo.copy(highestQualificationUrl = result.data)
                _advisorData.value = Resource.Success(current.copy(educationInfo = updatedEd))
                _uploadStatus.value = Resource.Success("Certificate uploaded")
            } else {
                _uploadStatus.value = Resource.Error(result.toString() ?: "Upload failed")
            }
        }
    }

    fun uploadSpecializationCertificate(uri: android.net.Uri, specializationName: String) {
        val userId = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            _uploadStatus.value = Resource.Loading()
            val result = storageRepository.uploadAdvisorDocument(userId, uri, "specialization_${specializationName.replace(" ", "_")}")
            if (result is Resource.Success && result.data != null) {
                // Update Specialization Map
                val current = _advisorData.value?.data ?: createDefaultData()
                val currentMap = current.professionalInfo.specializationUrls.toMutableMap()
                currentMap[specializationName] = result.data
                val updatedProf = current.professionalInfo.copy(specializationUrls = currentMap)
                _advisorData.value = Resource.Success(current.copy(professionalInfo = updatedProf))
                _uploadStatus.value = Resource.Success("Certificate uploaded for $specializationName")
            } else {
                _uploadStatus.value = Resource.Error(result.toString() ?: "Upload failed")
            }
        }
    }

    fun updateResources(info: Resources) {
        val current = _advisorData.value?.data ?: createDefaultData()
        _advisorData.value = Resource.Success(current.copy(resources = info))
    }

    fun uploadAwardImage(uri: android.net.Uri, callback: (String?) -> Unit) {
        val userId = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            _uploadStatus.value = Resource.Loading()
            val result = storageRepository.uploadAwardImage(userId, uri)
            if (result is Resource.Success && result.data != null) {
                _uploadStatus.value = Resource.Success("Award image uploaded")
                callback(result.data)
            } else {
                _uploadStatus.value = Resource.Error(result.toString() ?: "Upload failed")
                callback(null)
            }
        }
    }

    fun saveData() {
        val data = _advisorData.value?.data ?: return
        val userId = auth.currentUser?.uid ?: return

        viewModelScope.launch {
            _saveResult.value = Resource.Loading()
            
            // Ensure ID and timestamps are set
            val finalData = data.copy(
                basicInfo = data.basicInfo.copy(id = userId),
                timeInfo = data.timeInfo.copy(updatedAt = Timestamp.now())
            )
            
            val result = advisorRepository.updateAdvisor(userId, finalData)
            _saveResult.value = result
        }
    }

    private fun createDefaultData(): AdvisorDataClass {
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

    private fun createDataFromAuth(user: com.google.firebase.auth.FirebaseUser?): AdvisorDataClass {
        val default = createDefaultData()
        return if (user != null) {
            default.copy(
                basicInfo = default.basicInfo.copy(
                    id = user.uid,
                    name = user.displayName ?: "",
                    email = user.email ?: "",
                    phoneNumber = user.phoneNumber ?: ""
                )
            )
        } else {
            default
        }
    }

    private fun mergeAdvisorData(existing: AdvisorDataClass, new: AdvisorDataClass): AdvisorDataClass {
        // Reuse logic from Activity but simpler since we have partial updates now
        // For now, if we pass full object from fragments, we might overwrite. 
        // Better to use specific update functions or deep merge.
        // Assuming fragments update specific parts and call specific update functions.
        // If they call generic updateAdvisorData, strict merging might be needed.
        
        // Simple merge for now assuming 'new' contains the delta or full state from a specific step
        return new 
    }
}

class OnboardingViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(OnboardingViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return OnboardingViewModel(
                application, 
                AdvisorRepository(),
                com.example.associateconnect.data.repository.StorageRepository(application)
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
