package com.example.associateconnect.ui.wallet

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.R
import com.example.associateconnect.data.model.TransactionDataClass
import com.example.associateconnect.databinding.ItemTransactionBinding
import java.text.SimpleDateFormat
import java.util.Locale

class TransactionAdapter(
    private var transactions: List<TransactionDataClass>,
    private val onItemClick: (TransactionDataClass) -> Unit
) : RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder>() {

    fun updateList(newTransactions: List<TransactionDataClass>) {
        transactions = newTransactions
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val binding = ItemTransactionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TransactionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        holder.bind(transactions[position])
    }

    override fun getItemCount() = transactions.size

    inner class TransactionViewHolder(
        private val binding: ItemTransactionBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(transaction: TransactionDataClass) {
            binding.root.setOnClickListener { onItemClick(transaction) }

            binding.tvDescription.text = transaction.description
            
            // Format time
            val dateFormat = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
            binding.tvDate.text = dateFormat.format(transaction.timestamp.toDate())

            // Handle Amount and styling based on Type
            val isCredit = transaction.type == "CREDIT"
            val sign = if (isCredit) "+" else "-"
            val colorRes = if (isCredit) R.color.green else R.color.red
            
            // Note: Withdrawal Requests that are "PENDING" are technically Debits from "Pending Balance"
            // So they should show as negative or orange (for processing)
            val isPending = transaction.status == "PENDING"
            val displayColor = if (isPending) R.color.orange else colorRes

            binding.tvAmount.text = "$sign₹${String.format("%.2f", transaction.amount)}"
            binding.tvAmount.setTextColor(ContextCompat.getColor(itemView.context, displayColor))

            // Icon
            val iconRes = when (transaction.category) {
                "WITHDRAWAL" -> R.drawable.money
                "BOOKING" -> R.drawable.money // Fallback if ic_call is missing
                else -> R.drawable.money
            }
            binding.ivIcon.setImageResource(iconRes)
            
            // For now using default money icon if others don't exist, but tinting it
            binding.ivIcon.setColorFilter(ContextCompat.getColor(itemView.context, displayColor))
            
            // Status Handling
            binding.tvStatus.text = transaction.status
            
            when (transaction.status) {
                "PENDING" -> {
                    binding.tvStatus.text = "Processing"
                    binding.tvStatus.setTextColor(ContextCompat.getColor(itemView.context, R.color.orange))
                    binding.tvStatus.background.setTint(ContextCompat.getColor(itemView.context, R.color.light_orange_bg))
                }
                "COMPLETED", "APPROVED" -> { // "APPROVED" for withdrawals
                    binding.tvStatus.text = "Success"
                    binding.tvStatus.setTextColor(ContextCompat.getColor(itemView.context, R.color.green))
                    binding.tvStatus.background.setTint(ContextCompat.getColor(itemView.context, R.color.light_green_bg))
                }
                "FAILED", "REJECTED" -> {
                     binding.tvStatus.text = "Failed"
                     binding.tvStatus.setTextColor(ContextCompat.getColor(itemView.context, R.color.red))
                     binding.tvStatus.background.setTint(ContextCompat.getColor(itemView.context, R.color.light_red_bg))
                }
                else -> {
                    binding.tvStatus.setTextColor(ContextCompat.getColor(itemView.context, R.color.gray))
                }
            }
        }
    }
}
