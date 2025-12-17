package com.example.associateconnect.OnboardingFragments

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.associateconnect.DataClass.AdvisorDataClass
import com.example.associateconnect.PreferencesHelper.PreferencesHelper
import com.example.associateconnect.R
import com.example.associateconnect.databinding.FragmentProfessionalDetailsBinding


class ProfessionalDetailsFragment : Fragment() {
    private lateinit var binding: FragmentProfessionalDetailsBinding
    private lateinit var preferencesHelper: PreferencesHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        binding= FragmentProfessionalDetailsBinding.inflate(inflater,container,false)

        preferencesHelper = PreferencesHelper(requireContext())
        preFillData()
        return binding.root
    }

    private fun preFillData() {
        val existingData = preferencesHelper.getAdvisorData()
        existingData?.let { data ->
            binding.etDesignation.setText(data.professionalInfo.designation)
            binding.etDepartment.setText(data.professionalInfo.department)
            binding.etEmployeeId.setText(data.professionalInfo.employeeId)
            binding.etExperience.setText(data.professionalInfo.experience.toString())
            binding.etHighestQualification.setText(data.educationInfo.highestQualification)
            binding.etUniversity.setText(data.educationInfo.university)
            binding.etBio.setText(data.professionalInfo.bio)
        }
    }

    fun saveData(): Boolean {
        if (!validateForm()) {
            return false
        }

        val existingData = preferencesHelper.getAdvisorData() ?: AdvisorDataClass()

        val updatedData = existingData.copy(
            professionalInfo = existingData.professionalInfo.copy(
                designation = binding.etDesignation.text.toString().trim(),
                department = binding.etDepartment.text.toString().trim(),
                employeeId = binding.etEmployeeId.text.toString().trim(),
                experience = binding.etExperience.text.toString().toIntOrNull() ?: 0,
                bio = binding.etBio.text.toString().trim()
            ),
            educationInfo = existingData.educationInfo.copy(
                highestQualification = binding.etHighestQualification.text.toString().trim(),
                university = binding.etUniversity.text.toString().trim()
            )
        )

        preferencesHelper.saveAdvisorData(updatedData)
        return true
    }

    private fun validateForm(): Boolean {
        var isValid = true

        if (binding.etDesignation.text.toString().trim().isEmpty()) {
            binding.etDesignation.error = "Please enter your designation"
            isValid = false
        } else {
            binding.etDesignation.error = null
        }

        if (binding.etDepartment.text.toString().trim().isEmpty()) {
            binding.etDepartment.error = "Please enter your department"
            isValid = false
        } else {
            binding.etDepartment.error = null
        }

        if (binding.etExperience.text.toString().trim().isEmpty()) {
            binding.etExperience.error = "Please enter years of experience"
            isValid = false
        } else {
            binding.etExperience.error = null
        }

        return isValid
    }

    override fun onDestroyView() {
        super.onDestroyView()

    }
}
