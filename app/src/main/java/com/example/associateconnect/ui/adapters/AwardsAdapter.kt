package com.example.associateconnect.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.associateconnect.data.model.Award
import com.example.associateconnect.databinding.ItemAwardBinding

class AwardsAdapter(
    private val awards: MutableList<Award>,
    private val onDelete: (Award) -> Unit
) : RecyclerView.Adapter<AwardsAdapter.AwardViewHolder>() {

    inner class AwardViewHolder(private val binding: ItemAwardBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(award: Award) {
            binding.tvAwardTitle.text = award.title
            binding.tvAwardIssuer.text = award.issuer
            binding.tvAwardDate.text = award.date

            if (award.url.isNotEmpty()) {
                Glide.with(itemView.context)
                     .load(award.url)
                     .placeholder(com.example.associateconnect.R.drawable.ic_certificate_placeholder)
                     .into(binding.imgAward)
            } else {
                 binding.imgAward.setImageResource(com.example.associateconnect.R.drawable.ic_certificate_placeholder)
            }

            binding.btnDeleteAward.setOnClickListener {
                onDelete(award)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AwardViewHolder {
        val binding = ItemAwardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return AwardViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AwardViewHolder, position: Int) {
        holder.bind(awards[position])
    }

    override fun getItemCount(): Int = awards.size

    fun updateList(newAwards: List<Award>) {
        awards.clear()
        awards.addAll(newAwards)
        notifyDataSetChanged()
    }
}
