package com.example.associateconnect.OnboardingFragments

import android.graphics.Color
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.associateconnect.DataClass.AdvisorDataClass

import com.example.associateconnect.DataClass.InstantAvailabilityConfig
import com.example.associateconnect.DataClass.ScheduledAvailabilityConfig
import com.example.associateconnect.PreferencesHelper.PreferencesHelper
import com.example.associateconnect.R
import com.example.associateconnect.databinding.FragmentAvailabilityBinding


class AvailabilityFragment : Fragment() {


    private lateinit var binding: FragmentAvailabilityBinding

    private lateinit var preferencesHelper: PreferencesHelper
    private var scheduledConfig = ScheduledAvailabilityConfig()
    private var instantConfig = InstantAvailabilityConfig()
    private var isScheduledTabActive = true // Default to Scheduled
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
        
        setupTabs()
        setupDaySelection()
        preFillData()
        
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
            binding.tabScheduled.setTextColor(Color.parseColor("#2E7D32")) // Green
            binding.tabInstant.setBackgroundResource(0)
            binding.tabInstant.setTextColor(Color.WHITE)
            
            // Restore UI from local var
            updateUiFromScheduledConfig(scheduledConfig)
            
            // Show all options for Scheduled
            binding.layoutInPerson.visibility = View.VISIBLE
            binding.layoutOfficeVisit.visibility = View.VISIBLE
        } else {
            binding.tabInstant.setBackgroundResource(R.drawable.tab_selected_bg)
            binding.tabInstant.setTextColor(Color.parseColor("#2E7D32")) // Green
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

    private fun preFillData() {
        val existingData = preferencesHelper.getAdvisorData()
        existingData?.let { data ->
            // Load both configs from data
            scheduledConfig = data.availabilityInfo.scheduledAvailability
            instantConfig = data.availabilityInfo.instantAvailability
            
            // Initial load - defaults to Scheduled Tab
            updateUiFromScheduledConfig(scheduledConfig)
            // Show all options for Scheduled initially
            binding.layoutInPerson.visibility = View.VISIBLE
            binding.layoutOfficeVisit.visibility = View.VISIBLE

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
            
            // These are hidden but we still populate them if needed or to preserve state
            binding.etStartTime.setText(data.availabilityInfo.workingHoursStart)
            binding.etEndTime.setText(data.availabilityInfo.workingHoursEnd)
            binding.etAppointmentDuration.setText(data.availabilityInfo.appointmentDuration.toString())
            binding.etMaxAppointments.setText(data.availabilityInfo.maxDailyAppointments.toString())
        }
    }

    fun saveData(): Boolean {
        // Save current UI state to the active config before persisting everything
        saveCurrentTabStateToLocalVar()

        val existingData = preferencesHelper.getAdvisorData() ?: AdvisorDataClass()

        val updatedData = existingData.copy(
            availabilityInfo = existingData.availabilityInfo.copy(
                workingDays = selectedDays,
                
                // Save both instances
                scheduledAvailability = scheduledConfig,
                instantAvailability = instantConfig,
                
                // Preserve hidden fields if valid, else keep existing
                workingHoursStart = binding.etStartTime.text.toString().trim().ifEmpty { existingData.availabilityInfo.workingHoursStart },
                workingHoursEnd = binding.etEndTime.text.toString().trim().ifEmpty { existingData.availabilityInfo.workingHoursEnd },
                appointmentDuration = binding.etAppointmentDuration.text.toString().toIntOrNull() ?: existingData.availabilityInfo.appointmentDuration,
                maxDailyAppointments = binding.etMaxAppointments.text.toString().toIntOrNull() ?: existingData.availabilityInfo.maxDailyAppointments
            )
        )

        preferencesHelper.saveAdvisorData(updatedData)
        return true
    }
}


