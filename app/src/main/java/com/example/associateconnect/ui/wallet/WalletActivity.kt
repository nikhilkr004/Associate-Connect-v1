package com.example.associateconnect.ui.wallet

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.DialogUtils
import com.example.associateconnect.R
import com.example.associateconnect.data.model.BankDetails
import com.example.associateconnect.data.model.TransactionDataClass
import com.example.associateconnect.data.model.WithdrawalRequest
import com.example.associateconnect.data.repository.AdvisorRepository
import com.example.associateconnect.data.repository.WithdrawalRepository
import com.example.associateconnect.databinding.ActivityWalletBinding
import com.example.associateconnect.databinding.BottomSheetWithdrawalBinding
import com.example.associateconnect.databinding.ItemTransactionBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

class WalletActivity : AppCompatActivity() {

    private val binding by lazy { ActivityWalletBinding.inflate(layoutInflater) }
    private val auth = FirebaseAuth.getInstance()
    private val advisorRepository = AdvisorRepository()
    private val withdrawalRepository = WithdrawalRepository()
    
    private var currentBalance = 0.0
    private var pendingWithdrawals = 0.0
    private var availableBalance = 0.0
    private var advisorData: com.example.associateconnect.data.model.AdvisorDataClass? = null

    private lateinit var transactionAdapter: TransactionAdapter
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        setupUI()
        loadWalletData()
    }

    private fun setupUI() {
        val toolbarBinding = com.example.associateconnect.databinding.LayoutToolbarBinding.bind(binding.toolbar.root)
        toolbarBinding.btnBack.setOnClickListener { finish() }
        
        // Initialize adapter
        transactionAdapter = TransactionAdapter(emptyList()) { transaction ->
             val intent = Intent(this@WalletActivity, TransactionDetailsActivity::class.java)
             intent.putExtra("transaction", transaction)
             startActivity(intent)
        }
        binding.rvTransactions.layoutManager = LinearLayoutManager(this)
        binding.rvTransactions.adapter = transactionAdapter
        
        // Withdraw button
        binding.btnWithdraw.setOnClickListener {
            showWithdrawalBottomSheet()
        }
    }

    private fun loadWalletData() {
        val userId = auth.currentUser?.uid ?: return
        
        DialogUtils.showLoadingDialog(this, "Loading wallet...")
        
        lifecycleScope.launch {
            // Load Advisor Data
            launch {
                try {
                    advisorRepository.getAdvisor(userId).collect { resource ->
                        // Only hide loading if we are not waiting for other things, or just let the flow update silently
                        // Ideally we coordinate, but for now we just let it run
                        resource.data?.let { advisor ->
                            advisorData = advisor
                            
                            // Update balance display
                            currentBalance = advisor.earningsInfo.pendingBalance
                            pendingWithdrawals = advisor.earningsInfo.pendingWithdrawals
                            availableBalance = currentBalance - pendingWithdrawals
                            
                            binding.tvTotalBalance.text = "₹ ${String.format("%.2f", availableBalance)}"
                            binding.tvPendingWithdrawals.text = "Pending: ₹ ${String.format("%.2f", pendingWithdrawals)}"
                        }
                    }
                } catch (e: Exception) {
                    Log.e("WalletActivity", "Error loading wallet: ${e.message}")
                }
            }

            // Load Transactions (Withdrawals)
            launch {
                Log.d("WalletActivity", "🔄 Starting to load transactions...")
                try {
                     // Check if adapter is initialized, if not, do it (just in case)
                     if (!::transactionAdapter.isInitialized) {
                         Log.e("WalletActivity", "⚠️ Adapter NOT initialized in loadWalletData")
                         transactionAdapter = com.example.associateconnect.ui.wallet.TransactionAdapter(emptyList()) { transaction ->
                             val intent = Intent(this@WalletActivity, TransactionDetailsActivity::class.java)
                             intent.putExtra("transaction", transaction)
                             startActivity(intent)
                         }
                         binding.rvTransactions.adapter = transactionAdapter
                     }

                     val result = withdrawalRepository.getAdvisorWithdrawals(userId)
                     if (result is com.example.associateconnect.utils.Resource.Success) {
                         val withdrawals = result.data ?: emptyList()
                         Log.d("WalletActivity", "✅ Loaded ${withdrawals.size} withdrawals")
                         
                         val transactions = withdrawals.map { request ->
                             TransactionDataClass(
                                 id = request.requestId,
                                 advisorId = request.advisorId,
                                 amount = request.requestedAmount,
                                 type = "DEBIT", // Withdrawal is a Debit
                                 category = "WITHDRAWAL",
                                 description = "Withdrawal Request",
                                 timestamp = request.requestedAt,
                                 status = request.status
                             )
                         }
                         
                         // Update adapter on Main Thread explicitly
                         runOnUiThread {
                             transactionAdapter.updateList(transactions)
                             if (transactions.isEmpty()) {
                                 // maybe show empty view
                                 Log.d("WalletActivity", "Showing empty list")
                             }
                         }
                         
                     } else {
                         Log.e("WalletActivity", "❌ Failed to load withdrawals: ${result.message}")
                     }
                } catch(e: Exception) {
                    Log.e("WalletActivity", "❌ Error loading transactions: ${e.message}", e)
                }
                
                // Hide dialog after trying to load transactions (and hopefully advisor data is first emit)
                DialogUtils.hideLoadingDialog()
            }
        }
    }

    private fun showWithdrawalBottomSheet() {
        val advisor = advisorData ?: run {
            Toast.makeText(this, "Please wait, loading data...", Toast.LENGTH_SHORT).show()
            return
        }
        
        // Check minimum balance
        if (availableBalance < WithdrawalRequest.MIN_WITHDRAWAL) {
            Toast.makeText(
                this,
                "Minimum withdrawal amount is ₹${WithdrawalRequest.MIN_WITHDRAWAL}",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        
        // Check if bank account exists
        if (advisor.bankAccounts.isEmpty()) {
            DialogUtils.showStatusDialog(
                this,
                false,
                "No Bank Account",
                "Please add a bank account first to withdraw earnings"
            ) {
                val intent = Intent(this, BankDetailsActivity::class.java)
                startActivity(intent)
            }
            return
        }

        val dialog = BottomSheetDialog(this)
        val sheetBinding = BottomSheetWithdrawalBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)

        var selectedBank: BankDetails? = null
        var withdrawalAmount = 0.0

        // Use the list of accounts
        val bankList = advisor.bankAccounts
        val bankAdapter = BankAccountSelectorAdapter(bankList) { bank ->
            selectedBank = bank
            updateSubmitButton(sheetBinding, withdrawalAmount, selectedBank)
        }
        
        sheetBinding.rvBankAccounts.layoutManager = LinearLayoutManager(this)
        sheetBinding.rvBankAccounts.adapter = bankAdapter
        
        // Auto-select first bank
        if (bankList.isNotEmpty()) {
            selectedBank = bankList[0]
        }

        sheetBinding.tvAvailableBalance.text = "Available: ₹ ${String.format("%.2f", availableBalance)}"

        // Amount input listener
        sheetBinding.etAmount.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val amountText = s.toString()
                withdrawalAmount = amountText.toDoubleOrNull() ?: 0.0
                
                // Calculate breakdown
                updateAmountBreakdown(sheetBinding, withdrawalAmount)
                updateSubmitButton(sheetBinding, withdrawalAmount, selectedBank)
            }
        })

        // Submit button
        sheetBinding.btnSubmit.setOnClickListener {
            if (validateWithdrawal(withdrawalAmount, selectedBank)) {
                dialog.dismiss()
                processWithdrawal(withdrawalAmount, selectedBank!!)
            }
        }

        dialog.show()
    }
    


    private fun updateAmountBreakdown(binding: BottomSheetWithdrawalBinding, amount: Double) {
        val platformFee = WithdrawalRequest.calculatePlatformFee(amount)
        val gst = WithdrawalRequest.calculateGST(amount)
        val tds = WithdrawalRequest.calculateTDS(amount)
        val totalDeductions = WithdrawalRequest.calculateTotalDeductions(platformFee, gst, tds)
        val netAmount = WithdrawalRequest.calculateNetAmount(amount, platformFee, gst, tds)

        binding.tvRequestedAmount.text = "₹ ${String.format("%.2f", amount)}"
        binding.tvNetAmount.text = "₹ ${String.format("%.2f", netAmount)}"

        // Platform Fee (Always show)
        if (platformFee > 0) {
            binding.layoutFee.visibility = View.VISIBLE
            binding.tvFee.text = "- ₹ ${String.format("%.2f", platformFee)}"
            
            // Update label for platform fee
            binding.tvFeeLabel.text = "Platform Fee (5%)"
        } else {
            binding.layoutFee.visibility = View.GONE
        }

        // GST (Always show if there's a tax)
        if (gst > 0) {
            // Create GST row if not exists (reuse TDS layout for GST)
            binding.layoutTds.visibility = View.VISIBLE
            binding.tvTds.text = "- ₹ ${String.format("%.2f", gst)}"
            
            // Update label for GST
            binding.tvGstLabel.text = "Tax (18%)"
        } else {
            binding.layoutTds.visibility = View.GONE
        }

        // Note: TDS is commented out for now as it's optional
        // If you want to show TDS, add another layout row
    }

    private fun updateSubmitButton(
        binding: BottomSheetWithdrawalBinding,
        amount: Double,
        bank: BankDetails?
    ) {
        val isValid = amount >= WithdrawalRequest.MIN_WITHDRAWAL &&
                     amount <= availableBalance &&
                      bank != null
        
        binding.btnSubmit.isEnabled = isValid
        binding.btnSubmit.alpha = if (isValid) 1.0f else 0.5f
    }

    private fun validateWithdrawal(amount: Double, bank: BankDetails?): Boolean {
        if (amount < WithdrawalRequest.MIN_WITHDRAWAL) {
            Toast.makeText(
                this,
                "Minimum withdrawal is ₹${WithdrawalRequest.MIN_WITHDRAWAL}",
                Toast.LENGTH_SHORT
            ).show()
            return false
        }

        if (amount > availableBalance) {
            Toast.makeText(
                this,
                "Insufficient balance. Available: ₹${String.format("%.2f", availableBalance)}",
                Toast.LENGTH_SHORT
            ).show()
            return false
        }

        if (bank == null) {
            Toast.makeText(this, "Please select a bank account", Toast.LENGTH_SHORT).show()
            return false
        }

        return true
    }

    private fun processWithdrawal(amount: Double, bank: BankDetails) {
        val advisor = advisorData ?: return

        DialogUtils.showLoadingDialog(this, "Processing withdrawal request...")

        lifecycleScope.launch {
            try {
                val platformFee = WithdrawalRequest.calculatePlatformFee(amount)
                val gst = WithdrawalRequest.calculateGST(amount)
                val tds = WithdrawalRequest.calculateTDS(amount)
                val totalDeductions = WithdrawalRequest.calculateTotalDeductions(platformFee, gst, tds)
                val netAmount = WithdrawalRequest.calculateNetAmount(amount, platformFee, gst, tds)

                val request = WithdrawalRequest(
                    advisorId = auth.currentUser?.uid ?: "",
                    advisorName = advisor.basicInfo.name,
                    advisorEmail = advisor.basicInfo.email,
                    advisorPhone = advisor.basicInfo.phoneNumber,
                    
                    requestedAmount = amount,
                    platformFee = platformFee,
                    gstOnFee = gst,
                    totalDeductions = totalDeductions,
                    tdsDeducted = tds,
                    netPayableAmount = netAmount,
                    
                    bankAccountNumber = bank.accountNumber,
                    bankAccountHolderName = bank.accountHolderName,
                    bankIfscCode = bank.ifscCode,
                    bankName = bank.bankName,
                    bankBranch = bank.branchName,
                    bankAccountType = bank.accountType,
                    bankPanNumber = bank.panNumber,
                    bankUpiId = bank.upiId,
                    
                    status = "PENDING",
                    appVersion = "1.0.0", // You can get this from BuildConfig
                    requestSource = "APP"
                )

                val result = withdrawalRepository.createWithdrawalRequest(request)

                DialogUtils.hideLoadingDialog()

                if (result is com.example.associateconnect.utils.Resource.Success) {
                    // Show detailed success message
                    val message = buildString {
                        append("Withdrawal request submitted successfully!\n\n")
                        append("Requested Amount: ₹${String.format("%.2f", amount)}\n")
                        append("Platform Fee (5%): - ₹${String.format("%.2f", platformFee)}\n")
                        append("Tax (18%): - ₹${String.format("%.2f", gst)}\n")
                        if (tds > 0) {
                            append("TDS (10%): - ₹${String.format("%.2f", tds)}\n")
                        }
                        append("─────────────────\n")
                        append("You'll Receive: ₹${String.format("%.2f", netAmount)}\n\n")
                        append("Processing time: 3-5 business days")
                    }
                    
                    DialogUtils.showStatusDialog(
                        this@WalletActivity,
                        true,
                        "Request Submitted!",
                        message
                    ) {
                        loadWalletData() // Refresh balance
                    }
                } else {
                    DialogUtils.showStatusDialog(
                        this@WalletActivity,
                        false,
                        "Request Failed",
                        result.message ?: "Failed to submit withdrawal request"
                    )
                }
            } catch (e: Exception) {
                DialogUtils.hideLoadingDialog()
                DialogUtils.showStatusDialog(
                    this@WalletActivity,
                    false,
                    "Error",
                    "An error occurred: ${e.message}"
                )
                Log.e("WalletActivity", "Withdrawal error: ${e.message}", e)
            }
        }
    }


}
