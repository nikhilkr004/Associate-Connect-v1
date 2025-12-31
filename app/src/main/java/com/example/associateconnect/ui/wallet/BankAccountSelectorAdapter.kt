package com.example.associateconnect.ui.wallet

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.R
import com.example.associateconnect.data.model.BankDetails
import com.example.associateconnect.databinding.ItemBankAccountSelectorBinding

class BankAccountSelectorAdapter(
    private val bankAccounts: List<BankDetails>,
    private val onBankSelected: (BankDetails) -> Unit
) : RecyclerView.Adapter<BankAccountSelectorAdapter.ViewHolder>() {

    private var selectedPosition = -1

    inner class ViewHolder(val binding: ItemBankAccountSelectorBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(bank: BankDetails, position: Int) {
            // Bank Name
            binding.tvBankName.text = bank.bankName.ifEmpty { "Unknown Bank" }

            // Masked Account Number
            val last4 = if (bank.accountNumber.length >= 4) {
                bank.accountNumber.takeLast(4)
            } else {
                bank.accountNumber
            }
            binding.tvAccountNumber.text = "**** **** $last4"

            // Account Type
            binding.tvAccountType.text = "${bank.accountType} Account"

            // Radio Button
            binding.rbSelect.isChecked = (position == selectedPosition)

            // Verified Badge
            if (bank.isVerified) {
                binding.ivVerified.visibility = android.view.View.VISIBLE
            } else {
                binding.ivVerified.visibility = android.view.View.GONE
            }

            // Highlight selected card (CardView doesn't support stroke, relying on RadioButton)
            // if (position == selectedPosition) { ... }

            // Click listener
            binding.root.setOnClickListener {
                val previousPosition = selectedPosition
                selectedPosition = position
                onBankSelected(bank)

                // Notify changes
                notifyItemChanged(previousPosition)
                notifyItemChanged(selectedPosition)
            }

            binding.rbSelect.setOnClickListener {
                binding.root.performClick()
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemBankAccountSelectorBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(bankAccounts[position], position)
    }

    override fun getItemCount() = bankAccounts.size

    fun getSelectedBank(): BankDetails? {
        return if (selectedPosition >= 0 && selectedPosition < bankAccounts.size) {
            bankAccounts[selectedPosition]
        } else {
            null
        }
    }
}
