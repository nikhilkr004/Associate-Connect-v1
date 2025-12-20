package com.example.associateconnect.ui.adapters

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.associateconnect.R

class CertificateAdapter(
    private val pdfUris: MutableList<Uri>,
    private val pdfNames: MutableList<String>,
    private val onPdfRemoveListener: OnPdfRemoveListener
) : RecyclerView.Adapter<CertificateAdapter.PdfViewHolder>() {

    interface OnPdfRemoveListener {
        fun onPdfRemoved(position: Int)
    }

    inner class PdfViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val pdfIcon: ImageView = itemView.findViewById(R.id.pdfIcon)
        val pdfName: TextView = itemView.findViewById(R.id.pdfName)
        val removeButton: ImageView = itemView.findViewById(R.id.removeButton)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PdfViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_image, parent, false)
        return PdfViewHolder(view)
    }

    override fun onBindViewHolder(holder: PdfViewHolder, position: Int) {
        val pdfName = pdfNames.getOrNull(position) ?: "Certificate_${position + 1}"

        holder.pdfName.text = pdfName

        holder.removeButton.setOnClickListener {
            onPdfRemoveListener.onPdfRemoved(position)
        }

        // Optional: Add click to view PDF
        holder.itemView.setOnClickListener {
            // You can implement PDF viewer here
        }
    }

    override fun getItemCount(): Int = pdfUris.size

    fun addPdf(uri: Uri, name: String) {
        pdfUris.add(uri)
        pdfNames.add(name)
        notifyItemInserted(pdfUris.size - 1)
    }

    fun removePdf(position: Int) {
        if (position in 0 until pdfUris.size) {
            pdfUris.removeAt(position)
            pdfNames.removeAt(position)
            notifyItemRemoved(position)
        }
    }
}