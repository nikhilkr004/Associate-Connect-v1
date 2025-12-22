package com.example.associateconnect.ui.activity

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.R
import com.example.associateconnect.data.model.TransactionDataClass
import com.example.associateconnect.databinding.ActivityWalletBinding
import com.example.associateconnect.databinding.ItemTransactionBinding
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

class WalletActivity : AppCompatActivity() {

    private val binding by lazy { ActivityWalletBinding.inflate(layoutInflater) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        setupUI()
        loadDummyData() 
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }
        
        binding.rvTransactions.layoutManager = LinearLayoutManager(this)
        // Set adapter later
    }

    private fun loadDummyData() {
        // Just for demo purposes so user sees the "Feature"
        val dummyTransactions = listOf(
            TransactionDataClass(amount = 50.0, description = "Video Call with Alex", type = "CREDIT"),
            TransactionDataClass(amount = 30.0, description = "Audio Call with Sarah", type = "CREDIT"),
            TransactionDataClass(amount = 250.0, description = "Withdrawal to Bank", type = "DEBIT")
        )
        
        val adapter = TransactionAdapter(dummyTransactions)
        binding.rvTransactions.adapter = adapter
    }

    inner class TransactionAdapter(private val list: List<TransactionDataClass>) : RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder>() {
        
        inner class TransactionViewHolder(val binding: ItemTransactionBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
            return TransactionViewHolder(ItemTransactionBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
            val item = list[position]
            holder.binding.apply {
                tvDescription.text = item.description
                
                val dateFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                tvDate.text = dateFormat.format(item.timestamp.toDate())

                val currencyFormat = NumberFormat.getCurrencyInstance(Locale.US)
                tvAmount.text = if (item.type == "CREDIT") "+${currencyFormat.format(item.amount)}" else "-${currencyFormat.format(item.amount)}"
                
                val color = if (item.type == "CREDIT") android.graphics.Color.parseColor("#4CAF50") else android.graphics.Color.parseColor("#F44336")
                tvAmount.setTextColor(color)
            }
        }

        override fun getItemCount() = list.size
    }
}
