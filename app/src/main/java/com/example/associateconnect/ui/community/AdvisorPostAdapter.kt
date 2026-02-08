package com.example.associateconnect.ui.community

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.associateconnect.R
import com.example.associateconnect.data.Post

class AdvisorPostAdapter(
    private var posts: List<Post>,
    private val onPostClick: (Post) -> Unit
) : RecyclerView.Adapter<AdvisorPostAdapter.PostViewHolder>() {

    class PostViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivThumbnail: ImageView = itemView.findViewById(R.id.ivPostThumbnail)
        val ivVideoIcon: ImageView = itemView.findViewById(R.id.ivVideoIcon)
        val tvViewCount: TextView = itemView.findViewById(R.id.tvViewCount)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_community_post_advisor, parent, false)
        return PostViewHolder(view)
    }

    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        val post = posts[position]
        
        // Load Thumbnail
        Glide.with(holder.itemView.context)
            .load(post.mediaUrl)
            .placeholder(android.R.color.darker_gray)
            .into(holder.ivThumbnail)

        // Show video icon if applicable
        holder.ivVideoIcon.visibility = if (post.mediaType == "VIDEO") View.VISIBLE else View.GONE
        
        // Set view count
        holder.tvViewCount.text = "${post.viewCount} views"

        holder.itemView.setOnClickListener { onPostClick(post) }
    }

    override fun getItemCount() = posts.size

    fun updatePosts(newPosts: List<Post>) {
        posts = newPosts
        notifyDataSetChanged()
    }
}
