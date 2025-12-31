package com.example.associateconnect.ui.Dashboard

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.associateconnect.R
import com.example.associateconnect.databinding.FragmentDashboardBinding
import com.example.associateconnect.ui.wallet.WalletActivity

import com.google.firebase.auth.FirebaseAuth
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var viewModel: DashboardViewModel

    // Helper to bind include layouts
    // Since ViewBinding for includes with IDs exposes them as the Binding Type of the included layout (if it has one) 
    // OR as a View if it doesn't. 
    // 'item_dashboard_stat_card.xml' will generate ItemDashboardStatCardBinding.
    
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        val bookingRepo = com.example.associateconnect.data.repository.BookingRepository()
        val advisorRepo = com.example.associateconnect.data.repository.AdvisorRepository()
        val factory = DashboardViewModelFactory(bookingRepo, advisorRepo)
        viewModel = ViewModelProvider(this, factory)[DashboardViewModel::class.java]
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupCardsUI()
        setupStatsFilter()
        observeData()

        // Monitor Data
        // Use Dynamic ID from Auth, Fallback to test ID if null
        val currentUser = FirebaseAuth.getInstance().currentUser
        val advisorId = currentUser?.uid ?: ""
        
        android.util.Log.d("DashboardDebug", "Monitoring data for Advisor: $advisorId")
        // android.widget.Toast.makeText(context, "Syncing: $advisorId", android.widget.Toast.LENGTH_SHORT).show()

        viewModel.monitorDashboardData(advisorId)
    }

    private fun setupCardsUI() {
        // Link to Wallet
        binding.cardLifetime.setOnClickListener {
            val intent = android.content.Intent(requireContext(), WalletActivity::class.java)
            startActivity(intent)
        }

        // 1. Today's Earning
        // Accessing included layouts via binding
        // binding.cardTodayEarning is an instance of ItemDashboardStatCardBinding (likely) 
        // IF the include tag has an ID and the layout is valid.
        
        // Note: Sometimes ViewBinding requires 'bind' on the view if types aren't inferred correctly, 
        // but typically:
        
        // Card 1: Today's Earning
        binding.cardTodayEarning.apply {
            ivIcon.setImageResource(R.drawable.money)
            ivIcon.background.setTint(Color.parseColor("#E0F7FA"))
            ivIcon.setColorFilter(Color.parseColor("#00BCD4"))
            tvTitle.text = "Today's Earning"
        }

        // Card 2: Lifetime Bookings
        binding.cardLifetimeBookings.apply {
            ivIcon.setImageResource(R.drawable.calendar)
            ivIcon.background.setTint(Color.parseColor("#FFF3E0"))
            ivIcon.setColorFilter(Color.parseColor("#FF9800"))
            tvTitle.text = "Total Bookings"
        }

        // Card 3: Today's Bookings
        binding.cardTodayBookings.apply {
            ivIcon.setImageResource(R.drawable.ic_clock) // or generic booking icon
            ivIcon.background.setTint(Color.parseColor("#E8F5E9"))
            ivIcon.setColorFilter(Color.parseColor("#4CAF50"))
            tvTitle.text = "Today's Bookings"
        }

        // Card 4: Rating
        binding.cardRating.apply {
            ivIcon.setImageResource(R.drawable.rating) 
            ivIcon.background.setTint(Color.parseColor("#FCE4EC"))
            ivIcon.setColorFilter(Color.parseColor("#E91E63"))
            tvTitle.text = "Average Rating"
        }
    }

    private fun setupStatsFilter() {
        fun updateStyle(selected: android.widget.TextView, others: List<android.widget.TextView>) {
            selected.setBackgroundResource(R.drawable.rounded_bg_green)
            selected.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.white))
            
            others.forEach { 
                it.setBackgroundResource(R.drawable.rounded_bg_gray)
                it.setTextColor(android.graphics.Color.parseColor("#424242"))
            }
        }

        binding.filterWeek.setOnClickListener {
            viewModel.updateTimeFilter("7 Days")
            updateStyle(binding.filterWeek, listOf(binding.filterMonth, binding.filterYear))
        }

        binding.filterMonth.setOnClickListener {
            viewModel.updateTimeFilter("Month")
            updateStyle(binding.filterMonth, listOf(binding.filterWeek, binding.filterYear))
        }

        binding.filterYear.setOnClickListener {
            viewModel.updateTimeFilter("Year")
            updateStyle(binding.filterYear, listOf(binding.filterMonth, binding.filterWeek))
        }
        
        viewModel.filteredEarnings.observe(viewLifecycleOwner) { amount ->
             binding.tvFilteredEarningValue.text = "₹ ${String.format("%.2f", amount)}"
        }

        // --- Chart Setup (One Time) ---
        binding.lineChart.apply {
            description.isEnabled = false
            setTouchEnabled(true)
            isDragEnabled = true
            setScaleEnabled(false)
            setPinchZoom(false)
            setDrawGridBackground(false)
            
            // Axis Setup
            xAxis.apply {
                position = com.github.mikephil.charting.components.XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(true)
                gridColor = Color.parseColor("#E0E0E0")
                textColor = Color.parseColor("#757575")
                textSize = 10f
                granularity = 1f
                isGranularityEnabled = true
            }

            axisLeft.apply {
                setDrawGridLines(true)
                gridColor = Color.parseColor("#E0E0E0")
                textColor = Color.parseColor("#757575")
                textSize = 10f
                axisMinimum = 0f // Start from 0
            }

            axisRight.isEnabled = false // Hide right axis
            legend.isEnabled = false // User image doesn't show legend typically or handled externally
        }
        
        // --- Booking Chart Setup ---
        binding.lineChartBookings.apply {
            description.isEnabled = false
            setTouchEnabled(true)
            isDragEnabled = true
            setScaleEnabled(true) // Allow scaling
            setScaleYEnabled(false) // Disable Y scaling
            setPinchZoom(false)
            setDrawGridBackground(false)
            
            // Axis Setup
            xAxis.apply {
                position = com.github.mikephil.charting.components.XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(true)
                gridColor = Color.parseColor("#E0E0E0")
                textColor = Color.parseColor("#757575")
                textSize = 10f
                granularity = 1f
                isGranularityEnabled = true
            }
            
            axisLeft.apply {
                setDrawGridLines(true)
                gridColor = Color.parseColor("#E0E0E0")
                textColor = Color.parseColor("#757575")
                textSize = 10f
                axisMinimum = 0f // Start from 0
                granularity = 1f // Steps of 1 for booking counts
            }
            
            axisRight.isEnabled = false
            legend.isEnabled = false 
        }

        // --- Data Observer ---
    }

    private fun observeData() {
        val currencyFormat = java.text.NumberFormat.getCurrencyInstance(java.util.Locale("en", "US"))
        
        viewModel.lifetimeEarnings.observe(viewLifecycleOwner) { amount ->
            binding.tvLifetimeEarning.text = "₹ ${String.format("%.2f", amount)}"
        }

        viewModel.todaysEarnings.observe(viewLifecycleOwner) { amount ->
            binding.cardTodayEarning.tvValue.text = "₹ ${String.format("%.2f", amount)}"
        }

        viewModel.lifetimeBookings.observe(viewLifecycleOwner) { count ->
             binding.cardLifetimeBookings.tvValue.text = count.toString()
        }

        viewModel.todaysBookings.observe(viewLifecycleOwner) { count ->
             binding.cardTodayBookings.tvValue.text = count.toString()
        }

        viewModel.averageRating.observe(viewLifecycleOwner) { rating ->
             binding.cardRating.tvValue.text = String.format("%.1f", rating)
        }
        
        // --- CHART 1: Earnings (Single Line) ---
        viewModel.earningsValues.observe(viewLifecycleOwner) { values ->
             val labels = viewModel.chartLabels.value ?: emptyList()
             if (values.isNotEmpty() && labels.isNotEmpty()) {
                 val entries = ArrayList<com.github.mikephil.charting.data.Entry>()
                 values.forEachIndexed { index, fl ->
                     entries.add(com.github.mikephil.charting.data.Entry(index.toFloat(), fl))
                 }

                 val dataSet = com.github.mikephil.charting.data.LineDataSet(entries, "Earnings")
                 dataSet.apply {
                     mode = com.github.mikephil.charting.data.LineDataSet.Mode.CUBIC_BEZIER
                     cubicIntensity = 0.2f
                     setDrawFilled(true)
                     setDrawCircles(false)
                     lineWidth = 2f
                     color = Color.parseColor("#FF9800") // Orange
                     fillDrawable = androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.bg_chart_gradient)
                     setDrawValues(false)
                     highLightColor = Color.parseColor("#FF9800")
                     setDrawHorizontalHighlightIndicator(false)
                 }

                 val lineData = com.github.mikephil.charting.data.LineData(dataSet)
                 binding.lineChart.data = lineData
                 
                 binding.lineChart.xAxis.valueFormatter = com.github.mikephil.charting.formatter.IndexAxisValueFormatter(labels)
                 // Removed fixed labelCount to allow auto-scaling logic
                 
                 binding.lineChart.setVisibleXRangeMaximum(7f) // Show max 7 items at once
                 binding.lineChart.moveViewToX(entries.size.toFloat()) // Scroll to end
                 
                 binding.lineChart.invalidate() 
                 binding.lineChart.animateY(1000, com.github.mikephil.charting.animation.Easing.EaseInOutQuad)
             } else {
                 binding.lineChart.clear()
             }
        }
        
        // --- CHART 2: Booking Trends (3 Lines) ---
        viewModel.bookingChartData.observe(viewLifecycleOwner) { data ->
            val labels = data.labels
            if (labels.isNotEmpty()) {
                
                fun createDataSet(values: List<Float>, label: String, colorParam: Int): com.github.mikephil.charting.data.LineDataSet {
                     val entries = ArrayList<com.github.mikephil.charting.data.Entry>()
                     values.forEachIndexed { index, fl ->
                         entries.add(com.github.mikephil.charting.data.Entry(index.toFloat(), fl))
                     }
                     
                     val set = com.github.mikephil.charting.data.LineDataSet(entries, label)
                     set.mode = com.github.mikephil.charting.data.LineDataSet.Mode.CUBIC_BEZIER
                     set.cubicIntensity = 0.2f
                     set.setDrawFilled(true) // Enable Fill (Shadow effect)
                     set.fillColor = colorParam
                     set.fillAlpha = 50 // Semi-transparent shadow
                     set.setDrawCircles(true)
                     set.circleRadius = 3f
                     set.setCircleColor(colorParam)
                     set.lineWidth = 2f
                     set.color = colorParam
                     set.setDrawValues(false)
                     set.highLightColor = colorParam
                     set.setDrawHorizontalHighlightIndicator(false)
                     return set
                }

                val videoSet = createDataSet(data.videoValues, "Video", Color.parseColor("#FF9800")) // Orange
                val audioSet = createDataSet(data.audioValues, "Audio", Color.parseColor("#2196F3")) // Blue
                val chatSet = createDataSet(data.chatValues, "Chat", Color.parseColor("#4CAF50"))  // Green

                val lineData = com.github.mikephil.charting.data.LineData(videoSet, audioSet, chatSet)
                binding.lineChartBookings.data = lineData
                
                binding.lineChartBookings.xAxis.valueFormatter = com.github.mikephil.charting.formatter.IndexAxisValueFormatter(labels)
                
                binding.lineChartBookings.setVisibleXRangeMaximum(7f) // Show max 7 items at once
                binding.lineChartBookings.moveViewToX(labels.size.toFloat()) // Scroll to end
                
                binding.lineChartBookings.invalidate()
                binding.lineChartBookings.animateY(1000, com.github.mikephil.charting.animation.Easing.EaseInOutQuad)
            } else {
                binding.lineChartBookings.clear()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}