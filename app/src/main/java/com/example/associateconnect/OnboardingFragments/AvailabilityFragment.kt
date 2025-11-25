package com.example.associateconnect.OnboardingFragments

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.associateconnect.DataClass.AdvisorDataClass
import com.example.associateconnect.PreferencesHelper.PreferencesHelper
import com.example.associateconnect.R
import com.example.associateconnect.databinding.FragmentAvailabilityBinding


class AvailabilityFragment : Fragment() {


    private lateinit var binding: FragmentAvailabilityBinding

    private lateinit var preferencesHelper: PreferencesHelper
    private val selectedDays = mutableListOf<String>()


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
       binding= FragmentAvailabilityBinding.inflate(layoutInflater,container,false)


        preferencesHelper = PreferencesHelper(requireContext())
        setupDaySelection()
        preFillData()

        return binding.root
    }





private fun setupDaySelection() {
    val dayCheckboxes = listOf(
        binding.cbMonday to "Monday",
        binding.cbTuesday to "Tuesday",
        binding.cbWednesday to "Wednesday",
        binding.cbThursday to "Thursday",
        binding.cbFriday to "Friday",
        binding.cbSaturday to "Saturday"
    )

    dayCheckboxes.forEach { (checkbox, day) ->
        checkbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (!selectedDays.contains(day)) {
                    selectedDays.add(day)
                }
            } else {
                selectedDays.remove(day)
            }
        }
    }
}

private fun preFillData() {
    val existingData = preferencesHelper.getAdvisorData()
    existingData?.let { data ->
        binding.etStartTime.setText(data.workingHoursStart)
        binding.etEndTime.setText(data.workingHoursEnd)
        binding.etAppointmentDuration.setText(data.appointmentDuration.toString())
        binding.etMaxAppointments.setText(data.maxDailyAppointments.toString())

        // Pre-select days
        data.workingDays.forEach { day ->
            when (day) {
                "Monday" -> binding.cbMonday.isChecked = true
                "Tuesday" -> binding.cbTuesday.isChecked = true
                "Wednesday" -> binding.cbWednesday.isChecked = true
                "Thursday" -> binding.cbThursday.isChecked = true
                "Friday" -> binding.cbFriday.isChecked = true
                "Saturday" -> binding.cbSaturday.isChecked = true
            }
        }
    }
}

fun saveData(): Boolean {
    if (!validateForm()) {
        return false
    }

    val existingData = preferencesHelper.getAdvisorData() ?: AdvisorDataClass()

    val updatedData = existingData.copy(
        workingDays = selectedDays,
        workingHoursStart = binding.etStartTime.text.toString().trim(),
        workingHoursEnd = binding.etEndTime.text.toString().trim(),
        appointmentDuration = binding.etAppointmentDuration.text.toString().toIntOrNull() ?: 30,
        maxDailyAppointments = binding.etMaxAppointments.text.toString().toIntOrNull() ?: 10
    )

    preferencesHelper.saveAdvisorData(updatedData)
    return true
}

private fun validateForm(): Boolean {
    var isValid = true

    if (selectedDays.isEmpty()) {
        // Show error message
        binding.tvDaysError.visibility = View.VISIBLE
        binding.tvDaysError.text = "Please select at least one working day"
        isValid = false
    } else {
        binding.tvDaysError.visibility = View.GONE
    }

    if (binding.etStartTime.text.toString().trim().isEmpty()) {
        binding.etStartTime.error = "Please enter start time"
        isValid = false
    } else {
        binding.etStartTime.error = null
    }

    if (binding.etEndTime.text.toString().trim().isEmpty()) {
        binding.etEndTime.error = "Please enter end time"
        isValid = false
    } else {
        binding.etEndTime.error = null
    }

    // Validate time format (basic validation)
    val startTime = binding.etStartTime.text.toString().trim()
    val endTime = binding.etEndTime.text.toString().trim()

    if (startTime.isNotEmpty() && endTime.isNotEmpty()) {
        if (!isValidTimeFormat(startTime)) {
            binding.etStartTime.error = "Please use HH:MM format (e.g., 09:00)"
            isValid = false
        }
        if (!isValidTimeFormat(endTime)) {
            binding.etEndTime.error = "Please use HH:MM format (e.g., 17:00)"
            isValid = false
        }
    }

    return isValid
}

private fun isValidTimeFormat(time: String): Boolean {
    return time.matches(Regex("^([0-1]?[0-9]|2[0-3]):[0-5][0-9]\$"))
}

override fun onDestroyView() {
    super.onDestroyView()
}
}


