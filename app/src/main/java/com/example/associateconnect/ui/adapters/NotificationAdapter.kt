package com.example.associateconnect.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.R
import com.example.associateconnect.data.model.NotificationItem
import android.text.format.DateUtils

class NotificationAdapter(
    private var notifications: List<NotificationItem>,
    private val onItemClick: (NotificationItem) -> Unit
) : RecyclerView.Adapter<NotificationAdapter.ViewHolder>() {

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val title: TextView = itemView.findViewById(R.id.tvNotificationTitle)
        val time: TextView = itemView.findViewById(R.id.tvNotificationTime)
        // Icons binding if needed
        
        fun bind(item: NotificationItem) {
            title.text = item.message.ifEmpty { item.title }
            
            // Format time relative (e.g., "32s ago")
            val relativeTime = DateUtils.getRelativeTimeSpanString(
                item.timestamp,
                System.currentTimeMillis(),
                DateUtils.SECOND_IN_MILLIS
            )
            time.text = relativeTime
            
            itemView.setOnClickListener { onItemClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_notification_row, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(notifications[position])
    }

    override fun getItemCount() = notifications.size
    
    
    fun updateList(newList: List<NotificationItem>) {
        android.util.Log.d("NotificationAdapter", "📝 Updating adapter with ${newList.size} notifications")
        notifications = newList
        notifyDataSetChanged()
        android.util.Log.d("NotificationAdapter", "✅ Adapter updated, itemCount: ${notifications.size}")
    }
}
