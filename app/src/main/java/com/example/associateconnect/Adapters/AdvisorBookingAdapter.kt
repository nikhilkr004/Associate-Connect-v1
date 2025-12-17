package com.example.associateconnect.Adapters

import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.DataClass.AdvisorBookingDataClass
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ItemAdvisorBookingBinding

class AdvisorBookingAdapter(
    private var bookings: List<AdvisorBookingDataClass>,
    private val onItemClick: (AdvisorBookingDataClass) -> Unit,

    private val onCallClick: (AdvisorBookingDataClass) -> Unit
) : RecyclerView.Adapter<AdvisorBookingAdapter.AdvisorBookingViewHolder>() {

    private val handler = Handler(Looper.getMainLooper())
    private var isUpdating = false
    private val pendingPositions = mutableSetOf<Int>()

    // 🔥 Timer for updating remaining time every second
    private val updateRunnable = object : Runnable {
        override fun run() {
            if (pendingPositions.isNotEmpty()) {
                pendingPositions.forEach { position ->
                    if (position in 0 until itemCount) {
                        notifyItemChanged(position)
                    }
                }

                // Clean up expired positions
                pendingPositions.removeIf { position ->
                    position >= itemCount || bookings.getOrNull(position)?.bookingStatus != "pending"
                }
            }
            handler.postDelayed(this, 1000) // Update every second
        }
    }

    init {
        // Start timer when adapter is created
        startTimer()
    }

    fun updateBookings(newBookings: List<AdvisorBookingDataClass>) {
        this.bookings = newBookings
        updatePendingPositions()
        notifyDataSetChanged()
    }

    private fun updatePendingPositions() {
        pendingPositions.clear()
        bookings.forEachIndexed { index, booking ->
            if (booking.bookingStatus == "pending" && booking.isActive()) {
                pendingPositions.add(index)
            }
        }
    }

    private fun startTimer() {
        if (!isUpdating && pendingPositions.isNotEmpty()) {
            isUpdating = true
            handler.post(updateRunnable)
        }
    }

    private fun stopTimer() {
        if (isUpdating) {
            isUpdating = false
            handler.removeCallbacks(updateRunnable)
        }
    }

    override fun onViewAttachedToWindow(holder: AdvisorBookingViewHolder) {
        super.onViewAttachedToWindow(holder)
        startTimer()
    }

    override fun onViewDetachedFromWindow(holder: AdvisorBookingViewHolder) {
        super.onViewDetachedFromWindow(holder)
        // Don't stop timer immediately, wait for all views to detach
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        stopTimer()
    }

    inner class AdvisorBookingViewHolder(private val binding: ItemAdvisorBookingBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(booking: AdvisorBookingDataClass) {
            binding.apply {
                // Student Info
                tvStudentName.text = booking.studentName
                tvBookingTime.text = "Booked at ${booking.getFormattedBookingTime()}"
                tvBookingDate.text = booking.getBookingDate()

                // Booking Details
                tvPurpose.text = booking.purpose
                tvLanguage.text = "Language: ${booking.preferredLanguage}"
                tvUrgency.text = booking.urgencyLevel

                // Video call button
                binding.btnCallStudent.setOnClickListener {
                    onCallClick(booking)
                }

                // Item click for details
                binding.root.setOnClickListener {
                    onItemClick(booking)
                }



                // Status
                tvStatus.text = booking.getStatusDisplayText()
                tvStatus.setTextColor(ContextCompat.getColor(root.context, booking.getStatusColor()))

                // 🔥 DYNAMIC REMAINING TIME UPDATE
                if (booking.bookingStatus == "pending") {
                    if (booking.isResponseExpired()) {
                        // If expired, show expired message and hide call button
                        tvRemainingTime.text = "Expired ❌"
                        tvRemainingTime.setTextColor(ContextCompat.getColor(root.context, R.color.red))
                        tvRemainingTime.visibility = android.view.View.VISIBLE
                        btnCallStudent.visibility = android.view.View.GONE

                        // Update status visually
                        tvStatus.text = "Expired"
                        tvStatus.setTextColor(ContextCompat.getColor(root.context, R.color.red))
                    } else {
                        // Update remaining time dynamically
                        val remainingTime = booking.getRemainingTimeFormatted()
                        tvRemainingTime.text = "Respond in: $remainingTime"
                        tvRemainingTime.visibility = android.view.View.VISIBLE
                        btnCallStudent.visibility = android.view.View.VISIBLE

                        // Change color based on remaining time
                        val deadline = booking.advisorResponseDeadline?.toDate()?.time ?: 0L
                        val remainingMinutes = (deadline - System.currentTimeMillis()) / (60 * 1000)
                        val textColor = when {
                            remainingMinutes <= 1 -> R.color.red // Less than 1 minute - Red
                            remainingMinutes <= 3 -> R.color.orange // Less than 3 minutes - Orange
                            else -> R.color.green // More than 3 minutes - Green
                        }
                        tvRemainingTime.setTextColor(ContextCompat.getColor(root.context, textColor))

                        // Add to pending positions for updates
                        val position = adapterPosition
                        if (position != RecyclerView.NO_POSITION) {
                            pendingPositions.add(position)
                        }
                    }
                } else {
                    tvRemainingTime.visibility = android.view.View.GONE
                    btnCallStudent.visibility = android.view.View.GONE
                }


                binding.btnCallStudent.setOnClickListener {

                }



                // Notes
                if (booking.additionalNotes.isNotEmpty()) {
                    tvNotes.text = "Notes: ${booking.additionalNotes}"
                    tvNotes.visibility = android.view.View.VISIBLE
                } else {
                    tvNotes.visibility = android.view.View.GONE
                }

                // Set urgency icon
                ivUrgency.setImageResource(booking.getUrgencyIcon())

                // 🔥 Update urgency text color
                tvUrgency.setTextColor(ContextCompat.getColor(root.context, booking.getUrgencyColor()))

                // Click Listeners
                root.setOnClickListener { onItemClick(booking) }
                btnCallStudent.setOnClickListener {
                    if (booking.canInitiateCall()) {
                        onCallClick(booking)
                    } else {
                        // Show message if call cannot be initiated
                        android.widget.Toast.makeText(
                            root.context,
                            "Cannot call - booking expired",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AdvisorBookingViewHolder {
        val binding = ItemAdvisorBookingBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return AdvisorBookingViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AdvisorBookingViewHolder, position: Int) {
        holder.bind(bookings[position])
    }

    override fun getItemCount(): Int = bookings.size

    // 🔥 Clean up resources
    fun cleanup() {
        stopTimer()
        handler.removeCallbacksAndMessages(null)
    }
}