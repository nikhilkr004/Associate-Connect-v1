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

import com.google.firebase.auth.FirebaseAuth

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
        val advisorId = currentUser?.uid ?: "nikhilkr004"
        
        android.util.Log.d("DashboardDebug", "Monitoring data for Advisor: $advisorId")
        // android.widget.Toast.makeText(context, "Syncing: $advisorId", android.widget.Toast.LENGTH_SHORT).show()

        viewModel.monitorDashboardData(advisorId)
    }

    private fun setupCardsUI() {
        // Link to Wallet
        binding.cardLifetime.setOnClickListener {
            val intent = android.content.Intent(requireContext(), com.example.associateconnect.ui.activity.WalletActivity::class.java)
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
            updateStyle(binding.filterYear, listOf(binding.filterWeek, binding.filterMonth))
        }
        
        viewModel.filteredEarnings.observe(viewLifecycleOwner) { amount ->
             binding.tvFilteredEarningValue.text = "₹ ${String.format("%.2f", amount)}"
        }

        viewModel.chartValues.observe(viewLifecycleOwner) { values ->
            val labels = viewModel.chartLabels.value ?: emptyList()
            if (values.isNotEmpty()) {
                binding.lineChart.setData(values, labels)
                // Toast.makeText(context, "Chart updated: ${values.size} pts", Toast.LENGTH_SHORT).show()
            }
        }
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
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}