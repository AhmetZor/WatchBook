package com.example.watchbook.ui.detail

import android.view.LayoutInflater
import android.view.ViewGroup
import com.example.watchbook.databinding.ItemCastMemberBinding
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.domain.model.Cast
import com.example.watchbook.utils.ImageLoader

class CastAdapter : ListAdapter<Cast, CastAdapter.CastViewHolder>(CastDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CastViewHolder {
        val binding = ItemCastMemberBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CastViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CastViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class CastViewHolder(private val binding: ItemCastMemberBinding) : RecyclerView.ViewHolder(binding.root) {
        private val profileImage = binding.profileImage
        private val actorName = binding.actorName
        private val characterName = binding.characterName

        fun bind(cast: Cast) {
            actorName.text = cast.name
            characterName.text = cast.character
            
            ImageLoader.loadProfileImage(profileImage, cast.profilePath)
        }
    }

    private class CastDiffCallback : DiffUtil.ItemCallback<Cast>() {
        override fun areItemsTheSame(oldItem: Cast, newItem: Cast): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Cast, newItem: Cast): Boolean {
            return oldItem == newItem
        }
    }
}