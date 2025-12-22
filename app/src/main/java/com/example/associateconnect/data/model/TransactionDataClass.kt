package com.example.associateconnect.data.model

import android.os.Parcelable
import com.google.firebase.Timestamp
import kotlinx.parcelize.Parcelize

@Parcelize
data class TransactionDataClass(
    val id: String = "",
    val advisorId: String = "",
    val amount: Double = 0.0,
    val type: String = "CREDIT", // CREDIT (Earning) or DEBIT (Withdrawal)
    val category: String = "BOOKING", // BOOKING, REFUND, PAYOUT
    val description: String = "", // e.g., "Video Call with John Doe"
    val referenceId: String = "", // Booking ID or Payout ID
    val timestamp: Timestamp = Timestamp.now(),
    val status: String = "COMPLETED" // COMPLETED, PENDING, FAILED
) : Parcelable
