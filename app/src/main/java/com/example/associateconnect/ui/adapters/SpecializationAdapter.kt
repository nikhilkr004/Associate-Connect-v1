package com.example.associateconnect.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ItemSpecializationRowBinding
import com.google.android.material.textfield.TextInputEditText

class SpecializationAdapter(
    private val allSpecializations: List<String>,
    private val preSelected: List<String>,
    private val uploadedUrls: Map<String, String>,
    private val onSelectionChanged: (List<String>) -> Unit,
    private val onUploadClicked: (String, TextInputEditText) -> Unit
) : RecyclerView.Adapter<SpecializationAdapter.ViewHolder>() {

    private val selectedItems = preSelected.toMutableList()
    private val uploadedUrlMap = uploadedUrls.toMutableMap()

    inner class ViewHolder(val binding: ItemSpecializationRowBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSpecializationRowBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val spec = allSpecializations[position]
        val isSelected = selectedItems.contains(spec)

        holder.binding.apply {
            // Detach listener to prevent loop
            cbSpecialization.setOnCheckedChangeListener(null)

            cbSpecialization.text = spec
            cbSpecialization.isChecked = isSelected
            tilUpload.visibility = if (isSelected) View.VISIBLE else View.GONE

            // Logic for Upload Button State
            if (isSelected) {
                if (uploadedUrlMap.containsKey(spec)) {
                    etUpload.setText("Certificate Uploaded")
                    etUpload.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.check_circle, 0) // Ensure drawable exists
                    etUpload.compoundDrawableTintList = ContextCompat.getColorStateList(root.context, R.color.green)
                } else {
                    etUpload.setText("Upload Certificate") // Changed from empty string for clarity
                    etUpload.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.upload_icon, 0) // Ensure drawable exists
                    etUpload.compoundDrawableTintList = ContextCompat.getColorStateList(root.context, R.color.gray)
                }
            }

            // Re-attach listener
            cbSpecialization.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    if (selectedItems.size >= 8) {
                        cbSpecialization.isChecked = false
                        // Notify restriction if needed via callback or Toast from Fragment
                    } else {
                        selectedItems.add(spec)
                        tilUpload.visibility = View.VISIBLE
                        notifyItemChanged(position) // Refresh layout for this item
                        onSelectionChanged(selectedItems.toList())
                    }
                } else {
                    selectedItems.remove(spec)
                    tilUpload.visibility = View.GONE
                    notifyItemChanged(position)
                    onSelectionChanged(selectedItems.toList())
                }
            }

            etUpload.setOnClickListener {
                onUploadClicked(spec, etUpload)
            }
        }
    }

    override fun getItemCount() = allSpecializations.size
    
    fun markAsUploaded(specName: String) {
        uploadedUrlMap[specName] = "uploaded"
        val pos = allSpecializations.indexOf(specName)
        if (pos != -1) {
            notifyItemChanged(pos)
        }
    }
}
