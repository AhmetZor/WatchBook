package com.example.watchbook.utils

import androidx.recyclerview.widget.DiffUtil
import com.example.watchbook.domain.model.Movie

/**
 * Shared DiffUtil callback for Movie objects.
 * Used across all movie adapters to ensure consistent behavior.
 */
object MovieDiffUtil : DiffUtil.ItemCallback<Movie>() {
    
    override fun areItemsTheSame(oldItem: Movie, newItem: Movie): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: Movie, newItem: Movie): Boolean {
        return oldItem == newItem
    }
}



