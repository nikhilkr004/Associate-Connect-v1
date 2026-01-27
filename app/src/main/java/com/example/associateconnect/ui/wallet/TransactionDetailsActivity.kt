package com.example.associateconnect.ui.wallet

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.associateconnect.R
import com.example.associateconnect.data.model.TransactionDataClass
import com.example.associateconnect.data.model.WithdrawalRequest
import com.example.associateconnect.databinding.ActivityTransactionDetailsBinding
import com.example.associateconnect.databinding.RowTransactionDetailBinding
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.toObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

class TransactionDetailsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTransactionDetailsBinding
    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTransactionDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Hide Action Bar
        supportActionBar?.hide()

        // Setup Toolbar
        val toolbarBinding = com.example.associateconnect.databinding.LayoutToolbarBinding.bind(binding.toolbar.root)
        toolbarBinding.btnBack.setOnClickListener { finish() }

        // Get Data from Intent
        // Assuming TransactionDataClass is Parcelable or passed as individual fields
        @Suppress("DEPRECATION")
        val transaction = intent.getParcelableExtra<TransactionDataClass>("transaction")
        
        if (transaction != null) {
            setupUI(transaction)
            
            // If it is a Withdrawal, fetch more details
            if (transaction.category == "WITHDRAWAL") {
                fetchWithdrawalDetails(transaction.id)
            } else {
                binding.llWithdrawalDetails.visibility = View.GONE
            }
        } else {
            Toast.makeText(this, "Error loading transaction details", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun setupUI(transaction: TransactionDataClass) {
        // Amount & Status
        val isCredit = transaction.type == "CREDIT"
        val sign = if (isCredit) "+" else "-"
        binding.tvAmount.text = "$sign₹${String.format("%.2f", transaction.amount)}"
        
        // Date
        val dateFormat = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
        binding.tvDate.text = dateFormat.format(transaction.timestamp.toDate())
        
        // Status Styling
        binding.tvStatus.text = transaction.status
        val (colorRes, bgRes) = getStatusColors(transaction.status)
        binding.tvStatus.setTextColor(ContextCompat.getColor(this, colorRes))
        binding.tvStatus.background.setTint(ContextCompat.getColor(this, bgRes))
        
        // Icon
        binding.ivStatusIcon.setImageResource(if (isCredit) R.drawable.money else R.drawable.money) // Or logic from adapter
        binding.ivStatusIcon.setColorFilter(ContextCompat.getColor(this, colorRes))

        // Basic Details Rows
        bindRow(binding.rowTransactionId, "Transaction ID", transaction.id.take(8).uppercase()) // Shorten ID for display
        bindRow(binding.rowCategory, "Category", transaction.category)
        bindRow(binding.rowDescription, "Description", transaction.description)
    }

    private fun fetchWithdrawalDetails(requestId: String) {
        // Show loading state for withdrawal part? Or just wait
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val doc = db.collection("withdrawal_requests").document(requestId).get().await()
                if (doc.exists()) {
                    val request = doc.toObject<WithdrawalRequest>()
                    if (request != null) {
                        withContext(Dispatchers.Main) {
                            showWithdrawalUI(request)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("TransactionDetails", "Error fetching withdrawal details: ${e.message}")
            }
        }
    }

    private fun showWithdrawalUI(request: WithdrawalRequest) {
        binding.llWithdrawalDetails.visibility = View.VISIBLE
        
        // Bank Details
        binding.tvBankName.text = request.bankName.ifEmpty { "N/A" }
        binding.tvAccountNumber.text = "Account ending in ${request.bankAccountNumber.takeLast(4).ifEmpty { "...." }}"
        
        // Breakdown
        bindRow(binding.rowRequestedAmount, "Requested", "₹${String.format("%.2f", request.requestedAmount)}")
        
        val platformFee = WithdrawalRequest.calculatePlatformFee(request.requestedAmount)
        val gst = WithdrawalRequest.calculateGST(platformFee)
        val netAmount = request.requestedAmount - platformFee - gst
        
        bindRow(binding.rowPlatformFee, "Platform Fee (5%)", "-₹${String.format("%.2f", platformFee)}")
        bindRow(binding.rowGst, "GST (18%)", "-₹${String.format("%.2f", gst)}")
        
        // Net Amount
        bindRow(binding.rowNetAmount, "Net Amount", "₹${String.format("%.2f", netAmount)}")

        // ----------------------------------------------------------------------
        // User Feedback Logic: Rejection, Approval Details, Admin Notes
        // ----------------------------------------------------------------------

        // 1. Rejected Status
        if (request.status == "REJECTED" && request.rejectionReason.isNotEmpty()) {
            bindRow(binding.rowRejectionReason, "Rejection Reason", request.rejectionReason)
            binding.rowRejectionReason.root.visibility = View.VISIBLE
            binding.sepRejection.visibility = View.VISIBLE
            binding.rowRejectionReason.tvValue.setTextColor(ContextCompat.getColor(this, R.color.red))
        } else {
            binding.rowRejectionReason.root.visibility = View.GONE
            binding.sepRejection.visibility = View.GONE
        }

        // 2. Approved / Completed (Show Payment Details if available)
        if ((request.status == "APPROVED" || request.status == "COMPLETED") && request.utrNumber.isNotEmpty()) {
            bindRow(binding.rowUtr, "UTR Number", request.utrNumber)
            binding.rowUtr.root.visibility = View.VISIBLE
            binding.sepUtr.visibility = View.VISIBLE

            bindRow(binding.rowPaymentMode, "Payment Mode", request.paymentMode)
            binding.rowPaymentMode.root.visibility = View.VISIBLE
            binding.sepPayment.visibility = View.VISIBLE
        } else {
            binding.rowUtr.root.visibility = View.GONE
            binding.sepUtr.visibility = View.GONE
            binding.rowPaymentMode.root.visibility = View.GONE
            binding.sepPayment.visibility = View.GONE
        }

        // 3. Admin Notes (Show if available)
        if (request.adminNotes.isNotEmpty()) {
            bindRow(binding.rowAdminNotes, "Admin Notes", request.adminNotes)
            binding.rowAdminNotes.root.visibility = View.VISIBLE
            binding.sepAdminNotes.visibility = View.VISIBLE
        } else {
             binding.rowAdminNotes.root.visibility = View.GONE
             binding.sepAdminNotes.visibility = View.GONE
        }
    }

    private fun bindRow(rowBinding: RowTransactionDetailBinding, label: String, value: String) {
        rowBinding.tvLabel.text = label
        rowBinding.tvValue.text = value
    }

    private fun getStatusColors(status: String): Pair<Int, Int> {
        return when (status) {
            "PENDING" -> Pair(R.color.orange, R.color.light_orange_bg)
            "COMPLETED", "APPROVED" -> Pair(R.color.green, R.color.light_green_bg)
            "FAILED", "REJECTED" -> Pair(R.color.red, R.color.light_red_bg)
            else -> Pair(R.color.gray, R.color.light_gray)
        }
    }
}
