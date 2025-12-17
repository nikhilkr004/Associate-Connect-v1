package com.example.associateconnect.OnboardingFragments

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.associateconnect.DataClass.AdvisorDataClass
import com.example.associateconnect.PreferencesHelper.PreferencesHelper
import com.example.associateconnect.R
import com.example.associateconnect.databinding.FragmentPersonalDetailsBinding
import com.google.firebase.auth.FirebaseAuth

class PersonalDetailsFragment : Fragment() {

    private var _binding: FragmentPersonalDetailsBinding? = null
    private val binding get() = _binding!!
    private lateinit var preferencesHelper: PreferencesHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentPersonalDetailsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        preferencesHelper = PreferencesHelper(requireContext())
        setupMobileNumberField()
        preFillData()
    }

    private fun setupMobileNumberField() {
        // Mobile number ko non-editable banayein
        binding.etPhone.isEnabled = false
        binding.etPhone.isFocusable = false
        binding.etPhone.isClickable = false
        binding.etPhone.alpha = 0.7f

        binding.tilPhone.hint = "Mobile Number (Cannot be changed)"
        binding.tilPhone.boxBackgroundColor = resources.getColor(R.color.light_gray, null)
    }

    private fun preFillData() {
        val existingData = preferencesHelper.getAdvisorData()

        // 🔥 Always show existing data if available
        existingData?.let { data ->
            binding.etName.setText(data.basicInfo.name)
            binding.etEmail.setText(data.basicInfo.email)
            binding.etCity.setText(data.basicInfo.city)

            // Set gender if available
            when (data.basicInfo.gender) {
                "Male" -> binding.radioGroupGender.check(R.id.radioMale)
                "Female" -> binding.radioGroupGender.check(R.id.radioFemale)
                "Other" -> binding.radioGroupGender.check(R.id.radioOther)
            }

            // Mobile number - existing data has highest priority
            if (data.basicInfo.phoneNumber.isNotEmpty()) {
                binding.etPhone.setText(data.basicInfo.phoneNumber)
            }
        }

        // 🔥 Fallback: Agar existing data mein mobile number nahi hai to Firebase user se lo
        if (binding.etPhone.text.isNullOrEmpty()) {
            FirebaseAuth.getInstance().currentUser?.phoneNumber?.let { phoneNumber ->
                if (phoneNumber.isNotEmpty()) {
                    binding.etPhone.setText(phoneNumber)
                }
            }
        }

        // Show data source info
        showDataSourceInfo(existingData)
    }

    // 🔥 Data source information show karein
    private fun showDataSourceInfo(existingData: AdvisorDataClass?) {
        val source = when {
            existingData?.basicInfo?.name?.isNotEmpty() == true -> "Loaded from your existing profile"
            FirebaseAuth.getInstance().currentUser?.displayName?.isNotEmpty() == true -> "Loaded from your registration"
            else -> "Please complete your profile"
        }

        // You can show this as a snackbar or small text
//        binding.tvDataSource.text = "ℹ️ $source"
//        binding.tvDataSource.visibility = View.VISIBLE

        Log.d("DEBUG",source)
    }

    fun saveData(): Boolean {
        if (!validateForm()) {
            return false
        }

        val existingData = preferencesHelper.getAdvisorData() ?: AdvisorDataClass()

        val updatedData = existingData.copy(
            basicInfo = existingData.basicInfo.copy(
                name = binding.etName.text.toString().trim(),
                email = binding.etEmail.text.toString().trim(),
                // Mobile number ko existing se hi lena hai
                phoneNumber = existingData.basicInfo.phoneNumber.ifEmpty {
                    binding.etPhone.text.toString().trim()
                },
                city = binding.etCity.text.toString().trim(),
                gender = getSelectedGender()
            )
        )

        preferencesHelper.saveAdvisorData(updatedData)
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