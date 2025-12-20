package com.example.associateconnect.ui.adapters

import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.associateconnect.data.model.AdvisorBookingDataClass
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ItemAdvisorBookingBinding

class AdvisorBookingAdapter(
    private var bookings: List<AdvisorBookingDataClass>,
    private val onItemClick: (AdvisorBookingDataClass) -> Unit,
    private val onCallClick: (AdvisorBookingDataClass) -> Unit,
    private val onAcceptClick: (AdvisorBookingDataClass) -> Unit,
    private val onRejectClick: (AdvisorBookingDataClass) -> Unit
) : RecyclerView.Adapter<AdvisorBookingAdapter.AdvisorBookingViewHolder>() {

    private val handler = Handler(Looper.getMainLooper())
    private var isUpdating = false
    private val pendingPositions = mutableSetOf<Int>()

    // Timer for updating remaining time every second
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
                tvBookingTime.text = booking.getFormattedBookingTime()
                tvBookingDate.text = booking.getBookingDate()
                tvPurpose.text = booking.purpose
                tvBookingType.text = booking.bookingType 
                
                // Load Profile Image
                if (booking.studentProfileImage.isNotEmpty()) {
                    Glide.with(root.context)
                        .load(booking.studentProfileImage)
                        .placeholder(R.drawable.user)
                        .error(R.drawable.user)
                        .into(ivUserProfile)
                } else {
                    ivUserProfile.setImageResource(R.drawable.user)
                } 

                // Status Logic
                if (booking.bookingStatus == "pending") {
                    if (booking.isResponseExpired()) {
                        layoutDateTime.visibility = View.VISIBLE
                        btnAccept.visibility = View.GONE
                        btnReject.visibility = View.GONE

                        
                        tvRemainingTime.text = "Expired ❌"
                        tvRemainingTime.setTextColor(ContextCompat.getColor(root.context, R.color.red))
                        tvRemainingTime.visibility = View.VISIBLE
                    } else {
                        btnAccept.visibility = View.VISIBLE
                        btnReject.visibility = View.VISIBLE
                        
                        // Update remaining time dynamically
                        val remainingTime = booking.getRemainingTimeFormatted()
                        tvRemainingTime.text = "Respond in: $remainingTime"
                        tvRemainingTime.visibility = View.VISIBLE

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
                } else if (booking.bookingStatus == "accepted" || booking.bookingStatus == "confirmed") {
                     btnAccept.visibility = View.GONE
                     btnReject.visibility = View.GONE
                     tvRemainingTime.visibility = View.GONE
                } else {
                     btnAccept.visibility = View.GONE
                     btnReject.visibility = View.GONE
                     
                     // Show status text for other states (Rejected, Cancelled, Completed, Expired)
                     tvRemainingTime.text = booking.getStatusDisplayText()
                     tvRemainingTime.setTextColor(ContextCompat.getColor(root.context, booking.getStatusColor()))
                     tvRemainingTime.visibility = View.VISIBLE
                }

                // Clicks
                btnAccept.setOnClickListener { onAcceptClick(booking) }
                btnReject.setOnClickListener { onRejectClick(booking) }
//                binding.btnCallStudent.setOnClickListener { onCallClick(booking) }
                root.setOnClickListener { onItemClick(booking) }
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

    // Clean up resources
    fun cleanup() {
        stopTimer()
        handler.removeCallbacksAndMessages(null)
    }
}