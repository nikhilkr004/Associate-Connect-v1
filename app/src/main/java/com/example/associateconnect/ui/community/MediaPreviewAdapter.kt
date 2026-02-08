package com.example.associateconnect.ui.community

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.associateconnect.R

class MediaPreviewAdapter(
    private val mediaUris: List<Uri>,
    private val isVideo: Boolean
) : RecyclerView.Adapter<MediaPreviewAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imageView: ImageView = view.findViewById(R.id.ivPreview)
        val videoIcon: ImageView = view.findViewById(R.id.ivVideoIndicator)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        // We can reuse a simple item layout or create one. 
        // For simplicity, let's reuse item_community_post_advisor but with some tweaks or create a new internal one.
        // Actually, let's just create a quick layout in code or assume a simple item layout.
        // Better: create 'item_media_preview.xml'
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_media_preview, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val uri = mediaUris[position]
        Glide.with(holder.itemView.context)
            .load(uri)
            .centerCrop()
            .into(holder.imageView)
            
        holder.videoIcon.visibility = if (isVideo) View.VISIBLE else View.GONE
    }

    override fun getItemCount() = mediaUris.size
}
