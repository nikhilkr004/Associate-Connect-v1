package com.example.associateconnect.ui.Dashboard

import android.text.format.DateUtils
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.associateconnect.data.model.AdvisorBookingDataClass
import com.example.associateconnect.data.repository.AdvisorRepository
import com.example.associateconnect.data.repository.BookingRepository
import com.example.associateconnect.utils.Resource
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Calendar

class DashboardViewModel(
    private val bookingRepository: BookingRepository,
    private val advisorRepository: AdvisorRepository
) : ViewModel() {

    private val _lifetimeEarnings = MutableLiveData<Double>()
    val lifetimeEarnings: LiveData<Double> = _lifetimeEarnings

    private val _todaysEarnings = MutableLiveData<Double>()
    val todaysEarnings: LiveData<Double> = _todaysEarnings

    private val _lifetimeBookings = MutableLiveData<Int>()
    val lifetimeBookings: LiveData<Int> = _lifetimeBookings

    private val _todaysBookings = MutableLiveData<Int>()
    val todaysBookings: LiveData<Int> = _todaysBookings

    private val _averageRating = MutableLiveData<Double>()
    val averageRating: LiveData<Double> = _averageRating

    // Analytics
    // Analytics
    private val _filteredEarnings = MutableLiveData<Double>()
    val filteredEarnings: LiveData<Double> = _filteredEarnings
    
    private val _chartValues = MutableLiveData<List<Float>>()
    val chartValues: LiveData<List<Float>> = _chartValues
    
    private val _chartLabels = MutableLiveData<List<String>>()
    val chartLabels: LiveData<List<String>> = _chartLabels
    
    private var allBookings: List<AdvisorBookingDataClass> = emptyList()

    fun monitorDashboardData(advisorId: String) {
        viewModelScope.launch {
            try {
                bookingRepository.getBookingsFlow(advisorId).collectLatest { bookings ->
                    calculateBookingStats(bookings)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                calculateBookingStats(emptyList()) // Ensure safe fallback
            }
        }

        viewModelScope.launch {
            try {
                advisorRepository.getAdvisor(advisorId).collectLatest { resource ->
                    if (resource is Resource.Success) {
                        val data = resource.data
                        _averageRating.value = data?.performanceInfo?.rating ?: 0.0
                        // Earnings are now calculated from Booking List for accuracy
                    } else if (resource is Resource.Error) {
                        // Log error
                        // _lifetimeEarnings.value = 0.0
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun updateTimeFilter(filter: String) {
        val sdf = java.text.SimpleDateFormat(if (filter == "Year") "MMM" else "dd MMM", java.util.Locale.US)
        val valuesList = ArrayList<Float>()
        val labelsList = ArrayList<String>()

        if (filter == "7 Days") {
             // 1. Generate last 7 days keys
             val map = LinkedHashMap<String, Float>()
             val cal = java.util.Calendar.getInstance()
             cal.add(java.util.Calendar.DAY_OF_YEAR, -6) 
             for(i in 0..6) {
                 val key = sdf.format(cal.timeInMillis)
                 map[key] = 0f
                 cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
             }
             
             // 2. Populate
             val startTime = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -7) }.timeInMillis
             val relevant = allBookings.filter { 
                 it.getBookingTimestampAsLong() >= startTime && 
                 (it.bookingStatus.equals("completed", true) || it.bookingStatus.equals("ended", true))
             }
             
             relevant.forEach { 
                 val key = sdf.format(it.getBookingTimestampAsLong())
                 if (map.containsKey(key)) {
                     val current = map[key] ?: 0f
                     map[key] = current + it.sessionAmount.toFloat()
                 }
             }
             
             map.forEach { (key, value) ->
                 valuesList.add(value)
                 labelsList.add(key)
             }
             _filteredEarnings.value = relevant.sumOf { it.sessionAmount }
             
        } else {
             val cal = java.util.Calendar.getInstance()
             val startTime = when (filter) {
                "Month" -> { cal.add(java.util.Calendar.MONTH, -1); cal.timeInMillis }
                "Year" -> { cal.add(java.util.Calendar.YEAR, -1); cal.timeInMillis }
                else -> 0L
             }

             val filteredBookings = allBookings
                .filter { 
                    val ts = it.getBookingTimestampAsLong()
                    ts >= startTime && (it.bookingStatus.equals("completed", true) || it.bookingStatus.equals("ended", true))
                }
                .sortedBy { it.getBookingTimestampAsLong() }

            _filteredEarnings.value = filteredBookings.sumOf { it.sessionAmount }
            
            if (filteredBookings.isEmpty()) {
                 valuesList.add(0f)
                 labelsList.add(sdf.format(System.currentTimeMillis()))
            } else {
                val grouped = filteredBookings.groupBy {
                     val c = java.util.Calendar.getInstance().apply { timeInMillis = it.getBookingTimestampAsLong() }
                     if (filter == "Year") c.get(java.util.Calendar.MONTH) else c.get(java.util.Calendar.DAY_OF_YEAR)
                }
                grouped.forEach { (_, bookings) ->
                    val sum = bookings.sumOf { it.sessionAmount }.toFloat()
                    val dateLabel = sdf.format(bookings.first().getBookingTimestampAsLong())
                    valuesList.add(sum)
                    labelsList.add(dateLabel)
                }
            }
        }
        
        _chartValues.value = valuesList
        _chartLabels.value = labelsList
    }

    private fun calculateBookingStats(bookings: List<AdvisorBookingDataClass>) {
        allBookings = bookings
        
        // 1. Calculate Earnings from Bookings (Source of Truth)
        val validForEarnings = bookings.filter { 
            it.bookingStatus.equals("completed", true) || it.bookingStatus.equals("ended", true)
        }
        
        val totalLifetime = validForEarnings.sumOf { it.sessionAmount }
        _lifetimeEarnings.value = totalLifetime

        var countTodayBookings = 0
        var todayEarningsVal = 0.0

        bookings.forEach { booking ->
            val timestamp = booking.getBookingTimestampAsLong()
            val isToday = DateUtils.isToday(timestamp)

            if (isToday) {
                countTodayBookings++
                if (booking.bookingStatus.equals("completed", true) || booking.bookingStatus.equals("ended", true)) {
                    todayEarningsVal += booking.sessionAmount
                }
            }
        }

        _lifetimeBookings.value = bookings.size
        _todaysBookings.value = countTodayBookings
        _todaysEarnings.value = todayEarningsVal

        // 2. Update Graph Logic
        if (_filteredEarnings.value == null) {
            updateTimeFilter("7 Days")
        } else {
             // Refresh filter
             updateTimeFilter("7 Days") 
        }
    }
}

class DashboardViewModelFactory(
    private val bookingRepository: BookingRepository,
    private val advisorRepository: AdvisorRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DashboardViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return DashboardViewModel(bookingRepository, advisorRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
