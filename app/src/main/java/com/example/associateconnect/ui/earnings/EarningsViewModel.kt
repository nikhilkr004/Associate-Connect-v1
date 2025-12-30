package com.example.associateconnect.ui.earnings

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.associateconnect.data.model.TransactionDataClass
import com.example.associateconnect.data.repository.AdvisorRepository
import com.example.associateconnect.data.repository.BookingRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class EarningsViewModel : ViewModel() {

    private val bookingRepository = BookingRepository()
    private val advisorRepository = AdvisorRepository()
    private val auth = FirebaseAuth.getInstance()

    private val _transactions = MutableLiveData<List<TransactionDataClass>>()
    val transactions: LiveData<List<TransactionDataClass>> = _transactions

    private val _totalEarnings = MutableLiveData<Double>()
    val totalEarnings: MutableLiveData<Double> = _totalEarnings

    init {
        fetchData()
    }

    fun fetchData() {
        val advisorId = auth.currentUser?.uid ?: return

        // Fetch Transactions
        viewModelScope.launch {
            try {
                bookingRepository.getTransactionsFlow(advisorId).collectLatest { txList ->
                    _transactions.value = txList
                }
            } catch (e: Exception) {
                // handle error
            }
        }

        // Fetch Wallet Balance (Total Earnings since balance logic might differ)
        // Actually, let's sum up transactions for "Lifetime"? 
        // Or get from Advisor Profile. Advisor Profile has `totalEarnings`.
        viewModelScope.launch {
             // We can observe Advisor flow if needed, but for now let's calculate from transactions or implementation plan
             // Assuming AdvisorRepository has a stream
             advisorRepository.getAdvisor(advisorId).collectLatest { resource ->
                 if (resource is com.example.associateconnect.utils.Resource.Success) {
                      _totalEarnings.value = resource.data?.earningsInfo?.totalLifetimeEarnings ?: 0.0
                 }
             }
        }
    }
}
