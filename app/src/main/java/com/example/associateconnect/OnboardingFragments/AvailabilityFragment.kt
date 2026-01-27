package com.example.associateconnect.OnboardingFragments

import android.graphics.Color
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import com.example.associateconnect.data.model.AdvisorDataClass
import com.example.associateconnect.data.model.AvailabilityInfo
import com.example.associateconnect.data.model.InstantAvailabilityConfig
import com.example.associateconnect.data.model.ScheduledAvailabilityConfig
import com.example.associateconnect.R
import com.example.associateconnect.databinding.FragmentAvailabilityBinding
import com.example.associateconnect.ui.activity.onboarding.OnboardingViewModel

class   AvailabilityFragment : Fragment() {

    private lateinit var binding: FragmentAvailabilityBinding
    private lateinit var viewModel: OnboardingViewModel

    private var scheduledConfig = ScheduledAvailabilityConfig()
    private var instantConfig = InstantAvailabilityConfig()
    private var isScheduledTabActive = true // Default to Scheduled
    private val selectedDays = mutableListOf<String>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentAvailabilityBinding.inflate(inflater, container, false)
        viewModel = ViewModelProvider(requireActivity())[OnboardingViewModel::class.java]
        
        setupTabs()
        setupDaySelection()
        observeViewModel()
        
        binding.btnUpdateSlots.setOnClickListener { 
            saveData()
        }

        return binding.root
    }

    private fun setupTabs() {
        binding.tabScheduled.setOnClickListener {
            if (!isScheduledTabActive) {
                saveCurrentTabStateToLocalVar() // Save state of "Instant" before switching
                selectTab(isScheduled = true)
            }
        }
        binding.tabInstant.setOnClickListener {
            if (isScheduledTabActive) {
                saveCurrentTabStateToLocalVar() // Save state of "Scheduled" before switching
                selectTab(isScheduled = false)
            }
        }
    }

    private fun selectTab(isScheduled: Boolean) {
        isScheduledTabActive = isScheduled
        
        if (isScheduled) {
            binding.tabScheduled.setBackgroundResource(R.drawable.tab_selected_bg)
            binding.tabScheduled.setTextColor(Color.parseColor("#3D8D7A")) // Green
            binding.tabInstant.setBackgroundResource(0)
            binding.tabInstant.setTextColor(Color.WHITE)
            
            // Restore UI from local var
            updateUiFromScheduledConfig(scheduledConfig)
            
            // Show all options for Scheduled
            binding.layoutInPerson.visibility = View.VISIBLE
            binding.layoutOfficeVisit.visibility = View.VISIBLE
        } else {
            binding.tabInstant.setBackgroundResource(R.drawable.tab_selected_bg)
            binding.tabInstant.setTextColor(Color.parseColor("#3D8D7A")) // Green
            binding.tabScheduled.setBackgroundResource(0)
            binding.tabScheduled.setTextColor(Color.WHITE)
            
            // Restore UI from local var
            updateUiFromInstantConfig(instantConfig)
            
            // Hide "In Person" and "Office Visit" for Instant
            binding.layoutInPerson.visibility = View.GONE
            binding.layoutOfficeVisit.visibility = View.GONE
        }
    }

    private fun updateUiFromScheduledConfig(config: ScheduledAvailabilityConfig) {
        binding.switchChat.isChecked = config.isChatEnabled
        binding.switchAudioCall.isChecked = config.isAudioCallEnabled
        binding.switchVideoCall.isChecked = config.isVideoCallEnabled
        binding.switchInPerson.isChecked = config.isInPersonEnabled
        binding.switchOfficeVisit.isChecked = config.isOfficeVisitEnabled
    }

    private fun updateUiFromInstantConfig(config: InstantAvailabilityConfig) {
        binding.switchChat.isChecked = config.isChatEnabled
        binding.switchAudioCall.isChecked = config.isAudioCallEnabled
        binding.switchVideoCall.isChecked = config.isVideoCallEnabled
        // Other fields do not exist for instant config
    }
    
    private fun saveCurrentTabStateToLocalVar() {
        if (isScheduledTabActive) {
            scheduledConfig = ScheduledAvailabilityConfig(
                isChatEnabled = binding.switchChat.isChecked,
                isAudioCallEnabled = binding.switchAudioCall.isChecked,
                isVideoCallEnabled = binding.switchVideoCall.isChecked,
                isInPersonEnabled = binding.switchInPerson.isChecked,
                isOfficeVisitEnabled = binding.switchOfficeVisit.isChecked
            )
        } else {
            instantConfig = InstantAvailabilityConfig(
                isChatEnabled = binding.switchChat.isChecked,
                isAudioCallEnabled = binding.switchAudioCall.isChecked,
                isVideoCallEnabled = binding.switchVideoCall.isChecked
            )
        }
    }

    private fun setupDaySelection() {
        val dayViews = mapOf(
            binding.dayMon to "Monday",
            binding.dayTue to "Tuesday",
            binding.dayWed to "Wednesday",
            binding.dayThu to "Thursday",
            binding.dayFri to "Friday",
            binding.daySat to "Saturday",
            binding.daySun to "Sunday"
        )

        dayViews.forEach { (view, day) ->
            view.setOnClickListener {
                toggleDay(view, day)
            }
        }
    }

    private fun toggleDay(view: TextView, day: String) {
        if (selectedDays.contains(day)) {
            selectedDays.remove(day)
            view.isSelected = false
            view.setTextColor(Color.GRAY) // Or original color
        } else {
            selectedDays.add(day)
            view.isSelected = true
            view.setTextColor(Color.WHITE)
        }
    }
    
    // Helper to set state without toggling logic (for pre-filling)
    private fun setDayState(view: TextView, isSelected: Boolean) {
        view.isSelected = isSelected
        view.setTextColor(if (isSelected) Color.WHITE else Color.GRAY)
    }

    private fun observeViewModel() {
        viewModel.advisorData.observe(viewLifecycleOwner) { resource ->
            resource.data?.let { data ->
                // Load configs
                scheduledConfig = data.availabilityInfo.scheduledAvailability
                instantConfig = data.availabilityInfo.instantAvailability
                
                // Update UI based on current tab
                if (isScheduledTabActive) {
                    updateUiFromScheduledConfig(scheduledConfig)
                } else {
                    updateUiFromInstantConfig(instantConfig)
                }

                // Pre-select days
                selectedDays.clear()
                selectedDays.addAll(data.availabilityInfo.workingDays)
                
                val dayViews = mapOf(
                    binding.dayMon to "Monday",
                    binding.dayTue to "Tuesday",
                    binding.dayWed to "Wednesday",
                    binding.dayThu to "Thursday",
                    binding.dayFri to "Friday",
                    binding.daySat to "Saturday",
                    binding.daySun to "Sunday"
                )
                
                dayViews.forEach { (view, day) ->
                   setDayState(view, selectedDays.contains(day))
                }
                
                // Fields
                if (binding.etStartTime.text.isNullOrEmpty()) binding.etStartTime.setText(data.availabilityInfo.workingHoursStart)
                if (binding.etEndTime.text.isNullOrEmpty()) binding.etEndTime.setText(data.availabilityInfo.workingHoursEnd)
                
                if (data.availabilityInfo.appointmentDuration > 0)
                    binding.etAppointmentDuration.setText(data.availabilityInfo.appointmentDuration.toString())
                    
                if (data.availabilityInfo.maxDailyAppointments > 0)
                    binding.etMaxAppointments.setText(data.availabilityInfo.maxDailyAppointments.toString())
            }
        }
    }

    fun saveData(): Boolean {
        // Save current UI state to the active config
        saveCurrentTabStateToLocalVar()
        
        // Construct new AvailabilityInfo
        val currentData = viewModel.advisorData.value?.data ?: AdvisorDataClass()
        val currentAvail = currentData.availabilityInfo

        val updatedAvail = currentAvail.copy(
            workingDays = selectedDays,
            scheduledAvailability = scheduledConfig,
            instantAvailability = instantConfig,
            workingHoursStart = binding.etStartTime.text.toString().trim(),
            workingHoursEnd = binding.etEndTime.text.toString().trim(),
            appointmentDuration = binding.etAppointmentDuration.text.toString().toIntOrNull() ?: currentAvail.appointmentDuration,
            maxDailyAppointments = binding.etMaxAppointments.text.toString().toIntOrNull() ?: currentAvail.maxDailyAppointments
        )

        viewModel.updateAvailabilityInfo(updatedAvail)
        return true
    }
}


