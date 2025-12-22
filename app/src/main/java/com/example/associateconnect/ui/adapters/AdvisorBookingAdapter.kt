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
import com.example.associateconnect.databinding.ScheduleBookingItemBinding

class AdvisorBookingAdapter(
    private var bookings: List<AdvisorBookingDataClass>,
    private val onItemClick: (AdvisorBookingDataClass) -> Unit,
    private val onCallClick: (AdvisorBookingDataClass) -> Unit,
    private val onAcceptClick: (AdvisorBookingDataClass) -> Unit,
    private val onRejectClick: (AdvisorBookingDataClass) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val VIEW_TYPE_INSTANT = 0
        private const val VIEW_TYPE_SCHEDULED = 1
    }

    private val handler = Handler(Looper.getMainLooper())
    private var isUpdating = false
    private val pendingPositions = mutableSetOf<Int>()

    private val updateRunnable = object : Runnable {
        override fun run() {
            if (pendingPositions.isNotEmpty()) {
                pendingPositions.forEach { position ->
                    if (position in 0 until itemCount) {
                        notifyItemChanged(position)
                    }
                }
                pendingPositions.removeIf { position ->
                    position >= itemCount || bookings.getOrNull(position)?.bookingStatus != "pending"
                }
            }
            handler.postDelayed(this, 1000)
        }
    }

    init {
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
            // Only track Instant bookings that are pending for timer updates
            if (booking.bookingCategory != "Scheduled" && booking.bookingStatus == "pending" && booking.isActive()) {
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
    
    // View Type Logic
    override fun getItemViewType(position: Int): Int {
        val booking = bookings[position]
        return if (booking.bookingCategory.equals("Scheduled", ignoreCase = true)) {
            VIEW_TYPE_SCHEDULED
        } else {
            VIEW_TYPE_INSTANT
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_SCHEDULED) {
            val binding = ScheduleBookingItemBinding.inflate(inflater, parent, false)
            ScheduledBookingViewHolder(binding)
        } else {
            val binding = ItemAdvisorBookingBinding.inflate(inflater, parent, false)
            InstantBookingViewHolder(binding)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val booking = bookings[position]
        if (holder is InstantBookingViewHolder) {
            holder.bind(booking)
        } else if (holder is ScheduledBookingViewHolder) {
            holder.bind(booking)
        }
    }
    
    override fun getItemCount(): Int = bookings.size
    
    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        stopTimer()
    }
    
    fun cleanup() {
        stopTimer()
        handler.removeCallbacksAndMessages(null)
    }

    // ViewHolder for INSTANT Bookings (Existing Logic)
    inner class InstantBookingViewHolder(private val binding: ItemAdvisorBookingBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(booking: AdvisorBookingDataClass) {
            binding.apply {
                tvStudentName.text = booking.studentName
                tvBookingTime.text = booking.getFormattedBookingTime()
                tvBookingDate.text = booking.getFormattedDate()
                tvPurpose.text = booking.purpose
                
                tvBookingType.text = "Instant Booking"
                
                if (booking.studentProfileImage.isNotEmpty()) {
                    Glide.with(root.context).load(booking.studentProfileImage).placeholder(R.drawable.user).into(ivUserProfile)
                } else {
                    ivUserProfile.setImageResource(R.drawable.user)
                }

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
                        
                        val remainingTime = booking.getRemainingTimeFormatted()
                        tvRemainingTime.text = "Respond in: $remainingTime"
                        tvRemainingTime.visibility = View.VISIBLE

                        val deadline = booking.advisorResponseDeadline?.toDate()?.time ?: 0L
                        val remainingMinutes = (deadline - System.currentTimeMillis()) / (60 * 1000)
                        val textColor = when {
                            remainingMinutes <= 1 -> R.color.red
                            remainingMinutes <= 3 -> R.color.orange
                            else -> R.color.green
                        }
                        tvRemainingTime.setTextColor(ContextCompat.getColor(root.context, textColor))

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
                     tvRemainingTime.text = booking.getStatusDisplayText()
                     tvRemainingTime.setTextColor(ContextCompat.getColor(root.context, booking.getStatusColor()))
                     tvRemainingTime.visibility = View.VISIBLE
                }

                btnAccept.setOnClickListener { onAcceptClick(booking) }
                btnReject.setOnClickListener { onRejectClick(booking) }
                root.setOnClickListener { onItemClick(booking) }
            }
        }
    }

    // ViewHolder for SCHEDULED Bookings (New Logic)
    inner class ScheduledBookingViewHolder(private val binding: ScheduleBookingItemBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(booking: AdvisorBookingDataClass) {
            binding.apply {
                tvStudentName.text = booking.studentName
                tvBookingTime.text = booking.getFormattedBookingTime()
                tvBookingDate.text = booking.getFormattedDate()
                tvPurpose.text = booking.purpose
                tvBookingType.text = "Scheduled Booking"
                
                // Set Purpose Label to something relevant or keep default
                if (booking.purpose.isNotEmpty()) {
                    tvPurpose.text = booking.purpose
                } else {
                    tvPurpose.text = "General Consultation"
                }

                if (booking.studentProfileImage.isNotEmpty()) {
                    Glide.with(root.context).load(booking.studentProfileImage).placeholder(R.drawable.user).into(ivUserProfile)
                } else {
                    ivUserProfile.setImageResource(R.drawable.user)
                }

                // Status
                bookingStatus.text = booking.getStatusDisplayText()
                bookingStatus.setTextColor(ContextCompat.getColor(root.context, booking.getStatusColor()))
                
                root.setOnClickListener { onItemClick(booking) }
            }
        }
    }
}