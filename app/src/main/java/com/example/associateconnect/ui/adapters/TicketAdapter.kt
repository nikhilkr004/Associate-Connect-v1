package com.example.associateconnect.ui.adapters

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.data.model.SupportTicket
import com.example.associateconnect.databinding.ItemTicketBinding
import java.text.SimpleDateFormat
import java.util.Locale

class TicketAdapter(
    private var tickets: List<SupportTicket>,
    private val onItemClick: (SupportTicket) -> Unit
) : RecyclerView.Adapter<TicketAdapter.ViewHolder>() {

    inner class ViewHolder(private val binding: ItemTicketBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(ticket: SupportTicket) {
            binding.tvSubject.text = ticket.subject
            binding.tvCategory.text = ticket.category
            binding.tvTicketId.text = "ID: ${ticket.ticketId}"
            binding.tvStatus.text = ticket.status.uppercase()
            
            // Format Status Color
            val statusColor = when(ticket.status.lowercase()) {
                "open" -> Color.parseColor("#8B4513") // SaddleBrown
                "closed" -> Color.parseColor("#4CAF50") // Green
                "resolved" -> Color.parseColor("#4CAF50") // Green
                "in_progress" -> Color.parseColor("#FF9800") // Orange
                else -> Color.GRAY
            }
            binding.tvStatus.setTextColor(statusColor)

            // Format Date
            ticket.createdAt?.let { timestamp ->
                val sdf = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
                binding.tvDate.text = sdf.format(timestamp.toDate())
            } ?: run {
                binding.tvDate.text = "Recent"
            }

            binding.root.setOnClickListener { onItemClick(ticket) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemTicketBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(tickets[position])
    }

    override fun getItemCount() = tickets.size

    fun updateList(newList: List<SupportTicket>) {
        tickets = newList
        notifyDataSetChanged()
    }
}
