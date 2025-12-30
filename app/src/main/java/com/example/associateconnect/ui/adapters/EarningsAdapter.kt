package com.example.associateconnect.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.R
import com.example.associateconnect.data.model.TransactionDataClass
import com.example.associateconnect.databinding.ItemTransactionBinding
import java.text.SimpleDateFormat
import java.util.Locale

class EarningsAdapter(
    private val onItemClick: (TransactionDataClass) -> Unit
) : ListAdapter<TransactionDataClass, EarningsAdapter.TransactionViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val binding = ItemTransactionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TransactionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        val transaction = getItem(position)
        holder.bind(transaction)
    }

    inner class TransactionViewHolder(private val binding: ItemTransactionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(transaction: TransactionDataClass) {
            binding.apply {
                // Description
                tvDescription.text = if (transaction.description.isNotEmpty()) {
                    transaction.description
                } else {
                    "Transaction #${transaction.id.takeLast(4)}"
                }

                // Date
                val date = transaction.timestamp.toDate()
                val dateFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                tvDate.text = dateFormat.format(date)

                // Amount
                val formattedAmount = String.format("₹%.2f", transaction.amount)
                if (transaction.type == "CREDIT") {
                    tvAmount.text = "+$formattedAmount"
                    tvAmount.setTextColor(ContextCompat.getColor(root.context, R.color.green))
                    ivIcon.setColorFilter(ContextCompat.getColor(root.context, R.color.green))
                    ivIcon.setImageResource(R.drawable.money) // Ensure this drawable exists or use fallback
                } else {
                    tvAmount.text = "-$formattedAmount"
                    tvAmount.setTextColor(ContextCompat.getColor(root.context, R.color.red))
                    ivIcon.setColorFilter(ContextCompat.getColor(root.context, R.color.red))
                    // ivIcon.setImageResource(R.drawable.ic_arrow_up) // Withdrawal icon
                }

                root.setOnClickListener {
                    onItemClick(transaction)
                }
            }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<TransactionDataClass>() {
        override fun areItemsTheSame(oldItem: TransactionDataClass, newItem: TransactionDataClass): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: TransactionDataClass, newItem: TransactionDataClass): Boolean {
            return oldItem == newItem
        }
    }
}
