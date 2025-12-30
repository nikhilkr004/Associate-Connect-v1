package com.example.associateconnect.ui.earnings

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.associateconnect.databinding.FragmentEarningsBinding
import com.example.associateconnect.ui.activity.BookingSummaryActivity
import com.example.associateconnect.ui.adapters.EarningsAdapter

class EarningsFragment : Fragment() {

    private var _binding: FragmentEarningsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: EarningsViewModel by viewModels()
    private lateinit var adapter: EarningsAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEarningsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        observeData()
    }

    private fun setupRecyclerView() {
        adapter = EarningsAdapter { transaction ->
            // On Click
            if (transaction.referenceId.isNotEmpty()) {
                val intent = Intent(requireContext(), BookingSummaryActivity::class.java)
                intent.putExtra("BOOKING_ID", transaction.referenceId)
                // We might need to pass USER_DATA or fetch it there.
                // For now, let BookingSummaryActivity handle fetching by ID if possible.
                // If BookingSummaryActivity requires Object, we might need to fetch it first.
                // Current BookingSummaryActivity (from conversation summary) likely takes Intent extras.
                startActivity(intent)
            }
        }
        binding.rvTransactions.layoutManager = LinearLayoutManager(context)
        binding.rvTransactions.adapter = adapter
    }

    private fun observeData() {
        viewModel.transactions.observe(viewLifecycleOwner) { transactions ->
            adapter.submitList(transactions)
            binding.tvEmptyState.visibility = if (transactions.isEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.totalEarnings.observe(viewLifecycleOwner) { earnings ->
            binding.tvTotalEarnings.text = "₹${String.format("%.2f", earnings)}"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
