package com.example.associateconnect.ui.chatlist

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.associateconnect.ChatActivity
import com.example.associateconnect.databinding.FragmentChatListBinding
import com.example.associateconnect.ui.chatlist.ChatListAdapter

class ChatListFragment : Fragment() {

    private var _binding: FragmentChatListBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: ChatListViewModel
    private lateinit var adapter: ChatListAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChatListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(this)[ChatListViewModel::class.java]

        setupRecyclerView()
        observeViewModel()
        
        viewModel.loadChats()
    }
    
    private fun setupRecyclerView() {
        adapter = ChatListAdapter { chatItem ->
            val intent = Intent(requireContext(), ChatActivity::class.java).apply {
                putExtra("CALL_ID", chatItem.callId)
                putExtra("CHANNEL_NAME", chatItem.channelName)
                putExtra("receiverId", chatItem.studentId)
                putExtra("IS_HISTORY", true) // Trigger History Mode
                putExtra("TOTAL_AMOUNT", chatItem.totalAmount)
                putExtra("advisorName", chatItem.studentName)
                putExtra("CALL_TYPE", chatItem.type) // Pass the correct type (VIDEO/AUDIO/CHAT)
            }
            startActivity(intent)
        }
        binding.rvChatList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvChatList.adapter = adapter
    }
    
    private fun observeViewModel() {
        viewModel.chatList.observe(viewLifecycleOwner) { list ->
            if (list.isEmpty()) {
                binding.tvEmpty.visibility = View.VISIBLE
                binding.rvChatList.visibility = View.GONE
            } else {
                binding.tvEmpty.visibility = View.GONE
                binding.rvChatList.visibility = View.VISIBLE
                adapter.submitList(list)
            }
        }
        
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
