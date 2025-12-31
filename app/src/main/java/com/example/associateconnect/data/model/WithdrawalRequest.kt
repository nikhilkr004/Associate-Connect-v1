package com.example.associateconnect.data.model

import android.os.Parcelable
import com.google.firebase.Timestamp
import kotlinx.parcelize.Parcelize
import java.util.UUID

@Parcelize
data class WithdrawalRequest(
    val requestId: String = UUID.randomUUID().toString(),
    val advisorId: String = "",
    val advisorName: String = "",
    val advisorEmail: String = "",
    val advisorPhone: String = "",
    
    // Amount Breakdown (All amounts in INR)
    val requestedAmount: Double = 0.0,          // Original amount advisor wants to withdraw
    val platformFee: Double = 0.0,              // 5% of requested amount
    val gstOnFee: Double = 0.0,                 // 18% GST on platform fee
    val totalDeductions: Double = 0.0,          // platformFee + gstOnFee + tdsDeducted
    val tdsDeducted: Double = 0.0,              // 10% TDS if amount > ₹10,000 (optional)
    val netPayableAmount: Double = 0.0,         // requestedAmount - totalDeductions (what advisor gets)
    
    // Bank Details (snapshot at request time - immutable)
    val bankAccountNumber: String = "",
    val bankAccountHolderName: String = "",
    val bankIfscCode: String = "",
    val bankName: String = "",
    val bankBranch: String = "",
    val bankAccountType: String = "",           // Savings, Current, Salary
    val bankPanNumber: String = "",             // For TDS/verification
    val bankUpiId: String = "",                 // Optional UPI ID
    
    // Status & Tracking
    val status: String = "PENDING",             // PENDING, APPROVED, PROCESSING, COMPLETED, FAILED, CANCELLED, REJECTED
    val requestedAt: Timestamp = Timestamp.now(),
    val approvedAt: Timestamp? = null,          // When admin approved
    val processedAt: Timestamp? = null,         // When payment initiated
    val completedAt: Timestamp? = null,         // When payment confirmed
    val rejectedAt: Timestamp? = null,          // If rejected
    
    // Payment Details (filled when payment is made)
    val paymentReferenceNumber: String = "",    // Internal reference
    val transactionId: String = "",             // Bank transaction ID
    val utrNumber: String = "",                 // Unique Transaction Reference (UTR)
    val paymentMode: String = "UPI",           // NEFT, RTGS, IMPS, UPI
    val paymentDate: Timestamp? = null,         // Actual payment date
    val paymentProof: String = "",              // URL to payment screenshot/receipt
    
    // Failure/Rejection Details
    val failureReason: String = "",             // If status = FAILED
    val rejectionReason: String = "",           // If status = REJECTED
    val retryCount: Int = 0,                    // Number of payment retry attempts
    
    // Admin/System Management
    val approvedBy: String = "",                // Admin user ID who approved
    val processedBy: String = "",               // Admin user ID who processed payment
    val adminNotes: String = "",                // Internal notes
    val advisorNotes: String = "",              // Notes from advisor (if any)
    
    // Compliance & Audit
    val taxYear: String = "",                   // Financial year (e.g., "2024-25")
    val invoiceNumber: String = "",             // Invoice/receipt number for platform fee
    val gstInvoiceUrl: String = "",             // GST invoice URL
    
    // Metadata & Analytics
    val deviceInfo: String = "",                // Device from which requested
    val ipAddress: String = "",                 // For security audit
    val appVersion: String = "",                // App version at request time
    val requestSource: String = "APP",          // APP, WEB, API
    
    // Future-proof fields
    val additionalCharges: Double = 0.0,        // Any future additional charges
    val discount: Double = 0.0,                 // Promotional discounts (if any)
    val priority: String = "NORMAL",            // NORMAL, HIGH, URGENT
    val estimatedProcessingDays: Int = 5,       // Expected days to process
    val actualProcessingDays: Int = 0,          // Actual days taken
    val isAutoProcessed: Boolean = false,       // If processed automatically
    val remarks: String = ""                    // Any additional remarks
) : Parcelable {
    
    /**
     * Fee and GST Calculation
     */
    companion object {
        // Fee Structure
        const val PLATFORM_FEE_PERCENTAGE = 0.05    // 5%
        const val GST_PERCENTAGE = 0.18             // 18%
        const val TDS_THRESHOLD = 10000.0           // ₹10,000
        const val TDS_RATE = 0.10                   // 10%
        const val MIN_WITHDRAWAL = 100.0            // ₹100
        
        /**
         * Calculate platform fee (5% of requested amount)
         */
        fun calculatePlatformFee(amount: Double): Double {
            return amount * PLATFORM_FEE_PERCENTAGE
        }
        
        /**
         * Calculate GST on platform fee (18% of platform fee)
         */
        fun calculateGST(platformFee: Double): Double {
            return platformFee * GST_PERCENTAGE
        }
        
        /**
         * Calculate TDS (10% if amount > ₹10,000)
         * Note: TDS is optional and depends on tax compliance
         */
        fun calculateTDS(amount: Double): Double {
            return if (amount > TDS_THRESHOLD) {
                amount * TDS_RATE
            } else {
                0.0
            }
        }
        
        /**
         * Calculate total deductions (Fee + GST + TDS)
         */
        fun calculateTotalDeductions(
            platformFee: Double,
            gst: Double,
            tds: Double = 0.0
        ): Double {
            return platformFee + gst + tds
        }
        
        /**
         * Calculate net payable amount (what advisor receives)
         */
        fun calculateNetAmount(
            requestedAmount: Double,
            platformFee: Double,
            gst: Double,
            tds: Double = 0.0
        ): Double {
            return requestedAmount - platformFee - gst - tds
        }
        
        /**
         * Create a complete breakdown
         */
        fun createBreakdown(requestedAmount: Double): Map<String, Double> {
            val platformFee = calculatePlatformFee(requestedAmount)
            val gst = calculateGST(platformFee)
            val tds = calculateTDS(requestedAmount)
            val totalDeductions = calculateTotalDeductions(platformFee, gst, tds)
            val netAmount = calculateNetAmount(requestedAmount, platformFee, gst, tds)
            
            return mapOf(
                "requestedAmount" to requestedAmount,
                "platformFee" to platformFee,
                "gst" to gst,
                "tds" to tds,
                "totalDeductions" to totalDeductions,
                "netAmount" to netAmount
            )
        }
    }
    
    /**
     * Check if this request can be cancelled (only PENDING requests)
     */
    fun isCancellable(): Boolean = status == "PENDING"
    
    /**
     * Check if this request can be edited
     */
    fun isEditable(): Boolean = status == "PENDING"
    
    /**
     * Get status color for UI
     */
    fun getStatusColor(): String {
        return when (status) {
            "PENDING" -> "#FFA500"      // Orange
            "APPROVED" -> "#2196F3"     // Blue
            "PROCESSING" -> "#9C27B0"   // Purple
            "COMPLETED" -> "#4CAF50"    // Green
            "FAILED" -> "#F44336"       // Red
            "CANCELLED" -> "#9E9E9E"    // Gray
            "REJECTED" -> "#D32F2F"     // Dark Red
            else -> "#000000"
        }
    }
    
    /**
     * Get formatted status text
     */
    fun getStatusText(): String {
        return when (status) {
            "PENDING" -> "Pending Approval"
            "APPROVED" -> "Approved - Awaiting Payment"
            "PROCESSING" -> "Payment in Progress"
            "COMPLETED" -> "Completed"
            "FAILED" -> "Payment Failed"
            "CANCELLED" -> "Cancelled"
            "REJECTED" -> "Rejected"
            else -> status
        }
    }
    
    /**
     * Get processing time in days
     */
    fun getProcessingTime(): Int {
        return if (completedAt != null && requestedAt != null) {
            val diffMs = completedAt.toDate().time - requestedAt.toDate().time
            (diffMs / (1000 * 60 * 60 * 24)).toInt()
        } else {
            0
        }
    }
}
