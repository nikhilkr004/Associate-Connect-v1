package com.example.associateconnect.OnboardingFragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.associateconnect.data.model.AdvisorDataClass
import com.example.associateconnect.data.model.PricingInfo
import com.example.associateconnect.databinding.FragmentPricingBinding
import com.example.associateconnect.ui.activity.onboarding.OnboardingViewModel

class PricingFragment : Fragment() {

    private lateinit var binding: FragmentPricingBinding
    private lateinit var viewModel: OnboardingViewModel

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentPricingBinding.inflate(inflater, container, false)
        viewModel = ViewModelProvider(requireActivity())[OnboardingViewModel::class.java]
        
        loadData()
        
        return binding.root
    }

    private fun loadData() {
        viewModel.advisorData.observe(viewLifecycleOwner) { resource ->
            resource.data?.let { data ->
                val pricing = data.pricingInfo
                
                // Populate inputs
                if (binding.etInstantChat.text.isNullOrEmpty() && pricing.instantChatFee > 0)
                    binding.etInstantChat.setText(pricing.instantChatFee.toString())
                if (binding.etInstantAudio.text.isNullOrEmpty() && pricing.instantAudioFee > 0)
                    binding.etInstantAudio.setText(pricing.instantAudioFee.toString())
                if (binding.etInstantVideo.text.isNullOrEmpty() && pricing.instantVideoFee > 0)
                    binding.etInstantVideo.setText(pricing.instantVideoFee.toString())
                
                if (binding.etScheduledChat.text.isNullOrEmpty() && pricing.scheduledChatFee > 0)
                    binding.etScheduledChat.setText(pricing.scheduledChatFee.toString())
                if (binding.etScheduledAudio.text.isNullOrEmpty() && pricing.scheduledAudioFee > 0)
                    binding.etScheduledAudio.setText(pricing.scheduledAudioFee.toString())
                if (binding.etScheduledVideo.text.isNullOrEmpty() && pricing.scheduledVideoFee > 0)
                    binding.etScheduledVideo.setText(pricing.scheduledVideoFee.toString())
                if (binding.etScheduledInPerson.text.isNullOrEmpty() && pricing.scheduledInPersonFee > 0)
                    binding.etScheduledInPerson.setText(pricing.scheduledInPersonFee.toString())
                
                // Handle Enable/Disable based on latest state
                val instant = data.availabilityInfo.instantAvailability
                val scheduled = data.availabilityInfo.scheduledAvailability
                
                setupInputState(binding.etInstantChat, instant.isChatEnabled, "Chat not enabled")
                setupInputState(binding.etInstantAudio, instant.isAudioCallEnabled, "Audio not enabled")
                setupInputState(binding.etInstantVideo, instant.isVideoCallEnabled, "Video not enabled")
                
                setupInputState(binding.etScheduledChat, scheduled.isChatEnabled, "Chat not enabled")
                setupInputState(binding.etScheduledAudio, scheduled.isAudioCallEnabled, "Audio not enabled")
                setupInputState(binding.etScheduledVideo, scheduled.isVideoCallEnabled, "Video not enabled")
                setupInputState(binding.etScheduledInPerson, scheduled.isInPersonEnabled, "In-Person not enabled")
            }
        }
    }
    
    private fun setupInputState(editText: com.google.android.material.textfield.TextInputEditText, isEnabled: Boolean, disabledHint: String) {
        editText.isEnabled = isEnabled
        if (!isEnabled) {
            editText.hint = disabledHint
            editText.setText("0")
            editText.alpha = 0.5f
            editText.isFocusable = false
        } else {
             editText.alpha = 1.0f
             editText.isFocusable = true
             editText.isFocusableInTouchMode = true
        }
    }

    fun saveData(): Boolean {
        // Called by Activity
        return validateAndSave()
    }

    private fun validateAndSave(): Boolean {
        val data = viewModel.advisorData.value?.data ?: return false

        // Parse and Validate - Only validate enabled fields
        val instant = data.availabilityInfo.instantAvailability
        val scheduled = data.availabilityInfo.scheduledAvailability
        
        // Instant
        val iChat = ValidateField(binding.etInstantChat, 5, 1000, "Instant Chat", instant.isChatEnabled)
        val iAudio = ValidateField(binding.etInstantAudio, 5, 1000, "Instant Audio", instant.isAudioCallEnabled)
        val iVideo = ValidateField(binding.etInstantVideo, 5, 1000, "Instant Video", instant.isVideoCallEnabled)
        
        // Scheduled
        val sChat = ValidateField(binding.etScheduledChat, 5, 1000, "Scheduled Chat", scheduled.isChatEnabled)
        val sAudio = ValidateField(binding.etScheduledAudio, 5, 1000, "Scheduled Audio", scheduled.isAudioCallEnabled)
        val sVideo = ValidateField(binding.etScheduledVideo, 5, 1000, "Scheduled Video", scheduled.isVideoCallEnabled)
        val sInPerson = ValidateField(binding.etScheduledInPerson, 20, 10000, "In-Person", scheduled.isInPersonEnabled)

        if (iChat == -1 || iAudio == -1 || iVideo == -1 || sChat == -1 || sAudio == -1 || sVideo == -1 || sInPerson == -1) {
            return false
        }
        
        // Save
        val newPricing = PricingInfo(
            instantChatFee = iChat,
            instantAudioFee = iAudio,
            instantVideoFee = iVideo,
            scheduledChatFee = sChat,
            scheduledAudioFee = sAudio,
            scheduledVideoFee = sVideo,
            scheduledInPersonFee = sInPerson
        )
        
        viewModel.updatePricingInfo(newPricing)
        return true
    }
    
    private fun ValidateField(editText: android.widget.EditText, min: Int, max: Int, name: String, isEnabled: Boolean): Int {
        if (!isEnabled) return 0
        
        val valueStr = editText.text.toString()
        if (valueStr.isEmpty()) {
            editText.error = "$name fee is required"
            editText.requestFocus()
            return -1
        }
        
        try {
            val value = valueStr.toInt()
            if (value < min || value > max) {
                editText.error = "Must be between $min and $max"
                editText.requestFocus()
                return -1
            }
            return value
        } catch (e: NumberFormatException) {
            editText.error = "Invalid number"
            return -1
        }
    }
}
