package com.example.associateconnect.ui.chatlist

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ItemChatListBinding
import java.text.SimpleDateFormat
import java.util.Locale

class ChatListAdapter(
    private val onItemClick: (ChatListItem) -> Unit
) : RecyclerView.Adapter<ChatListAdapter.ChatViewHolder>() {

    private var chatList = listOf<ChatListItem>()

    fun submitList(list: List<ChatListItem>) {
        chatList = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val binding = ItemChatListBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ChatViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        holder.bind(chatList[position])
    }

    override fun getItemCount(): Int = chatList.size

    inner class ChatViewHolder(private val binding: ItemChatListBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ChatListItem) {
            binding.tvResultName.text = item.studentName
            binding.tvResultCategory.text = item.lastMessage.ifEmpty { "No messages yet" }
            
            if (item.lastMessageTime != null) {
                val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
                binding.tvTime.text = sdf.format(item.lastMessageTime)
            } else {
                binding.tvTime.text = ""
            }
            
            if (item.studentImage.isNotEmpty()) {
                Glide.with(binding.root.context)
                    .load(item.studentImage)
                    .placeholder(R.drawable.user)
                    .into(binding.ivResultUser)
            } else {
                binding.ivResultUser.setImageResource(R.drawable.user)
            }
            
            binding.root.setOnClickListener {
                onItemClick(item)
            }
        }
    }
}
