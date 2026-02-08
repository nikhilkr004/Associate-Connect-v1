package com.example.associateconnect.ui.community

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.example.associateconnect.databinding.FragmentAdvisorCommunityBinding
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class AdvisorCommunityFragment : Fragment() {

    private var _binding: FragmentAdvisorCommunityBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: CommunityViewModel
    private lateinit var adapter: AdvisorPostAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdvisorCommunityBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        viewModel = ViewModelProvider(this)[CommunityViewModel::class.java]
        setupRecyclerView()
        setupObservers()
        setupClickListeners()

        // Load data
        val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
        currentUserId?.let {
            viewModel.loadAnalytics(it)
            viewModel.loadAdvisorPosts(it)
        }
    }

    private var fullPostList: List<com.example.associateconnect.data.Post> = emptyList()

    private fun setupRecyclerView() {
        adapter = AdvisorPostAdapter(emptyList()) { post ->
            val intent = Intent(requireContext(), PostDetailActivity::class.java)
            intent.putExtra("post_data", com.google.gson.Gson().toJson(post))
            startActivity(intent)
        }
        binding.rvPosts.layoutManager = GridLayoutManager(context, 3)
        binding.rvPosts.adapter = adapter
    }
    
    // ...

    private fun setupObservers() {
        lifecycleScope.launch {
            viewModel.posts.collectLatest { posts ->
                fullPostList = posts
                // Default: Show Images (Grid)
                val images = posts.filter { it.mediaType == "IMAGE" }
                adapter.updatePosts(images)
            }
        }
        lifecycleScope.launch {
            viewModel.analytics.collectLatest { analytics ->
                binding.tvTotalViews.text = (analytics["views"] ?: 0).toString()
                binding.tvTotalLikes.text = (analytics["likes"] ?: 0).toString()
                binding.tvProfileVisits.text = (analytics["profile_visits"] ?: 0).toString()
            }
        }
    }

    private fun setupClickListeners() {
        binding.fabAddPost.setOnClickListener {
             val intent = Intent(requireContext(), CreatePostActivity::class.java)
             startActivity(intent)
        }
        
        binding.ivTabGrid.setOnClickListener {
            // Filter Images Only (Posts)
            binding.ivTabGrid.setColorFilter(android.graphics.Color.BLACK)
            binding.ivTabReels.setColorFilter(android.graphics.Color.LTGRAY)
            val images = fullPostList.filter { it.mediaType == "IMAGE" }
            adapter.updatePosts(images)
        }
        
        binding.ivTabReels.setOnClickListener {
            // Filter Video Only (Reels)
            binding.ivTabGrid.setColorFilter(android.graphics.Color.LTGRAY)
            binding.ivTabReels.setColorFilter(android.graphics.Color.BLACK)
            val videos = fullPostList.filter { it.mediaType == "VIDEO" }
            adapter.updatePosts(videos)
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
