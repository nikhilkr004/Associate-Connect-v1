package com.example.associateconnect.Adapters


import android.net.Uri
import android.view.LayoutInflater
import android.view.View

import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.associateconnect.R

class CertificateAdapter(
    val imageUris: MutableList<Uri>,
    private val onImageRemoveListener: OnImageRemoveListener
) : RecyclerView.Adapter<CertificateAdapter.ImageViewHolder>() {

    interface OnImageRemoveListener {
        fun onImageRemoved(position: Int)

    }

    inner class ImageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val imageView: ImageView = itemView.findViewById(R.id.imageView)
        val removeButton: ImageView = itemView.findViewById(R.id.removeButton)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ImageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_image, parent, false)
        return ImageViewHolder(view)
    }

    override fun onBindViewHolder(holder: ImageViewHolder, position: Int) {
        val uri = imageUris[position]

        Glide.with(holder.itemView.context)
            .load(uri)
            .into(holder.imageView)

        holder.removeButton.setOnClickListener {
            onImageRemoveListener.onImageRemoved(position)
        }
    }

    override fun getItemCount(): Int = imageUris.size
}