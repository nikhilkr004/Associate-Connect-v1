package com.example.associateconnect.ui.adapters

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.associateconnect.data.model.ChatMessage
import com.example.associateconnect.R
import java.text.SimpleDateFormat
import java.util.Locale

class ChatAdapter(
    private val context: Context,
    private val currentUserId: String,
    private val onMessageLongClick: (ChatMessage) -> Unit
) : RecyclerView.Adapter<ChatAdapter.ChatViewHolder>() {

    private val messages = mutableListOf<ChatMessage>()

    fun setMessages(newMessages: List<ChatMessage>) {
        messages.clear()
        messages.addAll(newMessages)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val view = LayoutInflater.from(context).inflate(R.layout.item_chat_message, parent, false)
        return ChatViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        val message = messages[position]
        holder.bind(message)
    }

    override fun getItemCount(): Int = messages.size

    inner class ChatViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val layoutSender: LinearLayout = itemView.findViewById(R.id.layoutSender)
        private val layoutReceiver: LinearLayout = itemView.findViewById(R.id.layoutReceiver)

        // Sender Views
        private val tvSenderMessage: TextView = itemView.findViewById(R.id.tvSenderMessage)
        private val ivSenderImage: ImageView = itemView.findViewById(R.id.ivSenderImage)
        private val layoutSenderDoc: LinearLayout = itemView.findViewById(R.id.layoutSenderDoc)
        private val tvSenderDocName: TextView = itemView.findViewById(R.id.tvSenderDocName)
        private val tvSenderTime: TextView = itemView.findViewById(R.id.tvSenderTime)

        // Receiver Views
        private val tvReceiverMessage: TextView = itemView.findViewById(R.id.tvReceiverMessage)
        private val ivReceiverImage: ImageView = itemView.findViewById(R.id.ivReceiverImage)
        private val layoutReceiverDoc: LinearLayout = itemView.findViewById(R.id.layoutReceiverDoc)
        private val tvReceiverDocName: TextView = itemView.findViewById(R.id.tvReceiverDocName)
        private val tvReceiverTime: TextView = itemView.findViewById(R.id.tvReceiverTime)

        fun bind(message: ChatMessage) {
            val isMe = message.senderId == currentUserId
            val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
            val formattedTime = if (message.timestamp != null) timeFormat.format(message.timestamp.toDate()) else ""

            if (isMe) {
                // Show Sender Layout
                layoutSender.visibility = View.VISIBLE
                layoutReceiver.visibility = View.GONE
                tvSenderTime.text = formattedTime

                when (message.type) {
                    "text" -> {
                        tvSenderMessage.visibility = View.VISIBLE
                        ivSenderImage.visibility = View.GONE
                        layoutSenderDoc.visibility = View.GONE
                        tvSenderMessage.text = message.content
                    }
                    "image" -> {
                        tvSenderMessage.visibility = View.GONE
                        ivSenderImage.visibility = View.VISIBLE
                        layoutSenderDoc.visibility = View.GONE
                        Glide.with(context)
                            .load(message.content)
                            .placeholder(R.drawable.user) // Use a better placeholder if available
                            .into(ivSenderImage)
                        
                        ivSenderImage.setOnClickListener {
                             // Optional: Open full screen image
                        }
                    }
                    "document" -> {
                        tvSenderMessage.visibility = View.GONE
                        ivSenderImage.visibility = View.GONE
                        layoutSenderDoc.visibility = View.VISIBLE
                        tvSenderDocName.text = message.name
                        
                        layoutSenderDoc.setOnClickListener {
                            openDocument(message.content)
                        }
                    }
                }
                
                // Long click to delete own messages
                itemView.setOnLongClickListener {
                    onMessageLongClick(message)
                    true
                }

            } else {
                // Show Receiver Layout
                layoutSender.visibility = View.GONE
                layoutReceiver.visibility = View.VISIBLE
                tvReceiverTime.text = formattedTime

                when (message.type) {
                    "text" -> {
                        tvReceiverMessage.visibility = View.VISIBLE
                        ivReceiverImage.visibility = View.GONE
                        layoutReceiverDoc.visibility = View.GONE
                        tvReceiverMessage.text = message.content
                    }
                    "image" -> {
                        tvReceiverMessage.visibility = View.GONE
                        ivReceiverImage.visibility = View.VISIBLE
                        layoutReceiverDoc.visibility = View.GONE
                        Glide.with(context)
                            .load(message.content)
                            .placeholder(R.drawable.user)
                            .into(ivReceiverImage)
                         ivReceiverImage.setOnClickListener {
                             // Optional: Open full screen image
                        }
                    }
                    "document" -> {
                        tvReceiverMessage.visibility = View.GONE
                        ivReceiverImage.visibility = View.GONE
                        layoutReceiverDoc.visibility = View.VISIBLE
                        tvReceiverDocName.text = message.name
                        
                        layoutReceiverDoc.setOnClickListener {
                            openDocument(message.content)
                        }
                    }
                }
                itemView.setOnLongClickListener(null)
            }
        }
        
        private fun openDocument(url: String) {
            try {
                val intent = Intent(Intent.ACTION_VIEW)
                intent.data = Uri.parse(url)
                // intent.type = "application/pdf" // Or specific type, but allowing browser to handle it is often safer for generic docs
                context.startActivity(intent)
            } catch (e: Exception) {
               // Handle no app found
            }
        }
    }
}
