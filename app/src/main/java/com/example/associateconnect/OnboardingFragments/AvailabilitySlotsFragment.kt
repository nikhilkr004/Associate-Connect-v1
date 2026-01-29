package com.example.associateconnect.OnboardingFragments

import android.app.TimePickerDialog
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.data.model.AdvisorDataClass
import com.example.associateconnect.data.model.AvailabilitySchedule
import com.example.associateconnect.R
import com.example.associateconnect.databinding.FragmentAvailabilitySlotsBinding
import com.example.associateconnect.ui.activity.onboarding.OnboardingViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AvailabilitySlotsFragment : Fragment() {

    private lateinit var binding: FragmentAvailabilitySlotsBinding
    private lateinit var viewModel: OnboardingViewModel
    
    // State
    private var isVirtualTabActive = true
    private val selectedDays = mutableListOf<String>()
    private var currentDuration = 15 // Default
    private var startTimeStr = "09:00 AM"
    private var endTimeStr = "05:00 PM"
    
    // Configs
    private var virtualSchedule = AvailabilitySchedule()
    private var inPersonSchedule = AvailabilitySchedule()
    
    // Slots Adapter
    private lateinit var slotsAdapter: SlotsAdapter
    private val generatedSlots = mutableListOf<String>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentAvailabilitySlotsBinding.inflate(inflater, container, false)
        viewModel = ViewModelProvider(requireActivity())[OnboardingViewModel::class.java]
        
        setupUI()
        observeViewModel()
        
        return binding.root
    }

    private fun setupUI() {
        // Tabs
        binding.tabVirtual.setOnClickListener { switchTab(true) }
        binding.tabInPerson.setOnClickListener { switchTab(false) }

        // Days
        val dayViews = mapOf(
            binding.dayMon to "Mon",
            binding.dayTue to "Tue",
            binding.dayWed to "Wed",
            binding.dayThu to "Thu",
            binding.dayFri to "Fri",
            binding.daySat to "Sat",
            binding.daySun to "Sun"
        )
        dayViews.forEach { (view, day) ->
            view.setOnClickListener { toggleDay(view, day) }
        }

        // Duration
        binding.btn15Min.setOnClickListener { setDuration(15) }
        binding.btn30Min.setOnClickListener { setDuration(30) }
        binding.btn45Min.setOnClickListener { setDuration(45) }

        // Time Pickers
        binding.containerStartTime.setOnClickListener { pickTime(true) }
        binding.containerEndTime.setOnClickListener { pickTime(false) }
        
        // Slots RecyclerView
        slotsAdapter = SlotsAdapter(generatedSlots) { slot ->
            generatedSlots.remove(slot)
            slotsAdapter.notifyDataSetChanged()
        }
        binding.rvSlots.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvSlots.adapter = slotsAdapter

        // Change/Add Slots
        binding.btnChangeSlots.setOnClickListener {
            addNewSlot()
        }
    }
    
    private fun addNewSlot() {
        val calendar = Calendar.getInstance()
        val timeListener = TimePickerDialog.OnTimeSetListener { _, hour, minute ->
            val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
            
            // Create selected start time
            val calStart = Calendar.getInstance()
            calStart.set(Calendar.HOUR_OF_DAY, hour)
            calStart.set(Calendar.MINUTE, minute)
            val startTimeVal = calStart.time

            // Calculate end time based on duration
            val calEnd = Calendar.getInstance()
            calEnd.time = startTimeVal
            calEnd.add(Calendar.MINUTE, currentDuration)
            val endTimeVal = calEnd.time
            
            // Parse bounds
            val boundStart = sdf.parse(startTimeStr)
            val boundEnd = sdf.parse(endTimeStr)
            
            // Adjust dates for comparison (ignore actual date component, focus on time)
            val normalizedStart = normalizeTime(startTimeVal, sdf)
            val normalizedEnd = normalizeTime(endTimeVal, sdf)
            val normalizedBoundStart = normalizeTime(boundStart, sdf)
            val normalizedBoundEnd = normalizeTime(boundEnd, sdf)
            
            if (normalizedStart >= normalizedBoundStart && normalizedEnd <= normalizedBoundEnd) {
                 val slotStr = "${sdf.format(startTimeVal)} - ${sdf.format(endTimeVal)}"
                 if (!generatedSlots.contains(slotStr)) {
                     generatedSlots.add(slotStr)
                     sortSlots() 
                     slotsAdapter.notifyDataSetChanged()
                 } else {
                     Toast.makeText(requireContext(), "Slot already exists", Toast.LENGTH_SHORT).show()
                 }
            } else {
                 Toast.makeText(requireContext(), "Slot must be within $startTimeStr - $endTimeStr", Toast.LENGTH_SHORT).show()
            }
        }
        TimePickerDialog(requireContext(), timeListener, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), false).show()
    }

    private fun sortSlots() {
        val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
        generatedSlots.sortWith { s1, s2 ->
            try {
                val start1 = s1.split(" - ")[0]
                val start2 = s2.split(" - ")[0]
                val t1 = sdf.parse(start1)
                val t2 = sdf.parse(start2)
                t1?.compareTo(t2) ?: 0
            } catch (e: Exception) {
                0
            }
        }
    }

    private fun normalizeTime(date: java.util.Date?, sdf: SimpleDateFormat): Long {
        if (date == null) return 0L
        val timeStr = sdf.format(date)
        return sdf.parse(timeStr)?.time ?: 0L
    }
    
    private fun observeViewModel() {
        viewModel.advisorData.observe(viewLifecycleOwner) { resource ->
            resource.data?.let { data ->
                virtualSchedule = data.availabilityInfo.virtualSchedule
                inPersonSchedule = data.availabilityInfo.inPersonSchedule
                
                // Set defaults if empty
                if (virtualSchedule.startTime.isEmpty()) virtualSchedule = virtualSchedule.copy(startTime = "09:00 AM", endTime = "05:00 PM", duration = 15)
                if (inPersonSchedule.startTime.isEmpty()) inPersonSchedule = inPersonSchedule.copy(startTime = "09:00 AM", endTime = "05:00 PM", duration = 15)
                
                // If initializing (e.g. first observe), load tab. 
                // But avoid resetting user work if observing updates during editing.
                // We will refresh UI only if view was just created, but we don't track that easily inside observe.
                // However, since ViewModel is the source of truth, we should reflect it.
                // But `generatedSlots` is local state until save.
                // We'll trust that ViewModel updates came from loading or external saves.
                
                // Load UI for current Active Tab
                val config = if (isVirtualTabActive) virtualSchedule else inPersonSchedule
                
                // Only update if current in-memory differs significantly or on first load?
                // For simplicity, we sync on load. If user clicks "Save" then "Observe" happens, it's fine.
                // If first load:
                // If first load (or empty local slots), populate from config. 
                // Using updateUIFromConfig handles default generation if config.generatedSlots is empty.
                // Always sync with ViewModel on load/update to ensure DB data is shown
                // If the user has just typed something and a background update happens, this might overwrite.
                // But in this flow, updates come from Repository loading or internal saves.
                
                // Load UI for current Active Tab
                val config = if (isVirtualTabActive) virtualSchedule else inPersonSchedule
                
                // Compare with current to avoid unnecessary redraws/loops
                // But for "Show all data", we prioritize the ViewModel source.
                updateUIFromConfig(config)
                
                // Actually, ensure styles are correct (tab color etc)
                updateTabStyle(isVirtualTabActive)
            }
        }
    }
    
    // Helper to refresh UI from the current selected config
    private fun updateUIFromConfig(config: AvailabilitySchedule) {
        startTimeStr = config.startTime.ifEmpty { "09:00 AM" }
        endTimeStr = config.endTime.ifEmpty { "05:00 PM" }
        currentDuration = if (config.duration > 0) config.duration else 15
        
        selectedDays.clear()
        selectedDays.addAll(config.activeDays)
        
        generatedSlots.clear()
        if (config.generatedSlots.isNotEmpty()) {
            generatedSlots.addAll(config.generatedSlots)
        } else {
            generateSlots()
        }
        
        binding.tvStartTime.text = startTimeStr
        binding.tvEndTime.text = endTimeStr
        setDurationUI(currentDuration)
        updateDaysUI()
        slotsAdapter.notifyDataSetChanged()
        
        binding.tvSlotsHeader.text = if (isVirtualTabActive) "Virtual Slots" else "In Person Slots"
    }

    private fun switchTab(isVirtual: Boolean) {
        // Validation check for In-Person
        if (!isVirtual) {
            val data = viewModel.advisorData.value?.data
            val inPersonEnabled = data?.availabilityInfo?.scheduledAvailability?.isInPersonEnabled == true
            if (!inPersonEnabled) {
                Toast.makeText(requireContext(), "First enable 'In-Person Visit' in previous step to configure this.", Toast.LENGTH_LONG).show()
                return
            }
        }

        saveCurrentTabState() // Save previous tab data before switching
        
        isVirtualTabActive = isVirtual
        val config = if (isVirtual) virtualSchedule else inPersonSchedule
        
        updateTabStyle(isVirtual)
        updateUIFromConfig(config)
    }
    
    private fun saveCurrentTabState() {
        val schedule = AvailabilitySchedule(
            startTime = startTimeStr,
            endTime = endTimeStr,
            activeDays = ArrayList(selectedDays),
            duration = currentDuration,
            generatedSlots = ArrayList(generatedSlots)
        )
        
        if (isVirtualTabActive) {
            virtualSchedule = schedule
        } else {
            inPersonSchedule = schedule
        }
    }
    
    private fun updateTabStyle(isVirtual: Boolean) {
        if (isVirtual) {
            binding.tabVirtual.setBackgroundResource(R.drawable.tab_selected_bg)
            binding.tabVirtual.setTextColor(Color.parseColor("#2E7D32"))
            binding.tabInPerson.setBackgroundResource(0)
            binding.tabInPerson.setTextColor(Color.WHITE)
        } else {
            binding.tabInPerson.setBackgroundResource(R.drawable.tab_selected_bg)
            binding.tabInPerson.setTextColor(Color.parseColor("#2E7D32"))
            binding.tabVirtual.setBackgroundResource(0)
            binding.tabVirtual.setTextColor(Color.WHITE)
        }
    }

    private fun setDuration(duration: Int) {
        currentDuration = duration
        setDurationUI(duration)
        generateSlots()
    }
    
    private fun setDurationUI(duration: Int) {
        val selectedBg = R.drawable.primary_button_bg // Using primary blue for selected
        val unselectedBg = R.drawable.eleveted_bg 
        
        binding.btn15Min.setBackgroundResource(unselectedBg)
        binding.btn30Min.setBackgroundResource(unselectedBg)
        binding.btn45Min.setBackgroundResource(unselectedBg)
        
        when(duration) {
            15 -> binding.btn15Min.setBackgroundResource(selectedBg)
            30 -> binding.btn30Min.setBackgroundResource(selectedBg)
            45 -> binding.btn45Min.setBackgroundResource(selectedBg)
        }
    }

    private fun toggleDay(view: TextView, day: String) {
        if (selectedDays.contains(day)) {
            selectedDays.remove(day)
            view.isSelected = false
            view.setTextColor(Color.GRAY)
        } else {
            selectedDays.add(day)
            view.isSelected = true
            view.setTextColor(Color.WHITE)
        }
    }
    
    private fun updateDaysUI() {
        val dayViews = mapOf(
            binding.dayMon to "Mon",
            binding.dayTue to "Tue",
            binding.dayWed to "Wed",
            binding.dayThu to "Thu",
            binding.dayFri to "Fri",
            binding.daySat to "Sat",
            binding.daySun to "Sun"
        )
        dayViews.forEach { (view, day) ->
            val isSelected = selectedDays.contains(day)
            view.isSelected = isSelected
            view.setTextColor(if (isSelected) Color.WHITE else Color.GRAY)
        }
    }

    private fun pickTime(isStart: Boolean) {
        val calendar = Calendar.getInstance()
        val timeListener = TimePickerDialog.OnTimeSetListener { _, hour, minute ->
            val time = String.format(Locale.getDefault(), "%02d:%02d %s", 
                if (hour == 0 || hour == 12) 12 else hour % 12, 
                minute, 
                if (hour < 12) "AM" else "PM")
            
            if (isStart) {
                startTimeStr = time
                binding.tvStartTime.text = time
            } else {
                endTimeStr = time
                binding.tvEndTime.text = time
            }
            generateSlots()
        }
        val current = if (isStart) startTimeStr else endTimeStr
        // Parse current to set initial picker - skipping for brevity
        TimePickerDialog(requireContext(), timeListener, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), false).show()
    }

    private fun generateSlots() {
        generatedSlots.clear()
        try {
            val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
            val start = sdf.parse(startTimeStr)
            val end = sdf.parse(endTimeStr)
            var current = start.time
            val endTime = end.time
            val durationMillis = currentDuration * 60 * 1000

            while (current + durationMillis <= endTime) {
                val s = sdf.format(current)
                val e = sdf.format(current + durationMillis)
                generatedSlots.add("$s - $e")
                current += durationMillis
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        slotsAdapter.notifyDataSetChanged()
    }

    fun saveData(): Boolean {
        saveCurrentTabState()
        
        if (!validateSchedule()) return false
        
        return saveToViewModel()
    }

    private fun validateSchedule(): Boolean {
        val data = viewModel.advisorData.value?.data ?: return false
        
        // Validate Virtual
        if (virtualSchedule.activeDays.isEmpty()) {
            Toast.makeText(requireContext(), "Please select active days for Virtual Schedule", Toast.LENGTH_SHORT).show()
            // Just warn, allow save? No, strict.
             return false
        }
        if (virtualSchedule.generatedSlots.isEmpty()) {
            Toast.makeText(requireContext(), "Please generate slots for Virtual Schedule", Toast.LENGTH_SHORT).show()
            return false
        }
        
        // Validate In Person if enabled
        val inPersonEnabled = data.availabilityInfo.scheduledAvailability.isInPersonEnabled
        if (inPersonEnabled) {
             if (inPersonSchedule.activeDays.isEmpty()) {
                Toast.makeText(requireContext(), "In-Person enabled: Please select active days or Disable in Previous Step", Toast.LENGTH_SHORT).show()
                return false
            }
            if (inPersonSchedule.generatedSlots.isEmpty()) {
                Toast.makeText(requireContext(), "In-Person enabled: Please generate slots", Toast.LENGTH_SHORT).show()
                return false
            }
        }
        
        return true
    }

    private fun saveToViewModel(): Boolean {
        val existingData = viewModel.advisorData.value?.data ?: AdvisorDataClass()
        val updatedData = existingData.availabilityInfo.copy(
             virtualSchedule = virtualSchedule,
             inPersonSchedule = inPersonSchedule
        )
        viewModel.updateAvailabilityInfo(updatedData)
        return true
    }

    // Inner Adapter Class
    inner class SlotsAdapter(private val slots: List<String>, private val onRemove: (String) -> Unit) : RecyclerView.Adapter<SlotsAdapter.ViewHolder>() {
        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val tvRange: TextView = itemView.findViewById(R.id.tvTimeRange)
            val btnRemove: android.widget.ImageView = itemView.findViewById(R.id.btnRemoveSlot)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_time_slot, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val slot = slots[position]
            holder.tvRange.text = slot
            holder.btnRemove.setOnClickListener { onRemove(slot) }
        }

        override fun getItemCount() = slots.size
    }
}
