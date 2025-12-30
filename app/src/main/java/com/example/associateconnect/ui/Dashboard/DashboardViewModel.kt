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

data class ChartData(
    val labels: List<String>,
    val videoValues: List<Float>,
    val audioValues: List<Float>,
    val chatValues: List<Float>
)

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
    private val _filteredEarnings = MutableLiveData<Double>()
    val filteredEarnings: LiveData<Double> = _filteredEarnings
    
    // Graph 1: Earnings (Single Line, from Transactions)
    private val _earningsValues = MutableLiveData<List<Float>>()
    val earningsValues: LiveData<List<Float>> = _earningsValues
    
    // Graph 2: Bookings (3 Lines, from Bookings)
    private val _bookingChartData = MutableLiveData<ChartData>()
    val bookingChartData: LiveData<ChartData> = _bookingChartData
    
    private val _chartLabels = MutableLiveData<List<String>>()
    val chartLabels: LiveData<List<String>> = _chartLabels
    
    private var allBookings: List<AdvisorBookingDataClass> = emptyList()
    private var allTransactions: List<com.example.associateconnect.data.model.TransactionDataClass> = emptyList()
    
    // Maintain current filter state
    private var currentFilter: String = "All Time"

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

        // 🔥 NEW: Monitor Transactions for Accurate Today's Earnings
        viewModelScope.launch {
            try {
                bookingRepository.getTransactionsFlow(advisorId).collectLatest { transactions ->
                     // Calculate start of today manually to be precise
                    val cal = java.util.Calendar.getInstance()
                    cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
                    cal.set(java.util.Calendar.MINUTE, 0)
                    cal.set(java.util.Calendar.SECOND, 0)
                    cal.set(java.util.Calendar.MILLISECOND, 0)
                    val startOfToday = cal.timeInMillis

                    // Update Graph Source
                    allTransactions = transactions
                    updateTimeFilter(currentFilter) // Refresh Graph whenever transactions update

                    val todayCredit = transactions
                        .filter { it.type == "CREDIT" && it.timestamp.toDate().time >= startOfToday }
                        .sumOf { it.amount }

                    _todaysEarnings.value = todayCredit
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        viewModelScope.launch {
            try {
                advisorRepository.getAdvisor(advisorId).collectLatest { resource ->
                    if (resource is Resource.Success) {
                        val data = resource.data
                        _averageRating.value = data?.performanceInfo?.rating ?: 0.0
                        // Use Source of Truth for Lifetime Earning
                        _lifetimeEarnings.value = data?.earningsInfo?.totalLifetimeEarnings ?: 0.0
                    } else if (resource is Resource.Error) {
                        // Log error
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun updateTimeFilter(filter: String) {
        currentFilter = filter // Update state
        
        val pattern = when (filter) {
            "Year" -> "MMM yyyy"
            "All Time" -> "dd MMM yy"
            else -> "dd MMM"
        }
        val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
        
        // --- 1. Earnings Logic (Transactions) ---
        val earningValues = ArrayList<Float>()
        val labelsList = ArrayList<String>()

        val map = LinkedHashMap<String, Float>()
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        
        val startTime: Long
        
        // Initialize Map & StartTime
        when (filter) {
            "7 Days" -> {
                cal.add(java.util.Calendar.DAY_OF_YEAR, -6)
                startTime = cal.timeInMillis
                for (i in 0..6) {
                    val key = sdf.format(cal.time)
                    map[key] = 0f
                    cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                }
            }
            "Month" -> {
                cal.add(java.util.Calendar.DAY_OF_YEAR, -29)
                startTime = cal.timeInMillis
                for (i in 0..29) {
                     val key = sdf.format(cal.time)
                     map[key] = 0f
                     cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                }
            }
            "Year" -> {
                cal.add(java.util.Calendar.MONTH, -11)
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                startTime = cal.timeInMillis
                for(i in 0..11) {
                    val key = sdf.format(cal.time)
                    map[key] = 0f 
                    cal.add(java.util.Calendar.MONTH, 1)
                }
            }
            else -> { startTime = 0L }
        }

        // Filter Transactions
        val filteredTransactions = allTransactions.filter { 
             val ts = it.timestamp.toDate().time
             ts >= startTime && it.type == "CREDIT"
        }.sortedBy { it.timestamp.toDate().time }

        _filteredEarnings.value = filteredTransactions.sumOf { it.amount }

        if (filter == "All Time") {
             val uniqueKeys = filteredTransactions.map { sdf.format(it.timestamp.toDate()) }.distinct()
             labelsList.addAll(uniqueKeys)
             
             // Initialize 0s
             val earningMap = LinkedHashMap<String, Float>()
             labelsList.forEach { earningMap[it] = 0f }
             
             filteredTransactions.forEach { 
                 val key = sdf.format(it.timestamp.toDate())
                 earningMap[key] = (earningMap[key] ?: 0f) + it.amount.toFloat()
             }
             earningMap.forEach { (_, v) -> earningValues.add(v) }
        } else {
             // Populate pre-filled map
             val earningMap = LinkedHashMap(map)
             filteredTransactions.forEach { 
                 val key = sdf.format(it.timestamp.toDate())
                 if (earningMap.containsKey(key)) {
                     earningMap[key] = (earningMap[key] ?: 0f) + it.amount.toFloat()
                 } else if (filter == "Year") { 
                      earningMap[key] = (earningMap[key] ?: 0f) + it.amount.toFloat()
                 }
             }
             earningMap.forEach { (k, v) -> 
                 earningValues.add(v)
                 labelsList.add(k)
             }
        }

        // --- 2. Booking Logic (Counts) ---
        val videoList = ArrayList<Float>()
        val audioList = ArrayList<Float>()
        val chatList = ArrayList<Float>()
        
        labelsList.forEach { _ ->
            videoList.add(0f)
            audioList.add(0f)
            chatList.add(0f)
        }
        
        val relevantBookings = allBookings.filter { 
             val ts = it.getBookingTimestampAsLong()
             ts >= startTime
        }
        
        relevantBookings.forEach { booking ->
             val key = sdf.format(booking.getBookingTimestampAsLong())
             val index = labelsList.indexOf(key)
             if (index != -1) {
                 val amount = 1f 
                 when(booking.bookingType?.uppercase()) {
                     "VIDEO", "VIDEO_CALL" -> videoList[index] = videoList[index] + amount
                     "AUDIO", "AUDIO_CALL" -> audioList[index] = audioList[index] + amount
                     "CHAT", "MESSAGE" -> chatList[index] = chatList[index] + amount
                     else -> videoList[index] = videoList[index] + amount 
                 }
             }
        }

        _earningsValues.value = earningValues
        _bookingChartData.value = ChartData(labelsList, videoList, audioList, chatList)
        _chartLabels.value = labelsList
    }

    private fun calculateBookingStats(bookings: List<AdvisorBookingDataClass>) {
        allBookings = bookings
        
        // 1. Calculate Earnings from Bookings
        // Used for Today's calculation logic below

        var countTodayBookings = 0

        bookings.forEach { booking ->
            val timestamp = booking.getBookingTimestampAsLong()
            val isToday = DateUtils.isToday(timestamp)

            if (isToday) {
                countTodayBookings++
            }
        }

        _lifetimeBookings.value = bookings.size
        _todaysBookings.value = countTodayBookings

        // 2. Update Graph Logic
        // Use CURRENT filter so we don't reset the user's view
        updateTimeFilter(currentFilter)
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
