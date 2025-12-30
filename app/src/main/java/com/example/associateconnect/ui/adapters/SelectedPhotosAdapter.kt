package com.example.associateconnect.ui.adapters

import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ItemSelectedPhotoBinding

class SelectedPhotosAdapter(
    private val photoUris: List<Uri>,
    private val onRemoveClick: (Int) -> Unit
) : RecyclerView.Adapter<SelectedPhotosAdapter.PhotoViewHolder>() {

    inner class PhotoViewHolder(val binding: ItemSelectedPhotoBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PhotoViewHolder {
        val binding = ItemSelectedPhotoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return PhotoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PhotoViewHolder, position: Int) {
        val uri = photoUris[position]
        
        Glide.with(holder.itemView.context)
            .load(uri)
            .placeholder(R.drawable.user)
            .into(holder.binding.ivPhoto)
        
        holder.binding.btnRemove.setOnClickListener {
            onRemoveClick(position)
        }
    }

    override fun getItemCount() = photoUris.size
}
