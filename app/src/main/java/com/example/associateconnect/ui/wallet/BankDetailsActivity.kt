package com.example.associateconnect.ui.wallet

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.associateconnect.DialogUtils
import com.example.associateconnect.data.model.BankDetails
import com.example.associateconnect.databinding.ActivityBankDetailsBinding
import com.example.associateconnect.data.repository.AdvisorRepository
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

class BankDetailsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBankDetailsBinding
    private val auth = FirebaseAuth.getInstance()
    private val repository = AdvisorRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBankDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
        loadExistingDetails()
    }

    private fun setupListeners() {
        // Toolbar binding
        val toolbarBinding = com.example.associateconnect.databinding.LayoutToolbarBinding.bind(binding.toolbar.root)
        toolbarBinding.btnBack.setOnClickListener {
            finish()
        }

        // Auto-fill bank name from IFSC
        binding.etIfscCode.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val ifsc = s.toString().uppercase()
                if (ifsc.length == 11) {
                    binding.etBankName.setText(getBankNameFromIFSC(ifsc))
                }
            }
        })

        binding.btnSave.setOnClickListener {
            if (validateInput()) {
                saveBankDetails()
            }
        }
    }

    private fun loadExistingDetails() {
        val userId = auth.currentUser?.uid ?: return
        
        lifecycleScope.launch {
            try {
                repository.getAdvisor(userId).collect { resource ->
                    // Load the first account if any exist (Simplification for now) or intended to add new?
                    // "Advisor can have multiple account" -> Likely wants to Add.
                    // But if we load one, we are editing.
                    // Let's assume this activity is for ADDING if not passed an ID.
                    // But since the UI is simple, let's just NOT load if we want to add multiple?
                    // Or cycle them?
                    // User request: "changes to array and load all... in withdrawal dialog".
                    // The request didn't specify building a "Manage Accounts" screen.
                    // So for now, I will keep loading the FIRST one if exists, to allow editing the primary. 
                    // AND if they change the account number, it adds a new one? No, that's confusing.
                    // Better: Just don't load anything if you want to support adding? 
                    // No, existing users need to see their info.
                    // I will load the LAST added (most recent) or just the first.
                    // Let's load the first one for backward compatibility.
                    
                    val accounts = resource.data?.bankAccounts ?: emptyList()
                    if (accounts.isNotEmpty()) {
                        val bank = accounts[0] // Load primary
                         if (bank.accountHolderName.isNotEmpty()) {
                            binding.etAccountHolderName.setText(bank.accountHolderName)
                            binding.etAccountNumber.setText(bank.accountNumber)
                            binding.etConfirmAccountNumber.setText(bank.accountNumber)
                            binding.etIfscCode.setText(bank.ifscCode)
                            binding.etBankName.setText(bank.bankName)
                            binding.etBranchName.setText(bank.branchName)
                            binding.etPanNumber.setText(bank.panNumber)
                            binding.etUpiId.setText(bank.upiId)
                            binding.etLinkedMobile.setText(bank.linkedMobile)

                            when (bank.accountType) {
                                "Savings" -> binding.rbSavings.isChecked = true
                                "Current" -> binding.rbCurrent.isChecked = true
                                "Salary" -> binding.rbSalary.isChecked = true
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("BankDetailsActivity", "Error loading: ${e.message}")
            }
        }
    }
    
    private fun validateInput(): Boolean {
        val accountName = binding.etAccountHolderName.text.toString().trim()
        val accountNumber = binding.etAccountNumber.text.toString().trim()
        val confirmAccount = binding.etConfirmAccountNumber.text.toString().trim()
        val ifsc = binding.etIfscCode.text.toString().trim().uppercase()
        val pan = binding.etPanNumber.text.toString().trim().uppercase()

        // Account Holder Name
        if (accountName.length < 3) {
            binding.etAccountHolderName.error = "Enter valid name (min 3 characters)"
            binding.etAccountHolderName.requestFocus()
            return false
        }

        // Account Number
        if (accountNumber.length < 9 || accountNumber.length > 18) {
            binding.etAccountNumber.error = "Enter valid account number (9-18 digits)"
            binding.etAccountNumber.requestFocus()
            return false
        }

        // Confirm Account Number
        if (accountNumber != confirmAccount) {
            binding.etConfirmAccountNumber.error = "Account numbers don't match"
            binding.etConfirmAccountNumber.requestFocus()
            return false
        }

        // IFSC Code
        val ifscPattern = "^[A-Z]{4}0[A-Z0-9]{6}$".toRegex()
        if (!ifsc.matches(ifscPattern)) {
            binding.etIfscCode.error = "Invalid IFSC code format"
            binding.etIfscCode.requestFocus()
            return false
        }

        // PAN Number
        val panPattern = "^[A-Z]{5}[0-9]{4}[A-Z]{1}$".toRegex()
        if (!pan.matches(panPattern)) {
            binding.etPanNumber.error = "Invalid PAN format (e.g., ABCDE1234F)"
            binding.etPanNumber.requestFocus()
            return false
        }

        // Terms Checkbox
        if (!binding.cbTerms.isChecked) {
            Toast.makeText(this, "Please confirm the details are correct", Toast.LENGTH_SHORT).show()
            return false
        }

        return true
    }

    private fun saveBankDetails() {
        val userId = auth.currentUser?.uid ?: return

        DialogUtils.showLoadingDialog(this, "Saving bank details...")

        lifecycleScope.launch {
            try {
                val accountType = when {
                    binding.rbSavings.isChecked -> "Savings"
                    binding.rbCurrent.isChecked -> "Current"
                    binding.rbSalary.isChecked -> "Salary"
                    else -> "Savings"
                }

                val newBankDetails = BankDetails(
                    accountHolderName = binding.etAccountHolderName.text.toString().trim(),
                    accountNumber = binding.etAccountNumber.text.toString().trim(),
                    ifscCode = binding.etIfscCode.text.toString().trim().uppercase(),
                    bankName = binding.etBankName.text.toString().trim(),
                    branchName = binding.etBranchName.text.toString().trim(),
                    accountType = accountType,
                    panNumber = binding.etPanNumber.text.toString().trim().uppercase(),
                    upiId = binding.etUpiId.text.toString().trim(),
                    linkedMobile = "+91${binding.etLinkedMobile.text.toString().trim()}",
                    isVerified = false,
                    addedAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )

                // Get current advisor data and update
                repository.getAdvisor(userId).take(1).collect { resource ->
                    resource.data?.let { advisor ->
                        // Add to list or Update existing
                        val currentList = advisor.bankAccounts.toMutableList()
                        
                        // Check if account with same number exists
                        val index = currentList.indexOfFirst { it.accountNumber == newBankDetails.accountNumber }
                        
                        if (index != -1) {
                            // Update existing
                            currentList[index] = newBankDetails
                        } else {
                            // Add new
                            currentList.add(newBankDetails)
                        }
                        
                        val updatedAdvisor = advisor.copy(bankAccounts = currentList)
                        repository.updateAdvisor(userId, updatedAdvisor)
                        
                        DialogUtils.hideLoadingDialog()
                        DialogUtils.showStatusDialog(
                            this@BankDetailsActivity,
                            true,
                            "Success!",
                            "Bank details saved successfully"
                        ) {
                            finish()
                        }
                    }
                }
            } catch (e: Exception) {

                DialogUtils.hideLoadingDialog()
                DialogUtils.showStatusDialog(
                    this@BankDetailsActivity,
                    false,
                    "Error",
                    "Failed to save: ${e.message}"
                )
                Log.e("BankDetailsActivity", "Save failed: ${e.message}", e)
            }
        }
    }

    private fun getBankNameFromIFSC(ifsc: String): String {
        // Simple bank code mapping (first 4 characters)
        val bankCode = ifsc.substring(0, 4)
        return when (bankCode) {
            "SBIN" -> "State Bank of India"
            "HDFC" -> "HDFC Bank"
            "ICIC" -> "ICICI Bank"
            "UTIB" -> "Axis Bank"
            "KKBK" -> "Kotak Mahindra Bank"
            "PUNB" -> "Punjab National Bank"
            "BARB" -> "Bank of Baroda"
            "CNRB" -> "Canara Bank"
            "UBIN" -> "Union Bank of India"
            "IOB" -> "Indian Overseas Bank"
            "IDIB" -> "Indian Bank"
            "BKID" -> "Bank of India"
            "MAHB" -> "Bank of Maharashtra"
            "UCBA" -> "UCO Bank"
            "CBIN" -> "Central Bank of India"
            "YESB" -> "Yes Bank"
            "INDB" -> "IndusInd Bank"
            "FDRL" -> "Federal Bank"
            "IDFB" -> "IDFC First Bank"
            "RATN" -> "RBL Bank"
            else -> "Unknown Bank"
        }
    }
}
