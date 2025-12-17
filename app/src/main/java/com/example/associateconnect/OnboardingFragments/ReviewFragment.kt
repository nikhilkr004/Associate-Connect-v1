package com.example.associateconnect.OnboardingFragments

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.associateconnect.PreferencesHelper.PreferencesHelper
import com.example.associateconnect.R
import com.example.associateconnect.databinding.FragmentReviewBinding
import com.example.associateconnect.databinding.ReviewDetailsItemBinding


class ReviewFragment : Fragment() {

    private lateinit var binding: FragmentReviewBinding
    private lateinit var preferencesHelper: PreferencesHelper
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        binding= FragmentReviewBinding.inflate(layoutInflater)
        preferencesHelper = PreferencesHelper(requireContext())
        displayReviewData()
        return binding.root
    }


    private fun displayReviewData() {
        val advisorData = preferencesHelper.getAdvisorData() ?: return

        // Clear existing views
        binding.personalDetails.removeAllViews()
        binding.professionalDetails.removeAllViews()
        binding.availabilityDetails.removeAllViews()

        // Personal Details
        addDetailItem(binding.personalDetails, "Name", advisorData.basicInfo.name)
        addDetailItem(binding.personalDetails, "Email", advisorData.basicInfo.email)
        addDetailItem(binding.personalDetails, "Phone", advisorData.basicInfo.phoneNumber)
        addDetailItem(binding.personalDetails, "City", advisorData.basicInfo.city)
        addDetailItem(binding.personalDetails, "Gender", advisorData.basicInfo.gender)

        // Professional Details
        addDetailItem(binding.professionalDetails, "Designation", advisorData.professionalInfo.designation)
        addDetailItem(binding.professionalDetails, "Department", advisorData.professionalInfo.department)
        addDetailItem(binding.professionalDetails, "Employee ID", advisorData.professionalInfo.employeeId)
        addDetailItem(binding.professionalDetails, "Experience", "${advisorData.professionalInfo.experience} years")
        addDetailItem(binding.professionalDetails, "Qualification", advisorData.educationInfo.highestQualification)
        addDetailItem(binding.professionalDetails, "University", advisorData.educationInfo.university)
        addDetailItem(binding.professionalDetails, "Bio", advisorData.professionalInfo.bio.takeIf { it.isNotEmpty() } ?: "Not provided")

        // Availability
        addDetailItem(binding.availabilityDetails, "Working Days",
            if (advisorData.availabilityInfo.workingDays.isNotEmpty()) advisorData.availabilityInfo.workingDays.joinToString(", ")
            else "Not specified")
        addDetailItem(binding.availabilityDetails, "Working Hours",
            if (advisorData.availabilityInfo.workingHoursStart.isNotEmpty() && advisorData.availabilityInfo.workingHoursEnd.isNotEmpty())
                "${advisorData.availabilityInfo.workingHoursStart} - ${advisorData.availabilityInfo.workingHoursEnd}"
            else "Not specified")
        addDetailItem(binding.availabilityDetails, "Appointment Duration", "${advisorData.availabilityInfo.appointmentDuration} minutes")
        addDetailItem(binding.availabilityDetails, "Max Daily Appointments", advisorData.availabilityInfo.maxDailyAppointments.toString())

        // Show empty state if no data
        showEmptyStateIfNeeded()
    }

    private fun addDetailItem(container: ViewGroup, label: String, value: String) {
        if (value.isNotEmpty() && value != "Not specified" && value != "Not provided") {
            val itemBinding = ReviewDetailsItemBinding.inflate(LayoutInflater.from(requireContext()), container, false)

            itemBinding.tvLabel.text = label
            itemBinding.tvValue.text = value

            container.addView(itemBinding.root)
        }
    }

    private fun showEmptyStateIfNeeded() {
        val hasPersonalData = binding.personalDetails.childCount > 0
        val hasProfessionalData = binding.professionalDetails.childCount > 0
        val hasAvailabilityData = binding.availabilityDetails.childCount > 0

        if (!hasPersonalData && !hasProfessionalData && !hasAvailabilityData) {
            binding.emptyState.visibility = View.VISIBLE
            binding.contentScrollView.visibility = View.GONE
        } else {
            binding.emptyState.visibility = View.GONE
            binding.contentScrollView.visibility = View.VISIBLE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
       
    }
}

