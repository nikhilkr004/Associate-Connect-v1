package com.example.associateconnect.OnboardingFragments

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.associateconnect.DataClass.AdvisorDataClass
import com.example.associateconnect.DataClass.PricingInfo
import com.example.associateconnect.PreferencesHelper.PreferencesHelper
import com.example.associateconnect.databinding.FragmentPricingBinding

class PricingFragment : Fragment() {

    private lateinit var binding: FragmentPricingBinding
    private lateinit var preferencesHelper: PreferencesHelper
    private var advisorData: AdvisorDataClass? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentPricingBinding.inflate(inflater, container, false)
        preferencesHelper = PreferencesHelper(requireContext())
        
        loadData()
        setupListeners()
        
        return binding.root
    }

    private fun loadData() {
        advisorData = preferencesHelper.getAdvisorData()
        val data = advisorData ?: return
        
        // Populate inputs
        binding.etInstantChat.setText(if (data.pricingInfo.instantChatFee > 0) data.pricingInfo.instantChatFee.toString() else "")
        binding.etInstantAudio.setText(if (data.pricingInfo.instantAudioFee > 0) data.pricingInfo.instantAudioFee.toString() else "")
        binding.etInstantVideo.setText(if (data.pricingInfo.instantVideoFee > 0) data.pricingInfo.instantVideoFee.toString() else "")
        
        binding.etScheduledChat.setText(if (data.pricingInfo.scheduledChatFee > 0) data.pricingInfo.scheduledChatFee.toString() else "")
        binding.etScheduledAudio.setText(if (data.pricingInfo.scheduledAudioFee > 0) data.pricingInfo.scheduledAudioFee.toString() else "")
        binding.etScheduledVideo.setText(if (data.pricingInfo.scheduledVideoFee > 0) data.pricingInfo.scheduledVideoFee.toString() else "")
        binding.etScheduledInPerson.setText(if (data.pricingInfo.scheduledInPersonFee > 0) data.pricingInfo.scheduledInPersonFee.toString() else "")
        
        // Handle Enable/Disable based on previous steps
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
    
    private fun setupInputState(editText: com.google.android.material.textfield.TextInputEditText, isEnabled: Boolean, disabledHint: String) {
        editText.isEnabled = isEnabled
        if (!isEnabled) {
            editText.hint = disabledHint
            editText.setText("0")
            editText.alpha = 0.5f
            editText.isFocusable = false
        }
    }

    private fun setupListeners() {
        binding.btnSave.setOnClickListener {
            if (validateAndSave()) {
               Toast.makeText(context, "Pricing Saved", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun saveData(): Boolean {
        // Called by Activity
        return validateAndSave()
    }

    private fun validateAndSave(): Boolean {
        if (advisorData == null) return false

        // Parse and Validate
        // Note: Only validate enabled fields
        
        // Instant
        val iChat = ValidateField(binding.etInstantChat, 5, 15, "Instant Chat", advisorData!!.availabilityInfo.instantAvailability.isChatEnabled)
        val iAudio = ValidateField(binding.etInstantAudio, 5, 25, "Instant Audio", advisorData!!.availabilityInfo.instantAvailability.isAudioCallEnabled)
        val iVideo = ValidateField(binding.etInstantVideo, 5, 35, "Instant Video", advisorData!!.availabilityInfo.instantAvailability.isVideoCallEnabled)
        
        // Scheduled
        val sChat = ValidateField(binding.etScheduledChat, 5, 15, "Scheduled Chat", advisorData!!.availabilityInfo.scheduledAvailability.isChatEnabled)
        val sAudio = ValidateField(binding.etScheduledAudio, 5, 25, "Scheduled Audio", advisorData!!.availabilityInfo.scheduledAvailability.isAudioCallEnabled)
        val sVideo = ValidateField(binding.etScheduledVideo, 5, 35, "Scheduled Video", advisorData!!.availabilityInfo.scheduledAvailability.isVideoCallEnabled)
        val sInPerson = ValidateField(binding.etScheduledInPerson, 20, 1000, "In-Person", advisorData!!.availabilityInfo.scheduledAvailability.isInPersonEnabled)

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
        
        val updatedData = advisorData!!.copy(pricingInfo = newPricing)
        preferencesHelper.saveAdvisorData(updatedData)
        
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
