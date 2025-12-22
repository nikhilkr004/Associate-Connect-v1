package com.example.associateconnect.OnboardingFragments

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.associateconnect.data.model.AdvisorDataClass
import com.example.associateconnect.R
import com.example.associateconnect.databinding.FragmentPersonalDetailsBinding
import com.example.associateconnect.ui.activity.onboarding.OnboardingViewModel

class PersonalDetailsFragment : Fragment() {

    private var _binding: FragmentPersonalDetailsBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: OnboardingViewModel

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentPersonalDetailsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Init ViewModel from Activity scope
        viewModel = ViewModelProvider(requireActivity())[OnboardingViewModel::class.java]

        setupMobileNumberField()
        observeViewModel()
    }

    private fun setupMobileNumberField() {
        // Disabled by default, will enable in preFillData if empty
        binding.etPhone.isEnabled = false
        binding.etPhone.isFocusable = false
        binding.etPhone.isClickable = false
        binding.etPhone.alpha = 0.7f

        binding.tilPhone.hint = "Mobile Number (Cannot be changed)"
        binding.tilPhone.boxBackgroundColor = resources.getColor(R.color.light_gray, null)
    }

    private fun observeViewModel() {
        viewModel.advisorData.observe(viewLifecycleOwner) { resource ->
            resource.data?.let { data ->
                preFillData(data)
            }
        }
    }

    private fun preFillData(data: AdvisorDataClass) {
        // Only update if views are empty to avoid overwriting user edits while typing if observable emits frequently
        // For simple form, overwriting on load is okay.
        
        if (binding.etName.text.isNullOrEmpty()) binding.etName.setText(data.basicInfo.name)
        if (binding.etEmail.text.isNullOrEmpty()) binding.etEmail.setText(data.basicInfo.email)
        if (binding.etCity.text.isNullOrEmpty()) binding.etCity.setText(data.basicInfo.city)

        // Set gender if not already selected
        if (binding.radioGroupGender.checkedRadioButtonId == -1) {
            when (data.basicInfo.gender) {
                "Male" -> binding.radioGroupGender.check(R.id.radioMale)
                "Female" -> binding.radioGroupGender.check(R.id.radioFemale)
                "Other" -> binding.radioGroupGender.check(R.id.radioOther)
            }
        }

        if (binding.etPhone.text.isNullOrEmpty()) {
            if (data.basicInfo.phoneNumber.isNotEmpty()) {
                binding.etPhone.setText(data.basicInfo.phoneNumber)
                // Keep disabled
            } else {
                // Phone number missing, allow user to enter
                binding.etPhone.isEnabled = true
                binding.etPhone.isFocusable = true
                binding.etPhone.isFocusableInTouchMode = true
                binding.etPhone.isClickable = true
                binding.etPhone.alpha = 1.0f
                binding.tilPhone.hint = "Enter Mobile Number"
                binding.tilPhone.boxBackgroundColor = android.graphics.Color.TRANSPARENT
            }
        }
    }

    fun saveData(): Boolean {
        if (!validateForm()) {
            return false
        }
        
        val gender = getSelectedGender()
        val currentBasicInfo = viewModel.advisorData.value?.data?.basicInfo ?: return false
        
        val updatedBasicInfo = currentBasicInfo.copy(
            name = binding.etName.text.toString().trim(),
            email = binding.etEmail.text.toString().trim(),
            city = binding.etCity.text.toString().trim(),
            gender = gender
        )

        viewModel.updateBasicInfo(updatedBasicInfo)
        return true
    }

    private fun getSelectedGender(): String {
        return when (binding.radioGroupGender.checkedRadioButtonId) {
            R.id.radioMale -> "Male"
            R.id.radioFemale -> "Female"
            R.id.radioOther -> "Other"
            else -> ""
        }
    }

    private fun validateForm(): Boolean {
        var isValid = true

        if (binding.etName.text.toString().trim().isEmpty()) {
            binding.etName.error = "Please enter your name"
            isValid = false
        } else {
            binding.etName.error = null
        }

        if (binding.etEmail.text.toString().trim().isEmpty()) {
            binding.etEmail.error = "Please enter your email"
            isValid = false
        } else {
            binding.etEmail.error = null
        }

        val mobileNumber = binding.etPhone.text.toString().trim()
        if (mobileNumber.isEmpty()) {
            binding.tilPhone.error = "Mobile number is required"
            isValid = false
        } else {
            binding.tilPhone.error = null
        }

        if (binding.radioGroupGender.checkedRadioButtonId == -1) {
            binding.tvGenderError.visibility = View.VISIBLE
            isValid = false
        } else {
            binding.tvGenderError.visibility = View.GONE
        }

        return isValid
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}